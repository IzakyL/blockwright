# Contributing

Released builds use Linux x64 and the environment described in [docs/environment.md](docs/environment.md).
The repository pins Rust in `rust-toolchain.toml`, Node in `.nvmrc`, npm in
`package.json`, and Gradle in both projects' checked-in wrappers. Install JDKs 17 and 21. Use JDK 21 to run Gradle.

Windows 11 x64 is a development candidate. Use the same pinned tools plus MSVC
build tools, a logged-in GPU desktop and FFmpeg for client qualification. Read the
[Windows candidate requirements](docs/environment.md#windows-development-candidate)
for device modes, JDK 21 path encoding and separate Windows/WSL stores. Passing a
hosted Windows build does not qualify real client rendering.

```sh
npm ci
npm test
npm run typecheck:live
cargo test --locked
npm run test:java
```

`npm ci` does not compile native components. For a current-platform development
bundle with the driver and JARs:

```sh
npm run build:native
npm run build:agents
npm run build:dev
```

Publishing requires both native target artifacts; follow
[docs/releasing.md](docs/releasing.md) to assemble the complete release before
running `pack:check`. It installs all six archives in a temporary directory outside the
workspace, checks imports and declarations, reads packaged Java sources, runs a
driver ping and verifies MCP CLI execution and a protocol handshake. Verified
archives are copied into ignored `release/`. It needs registry access for external
dependencies. No publish operation runs as part of these commands.

For game integration tests, read the EULA first, then use `npm run test:live`.
These tests download and launch real games; use `-- --workers=1` to limit resource
usage. For a shorter fixture smoke test:

```sh
npm run test:live -- live/test-fixtures.spec.ts --workers=1
```

Keep package versions synchronized with `npm run version:release -- VERSION`.
Update the changelog for user-visible changes. Add regression tests for behavioral
changes and preserve the Linux x64 release boundary until another platform has
native implementations and an installation test.

Do not commit runtime worlds, caches, credentials, local `.env` files or generated
archives. CI scans Git history for secrets with Gitleaks. Report vulnerabilities
using the process in [SECURITY.md](SECURITY.md).

## Forge live checks

Build the development bundle above. After reading and accepting the Minecraft
EULA, run the Forge suite from the repository root with JDK 17 and FFmpeg on PATH.
Clients run offscreen, so no display server is needed.

```sh
export BW_FORGE_CONFIG="$PWD/live/blockwright-forge.toml"
npm run test:live -- forge.spec.ts forge-tick.spec.ts minecraft-core.spec.ts \
  minecraft-client.spec.ts minecraft-media.spec.ts free-camera.spec.ts render-capture.spec.ts \
  sound.spec.ts cinema.spec.ts --workers=1
```

The two Forge-specific suites skip when `BW_FORGE_CONFIG` is unset. The shared
suites then use their default NeoForge configurations. To test with your own
mods, set `BW_FORGE_CONFIG` to the absolute path of your Forge configuration.
Some tests assume the supplied flat world, default inventory and vanilla UI.
Set `BW_FORGE_AGENT` to an absolute path to test a rebuilt Forge agent jar
before assembling a new development bundle.

## Agent source layers

Each directory `agent/<loader>-<version>/` is one Gradle build and holds only what is specific to that
platform. The code it shares comes from layers:

| Directory | Holds |
| --- | --- |
| `agent/common/` | The game channel, task compilation and execution, capture and everything else that compiles everywhere |
| `agent/minecraft/<version>/` | Mixins, rendering, input and accessors that follow the Minecraft version. `legacy` serves 1.20.1 and 1.21.1, `modern` serves 1.21.11 and 26.x, `26` serves both 26.x versions |
| `agent/loader/<loader>/` | Entry point, lifecycle, networking and class loading |

`agent/layers.json` lists each platform's layers, most general first. A file that replaces one from a more
general layer must be listed under `overrides` for its own layer, and a shared file that a platform cannot
use must be listed under its `omits`. Every Gradle build checks the entries of all platforms and fails on an
undeclared or stale one. The SDK's Java in `packages/blockwright-minecraft/java/` follows the same rules with
its own `layers.json`, which the SDK also reads at run time.

`agent/agent.gradle` implements the layers, and `agent/agent.properties` holds the agent version.

## Versioned development agents

The Linux development bundle can include any subset of these targets. Keep
JDK 21 as `JAVA_HOME` for the baseline builds and set `JAVA25_HOME` to
JDK 25 for the Fabric 1.21.11, Fabric 26.4.1 and NeoForge 26.1.2 builds. Also install JDK 17 for 1.20.1.

| BW_PLATFORM | Build target | Loader | Game JDK |
| --- | --- | --- | --- |
| fabric1201 | fabric-1.20.1 | Fabric Loader 0.20.1 | 17 |
| fabric1211 | fabric-1.21.1 | Fabric Loader 0.20.1 | 21 |
| fabric12111 | fabric-1.21.11 | Fabric Loader 0.20.1 | 21 |
| fabric2641 | fabric-26.4.1 | Fabric Loader 0.20.1 | 25 |
| neoforge26 | neoforge26 | NeoForge 26.1.2.130 | 25 |

```sh
npm run build:native
npm run build:agents -- --all
npm run build:dev
```

Replace `--all` with one or more `--with=fabric-1.21.1` style options to
build selected targets alongside the original agents. Each game loads the
matching agent and Java sources. Keep Minecraft versions in separate worlds.
On Linux, clients run offscreen. Minecraft 26.4.1 draws with Vulkan, or with
OpenGL when the only Vulkan device is a software one and the config does not ask for it.

After accepting the Minecraft EULA and putting the game JDK on PATH, run
the same server and client checks with the selected platform.

```sh
BW_PLATFORM=fabric1211 npm run test:live -- offscreen.spec.ts forge-tick.spec.ts forge.spec.ts \
  minecraft-core.spec.ts minecraft-world.spec.ts minecraft-client.spec.ts minecraft-media.spec.ts --workers=1
```

Use `BW_AGENT` to test one rebuilt jar before bundling. The live workflow
also tests each preview in an isolated Linux job when manually dispatched.
