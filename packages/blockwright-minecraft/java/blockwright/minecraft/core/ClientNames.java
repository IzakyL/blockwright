package blockwright.minecraft.core;

// Levels uses reflection to remain compilable on dedicated servers. These are runtime member names.
final class ClientNames {
    static final String GET_INSTANCE = "getInstance";
    static final String LEVEL = "level";
    static final String PLAYER = "player";

    private ClientNames() {
    }
}
