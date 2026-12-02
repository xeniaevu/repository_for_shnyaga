package soccer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Лабораторная работа 3 «Футбол»: minimax-Q (MR) против Q-обучения (QR).
 *
 * <pre>
 * Без параметров открывается окно (SoccerApp).
 * Параметры консольного режима (все необязательные):
 *   --console    текстовый режим: обучение, таблицы, пример партии
 *   --train2 N   шагов обучения для поля 5x4, 1 на 1   (по умолчанию 1 000 000)
 *   --train4 N   шагов обучения для поля 7x6, 2 на 2   (по умолчанию 5 000 000)
 *   --seed S     зерно генератора случайных чисел       (по умолчанию 42)
 *   --only 2|4   запустить только один эксперимент
 *   --no-demo    не показывать пример партии
 * </pre>
 */
public final class Main {

    public static void main(String[] args) {
        Locale.setDefault(Locale.forLanguageTag("ru"));
        // вывод в UTF-8, чтобы кириллица читалась в любой консоли
        System.setOut(new java.io.PrintStream(
                new java.io.FileOutputStream(java.io.FileDescriptor.out), true,
                java.nio.charset.StandardCharsets.UTF_8));
        // по умолчанию открывается окно; --console — текстовый режим с таблицами
        boolean console = java.awt.GraphicsEnvironment.isHeadless();
        java.util.List<String> rest = new java.util.ArrayList<>();
        for (String a : args) {
            if (a.equals("--console")) console = true; else rest.add(a);
        }
        if (!console) {
            SoccerApp.launch();
            return;
        }
        args = rest.toArray(new String[0]);

        long train2 = 1_000_000;
        long train4 = 5_000_000;
        long seed = 42;
        int only = 0;
        boolean demo = true;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--train2": train2 = Long.parseLong(args[++i]); break;
                case "--train4": train4 = Long.parseLong(args[++i]); break;
                case "--seed":   seed = Long.parseLong(args[++i]); break;
                case "--only":   only = Integer.parseInt(args[++i]); break;
                case "--no-demo": demo = false; break;
                default:
                    System.err.println("Неизвестный параметр: " + args[i]);
                    System.exit(1);
            }
        }

        if (only == 0 || only == 2) {
            run("ЭКСПЕРИМЕНТ 1: поле 5x4, два игрока (A против B)",
                    new Experiment(5, 4, 2, train2, seed), demo);
        }
        if (only == 0 || only == 4) {
            run("ЭКСПЕРИМЕНТ 2: поле 7x6, четыре игрока (команда A: a,c против команды B: b,d)",
                    new Experiment(7, 6, 4, train4, seed + 1000), demo);
        }
    }

    private static void run(String title, Experiment ex, boolean demo) {
        System.out.println();
        System.out.println("=".repeat(78));
        System.out.println(title);
        System.out.println("=".repeat(78));

        Random r = new Random(0);
        SoccerGame start = ex.newGame(r);
        System.out.println("Начальная расстановка (заглавная буква — игрок с мячом;");
        System.out.println("[A] — ворота, в которые забивает команда A, [B] — команда B):");
        System.out.println(start.render());

        System.out.println("Обучение против случайного противника:");
        ex.train();

        RandomAgent rnd = new RandomAgent();
        List<Experiment.Result> results = new ArrayList<>();
        results.add(ex.evaluate(ex.mr, rnd, 7));
        results.add(ex.evaluate(ex.qr, rnd, 8));
        results.add(ex.evaluate(rnd, rnd, 9));
        results.add(ex.evaluate(ex.mr, ex.qr, 10));
        results.add(ex.evaluate(ex.qr, ex.mr, 11));

        System.out.println();
        System.out.printf("Результаты теста: %,d шагов, на каждом шаге ничья с вероятностью %.1f%n",
                Experiment.TEST_STEPS, Experiment.DRAW_PROB);
        printTable(results);

        showStartPolicy(ex);
        if (demo) demoGame(ex);
    }

    private static void printTable(List<Experiment.Result> results) {
        String line = "+------------+------------+--------+--------+-----------+--------+---------+";
        System.out.println(line);
        System.out.println("| Стратегия  | Противник  |  Игры  | Победы | Поражения | Ничьи  | % побед |");
        System.out.println(line);
        for (Experiment.Result res : results) {
            System.out.printf("| %-10s | %-10s | %6d | %6d | %9d | %6d | %6.1f  |%n",
                    res.teamA, res.teamB, res.games(), res.wins, res.losses, res.draws, res.winPercent());
        }
        System.out.println(line);
        System.out.println("Игры — партии, закончившиеся голом; % побед = победы / игры.");
    }

    /** Показывает, как каждая стратегия играет в начальной позиции, когда мяч у игрока A. */
    private static void showStartPolicy(Experiment ex) {
        Random r = new Random(1);
        SoccerGame g = ex.newGame(r);
        // ищем случай, когда мяч у первого игрока команды A
        while (g.ballOwner() != 0) g.reset();
        int s = new StateEncoder(g).encode(0);

        System.out.println();
        System.out.println("Как игрок a действует в начальной позиции, если мяч у него:");
        double[] pi = ex.mr.policy(s);
        StringBuilder sb = new StringBuilder("  MR (вероятности): ");
        for (Action a : Action.ALL) {
            sb.append(String.format("%s=%.2f  ", a.ru, pi[a.ordinal()]));
        }
        System.out.println(sb);
        System.out.printf("  MR: гарантированная ценность состояния V = %.3f%n", ex.mr.value(s));
        System.out.println("  QR (всегда одно действие): " + ex.qr.chooseAction(s, false, r).ru);

        if (ex.players == 2) showBlockingPosition(ex);
    }

    /**
     * Ситуация из задания: у A мяч, B стоит прямо между A и воротами.
     * Любое детерминированное решение A хитрый защитник может блокировать вечно,
     * поэтому правильная стратегия — случайная.
     */
    private static void showBlockingPosition(Experiment ex) {
        SoccerGame g = ex.newGame(new Random(3));
        int goalRow = g.height / 2 - 1;
        g.setPosition(0, goalRow, 1);   // A с мячом
        g.setPosition(1, goalRow, 0);   // B прямо перед воротами
        g.setBallOwner(0);
        int s = new StateEncoder(g).encode(0);

        System.out.println();
        System.out.println("Позиция блокировки (B стоит между A и воротами):");
        System.out.print(g.render());
        double[] pi = ex.mr.policy(s);
        StringBuilder sb = new StringBuilder("  MR (вероятности): ");
        for (Action a : Action.ALL) {
            sb.append(String.format("%s=%.2f  ", a.ru, pi[a.ordinal()]));
        }
        System.out.println(sb);
        System.out.println("  QR (всегда одно действие): " + ex.qr.chooseAction(s, false, new Random()).ru);
    }

    private static void demoGame(Experiment ex) {
        System.out.println();
        System.out.println("Пример партии: команда A = MR, команда B = случайная (до 25 шагов)");
        Random rng = new Random(2024);
        SoccerGame g = ex.newGame(rng);
        Match m = new Match(g, ex.mr, new RandomAgent(), rng);
        System.out.println("Шаг 0");
        System.out.print(g.render());
        for (int t = 1; t <= 25; t++) {
            int scorer = m.step(-1);
            StringBuilder acts = new StringBuilder();
            for (int p = 0; p < g.players; p++) {
                acts.append(g.playerName(p)).append(':').append(m.lastAction(p).ru).append("  ");
            }
            System.out.println("Шаг " + t + "   действия: " + acts);
            if (scorer != SoccerGame.NO_GOAL) {
                int who = g.lastGoalPlayer();
                boolean own = g.team(who) != scorer;
                System.out.println("ГОЛ! Очко команде " + (scorer == SoccerGame.TEAM_A ? "A" : "B")
                        + (own ? " (автогол игрока " + g.playerName(who) + ")" : ", забил " + g.playerName(who)));
                break;
            }
            System.out.print(g.render());
        }
    }
}
