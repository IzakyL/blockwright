package dev.blockwright.api;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.MinecraftServer;

/**
 * Server-thread simulation clock for Minecraft versions before the vanilla tick manager.
 * Separate the server loop (tasks, connections and tick hooks) from advancing game time.
 */
public final class LegacyTicks {
    private static final Map<MinecraftServer, LegacyTicks> CLOCKS = new WeakHashMap<>();

    private boolean frozen;
    private int steps;
    private int sprint;
    private boolean running = true;
    private boolean sprintTick;
    private long sprintStart;
    private float rate = 20;
    private double fractionalMillis;

    LegacyTicks() {
    }

    public static synchronized LegacyTicks of(MinecraftServer server) {
        return CLOCKS.computeIfAbsent(server, ignored -> new LegacyTicks());
    }

    public boolean isFrozen() {
        return frozen;
    }

    public void setFrozen(boolean frozen) {
        this.frozen = frozen;
        steps = 0;
        sprint = 0;
    }

    public boolean isSprinting() {
        return sprint > 0;
    }

    public boolean requestGameToSprint(int ticks) {
        boolean wasSprinting = isSprinting();
        sprint = ticks;
        steps = 0;
        return wasSprinting;
    }

    public void stopSprinting() {
        sprint = 0;
    }

    public boolean isSteppingForward() {
        return steps > 0;
    }

    public boolean stepGameIfPaused(int ticks) {
        if (!frozen || isSprinting()) {
            return false;
        }
        steps = ticks;
        return true;
    }

    public void stopStepping() {
        steps = 0;
    }

    public float tickrate() {
        return rate;
    }

    public void setTickRate(float rate) {
        if (!(rate >= 1 && rate <= 10000)) {
            throw new IllegalArgumentException("Tick rate must be in [1, 10000]");
        }
        this.rate = rate;
        fractionalMillis = 0;
    }

    public long nanosecondsPerTick() {
        return (long) (1_000_000_000.0 / rate);
    }

    public boolean runsNormally() {
        return running;
    }

    /** Latch once for all dimensions. Vanilla already added 50 ms to the next deadline. */
    public long beginTick(long vanillaDeadline, long now) {
        running = !frozen || steps > 0 || sprint > 0;
        sprintTick = sprint > 0;
        if (sprintTick) {
            sprint--;
            sprintStart = now;
            // Tick hooks budget simulation work against this deadline, even on the last sprint tick.
            return now + Math.max(1L, nanosecondsPerTick() / 1_000_000L);
        }
        if (steps > 0) {
            steps--;
        }
        fractionalMillis += 1000.0 / rate;
        long wholeMillis = (long) fractionalMillis;
        fractionalMillis -= wholeMillis;
        return vanillaDeadline - 50 + wholeMillis;
    }

    /** Remove the tick's work allowance before the server loop decides how long to sleep. */
    public long finishTick(long deadline) {
        return sprintTick ? sprintStart : deadline;
    }
}
