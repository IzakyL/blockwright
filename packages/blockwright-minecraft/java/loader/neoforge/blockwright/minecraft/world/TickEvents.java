package blockwright.minecraft.world;

import java.util.List;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class TickEvents {
    private TickEvents() {
    }

    static void install(List<long[]> rows) {
        long[] at = new long[5];
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Pre.class, event -> {
            at[0] = System.nanoTime();
            at[4] = System.currentTimeMillis();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.Post.class, event -> at[1] = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, ServerTickEvent.Post.class, event -> at[2] = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, false, ServerTickEvent.Post.class, event -> at[3] = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.Post.class, event -> {
            MinecraftServer server = event.getServer();
            if (at[0] == 0L || !server.tickRateManager().runsNormally()) {
                return;
            }
            long now = System.nanoTime();
            rows.add(new long[] {server.overworld().getGameTime(), at[0], now - at[0], now - at[1], at[3] - at[2], at[4]});
        });
    }
}
