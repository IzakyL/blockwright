# @izakyl/blockwright-minecraft

Typed Minecraft world, client, media and UI operations. Includes Java source modules compiled inside the game.

```sh
npm install @izakyl/blockwright-minecraft
```

Released baseline: Linux x64, Node >=22.14, ESM. The initial native release targets Ubuntu 24.04
(glibc 2.39, OpenSSL 3). NeoForge launches need a Java 21 JDK and client graphics libraries.
Minecraft 1.21.1 / NeoForge 21.1.233 is the default pair. Development builds also
include a Forge 47.4.10 preview for Minecraft 1.20.1 on JDK 17. Use a display
or Xvfb for Forge clients on Linux.
The published client dependency includes the driver and agents; Rust and Gradle
are not required by package consumers.

Windows 11 x64 is a development candidate, pending complete installed-package,
real-game and Linux regression qualification. Candidate clients use an interactive
GPU desktop with `device = "auto"` or `"gpu"`; software/index modes are rejected.
Java 21 paths must be representable in the Windows system code page, and Windows
and WSL need separate stores. The complete bundle includes both native targets
and shared agents, with static Windows CRT; consumers need no Rust, Gradle or
separate Visual C++ runtime. See the [candidate setup](https://github.com/IzakyL/blockwright/blob/master/docs/environment.md#windows-development-candidate).

## Forge preview

Pass `loader: "forge"` and a configuration with a `[forge]` section to `launchGame`.
Java tasks and `reflect` queries use Mojang names on both loaders. Use the methods
and fields available in the selected game version. Forge supports free camera,
draw capture, loopback audio and video recording. Install FFmpeg for encoding.

## Example

```ts
import { launchGame, world } from '@izakyl/blockwright-minecraft';
const game = await launchGame({ config: 'blockwright.toml' });
try {
  await world.command(game.server, 'setblock 0 -60 0 minecraft:diamond_block');
  console.log(await world.block(game.server, { x: 0, y: -60, z: 0 }));
} finally {
  await game.close();
}
```

Any additional packages imported by the example must also be installed explicitly.
Game examples require a `blockwright.toml` with explicit EULA acceptance.
See [setup and configuration](https://github.com/IzakyL/blockwright#quick-start),
[environment requirements](https://github.com/IzakyL/blockwright/blob/master/docs/environment.md),
and [the complete Playwright example](https://github.com/IzakyL/blockwright/tree/master/examples/playwright).

MIT licensed; see LICENSE. Native dependency notices are shipped in
`@izakyl/blockwright-client/dist/third-party/`.

## LDLib2 panels

Use the optional adapter for LDLib2 screens and container menus. It reads the
element tree in the client, checks clipping and mouse targets, and exposes
the panel to the same UI host as vanilla screens.

```ts
import { ui } from "@izakyl/blockwright-minecraft";
import { ldlib2Adapter, clickElement } from "@izakyl/blockwright-minecraft/ldlib2";

const host = ui.host([ldlib2Adapter]);
const view = await host.read(game.client);
await clickElement(game.client, { id: "confirm" });
```

For MCP, pass `--ui-adapter @izakyl/blockwright-minecraft/ldlib2`. The Java
helper uses reflection and loads only for client operations. Call
`ldlib2Adapter.verify(game.client)` to diagnose missing LDLib2 members.
