package soccer;

import java.util.Random;

/**
 * Среда «Футбол» (игра Литтмана, 1994).
 *
 * <p>Поле width x height клеток. Игроки 0..n/2-1 — команда A, остальные — команда B.
 * Команда A атакует ЛЕВЫЕ ворота, команда B — ПРАВЫЕ (как в задании).
 * Ворота — это «клетки за краем поля» в двух средних строках.
 *
 * <p>Правила одного шага:
 * <ol>
 *   <li>Все игроки одновременно выбирают действия.</li>
 *   <li>Ходы выполняются по одному в СЛУЧАЙНОМ порядке.</li>
 *   <li>Если клетка, куда хочет пойти игрок, занята, — ход не происходит,
 *       а если у идущего был мяч, мяч переходит к стоящему игроку.</li>
 *   <li>Если игрок с мячом шагает за край поля в строке ворот — гол
 *       (в левые ворота — очко команде A, в правые — команде B; автогол тоже считается).</li>
 *   <li>Шаг за край поля в остальных местах просто не выполняется.</li>
 * </ol>
 * После гола поле возвращается в начальную расстановку, мяч получает случайный игрок.
 */
public final class SoccerGame {

    public static final int TEAM_A = 0;
    public static final int TEAM_B = 1;
    public static final int NO_GOAL = -1;

    public final int width;
    public final int height;
    public final int players;

    private final int[] startRow;
    private final int[] startCol;
    private final int[] row;
    private final int[] col;
    private int ballOwner;
    private int lastGoalPlayer = -1;

    private final Random rng;
    private final int[] order;

    public SoccerGame(int width, int height, int players, Random rng) {
        if (players != 2 && players != 4) {
            throw new IllegalArgumentException("Поддерживается 2 (1 на 1) или 4 (2 на 2) игрока");
        }
        if (width < 4 || height < 4) {
            throw new IllegalArgumentException("Поле должно быть не меньше 4x4");
        }
        this.width = width;
        this.height = height;
        this.players = players;
        this.rng = rng;
        this.startRow = new int[players];
        this.startCol = new int[players];
        this.row = new int[players];
        this.col = new int[players];
        this.order = new int[players];
        placeStartPositions();
        reset();
    }

    /**
     * Начальная расстановка. Для 5x4 и двух игроков она совпадает с рисунком 1:
     * A в строке 1, столбце 3; B в строке 2, столбце 1 (счёт с нуля).
     * Позиции команды B — это позиции команды A, повёрнутые на 180° относительно центра,
     * поэтому начальная позиция одинаково выгодна обеим командам.
     */
    private void placeStartPositions() {
        int half = players / 2;
        int[][] teamA;
        if (players == 2) {
            teamA = new int[][]{{height / 2 - 1, width - 2}};
        } else {
            teamA = new int[][]{
                    {height / 2 - 1, width - 3},
                    {height / 2 + 1, width - 2}
            };
        }
        for (int i = 0; i < half; i++) {
            startRow[i] = teamA[i][0];
            startCol[i] = teamA[i][1];
            startRow[half + i] = height - 1 - teamA[i][0];
            startCol[half + i] = width - 1 - teamA[i][1];
        }
    }

    public void reset() {
        System.arraycopy(startRow, 0, row, 0, players);
        System.arraycopy(startCol, 0, col, 0, players);
        ballOwner = rng.nextInt(players);
    }

    public int team(int player) {
        return player < players / 2 ? TEAM_A : TEAM_B;
    }

    /** Строки, в которых находятся ворота: две средние строки поля. */
    public boolean isGoalRow(int r) {
        return r == height / 2 - 1 || r == height / 2;
    }

    /** Ручная расстановка (для демонстрации конкретных позиций). */
    public void setPosition(int p, int r, int c) {
        row[p] = r;
        col[p] = c;
    }

    public void setBallOwner(int p) {
        ballOwner = p;
    }

    public int row(int p) { return row[p]; }
    public int col(int p) { return col[p]; }
    public int ballOwner() { return ballOwner; }

    /** Игрок, который занёс мяч в ворота на последнем голе. */
    public int lastGoalPlayer() { return lastGoalPlayer; }

    public int playerAt(int r, int c) {
        for (int p = 0; p < players; p++) {
            if (row[p] == r && col[p] == c) return p;
        }
        return -1;
    }

    /**
     * Выполняет один шаг игры.
     *
     * @param actions действие каждого игрока (в абсолютных координатах поля)
     * @return команда, забившая гол ({@link #TEAM_A} / {@link #TEAM_B}), или {@link #NO_GOAL}
     */
    public int step(Action[] actions) {
        // случайный порядок выполнения ходов (перемешивание Фишера–Йетса)
        for (int i = 0; i < players; i++) order[i] = i;
        for (int i = players - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int t = order[i]; order[i] = order[j]; order[j] = t;
        }

        for (int k = 0; k < players; k++) {
            int p = order[k];
            Action a = actions[p];
            if (a == Action.STAND) continue;

            int nr = row[p] + a.dRow;
            int nc = col[p] + a.dCol;

            if (nc < 0 || nc >= width) {
                // шаг за левый/правый край: если с мячом и напротив ворот — гол
                if (ballOwner == p && isGoalRow(row[p])) {
                    lastGoalPlayer = p;
                    return nc < 0 ? TEAM_A : TEAM_B;
                }
                continue;
            }
            if (nr < 0 || nr >= height) continue;   // за верхний/нижний край — стоим на месте

            int other = playerAt(nr, nc);
            if (other >= 0) {
                // клетка занята: хода нет, мяч переходит к стоящему игроку
                if (ballOwner == p) ballOwner = other;
                continue;
            }
            row[p] = nr;
            col[p] = nc;
        }
        return NO_GOAL;
    }

    /** Текстовая картинка поля: заглавная буква — игрок с мячом, [ ] — ворота. */
    public String render() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < height; r++) {
            sb.append(isGoalRow(r) ? "[A]" : "   ");
            for (int c = 0; c < width; c++) {
                int p = playerAt(r, c);
                if (p < 0) {
                    sb.append(" .");
                } else {
                    String name = playerName(p);
                    sb.append(' ').append(p == ballOwner ? name.toUpperCase() : name.toLowerCase());
                }
            }
            sb.append(isGoalRow(r) ? " [B]" : "");
            sb.append('\n');
        }
        return sb.toString();
    }

    public String playerName(int p) {
        int half = players / 2;
        if (players == 2) return p == 0 ? "a" : "b";
        return team(p) == TEAM_A ? (p == 0 ? "a" : "c") : (p == half ? "b" : "d");
    }
}
