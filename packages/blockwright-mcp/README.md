# @izakyl/blockwright-mcp

MCP stdio server for Minecraft automation. Exposes world control, observation, screenshots, Java tasks and Playwright test export.

```sh
npm install @izakyl/blockwright-mcp
```

Released baseline: Linux x64, Node >=22.14, ESM. The initial native release targets Ubuntu 24.04
(glibc 2.39, OpenSSL 3). NeoForge launches need a Java 21 JDK and client graphics libraries.
Minecraft 1.21.1 / NeoForge 21.1.233 is the default pair. The packages also
include Linux previews for Forge 1.20.1, Fabric 1.20.1, 1.21.1, 1.21.11 and 26.4.1, and NeoForge 26.1.2. Clients
on Linux run offscreen and need no display server.
The published client dependency includes the driver and agents; Rust and Gradle
are not required by package consumers.

Windows 11 x64 is a development candidate, pending complete installed-package,
real-game and Linux regression qualification. Candidate clients use an interactive
GPU desktop with `device = "auto"` or `"gpu"`; software/index modes are rejected.
Java 21 paths must be representable in the Windows system code page, and Windows
and WSL need separate stores. The complete bundle includes both native targets
and shared agents, with static Windows CRT; consumers need no Rust, Gradle or
separate Visual C++ runtime. See the [candidate setup](https://github.com/IzakyL/blockwright/blob/master/docs/environment.md#windows-development-candidate).

## CLI

```sh
npm install @izakyl/blockwright-mcp
npx blockwright-mcp --help
npx blockwright-mcp --cwd /absolute/project --config blockwright.toml
```

Experimental builds accept `--loader forge --config forge.toml` for a
Minecraft 1.20.1 configuration with a `[forge]` section. A launch request
may override the loader. Recorded specs use the loader from that launch.

Configure your MCP host with the project's absolute `node_modules/.bin/blockwright-mcp`
path as `command` and the options above as `args`. Protocol traffic uses stdio.
No game starts until `blockwright_launch` is called. Default capabilities are
`core,vision,query`; opt into recording with `--caps core,vision,query,record`.
Java tasks execute code with your account's permissions.

For the Windows candidate, configure the host with an absolute `node.exe` path
as `command` and the package's `node_modules/@izakyl/blockwright-mcp/dist/main.js`
path as the first argument. This avoids a shell or `.cmd` wrapper. For example:

```json
{
  "command": "C:\\Program Files\\nodejs\\node.exe",
  "args": ["C:\\project\\node_modules\\@izakyl\\blockwright-mcp\\dist\\main.js", "--cwd", "C:\\project", "--config", "blockwright.toml"]
}
```

Ending host stdin requests cleanup, including a launch still being owned by the
session. Shutdown waits for game/driver teardown and exits unsuccessfully if
driver cleanup fails.

Screens are read through the vanilla adapter. To add a mod's UI library, pass
`--ui-adapter PATH` (repeatable, relative to `--cwd`): a module whose default export
is a UI adapter or an array of them.

Any additional packages imported by the example must also be installed explicitly.
Game examples require a `blockwright.toml` with explicit EULA acceptance.
See [setup and configuration](https://github.com/IzakyL/blockwright#quick-start),
[environment requirements](https://github.com/IzakyL/blockwright/blob/master/docs/environment.md),
and [the complete Playwright example](https://github.com/IzakyL/blockwright/tree/master/examples/playwright).

MIT licensed; see LICENSE. Native dependency notices are shipped in
`@izakyl/blockwright-client/dist/third-party/`.
