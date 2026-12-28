package blockwright.minecraft.client;

import dev.blockwright.api.MouseDispatch;
import java.util.Map;

public final class InputWitness {
    private InputWitness() {
    }

    public static Map<String, Object> watch(Runnable dispatch) {
        return MouseDispatch.watch(dispatch);
    }
}
