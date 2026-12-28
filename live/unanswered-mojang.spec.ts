import { expect, test } from "@playwright/test";
import { BlockwrightDriver, closeQuietly, type BlockwrightInstance } from "@izakyl/blockwright-client";
import { minecraft, world } from "@izakyl/blockwright-minecraft";
import { readFileSync, writeFileSync } from "node:fs";
import { createServer, type AddressInfo, type Socket } from "node:net";
import { attachJsonArtifact, LIVE_DIR, liveConfig, liveTarget } from "./helpers";

/**
 * A client joins its server while Mojang's services accept connections and never answer. Vanilla first downloads
 * the list of blocked servers, whatever the address, and would stay on the connecting screen.
 */
test("a client joins a local server while Mojang's services do not answer", async ({}, testInfo) => {
  test.setTimeout(900_000);
  const { loader, config } = liveTarget();
  const target = config ? { loader, config } : { loader: "neoforge" as const, config: liveConfig("blockwright.toml") };
  const agentMod = process.env.BW_AGENT ?? process.env.BW_FORGE_AGENT;

  // The games' HTTPS proxy: it reads each request and leaves it open.
  const asked: string[] = [];
  const sockets = new Set<Socket>();
  const proxy = createServer((socket) => {
    sockets.add(socket);
    socket.on("error", () => undefined);
    socket.once("data", (data) => asked.push(data.toString("latin1").split("\r\n")[0]!));
  });
  await new Promise<void>((resolve) => proxy.listen(0, "127.0.0.1", resolve));
  const port = (proxy.address() as AddressInfo).port;

  const [file, profile] = target.config.split("#");
  const jvmArgs = ["-Xmx2G", "-Dhttps.proxyHost=127.0.0.1", `-Dhttps.proxyPort=${port}`];
  const text = readFileSync(file!, "utf8");
  const proxied = text.replace(/^jvm_args = .*$/m, `jvm_args = ${JSON.stringify(jvmArgs)}`);
  expect(proxied, "the config sets jvm_args").not.toBe(text);
  const proxiedFile = testInfo.outputPath("blockwright.toml");
  writeFileSync(proxiedFile, proxied);
  const options = { loader: target.loader, config: profile ? `${proxiedFile}#${profile}` : proxiedFile, agentMod };

  const driver = new BlockwrightDriver({ cwd: LIVE_DIR });
  let server: BlockwrightInstance | undefined;
  let client: BlockwrightInstance | undefined;
  try {
    server = await driver.launch("server", options);
    await server.waitForReady({ timeoutMs: 240_000 });
    client = await driver.launch("client", { ...options, serverId: server.instanceId });
    await client.waitForReady({ timeoutMs: 180_000 });
    expect(await world.players(minecraft.server(server))).toHaveLength(1);
    expect(asked.filter((request) => request.includes("sessionserver.mojang.com")), "the list was not asked for").toEqual([]);
  } finally {
    await attachJsonArtifact(testInfo, "asked.json", asked);
    await closeQuietly(client);
    await closeQuietly(server);
    await closeQuietly(driver);
    for (const socket of sockets) socket.destroy();
    proxy.close();
  }
});
