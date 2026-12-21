import { test, expect } from "@playwright/test";
import { BlockwrightDriver, closeQuietly, type BlockwrightInstance } from "@izakyl/blockwright-client";
import { LIVE_DIR, liveConfig } from "./helpers";

// Build the resource-only fixture with :glFeatureFixtureJar before running this regression.
test("a mod requiring OpenGL 3.2 loads with the real offscreen context", async () => {
  const driver = new BlockwrightDriver({ cwd: LIVE_DIR });
  let client: BlockwrightInstance | undefined;
  try {
    client = await driver.launchNeoForge("client", { config: liveConfig("blockwright-opengl-feature.toml") });
    // This client only needs to load mods; waitForReady requires joining a server/world.
    await client.waitForTrace("neoforge.client.setup", { timeoutMs: 240_000 });
    const result = await client.run<{ loaded: boolean; higherVersionAccepted: boolean }>({
      thread: "client",
      source: `public final class Task {
        public static Object run(dev.blockwright.api.Context ctx) {
          var mods = net.neoforged.fml.ModList.get();
          var mod = mods.getModContainerById("blockwright_gl_requirement").orElseThrow().getModInfo();
          int major = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_MAJOR_VERSION);
          var higher = new net.neoforged.neoforgespi.locating.ForgeFeature.Bound(
            "openGLVersion", "[" + (major + 1) + ".0,)", mod);
          return java.util.Map.of("loaded", mods.isLoaded("blockwright_gl_requirement"),
            "higherVersionAccepted", net.neoforged.neoforgespi.locating.ForgeFeature.testFeature(
              net.neoforged.api.distmarker.Dist.CLIENT, higher));
        }
      }`,
    }).result();
    expect(result).toEqual({ loaded: true, higherVersionAccepted: false });
  } finally {
    await closeQuietly(client);
    await closeQuietly(driver);
  }
});
