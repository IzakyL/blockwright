use std::{
    collections::HashMap,
    path::{Path, PathBuf},
    sync::{Mutex, OnceLock},
    time::{Duration, Instant},
};

use crate::config::{GameConfig, Loader};
use anyhow::{Context, Result};
use serde::{Deserialize, Serialize};
use urlencoding::encode;

pub(crate) const NEOFORGE_MAVEN_BASE: &str = "https://maven.neoforged.net/releases";
pub(crate) const NEOFORGE_GROUP_PATH: &str = "net/neoforged/neoforge";

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ResolvedVersions {
    pub loader: Loader,
    pub minecraft_version: String,
    pub loader_version: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct RuntimeRequirements {
    pub java_runtime: String,
    pub minimum_java: u16,
    pub managed_agent_minecraft: String,
    pub managed_agent_loader: String,
    pub managed_agent_java_release: u16,
}

impl ResolvedVersions {
    pub fn client_id(&self) -> String {
        match self.loader {
            Loader::Fabric => format!(
                "fabric-loader-{}-{}",
                self.loader_version, self.minecraft_version
            ),
            Loader::Forge => format!("{}-forge-{}", self.minecraft_version, self.loader_version),
            Loader::NeoForge => format!("neoforge-{}", self.loader_version),
        }
    }

    pub fn group_path(&self) -> &'static str {
        match self.loader {
            Loader::Fabric => "net/fabricmc/fabric-loader",
            Loader::Forge => "net/minecraftforge/forge",
            Loader::NeoForge => NEOFORGE_GROUP_PATH,
        }
    }

    pub fn artifact_version(&self) -> String {
        match self.loader {
            Loader::Forge => format!("{}-{}", self.minecraft_version, self.loader_version),
            Loader::Fabric | Loader::NeoForge => self.loader_version.clone(),
        }
    }
}

pub async fn resolve_versions(game: &GameConfig) -> Result<ResolvedVersions> {
    if game.loader == Loader::Fabric {
        anyhow::ensure!(
            matches!(
                game.minecraft_version.as_str(),
                "1.20.1" | "1.21.1" | "1.21.11" | "26.4.1"
            ),
            "unsupported Fabric Minecraft version: {}",
            game.minecraft_version
        );
        let version = &game.loader_version;
        anyhow::ensure!(
            version.split('.').count() == 3 && version.split('.').all(|n| n.parse::<u16>().is_ok()),
            "pin a numeric Fabric loader_version such as 0.20.1"
        );
        return Ok(ResolvedVersions {
            loader: Loader::Fabric,
            minecraft_version: game.minecraft_version.clone(),
            loader_version: version.clone(),
        });
    }
    if game.loader == Loader::Forge {
        anyhow::ensure!(game.minecraft_version == "1.20.1" && game.loader_version == "47.4.10",
            "Forge support requires minecraft_version = \"1.20.1\" and loader_version = \"47.4.10\"");
        return Ok(ResolvedVersions {
            loader: Loader::Forge,
            minecraft_version: game.minecraft_version.clone(),
            loader_version: game.loader_version.clone(),
        });
    }
    let minecraft_version = game.minecraft_version.clone();
    let loader_version = resolve_loader_version(&game.loader_version, &minecraft_version).await?;
    let minecraft_version = if minecraft_version == "latest" {
        minecraft_version_from_loader(&loader_version)
    } else {
        minecraft_version
    };

    Ok(ResolvedVersions {
        loader: Loader::NeoForge,
        minecraft_version,
        loader_version,
    })
}

pub(crate) async fn resolve_loader_version(
    requested: &str,
    minecraft_version: &str,
) -> Result<String> {
    if requested != "latest" {
        return Ok(requested.to_string());
    }

    // Server and client launches in one process resolve the same "latest"; ask Maven once.
    static RESOLVED: OnceLock<Mutex<HashMap<String, (Instant, String)>>> = OnceLock::new();
    const FRESH_FOR: Duration = Duration::from_secs(10 * 60);
    let cache = RESOLVED.get_or_init(Default::default);
    if let Some((at, version)) = cache.lock().unwrap().get(minecraft_version) {
        if at.elapsed() < FRESH_FOR {
            return Ok(version.clone());
        }
    }

    let url = format!("{NEOFORGE_MAVEN_BASE}/{NEOFORGE_GROUP_PATH}/maven-metadata.xml");
    let metadata = crate::http::http_client()
        .get(&url)
        .send()
        .await
        .with_context(|| format!("failed to query NeoForge versions from {url}"))?
        .error_for_status()
        .with_context(|| format!("NeoForge version query failed: {url}"))?
        .text()
        .await
        .context("failed to read NeoForge Maven metadata")?;

    let version = latest_loader_version(&parse_maven_versions(&metadata), minecraft_version)?;
    cache.lock().unwrap().insert(
        minecraft_version.to_string(),
        (Instant::now(), version.clone()),
    );
    Ok(version)
}

fn latest_loader_version(versions: &[String], minecraft_version: &str) -> Result<String> {
    if minecraft_version == "latest" {
        return versions
            .last()
            .cloned()
            .context("NeoForge Maven metadata returned no versions");
    }

    let prefix = loader_version_prefix_for_minecraft(minecraft_version);
    versions
        .iter()
        .rev()
        .find(|version| version.starts_with(&prefix))
        .cloned()
        .with_context(|| {
            format!(
                "NeoForge Maven metadata returned no versions matching Minecraft {minecraft_version} ({prefix}*)"
            )
        })
}

pub(crate) fn parse_maven_versions(metadata: &str) -> Vec<String> {
    let mut versions = Vec::new();
    let mut rest = metadata;
    while let Some(start) = rest.find("<version>") {
        rest = &rest[start + "<version>".len()..];
        let Some(end) = rest.find("</version>") else {
            break;
        };
        versions.push(rest[..end].trim().to_string());
        rest = &rest[end + "</version>".len()..];
    }
    versions
}

fn minecraft_version_from_loader(loader_version: &str) -> String {
    let mut parts = loader_version.split('.');
    if loader_version.starts_with("26.") {
        return parts.take(3).collect::<Vec<_>>().join(".");
    }
    match (parts.next(), parts.next()) {
        (Some(major), Some(minor)) => format!("1.{major}.{minor}"),
        _ => loader_version.to_string(),
    }
}

fn loader_version_prefix_for_minecraft(minecraft_version: &str) -> String {
    minecraft_version
        .strip_prefix("1.")
        .unwrap_or(minecraft_version)
        .to_string()
        + "."
}

pub async fn ensure_installer(store_dir: &Path, versions: &ResolvedVersions) -> Result<PathBuf> {
    let version = versions.artifact_version();
    let id = versions.loader.id();
    let filename = format!("{id}-{version}-installer.jar");
    let jar_path = store_dir
        .join(id)
        .join("installer")
        .join(&version)
        .join(filename);
    if jar_path.exists() {
        return Ok(jar_path);
    }

    let base = match versions.loader {
        Loader::Fabric => {
            anyhow::bail!("Fabric uses launcher metadata instead of a Forge installer")
        }
        Loader::Forge => "https://maven.minecraftforge.net",
        Loader::NeoForge => NEOFORGE_MAVEN_BASE,
    };
    let url = format!(
        "{base}/{}/{}/{id}-{}-installer.jar",
        versions.group_path(),
        encode(&version),
        encode(&version)
    );
    crate::http::download(&url, &jar_path)
        .await
        .with_context(|| format!("failed to download {id} installer from {url}"))?;

    Ok(jar_path)
}

/// What the bundled agent is built for (agent/neoforge-1.21.1/gradle.properties).
const AGENT_MINECRAFT: &str = "[1.21.1]";
const AGENT_LOADER: &str = "[21.1.233,)";
const AGENT_JAVA_RELEASE: u16 = 21;

pub fn runtime_requirements(game: &GameConfig, resolved: &ResolvedVersions) -> RuntimeRequirements {
    if resolved.loader == Loader::Fabric || resolved.minecraft_version == "26.1.2" {
        let java = required_java(&resolved.minecraft_version);
        return RuntimeRequirements {
            java_runtime: game.java.runtime.clone(),
            minimum_java: java,
            managed_agent_minecraft: format!("[{}]", resolved.minecraft_version),
            managed_agent_loader: format!("[{}]", resolved.loader_version),
            managed_agent_java_release: java,
        };
    }
    if resolved.loader == Loader::Forge {
        return RuntimeRequirements {
            java_runtime: game.java.runtime.clone(),
            minimum_java: 17,
            managed_agent_minecraft: "[1.20.1]".into(),
            managed_agent_loader: "[47.4.10]".into(),
            managed_agent_java_release: 17,
        };
    }
    RuntimeRequirements {
        java_runtime: game.java.runtime.clone(),
        minimum_java: required_java(&resolved.minecraft_version).max(AGENT_JAVA_RELEASE),
        managed_agent_minecraft: AGENT_MINECRAFT.to_string(),
        managed_agent_loader: AGENT_LOADER.to_string(),
        managed_agent_java_release: AGENT_JAVA_RELEASE,
    }
}

/// The Java release a Minecraft version runs on.
fn required_java(minecraft_version: &str) -> u16 {
    let mut parts = minecraft_version
        .split(['.', '-'])
        .map_while(|part| part.parse::<u32>().ok());
    let version = (
        parts.next().unwrap_or(0),
        parts.next().unwrap_or(0),
        parts.next().unwrap_or(0),
    );
    match version {
        (major, _, _) if major >= 26 => 25,
        (1, minor, patch) if (minor, patch) >= (20, 5) => 21,
        (1, minor, _) if minor >= 18 => 17,
        (1, 17, _) => 16,
        _ => 8,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn forge_uses_installer_coordinates_and_client_profile_id() {
        let config = GameConfig {
            loader: Loader::Forge,
            minecraft_version: "1.20.1".into(),
            loader_version: "47.4.10".into(),
            ..Default::default()
        };
        let target = resolve_versions(&config).await.unwrap();
        assert_eq!(target.client_id(), "1.20.1-forge-47.4.10");
        assert_eq!(target.group_path(), "net/minecraftforge/forge");
        assert_eq!(target.artifact_version(), "1.20.1-47.4.10");
        assert_eq!(runtime_requirements(&config, &target).minimum_java, 17);
        assert!(resolve_versions(&GameConfig {
            loader: Loader::Forge,
            ..Default::default()
        })
        .await
        .is_err());
    }

    #[test]
    fn infers_java_from_the_minecraft_version() {
        assert_eq!(required_java("26.1.2"), 25);
        assert_eq!(required_java("1.21.1"), 21);
        assert_eq!(required_java("1.20.5"), 21);
        assert_eq!(required_java("1.20.4"), 17);
        assert_eq!(required_java("1.17.1"), 16);
        assert_eq!(required_java("1.16.5"), 8);
    }

    #[test]
    fn extracts_versions_from_maven_metadata() {
        let metadata = r#"
            <metadata>
              <versioning>
                <versions>
                  <version>21.1.232</version>
                  <version>21.1.233</version>
                </versions>
              </versioning>
            </metadata>
        "#;

        assert_eq!(
            parse_maven_versions(metadata),
            vec!["21.1.232".to_string(), "21.1.233".to_string()]
        );
    }

    #[test]
    fn infers_minecraft_version_from_neoforge_loader_version() {
        assert_eq!(minecraft_version_from_loader("21.1.233"), "1.21.1");
        assert_eq!(minecraft_version_from_loader("26.1.2.65-beta"), "26.1.2");
    }

    #[test]
    fn filters_latest_loader_by_configured_minecraft_version() {
        assert_eq!(loader_version_prefix_for_minecraft("1.21.1"), "21.1.");
        assert_eq!(loader_version_prefix_for_minecraft("26.1.2"), "26.1.2.");
    }

    #[tokio::test]
    async fn fabric_versions_require_a_pinned_loader_and_matching_java() {
        for (mc, java) in [
            ("1.20.1", 17),
            ("1.21.1", 21),
            ("1.21.11", 21),
            ("26.4.1", 25),
        ] {
            let mut config = GameConfig {
                loader: Loader::Fabric,
                minecraft_version: mc.into(),
                ..Default::default()
            };
            assert!(resolve_versions(&config).await.is_err());
            config.loader_version = "0.20.1".into();
            let resolved = resolve_versions(&config).await.unwrap();
            assert_eq!(resolved.client_id(), format!("fabric-loader-0.20.1-{mc}"));
            assert_eq!(runtime_requirements(&config, &resolved).minimum_java, java);
        }
    }
}
