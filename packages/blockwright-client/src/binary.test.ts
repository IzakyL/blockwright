import { strict as assert } from "node:assert";
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import test from "node:test";
import { createRequire } from "node:module";
import { resolveBundledAgents, resolveBundledBinaryPath } from "./binary.js";

test("binary resolution selects the current platform and prefers native layout over a legacy bundle", () => {
  const directory = mkdtempSync(join(tmpdir(), "bw-binary-"));
  try {
    for (const [platform, executable] of [["linux", "blockwright"], ["win32", "blockwright.exe"]] as const) {
      assert.equal(resolveBundledBinaryPath(directory, platform, "x64"), undefined);
      const legacy = join(directory, executable);
      writeFileSync(legacy, "legacy");
      assert.equal(resolveBundledBinaryPath(directory, platform, "x64"), legacy);
      const native = join(directory, "native", `${platform}-x64`, executable);
      mkdirSync(dirname(native), { recursive: true });
      writeFileSync(native, "native");
      assert.equal(resolveBundledBinaryPath(directory, platform, "x64"), native);
    }
    assert.throws(() => resolveBundledBinaryPath(directory, "darwin", "x64"), /unsupported platform darwin\/x64/);
    assert.throws(() => resolveBundledBinaryPath(directory, "win32", "arm64"), /unsupported platform win32\/arm64/);
  } finally {
    rmSync(directory, { recursive: true, force: true });
  }
});

test("agent candidates are limited to the selected loader and installed release", () => {
  const directory = mkdtempSync(join(tmpdir(), "bw-agents-"));
  try {
    const { version } = createRequire(import.meta.url)("../package.json");
    const install = (target: string) => {
      const jar = join(directory, `blockwright-${target}-agent-${version}.jar`);
      writeFileSync(jar, "");
      return jar;
    };
    const old = install("fabric-1.20.1");
    const current = install("fabric-26.4.1");
    const neo = install("neoforge26");
    writeFileSync(join(directory, "blockwright-fabric-1.21.1-agent-0.jar"), "");
    assert.deepEqual(resolveBundledAgents("fabric", directory), { "1.20.1": old, "26.4.1": current });
    assert.deepEqual(resolveBundledAgents("neoforge", directory), { "26.1.2": neo });
    assert.equal(resolveBundledAgents("forge", directory), undefined);
  } finally {
    rmSync(directory, { recursive: true, force: true });
  }
});
