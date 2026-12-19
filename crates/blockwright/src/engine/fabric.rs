//! Fabric Meta supplies launcher profiles for both roles. Knot can load the vanilla
//! server bundler directly and remaps obfuscated games on first start.
use super::managed_client as launcher;
use crate::{config::InstanceRole, http, loader::ResolvedVersions};
use anyhow::{ensure, Context, Result};
use serde_json::{json, Value};
use std::{env, fs, io::Read, path::Path};

fn normalize_profile(profile: &mut Value) -> Result<()> {
    let libs = profile["libraries"]
        .as_array_mut()
        .context("missing Fabric libraries")?;
    for lib in libs {
        let name = lib["name"]
            .as_str()
            .context("missing Fabric artifact name")?;
        let coords: Vec<_> = name.split(':').collect();
        let [group, artifact, version] = &coords[..] else {
            anyhow::bail!("invalid Fabric artifact: {name}")
        };
        ensure!(
            coords.iter().all(|v| !v.is_empty()
                && !v.starts_with('.')
                && v.bytes()
                    .all(|c| c.is_ascii_alphanumeric() || b".-+_".contains(&c))),
            "invalid Fabric coordinates: {name}"
        );
        let path = format!(
            "{}/{artifact}/{version}/{artifact}-{version}.jar",
            group.replace('.', "/")
        );
        let base = lib["url"]
            .as_str()
            .context("missing Fabric library repository")?;
        ensure!(base.starts_with("https://"), "invalid Fabric repository");
        lib["downloads"] =
            json!({"artifact":{"path":path,"url":format!("{}/{path}",base.trim_end_matches('/'))}});
    }
    Ok(())
}

fn profile_file(dir: &Path, v: &ResolvedVersions) -> std::path::PathBuf {
    let id = v.client_id();
    dir.join("versions").join(&id).join(format!("{id}.json"))
}

pub(super) async fn install(role: InstanceRole, v: &ResolvedVersions, dir: &Path) -> Result<()> {
    let mc = &v.minecraft_version;
    launcher::ensure_vanilla_metadata(dir, mc).await?;
    let vanilla =
        launcher::read_json_file(&dir.join("versions").join(mc).join(format!("{mc}.json")))?;
    let side = role.as_str();
    let url = vanilla["downloads"][side]["url"]
        .as_str()
        .context("missing vanilla download")?;
    let kind = if role == InstanceRole::Server {
        "server"
    } else {
        "profile"
    };
    let endpoint = format!(
        "https://meta.fabricmc.net/v2/versions/loader/{mc}/{}/{kind}/json",
        v.loader_version
    );
    let mut profile: Value = serde_json::from_slice(&http::get_bytes(&endpoint).await?)?;
    ensure!(
        profile["inheritsFrom"] == mc.as_str(),
        "unexpected Fabric Minecraft version"
    );
    normalize_profile(&mut profile)?;
    if role == InstanceRole::Server {
        // The bundled server has its own dependencies; don't inherit client libraries.
        profile.as_object_mut().unwrap().remove("inheritsFrom");
    }
    let path = profile_file(dir, v);
    fs::create_dir_all(path.parent().unwrap())?;
    fs::write(path, serde_json::to_vec(&profile)?)?;
    let jar = dir.join(format!("{side}.jar"));
    let id = v.client_id();
    tokio::try_join!(
        http::download(url, &jar),
        launcher::ensure_client_libraries(dir, &id)
    )?;
    if mc.starts_with("1.") {
        let url = vanilla["downloads"][format!("{side}_mappings")]["url"]
            .as_str()
            .context("missing Mojang mappings")?;
        let official = String::from_utf8(http::get_bytes(url).await?)?;
        let inter = dir.join(format!(
            "libraries/net/fabricmc/intermediary/{mc}/intermediary-{mc}.jar"
        ));
        let output = dir.join("blockwright-mappings.txt");
        super::blocking(move || {
            let mut zip = zip::ZipArchive::new(fs::File::open(inter)?)?;
            let mut tiny = String::new();
            zip.by_name("mappings/mappings.tiny")?
                .read_to_string(&mut tiny)?;
            fs::write(output, crate::mappings::fabric(&tiny, &official)?)?;
            Ok(())
        })
        .await?;
    }
    if role == InstanceRole::Client {
        launcher::ensure_client_assets(dir, mc).await?;
    }
    Ok(())
}

pub(super) fn server_args(dir: &Path, v: &ResolvedVersions) -> Result<Vec<String>> {
    let profile = launcher::read_json_file(&profile_file(dir, v))?;
    let mut cp = Vec::new();
    for library in profile["libraries"]
        .as_array()
        .context("missing Fabric libraries")?
    {
        cp.push(
            dir.join("libraries").join(
                library["downloads"]["artifact"]["path"]
                    .as_str()
                    .context("missing Fabric library path")?,
            ),
        );
    }
    cp.push(dir.join("server.jar"));
    let mut args = Vec::new();
    if let Some(jvm) = profile["arguments"]["jvm"].as_array() {
        for arg in jvm {
            args.push(
                arg.as_str()
                    .context("invalid Fabric JVM argument")?
                    .to_string(),
            );
        }
    }
    args.extend([
        "-cp".to_string(),
        env::join_paths(cp)?
            .into_string()
            .map_err(|_| anyhow::anyhow!("invalid Fabric classpath"))?,
        profile["mainClass"]
            .as_str()
            .context("missing Fabric server main class")?
            .to_string(),
    ]);
    Ok(args)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::config::Loader;
    use crate::test_support::TempDir;

    #[test]
    fn server_has_knot_and_bundler_on_the_classpath() {
        let tmp = TempDir::new("fabric_server");
        let version = ResolvedVersions {
            loader: Loader::Fabric,
            minecraft_version: "1.21.1".into(),
            loader_version: "0.20.1".into(),
        };
        let mut profile = json!({
            "mainClass":"net.fabricmc.loader.impl.launch.knot.KnotServer",
            "libraries":[{"name":"net.fabricmc:fabric-loader:0.20.1","url":"https://maven.fabricmc.net/"}],
            "arguments":{"jvm":["-Dtest=true"]}
        });
        normalize_profile(&mut profile).unwrap();
        let path = profile_file(tmp.path(), &version);
        fs::create_dir_all(path.parent().unwrap()).unwrap();
        fs::write(path, serde_json::to_vec(&profile).unwrap()).unwrap();
        let args = server_args(tmp.path(), &version).unwrap();
        assert_eq!(args[..2], ["-Dtest=true", "-cp"]);
        let cp: Vec<_> = env::split_paths(&args[2]).collect();
        assert_eq!(
            cp,
            [
                tmp.path()
                    .join("libraries/net/fabricmc/fabric-loader/0.20.1/fabric-loader-0.20.1.jar"),
                tmp.path().join("server.jar")
            ]
        );
        assert_eq!(args[3], "net.fabricmc.loader.impl.launch.knot.KnotServer");
    }

    #[test]
    fn rejects_bad_fabric_library_paths() {
        for name in [
            "com.example:../jar:1",
            "com.example:bad",
            "com.example:thing:..",
        ] {
            let mut profile =
                json!({"libraries":[{"name":name,"url":"https://maven.fabricmc.net/"}]});
            assert!(normalize_profile(&mut profile).is_err());
        }
    }
}
