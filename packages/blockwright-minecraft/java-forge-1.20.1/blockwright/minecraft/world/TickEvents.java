package blockwright.minecraft.world;

import java.util.List;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.TickEvent.ServerTickEvent;

final class TickEvents {
    private TickEvents() {
    }

    static void install(List<long[]> rows) {
        long[] at = new long[5];
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.class, event -> {
            if (event.phase != TickEvent.Phase.START) return;
            at[0] = System.nanoTime();
            at[4] = System.currentTimeMillis();
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ServerTickEvent.class, event -> {
            if (event.phase == TickEvent.Phase.END) at[1] = System.nanoTime();
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, false, ServerTickEvent.class, event -> {
            if (event.phase == TickEvent.Phase.END) at[2] = System.nanoTime();
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, false, ServerTickEvent.class, event -> {
            if (event.phase == TickEvent.Phase.END) at[3] = System.nanoTime();
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ServerTickEvent.class, event -> {
            if (event.phase != TickEvent.Phase.END) return;
            MinecraftServer server = event.getServer();
            if (at[0] == 0L || !ServerAccess.ticks(server).runsNormally()) {
                return;
            }
            long now = System.nanoTime();
            rows.add(new long[] {server.overworld().getGameTime(), at[0], now - at[0], now - at[1], at[3] - at[2], at[4]});
        });
    }
}
