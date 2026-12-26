import { expect, test } from "@playwright/test";
import { BlockwrightDriver, closeQuietly } from "@izakyl/blockwright-client";
import { minecraft, tick, world, type MinecraftServer } from "@izakyl/blockwright-minecraft";
import { LIVE_DIR, liveTarget, runId } from "./helpers";

const { loader, config, agentMod, version } = liveTarget();
test.skip(!config, "Set BW_PLATFORM or BW_FORGE_CONFIG after accepting the Minecraft EULA");

async function withServer(startFrozen: boolean | undefined, body: (server: MinecraftServer) => Promise<void>) {
  const driver = new BlockwrightDriver({ cwd: LIVE_DIR });
  try {
    const instance = await driver.launch("server", {
      loader, config, agentMod, startFrozen, instance: `${runId(loader + "-" + version)}-tick-${startFrozen === false ? "free" : "frozen"}`,
    });
    try {
      await instance.waitForReady({ timeoutMs: 240_000 });
      await body(minecraft.server(instance));
    } finally {
      await closeQuietly(instance);
    }
  } finally {
    await closeQuietly(driver);
  }
}

test("advances entities, block entities and scheduled ticks only during steps and sprints", async () => {
  await withServer(undefined, async (server) => {
    const initial = await tick.status(server);
    expect(initial.frozen).toBe(true);
    await world.command(server, "forceload add 0 0");
    await world.command(server, [
      `summon item 1 65 1 {Tags:["clock"],NoGravity:1b,Age:100s,Item:{id:"minecraft:stone",${version === "1.20.1" ? "Count:1b" : "count:1"}}}`,
      "setblock 2 65 1 hopper{TransferCooldown:100}",
      "setblock 4 65 1 redstone_block",
      "setblock 5 65 1 redstone_lamp[lit=true]",
      "setblock 4 65 1 air",
    ]);

    async function check(elapsed: number) {
      const status = await tick.status(server);
      expect(status).toMatchObject({ frozen: true, stepping: false, sprinting: false, gameTime: initial.gameTime + elapsed });
      const age = await world.command(server, "data get entity @e[tag=clock,limit=1] Age");
      expect(age.resultCode).toBe(100 + elapsed);
      const cooldown = await world.command(server, "data get block 2 65 1 TransferCooldown");
      expect(cooldown.resultCode).toBe(100 - elapsed);
      await world.command(server, `execute if block 5 65 1 redstone_lamp[lit=${elapsed < 4}]`);
    }

    await check(0);
    await new Promise((resolve) => setTimeout(resolve, 500));
    await check(0);
    expect((await tick.status(server)).tick).toBeGreaterThan(initial.tick);
    await tick.step(server, 3);
    await check(3);
    await tick.step(server, 1);
    await check(4);
    await tick.sprint(server, 40);
    await check(44);
    await new Promise((resolve) => setTimeout(resolve, 500));
    await check(44);
  });
});

test("startFrozen false permits free simulation, freeze and resume", async () => {
  await withServer(false, async (server) => {
    const initial = await tick.status(server);
    expect(initial.frozen).toBe(false);
    await expect.poll(async () => (await tick.status(server)).gameTime).toBeGreaterThan(initial.gameTime);
    const frozen = await tick.freeze(server);
    await new Promise((resolve) => setTimeout(resolve, 500));
    expect((await tick.status(server)).gameTime).toBe(frozen.gameTime);
    await tick.freeze(server, false);
    await expect.poll(async () => (await tick.status(server)).gameTime).toBeGreaterThan(frozen.gameTime);
  });
});
