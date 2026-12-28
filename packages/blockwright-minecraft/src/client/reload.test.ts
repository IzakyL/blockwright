import assert from "node:assert/strict";
import test from "node:test";
import { screen, type MinecraftClient, type WaitSpec } from "../index.js";

test("resource reload waits on frames, forwards cancellation and diagnoses a queued reload", async () => {
  const calls: WaitSpec[] = [];
  const client = { waitUntil: async (spec: WaitSpec) => { calls.push(spec); } } as unknown as MinecraftClient;
  const signal = new AbortController().signal;
  await screen.waitForResourceReload(client, { timeoutMs: 4321, signal });
  assert.equal(calls.length, 1);
  assert.equal(calls[0].clock, "frame");
  assert.equal(calls[0].timeoutMs, 4321);
  assert.equal(calls[0].signal, signal);
  assert.match(calls[0].check, /MemberNames.field\(Minecraft.class, "pendingReload"\)/);
  assert.ok(calls[0].check.includes("ClientGame.overlay(mc)"));
  assert.match(calls[0].check, /!queued && overlay == null/);
});
