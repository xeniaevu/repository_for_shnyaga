package soccer;

import java.util.Random;

/** Случайная стратегия: каждое из 5 действий с вероятностью 1/5. */
public final class RandomAgent implements Agent {

    @Override
    public String name() {
        return "Случайный";
    }

    @Override
    public Action chooseAction(int state, boolean training, Random rng) {
        return Action.ALL[rng.nextInt(Action.COUNT)];
    }
}
