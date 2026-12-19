//! Join installer or intermediary mappings with Mojang's official names.
//! Keep the result in the local runtime. No mappings ship with Blockwright.
use std::{
    collections::HashMap,
    fmt::Write,
    fs,
    path::{Path, PathBuf},
};

use anyhow::{bail, Context, Result};

pub(crate) async fn prepare(runtime: &Path) -> Result<PathBuf> {
    let root = runtime.to_owned();
    crate::engine::blocking(move || {
        let libraries = root.join("libraries");
        let find = |relative: &str, suffix: &str| {
            walkdir::WalkDir::new(libraries.join(relative))
                .into_iter()
                .filter_map(Result::ok)
                .find(|e| e.file_name().to_string_lossy().ends_with(suffix))
                .map(|e| e.into_path())
                .with_context(|| format!("missing Forge installer output {relative}/**/*{suffix}"))
        };
        let srg = fs::read_to_string(find("de/oceanlabs/mcp/mcp_config", "-mappings-merged.txt")?)?;
        let official = fs::read_to_string(find("net/minecraft", "-mappings.txt")?)?;
        let table = join(&srg, &official)?;
        let output = root.join("blockwright-mappings.txt");
        fs::write(&output, table)?;
        Ok(output)
    })
    .await
}

fn descriptor(name: &str) -> String {
    if let Some(element) = name.strip_suffix("[]") {
        return format!("[{}", descriptor(element));
    }
    match name {
        "void" => "V",
        "boolean" => "Z",
        "byte" => "B",
        "short" => "S",
        "int" => "I",
        "long" => "J",
        "float" => "F",
        "double" => "D",
        "char" => "C",
        _ => return format!("L{};", name.replace('.', "/")),
    }
    .to_owned()
}

fn join(srg: &str, official: &str) -> Result<String> {
    // Overloads share obfuscated names. Translate the TSRG descriptors before matching.
    let classes: HashMap<_, _> = srg
        .lines()
        .filter(|line| !line.starts_with('\t'))
        .filter_map(|line| line.split_once(' '))
        .collect();
    let mut members = HashMap::new();
    let mut owner = "";
    for line in srg.lines().skip(1) {
        if line.starts_with("\t\t") {
            continue;
        }
        let mut parts = line.split_whitespace();
        let Some(name) = parts.next() else { continue };
        let Some(value) = parts.next() else { continue };
        if !line.starts_with('\t') {
            owner = value;
        } else if value.starts_with("f_") {
            members.insert((owner, name, "-".to_owned()), value);
        } else if let Some(id) = parts.next().filter(|id| id.starts_with("m_")) {
            let desc = translate_descriptor(value, &classes)?;
            members.insert((owner, name, desc), id);
        }
    }

    write_members(&members, official)
}

fn translate_descriptor(value: &str, classes: &HashMap<&str, &str>) -> Result<String> {
    let mut desc = String::new();
    let mut rest = value;
    while let Some((prefix, tail)) = rest.split_once('L') {
        let (class, after) = tail.split_once(';').context("bad mapping descriptor")?;
        desc.push_str(prefix);
        desc.push('L');
        desc.push_str(classes.get(class).copied().unwrap_or(class));
        desc.push(';');
        rest = after;
    }
    desc.push_str(rest);
    Ok(desc)
}

// Fabric intermediary v1 and Mojang's ProGuard map share their obfuscated namespace.
// Emit classes before members so the agent can translate both directions in one pass.
pub(crate) fn fabric(tiny: &str, official: &str) -> Result<String> {
    let mut lines = tiny.lines();
    anyhow::ensure!(
        lines.next() == Some("v1\tofficial\tintermediary"),
        "unexpected Fabric intermediary namespace"
    );
    let names: HashMap<_, _> = official
        .lines()
        .filter(|s| !s.starts_with(' '))
        .filter_map(|s| s.strip_suffix(':')?.split_once(" -> "))
        .map(|(name, raw)| (raw.replace('.', "/"), name.replace('.', "/")))
        .collect();
    let classes: HashMap<_, _> = names
        .iter()
        .map(|(key, val)| (key.as_str(), val.as_str()))
        .collect();
    let mut table = String::new();
    let mut members = HashMap::new();
    for line in lines {
        let mut parts = line.split('\t');
        let kind = parts.next().context("missing mapping kind")?;
        let raw = parts.next().context("missing mapping owner")?;
        let Some(&owner) = classes.get(raw) else {
            continue;
        };
        if kind == "CLASS" {
            let runtime = parts.next().context("missing intermediary class")?;
            writeln!(table, "{owner} {runtime}")?;
        } else {
            let desc = parts.next().context("missing intermediary descriptor")?;
            let name = parts.next().context("missing obfuscated name")?;
            let runtime = parts.next().context("missing intermediary name")?;
            let desc = if kind == "FIELD" {
                "-".to_owned()
            } else {
                translate_descriptor(desc, &classes)?
            };
            members.insert((owner, name, desc), runtime);
        }
    }
    table.push_str(&write_members(&members, official)?);
    Ok(table)
}

fn write_members(members: &HashMap<(&str, &str, String), &str>, official: &str) -> Result<String> {
    let mut table = String::new();
    let mut current = String::new();
    for line in official.lines() {
        let Some((left, obfuscated)) = line.split_once(" -> ") else {
            continue;
        };
        if !line.starts_with(' ') {
            current = left.replace('.', "/");
            continue;
        }
        let Some((ty, signature)) = left.trim().split_once(' ') else {
            continue;
        };
        let (name, desc) = if let Some((name, args)) = signature.split_once('(') {
            let mut desc = String::from("(");
            let (params, _) = args.split_once(')').context("bad Mojang descriptor")?;
            for param in params.split(',').filter(|s| !s.is_empty()) {
                desc.push_str(&descriptor(param));
            }
            desc.push(')');
            desc.push_str(&descriptor(ty.rsplit(':').next().unwrap_or(ty)));
            (name, desc)
        } else {
            (signature, "-".to_owned())
        };
        if let Some(id) = members.get(&(current.as_str(), obfuscated, desc.clone())) {
            writeln!(table, "{current} {id} {desc} {name}")?;
        }
    }
    if table.is_empty() {
        bail!("runtime mappings did not match any Mojang members");
    }
    Ok(table)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn handles_overloads_arrays_and_line_numbers() {
        let srg = "tsrg2 left right\na game/World\n\ta f_1_\n\ta (I)V m_2_\n\ta ([La;)La; m_3_\n\t\tstatic";
        let names = "game.World -> a:\n    int time -> a\n    1:2:void step(int) -> a\n    game.World find(game.World[]) -> a";
        assert_eq!(join(srg, names).unwrap(), "game/World f_1_ - time\ngame/World m_2_ (I)V step\ngame/World m_3_ ([Lgame/World;)Lgame/World; find\n");
    }

    #[test]
    fn fabric_matches_obfuscated_methods_by_named_array_descriptor() {
        let tiny="v1\tofficial\tintermediary\nCLASS\ta\tnet/minecraft/class_1\nFIELD\ta\tI\ta\tfield_1\nMETHOD\ta\t([La;)La;\ta\tmethod_1";
        let official="game.World -> a:\n    int time -> a\n    int find(int) -> a\n    game.World find(game.World[]) -> a";
        assert_eq!(fabric(tiny,official).unwrap(),"game/World net/minecraft/class_1\ngame/World field_1 - time\ngame/World method_1 ([Lgame/World;)Lgame/World; find\n");
    }

    #[test]
    fn intermediary_preserves_unobfuscated_class_owners() {
        let tiny = "v1\tofficial\tintermediary\nMETHOD\tgame/Server\t()Z\ta\tmethod_1";
        let official = "game.Server -> game.Server:\n    boolean isRunning() -> a";
        assert_eq!(
            fabric(tiny, official).unwrap(),
            "game/Server method_1 ()Z isRunning\n"
        );
    }
}
