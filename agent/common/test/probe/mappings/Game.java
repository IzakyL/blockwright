package probe.mappings;

/** Fixture in the production namespace. */
public class Game {
    public interface Action {
        int m_2_(int value);
    }

    public static int invoke(Action action) {
        return action.m_2_(2);
    }

    public int f_1_ = 40;

    public int m_1_(int delta) {
        return f_1_ + delta;
    }

    public static int dispatch(Game game) {
        return game.m_1_(1);
    }
}
