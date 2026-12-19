package dev.blockwright.agent;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class BlockwrightMod implements ModInitializer {
    static final String MOD_ID = "blockwright";

    @Override
    public void onInitialize() {
        FabricClasspath.install();
        boolean client = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
        String role = AgentTrace.configuredRole(client ? "client" : "server");
        if (AgentTrace.isEnabled()) {
            Control.start(role, client);
            OrphanGuard.startWatchdog(role);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> AgentTrace.emit("fabric.jvm_shutdown", role)));
        }
        CrashHandler.install(role);
        Lifecycle.register(role);
        EpochTransport.register();
        if (client) {
            ClientAutoConnect.register(role);
            Lifecycle.Client.register();
            EpochTransport.ClientChannel.register();
        }
    }
}
