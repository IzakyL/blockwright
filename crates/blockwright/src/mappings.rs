//! Join the two mapping files already materialized by the Forge installer.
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
            let mut desc = String::new();
            let mut rest = value;
            while let Some((prefix, tail)) = rest.split_once('L') {
                let (class, after) = tail.split_once(';').context("bad TSRG descriptor")?;
                desc.push_str(prefix);
                desc.push('L');
                desc.push_str(classes.get(class).copied().unwrap_or(class));
                desc.push(';');
                rest = after;
            }
            desc.push_str(rest);
            members.insert((owner, name, desc), id);
        }
    }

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
        bail!("Forge installer mappings did not match any Mojang members");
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
}
