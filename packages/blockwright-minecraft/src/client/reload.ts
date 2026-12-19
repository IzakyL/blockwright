import type { CallOptions, MinecraftClient } from "../core/binding.js";

/** Wait for queued resource reloads and the loading overlay's final fade in one client task. */
export async function waitForResourceReload(client: MinecraftClient, options: CallOptions = {}): Promise<void> {
  await client.waitUntil({
    name: "screen.waitForResourceReload",
    clock: "frame",
    timeoutMs: options.timeoutMs ?? 180_000,
    signal: options.signal,
    imports: ["net.minecraft.client.Minecraft", "dev.blockwright.api.MemberNames", "blockwright.minecraft.core.client.ClientGame"],
    check: `
Minecraft mc = (Minecraft) ctx.client();
var field = Minecraft.class.getDeclaredField(MemberNames.field(Minecraft.class, "pendingReload"));
field.setAccessible(true);
boolean queued = field.get(mc) != null;
var overlay = ClientGame.overlay(mc);
if (!queued && overlay == null) return true;
return Wait.pending(Values.obj("pending", queued,
    "overlay", overlay == null ? "none" : MemberNames.sourceClass(overlay.getClass())));`,
  });
}
