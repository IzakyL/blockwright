import { expect, test } from "@playwright/test";
import { launchPair } from "@izakyl/blockwright-client";
import { defineTask, input, javaTask, media, minecraft, player, screen, SyncLedger, tick, world } from "@izakyl/blockwright-minecraft";
import { LIVE_DIR, runId } from "./helpers";

// Run under a display (xvfb-run on headless Linux) with a Forge 1.20.1 config and JDK 17.
const config = process.env.BW_FORGE_CONFIG;
const agentMod = process.env.BW_FORGE_AGENT;

const CLIENT_BLOCK = defineTask<void, string>({
  name: "forge.clientBlock",
  side: "client",
  source: javaTask({
    body: `var pos = Levels.clientPlayer().blockPosition().offset(2, 2, 0);
return GameJson.blockAt(Levels.clientLevel(), pos, false).get("id");`,
  }),
});

test("Forge propagates frozen world updates and renders an interactive inventory", async () => {
  test.skip(!config, "Set BW_FORGE_CONFIG to an EULA-accepted Forge 1.20.1 config");
  const id = runId("forge");
  const pair = await launchPair({
    cwd: LIVE_DIR,
    loader: "forge",
    config,
    server: { instance: `${id}-server`, agentMod },
    client: { instance: `${id}-client`, agentMod },
  });
  try {
    const { server, client } = minecraft(pair, { sync: new SyncLedger() });
    expect((await tick.status(server)).frozen).toBe(true);
    const result = await tick.sprint(server, 20);
    expect(result.gameTime - result.startGameTime).toBe(20);
    expect((await tick.status(server)).frozen).toBe(true);
    await world.command(server, "execute at @p run setblock ~2 ~2 ~ minecraft:diamond_block");
    const [mark] = server.sync.pending(pair.client);
    expect(mark.epoch).toBeGreaterThan(0);
    const settled = await client.settle({ barrier: true, timeoutMs: 15_000 });
    expect(settled.serverId).toBe(mark.serverId);
    expect(settled.epoch).toBeGreaterThanOrEqual(mark.epoch);
    expect(settled.frames).toBeGreaterThanOrEqual(1);
    expect(await client.run(CLIENT_BLOCK)).toBe("minecraft:diamond_block");
    expect((await player.state(client))?.dimension).toBe("minecraft:overworld");
    await input.key(client, { keybind: "key.inventory" });
    await screen.waitFor(client, "InventoryScreen", { timeoutMs: 5_000 });
    expect((await screen.slots(client)).length).toBeGreaterThan(0);
    const shot = await media.screenshot(client, { maxWidth: 320 });
    expect(media.distinctColors(shot)).toBeGreaterThan(20);
    await screen.dismiss(client);
  } finally {
    await pair.close();
  }
});
