package blockwright.minecraft.world;

import dev.blockwright.api.Hooks;
import java.util.List;

final class TickEvents {
    private TickEvents() {
    }

    static void install(List<long[]> rows) {
        long[] at = new long[2];
        Hooks.SERVER_TICK_START.subscribe(server -> {
            at[0] = System.nanoTime();
            at[1] = System.currentTimeMillis();
        });
        Hooks.SERVER_TICK_END.subscribe(server -> {
            if (at[0] == 0L || !ServerAccess.ticks(server).runsNormally()) {
                return;
            }
            long elapsed = System.nanoTime() - at[0];
            // Fabric's lifecycle callbacks have no Forge Post or NORMAL priority bands.
            rows.add(new long[] {server.overworld().getGameTime(), at[0], elapsed, 0, 0, at[1]});
        });
    }
}
