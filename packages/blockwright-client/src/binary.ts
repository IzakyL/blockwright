import type { GameLoader } from "./types-launch.js";
import { createRequire } from "node:module";
import { existsSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

function platformTarget(platform: string, arch: string): string {
  if ((platform === "linux" || platform === "win32") && arch === "x64") return `${platform}-${arch}`;
  throw new Error(
    `Blockwright binaries target Linux x64 and Windows x64 (candidate); unsupported platform ${platform}/${arch}.`,
  );
}

export function resolveBinaryPath(override?: string): string {
  platformTarget(process.platform, process.arch);
  if (override) return override;
  const envPath = process.env.BLOCKWRIGHT_CLI;
  if (envPath) return envPath;
  return resolveBundledBinaryPath(dirname(fileURLToPath(import.meta.url)))
    ?? (process.platform === "win32" ? "blockwright.exe" : "blockwright");
}

/** Package-internal platform/layout resolver, also used to verify bundles without executing them. */
export function resolveBundledBinaryPath(directory: string, platform = process.platform, arch = process.arch): string | undefined {
  const target = platformTarget(platform, arch);
  const executable = platform === "win32" ? "blockwright.exe" : "blockwright";
  const bundled = join(directory, "native", target, executable);
  if (existsSync(bundled)) return bundled;
  // Development builds and existing Linux releases use the flat layout.
  const legacy = join(directory, executable);
  return existsSync(legacy) ? legacy : undefined;
}

export function resolveBundledAgent(engine: GameLoader): string | undefined {
  const agentsDir = join(dirname(fileURLToPath(import.meta.url)), "agents");
  if (!existsSync(agentsDir)) return undefined;
  const { version } = createRequire(import.meta.url)("../package.json");
  const jar = join(agentsDir, `blockwright-${engine}-agent-${version}.jar`);
  return existsSync(jar) ? jar : undefined;
}

/** The driver resolves the requested Minecraft version from the selected config profile. */
export function resolveBundledAgents(loader: GameLoader, directory = join(dirname(fileURLToPath(import.meta.url)), "agents")): Record<string, string> | undefined {
  if (!existsSync(directory)) return undefined;
  const { version } = createRequire(import.meta.url)("../package.json");
  const jars: Record<string, string> = {};
  const candidates = {
    forge: { "1.20.1": "forge" },
    neoforge: { "1.21.1": "neoforge", "26.1.2": "neoforge26" },
    fabric: {
      "1.20.1": "fabric-1.20.1",
      "1.21.1": "fabric-1.21.1",
      "1.21.11": "fabric-1.21.11",
      "26.4.1": "fabric-26.4.1",
    },
  };
  for (const [minecraft, target] of Object.entries(candidates[loader])) {
    const jar = join(directory, `blockwright-${target}-agent-${version}.jar`);
    if (existsSync(jar)) jars[minecraft] = jar;
  }
  return Object.keys(jars).length ? jars : undefined;
}
