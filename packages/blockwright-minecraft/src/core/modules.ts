import { existsSync, readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { readModuleDir, type GameLoader, type InstanceRole, type ModuleSpec } from "@izakyl/blockwright-client";

/**
 * The prefab's Java lives in `java/` at the package root (next to `dist/` and `src/`, shipped through
 * package.json "files"). From `dist/core/modules.js` (and `src/core/modules.ts`) that is `../../java/`.
 * Each layer below it (`common`, `minecraft/<version>`, `loader/<loader>`, `<platform>`) holds packages.
 */
export const JAVA_ROOT = fileURLToPath(new URL("../../java/", import.meta.url));

// The Gradle builds compile the same layers and reject replacements that this file does not declare.
let platforms: Record<string, string[]> | undefined;

/** The source layers of a platform, most general first: a later one replaces a file by package-relative path. */
function layers(loader: GameLoader, version?: string): string[] {
  platforms ??= (JSON.parse(readFileSync(join(JAVA_ROOT, "layers.json"), "utf8")) as { platforms: Record<string, string[]> }).platforms;
  const listed = platforms[`${loader}-${version}`];
  if (listed) return listed;
  if (loader === "fabric") {
    throw new Error(`Fabric prefabs require a supported Minecraft version from the driver, got ${version}`);
  }
  return platforms[loader === "forge" ? "forge-1.20.1" : "neoforge-1.21.1"]!;
}

/** One Java module of this prefab: one package directory across the layers of `java/`, named after the package. */
export interface PrefabModule {
  /** The Java package and the module name, e.g. `blockwright.minecraft.core`. */
  readonly name: string;
  /** Modules its source references; they are loaded before it. */
  readonly requires: readonly PrefabModule[];
  /** Instance roles it may be loaded on. A module naming client classes is client-only. */
  readonly roles: readonly InstanceRole[];
  /** Its sources, read from disk once. */
  spec(loader?: GameLoader, minecraftVersion?: string): ModuleSpec;
}

export interface DefineModuleOptions {
  requires?: readonly PrefabModule[];
  /** Default both. */
  roles?: readonly InstanceRole[];
  /** Where the package directories live, unlayered; default the layers of {@link JAVA_ROOT}. */
  root?: string;
  /** Also take the `.java` files of its subpackages (one module spanning several packages). */
  recursive?: boolean;
}

/**
 * Declares the module made of the `.java` files directly in the package directory `name` (not its
 * subdirectories, which are modules of their own, unless `recursive`).
 */
export function defineModule(name: string, options: DefineModuleOptions = {}): PrefabModule {
  let base: ModuleSpec | undefined;
  const variants = new Map<string, ModuleSpec>();
  const readOptions = options.recursive ? { recursive: true } : {};
  const layered = (directories: readonly string[]): ModuleSpec => {
    const sources: Record<string, string> = {};
    for (const directory of directories) {
      const root = join(JAVA_ROOT, directory);
      const path = join(root, ...name.split("."));
      if (!existsSync(path)) continue;
      if (options.recursive || readdirSync(path).some(file => file.endsWith(".java"))) {
        Object.assign(sources, readModuleDir(root, name, readOptions).sources);
      }
    }
    const paths = Object.keys(sources).sort();
    if (!paths.length) throw new Error(`module ${name}: no .java files in ${directories.join(", ")} under ${JAVA_ROOT}`);
    return { name, sources: Object.fromEntries(paths.map(path => [path, sources[path]!])) };
  };
  return {
    name,
    requires: options.requires ?? [],
    roles: options.roles ?? ["server", "client"],
    spec(loader = "neoforge", minecraftVersion) {
      if (options.root !== undefined) return base ??= readModuleDir(options.root, name, readOptions);
      const directories = layers(loader, minecraftVersion);
      const key = directories.join("\n");
      let variant = variants.get(key);
      if (!variant) variants.set(key, variant = layered(directories));
      return variant;
    },
  };
}

/** Common core: JSON readers, reflection, handles, waits, sync marks. Loads on servers and clients. */
export const CORE = defineModule("blockwright.minecraft.core");

/** Client-only core: settling (it names client classes, which a dedicated server cannot compile). */
export const CORE_CLIENT = defineModule("blockwright.minecraft.core.client", { requires: [CORE], roles: ["client"] });

/** The core modules an instance of `role` always has. */
export function coreModules(role: InstanceRole): PrefabModule[] {
  return role === "client" ? [CORE, CORE_CLIENT] : [CORE];
}

/**
 * `modules` and everything they require, each once, every module after what it requires. Throws for a
 * module not meant for `role`.
 */
export function loadOrder(modules: readonly PrefabModule[], role: InstanceRole): PrefabModule[] {
  const ordered: PrefabModule[] = [];
  const visiting = new Set<PrefabModule>();
  const visit = (module: PrefabModule, via: string[]) => {
    if (ordered.includes(module)) return;
    if (visiting.has(module)) throw new Error(`module cycle: ${[...via, module.name].join(" -> ")}`);
    if (!module.roles.includes(role)) {
      throw new Error(`module ${module.name} is for ${module.roles.join("/")} instances, not a ${role}` +
        (via.length > 0 ? ` (required by ${via[via.length - 1]})` : ""));
    }
    visiting.add(module);
    for (const required of module.requires) visit(required, [...via, module.name]);
    visiting.delete(module);
    ordered.push(module);
  };
  for (const module of modules) visit(module, []);
  return ordered;
}
