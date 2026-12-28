# Changelog

## Unreleased

- Join servers on this machine without downloading Mojang's list of blocked servers first. A client
  no longer waits on the connecting screen when Mojang's services accept a connection but do not
  answer. The list still applies to every other address.

## 0.2.0 — 2026-12-28

- Add preview agents for Fabric 1.20.1, 1.21.1, 1.21.11 and
  26.4.1 and NeoForge 26.1.2, with versioned SDK sources and runtime profiles.
- Run every client on Linux offscreen, as NeoForge 1.21.1 clients already did. No client
  needs a display or Xvfb, and clients running side by side no longer share a mouse pointer.
- Arrange the agents and the SDK's Java in layers for shared code, Minecraft versions, loaders and
  platforms. Builds fail when a layer replaces a shared file without declaring it.
- Keep the world frozen after a bounded sprint without simulating an extra tick.
- Add `screen.waitForResourceReload()` to wait for queued client reloads and the loading overlay.
- Add a Linux Forge 1.20.1 / 47.4.10 preview for JDK 17 with Mojang-named
  dynamic tasks and reflection, world simulation controls, client input,
  free camera, HUD and world draw capture, screenshots, audio and video recording.
  Set `loader: "forge"` in the SDK or `--loader forge` in MCP.
- Bind paired clients to the selected server when sharing a driver.

## 0.1.0-alpha.3 — 2026-11-02

- Default test servers to `sync-chunk-writes=false`, so disposable worlds no longer
  fsync every region write. A forcibly killed server can lose more recent chunks;
  set `"sync-chunk-writes" = "true"` in `[neoforge.server.properties]` to restore
  vanilla behaviour.
- Upgrade `@izakyl/blockwright-mcp` to `zod` 4 and refresh transitive dependencies to
  clear `npm audit` findings. MCP tool schemas no longer declare
  `additionalProperties: false`; unknown arguments are still stripped when parsed.

## 0.1.0-alpha.2 — 2026-10-22

- Add Windows x64 native process ownership, independent instance files, platform
  runtime caches and a hidden GLFW/WGL GPU client backend. Windows remains a
  qualification candidate; the released Linux support boundary is unchanged.
- Add idempotent `BlockwrightDriver.closeAsync()` for EOF shutdown, saved game
  cleanup and output draining. `close()` starts it synchronously; pair/fixture/MCP
  teardown waits and reports driver shutdown failure.
- Increase the default shutdown grace to 30 seconds so initial chunk saves can
  finish; explicit `graceMs` overrides and the driver's total cleanup budget
  still bound shutdown.
- Build native targets separately and assemble one complete six-package set with
  platform/source/hash checks and shared Java agents. Windows release drivers use
  static MSVC CRT; consumers need no Rust, Gradle or separate VC runtime install.
- Add Windows build/install CI and an explicit-EULA, interactive self-hosted GPU
  qualification workflow. Candidate clients require `auto`/`gpu`, representable
  Java 21 ACP paths, and separate Windows/WSL stores; software and indexed GPU
  rendering are rejected.

## 0.1.0-alpha.1 — 2026-10-13

- New package `@izakyl/blockwright-cinema`: smooth keyframed camera paths and orbits,
  world speed curves, and frame-stepped timelapse capture. Each run shoots several
  cameras from the same ticks, with optional motion blur, preview runs, cues at given
  ticks and an MP4 per camera. Also: walks and follow cameras as paths (`walkPath`,
  `followPath`, `standPath`, `cutTo`); further clients as cameras on one server
  (`launchCameras`, `standCamera`, `moveCamera`); `clearestView`, which picks the eye
  that sees most of a subject through the blocks standing now; `stillWorld` and
  `walkSpeed`; and Iris shader packs seeded into a client and confirmed from its log
  (`seedShaderPack`, `shaderEvidence`).
- `@izakyl/blockwright-client`: `seedInstance` fills an instance dir (configs, a world,
  packs) before its game launches and gives the launch options that keep it;
  `instanceDirOf` names the dir.
- `@izakyl/blockwright-minecraft`:
  - Calls that answer instead of throwing, for outcomes a test records and judges
    later: `attempt` (with `isRefusal`), `world.tryCommand`, `world.tryWaitFor`,
    `screen.tryWaitFor` (any screen without a class name).
  - `tick.sample` sprints in steps and reads the world after each; `tick.meter` keeps
    every tick's duration in the game and dumps it as CSV.
  - `camera.fov` holds the field of view without detaching the camera; `camera.hud`
    hides or shows the GUI alone. `camera.reset` releases both.
  - `world.keepSave` copies the running server's world, flushed and with saving off.
  - `reflect.dump` walks a whole object; `media.probeVideo` reads a recording's
    duration and how much of it is black.

## 0.1.0-alpha.0 — 2026-10-09

- Initial Linux x64 release: native driver, Minecraft automation, UI adapters,
  Playwright fixtures and MCP stdio server.
- Servers launch only after the Minecraft EULA is accepted explicitly with
  `neoforge.server.eula = true`, and test servers bind to loopback by default.
