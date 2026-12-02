package soccer;

import java.util.Arrays;
import java.util.Random;

/**
 * Обычное Q-обучение (стратегия QR).
 *
 * <p>Агент не замечает противника: для него противник — часть случайной среды.
 * Таблица Q(s, a), обновление:
 * <pre>
 *   Q(s,a) ← (1−α)·Q(s,a) + α·(r + γ·max_a' Q(s',a'))
 * </pre>
 * Итоговая стратегия — ДЕТЕРМИНИРОВАННАЯ: в каждом состоянии одно лучшее действие.
 * Против случайного соперника она хороша, но хитрый соперник, знающий её,
 * может её «заблокировать».
 */
public final class QLearningAgent implements Agent {

    private final float[] q;          // [s * 5 + a]
    private final double gamma;
    private final double explore;
    private double alpha;
    private final double alphaDecay;

    public QLearningAgent(int numStates, double gamma, double explore, long expectedUpdates) {
        this.q = new float[numStates * Action.COUNT];
        Arrays.fill(q, 1.0f);   // оптимистичное начальное значение, как у Литтмана
        this.gamma = gamma;
        this.explore = explore;
        this.alpha = 1.0;
        // α уменьшается с 1.0 до 0.01 к концу обучения
        this.alphaDecay = Math.pow(0.01, 1.0 / expectedUpdates);
    }

    @Override
    public String name() {
        return "QR";
    }

    private int greedy(int s) {
        int base = s * Action.COUNT;
        int best = 0;
        for (int a = 1; a < Action.COUNT; a++) {
            if (q[base + a] > q[base + best]) best = a;
        }
        return best;
    }

    @Override
    public Action chooseAction(int s, boolean training, Random rng) {
        if (training && rng.nextDouble() < explore) {
            return Action.ALL[rng.nextInt(Action.COUNT)];
        }
        return Action.ALL[greedy(s)];
    }

    @Override
    public void update(int s, Action a, Action o, double reward, int s2, boolean terminal) {
        double future = terminal ? 0.0 : q[s2 * Action.COUNT + greedy(s2)];
        int i = s * Action.COUNT + a.ordinal();
        q[i] = (float) ((1 - alpha) * q[i] + alpha * (reward + gamma * future));
        alpha *= alphaDecay;
    }

    public double[] qValues(int s) {
        double[] r = new double[Action.COUNT];
        for (int a = 0; a < Action.COUNT; a++) r[a] = q[s * Action.COUNT + a];
        return r;
    }
}
