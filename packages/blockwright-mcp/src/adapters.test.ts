import assert from "node:assert/strict";
import test from "node:test";
import { loadUiAdapters } from "./adapters.js";

test("the bundled LDLib2 adapter needs no project-side adapter file", async () => {
  const adapters = await loadUiAdapters(["@izakyl/blockwright-minecraft/ldlib2"]);
  assert.deepEqual(adapters.map(adapter => adapter.id), ["ldlib2"]);
});
