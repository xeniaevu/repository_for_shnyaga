package soccer;

/**
 * Решение матричной игры двух игроков с нулевой суммой методом линейного
 * программирования (симплекс-метод), без внешних библиотек.
 *
 * <p>Дана матрица M[a][o] — выигрыш «нас» (строки a) при ходе противника o (столбцы).
 * Ищем смешанную стратегию π, максимизирующую гарантированный выигрыш:
 * <pre>
 *   V = max_π  min_o  Σ_a π(a)·M[a][o]
 * </pre>
 *
 * <p>Классический приём: сдвигаем матрицу, чтобы все элементы стали положительны
 * (M' = M + c), и решаем задачу ЛП
 * <pre>
 *   max Σ_o y_o   при   Σ_o M'[a][o]·y_o ≤ 1  для всех a,   y ≥ 0.
 * </pre>
 * Если z* — оптимум, то цена игры V' = 1/z*, а оптимальная стратегия строк
 * π(a) = (двойственная переменная ограничения a) / z*. Двойственные переменные
 * читаются из строки целевой функции в столбцах дополнительных переменных.
 */
public final class MatrixGameSolver {

    private static final double EPS = 1e-12;

    private MatrixGameSolver() {
    }

    /**
     * @param m   матрица выигрышей [rows][cols]
     * @param pi  сюда записывается оптимальная смешанная стратегия строк (длина rows)
     * @return цена игры V
     */
    public static double solve(double[][] m, double[] pi) {
        int rows = m.length;
        int cols = m[0].length;

        double min = Double.POSITIVE_INFINITY;
        for (double[] r : m) for (double v : r) min = Math.min(min, v);
        double shift = 1.0 - min;              // теперь все элементы ≥ 1

        // симплекс-таблица: rows ограничений + строка цели; столбцы: y (cols), слэки (rows), правая часть
        int width = cols + rows + 1;
        double[][] t = new double[rows + 1][width];
        int[] basis = new int[rows];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) t[i][j] = m[i][j] + shift;
            t[i][cols + i] = 1.0;
            t[i][width - 1] = 1.0;
            basis[i] = cols + i;
        }
        for (int j = 0; j < cols; j++) t[rows][j] = -1.0;

        for (int iter = 0; iter < 1000; iter++) {
            // входящий столбец — правило Бленда (наименьший индекс с отрицательной оценкой)
            int enter = -1;
            for (int j = 0; j < width - 1; j++) {
                if (t[rows][j] < -EPS) {
                    enter = j;
                    break;
                }
            }
            if (enter < 0) break;   // оптимум

            // выходящая строка — минимальное отношение
            int leave = -1;
            double bestRatio = Double.POSITIVE_INFINITY;
            for (int i = 0; i < rows; i++) {
                if (t[i][enter] > EPS) {
                    double ratio = t[i][width - 1] / t[i][enter];
                    if (ratio < bestRatio - EPS
                            || (Math.abs(ratio - bestRatio) <= EPS && basis[i] < basis[leave])) {
                        bestRatio = ratio;
                        leave = i;
                    }
                }
            }
            if (leave < 0) break;   // не бывает: при положительной матрице задача ограничена

            pivot(t, leave, enter);
            basis[leave] = enter;
        }

        double z = t[rows][width - 1];
        double sum = 0;
        for (int a = 0; a < rows; a++) {
            pi[a] = Math.max(0.0, t[rows][cols + a] / z);
            sum += pi[a];
        }
        for (int a = 0; a < rows; a++) pi[a] /= sum;   // убираем погрешность округления
        return 1.0 / z - shift;
    }

    private static void pivot(double[][] t, int pr, int pc) {
        int width = t[0].length;
        double pv = t[pr][pc];
        for (int j = 0; j < width; j++) t[pr][j] /= pv;
        for (int i = 0; i < t.length; i++) {
            if (i == pr) continue;
            double f = t[i][pc];
            if (f == 0.0) continue;
            for (int j = 0; j < width; j++) t[i][j] -= f * t[pr][j];
        }
    }
}
