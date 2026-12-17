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
On headless Linux, install Xvfb and xauth as described in [environment setup](docs/environment.md).

```sh
export BW_FORGE_CONFIG="$PWD/live/blockwright-forge.toml"
xvfb-run -a npm run test:live -- forge.spec.ts forge-tick.spec.ts minecraft-core.spec.ts \
  minecraft-client.spec.ts minecraft-media.spec.ts free-camera.spec.ts render-capture.spec.ts \
  sound.spec.ts cinema.spec.ts --workers=1
```

The two Forge-specific suites skip when `BW_FORGE_CONFIG` is unset. The shared
suites then use their default NeoForge configurations. To test with your own
mods, set `BW_FORGE_CONFIG` to the absolute path of your Forge configuration.
Some tests assume the supplied flat world, default inventory and vanilla UI.
Set `BW_FORGE_AGENT` to an absolute path to test a rebuilt Forge agent jar
before assembling a new development bundle.
