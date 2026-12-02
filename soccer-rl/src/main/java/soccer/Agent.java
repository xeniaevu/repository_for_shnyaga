package soccer;

import java.util.Random;

/** Стратегия игрока. Все действия — в системе координат самого игрока («атакую влево»). */
public interface Agent {

    String name();

    /**
     * @param state    номер состояния (см. {@link StateEncoder})
     * @param training true — во время обучения (можно исследовать случайными ходами)
     */
    Action chooseAction(int state, boolean training, Random rng);

    /**
     * Обучающий шаг. По умолчанию ничего не делает (случайный агент не учится).
     *
     * @param s        состояние до хода
     * @param a        своё действие
     * @param o        действие противника (ближайшего соперника)
     * @param reward   +1 — наша команда забила, −1 — пропустила, 0 — иначе
     * @param s2       состояние после хода
     * @param terminal был ли гол (тогда будущего нет и V(s2) не используется)
     */
    default void update(int s, Action a, Action o, double reward, int s2, boolean terminal) {
    }
}
