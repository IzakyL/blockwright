package dev.blockwright.agent;

import com.google.gson.JsonObject;
import dev.blockwright.api.Hooks;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

import java.util.concurrent.atomic.AtomicLong;

/**
 * The one definition of "ready" for both roles. A server is ready once its world has started and
 * the first server tick has run; a client is ready while it has a player in a level whose chunks
 * around the player have loaded. Every transition to ready emits {@code blockwright.lifecycle.ready}.
 */
final class Lifecycle {
    static final String READY_EVENT = "blockwright.lifecycle.ready";
    static final String START_FROZEN_PROPERTY = "blockwright.server.startFrozen";
    private static final String BACKEND = "fabric-events";

    private static volatile String role = "server";
    private static volatile MinecraftServer server;
    private static volatile boolean serverStarted;
    private static boolean ready;

    private Lifecycle() {
    }

    static void register(String entrypointRole) {
        role = AgentTrace.configuredRole(entrypointRole);
        ServerLifecycleEvents.SERVER_STARTED.register(Lifecycle::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPED.register(Lifecycle::onServerStopped);
        ServerTickEvents.START_SERVER_TICK.register(Lifecycle::onStartServerTick);
        ServerTickEvents.END_SERVER_TICK.register(Lifecycle::onEndServerTick);
    }

    private static synchronized void markReady(JsonObject data) {
        if (!ready) {
            ready = true;
            AgentTrace.emit(READY_EVENT, role, data);
        }
    }

    private static synchronized void markNotReady() {
        ready = false;
    }

    static void onServerStarted(MinecraftServer current) {
        server = current;
        if (server.isDedicatedServer()) {
            ServerPort.publish(server);
        }
        if (Boolean.getBoolean(START_FROZEN_PROPERTY)) {
            GameVersion.clock(server).setFrozen(true);
        }
        serverStarted = true;
    }

    /** An integrated server stops when the player leaves the world; it must not be queried afterwards. */
    static void onServerStopped(MinecraftServer current) {
        server = null;
        serverStarted = false;
    }

    static void onStartServerTick(MinecraftServer current) {
        if (Hooks.SERVER_TICK_START.active()) {
            Hooks.SERVER_TICK_START.publish(current);
        }
    }

    static void onEndServerTick(MinecraftServer current) {
        if (server == null) {
            server = current;
        }
        if (serverStarted && "server".equals(role)) {
            markReady(Json.of("backend", BACKEND, "tick", current.getTickCount(), "frozen", GameVersion.clock(current).isFrozen()));
        }
        if (Hooks.SERVER_TICK_END.active()) {
            Hooks.SERVER_TICK_END.publish(current);
        }
    }

    /** The server in this process (dedicated, or a client's integrated server), or null. */
    static MinecraftServer currentServer() {
        return server;
    }

    /** Kept apart so dedicated servers never load client classes. */
    static final class Client {
        private static final AtomicLong OBSERVED_TICKS = new AtomicLong();
        private static boolean joined;

        private Client() {
        }

        static void register() {
            ClientTickEvents.START_CLIENT_TICK.register(Client::onStartClientTick);
            ClientTickEvents.END_CLIENT_TICK.register(Client::onEndClientTick);
        }

        static void onStartClientTick(Minecraft minecraft) {
            ClientHooks.attach();
            if (Hooks.CLIENT_TICK_START.active()) {
                Hooks.CLIENT_TICK_START.publish(minecraft);
            }
        }

        static void onEndClientTick(Minecraft minecraft) {
            long observedTick = OBSERVED_TICKS.incrementAndGet();
            if (Hooks.CLIENT_TICK_END.active()) {
                Hooks.CLIENT_TICK_END.publish(minecraft);
            }
            boolean inLevel = minecraft.player != null && minecraft.level != null && GameVersion.levelReady(minecraft);
            if (inLevel && !joined) {
                markReady(Json.of("backend", BACKEND, "observedTick", observedTick));
            } else if (!inLevel && joined) {
                markNotReady();
            }
            joined = inLevel;
            ClientAutoConnect.tick();
        }
    }
}
