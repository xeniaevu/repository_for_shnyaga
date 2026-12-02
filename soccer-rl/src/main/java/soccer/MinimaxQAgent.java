package soccer;

import java.util.Arrays;
import java.util.Random;

/**
 * Minimax-Q (стратегия MR), алгоритм Литтмана.
 *
 * <p>В отличие от Q-обучения, агент учитывает действие противника:
 * таблица Q(s, a, o). В каждом состоянии s эта таблица — матричная игра 5x5
 * «моё действие против действия противника». Агент выбирает смешанную стратегию,
 * которая максимизирует выигрыш В ХУДШЕМ случае (при самом неудачном ответе противника):
 * <pre>
 *   π(s) = argmax_π  min_o  Σ_a π(a)·Q(s,a,o)
 *   V(s) = значение этого max-min
 *   Q(s,a,o) ← (1−α)·Q(s,a,o) + α·(r + γ·V(s'))
 * </pre>
 * После каждого обновления max-min заново считается линейным программированием
 * ({@link MatrixGameSolver}). Итоговая стратегия — ВЕРОЯТНОСТНАЯ: агент бросает «кубик»
 * по π(s), поэтому его нельзя бесконечно блокировать.
 */
public final class MinimaxQAgent implements Agent {

    private static final int A = Action.COUNT;

    private final float[] q;     // [s*25 + a*5 + o]
    private final float[] v;     // [s]
    private final float[] pi;    // [s*5 + a]
    private final double gamma;
    private final double explore;
    private double alpha;
    private final double alphaDecay;

    private final double[][] matrix = new double[A][A];
    private final double[] piBuf = new double[A];

    public MinimaxQAgent(int numStates, double gamma, double explore, long expectedUpdates) {
        this.q = new float[numStates * A * A];
        this.v = new float[numStates];
        this.pi = new float[numStates * A];
        Arrays.fill(q, 1.0f);
        Arrays.fill(v, 1.0f);
        Arrays.fill(pi, 1.0f / A);
        this.gamma = gamma;
        this.explore = explore;
        this.alpha = 1.0;
        this.alphaDecay = Math.pow(0.01, 1.0 / expectedUpdates);
    }

    @Override
    public String name() {
        return "MR";
    }

    @Override
    public Action chooseAction(int s, boolean training, Random rng) {
        if (training && rng.nextDouble() < explore) {
            return Action.ALL[rng.nextInt(A)];
        }
        // выбор по смешанной стратегии π(s)
        double x = rng.nextDouble();
        int base = s * A;
        for (int a = 0; a < A - 1; a++) {
            x -= pi[base + a];
            if (x < 0) return Action.ALL[a];
        }
        return Action.ALL[A - 1];
    }

    @Override
    public void update(int s, Action a, Action o, double reward, int s2, boolean terminal) {
        double future = terminal ? 0.0 : v[s2];
        int i = (s * A + a.ordinal()) * A + o.ordinal();
        q[i] = (float) ((1 - alpha) * q[i] + alpha * (reward + gamma * future));

        // пересчитываем стратегию и ценность состояния s
        int base = s * A * A;
        for (int x = 0; x < A; x++) {
            for (int y = 0; y < A; y++) matrix[x][y] = q[base + x * A + y];
        }
        double value = MatrixGameSolver.solve(matrix, piBuf);
        for (int x = 0; x < A; x++) pi[s * A + x] = (float) piBuf[x];
        v[s] = (float) value;

        alpha *= alphaDecay;
    }

    public double[] policy(int s) {
        double[] r = new double[A];
        for (int a = 0; a < A; a++) r[a] = pi[s * A + a];
        return r;
    }

    public double value(int s) {
        return v[s];
    }
}
