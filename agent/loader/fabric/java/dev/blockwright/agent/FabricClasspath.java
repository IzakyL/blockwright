package dev.blockwright.agent;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** Knot's class loader hides its URLs. Ask Fabric for the actual roots, including extracted nested jars. */
final class FabricClasspath {
    private FabricClasspath() {
    }

    static void install() {
        SnippetClasspath.installRoots(FabricLoader.getInstance().getAllMods().stream()
            .flatMap(mod -> mod.getRootPaths().stream())
            .map(Path::toUri)
            .toList());
    }
}
