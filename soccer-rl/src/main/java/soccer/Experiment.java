package soccer;

import java.util.Random;

/** Обучение стратегий MR и QR и их тестирование по методике из задания. */
public final class Experiment {

    public static final double GAMMA = 0.9;       // коэффициент дисконтирования
    public static final double EXPLORE = 0.2;     // доля случайных ходов при обучении
    public static final double DRAW_PROB = 0.1;   // вероятность объявить ничью на каждом шаге теста
    public static final int TEST_STEPS = 100_000;

    /** Итог тестового прогона. */
    public static final class Result {
        public final String teamA;
        public final String teamB;
        public int wins;
        public int losses;
        public int draws;

        Result(String teamA, String teamB) {
            this.teamA = teamA;
            this.teamB = teamB;
        }

        /** «Игры» — завершённые голом партии. */
        public int games() {
            return wins + losses;
        }

        public double winPercent() {
            return games() == 0 ? 0 : 100.0 * wins / games();
        }
    }

    public final int width;
    public final int height;
    public final int players;
    public final long trainSteps;
    private final long seed;

    public MinimaxQAgent mr;
    public QLearningAgent qr;

    /** Слушатель хода обучения (для индикатора в окне). Может быть null. */
    public interface Progress {
        void update(String phase, double fraction);
    }

    public Progress progress;

    public Experiment(int width, int height, int players, long trainSteps, long seed) {
        this.width = width;
        this.height = height;
        this.players = players;
        this.trainSteps = trainSteps;
        this.seed = seed;
    }

    public SoccerGame newGame(Random rng) {
        return new SoccerGame(width, height, players, rng);
    }

    /** Обучение обеих стратегий против случайного противника. */
    public void train() {
        Random rng = new Random(seed);
        SoccerGame probe = newGame(rng);
        int numStates = new StateEncoder(probe).numStates;
        long updates = trainSteps * (players / 2);   // каждый игрок команды делает обновление

        mr = new MinimaxQAgent(numStates, GAMMA, EXPLORE, updates);
        qr = new QLearningAgent(numStates, GAMMA, EXPLORE, updates);

        trainOne(mr, new Random(seed + 1));
        trainOne(qr, new Random(seed + 2));
    }

    private void trainOne(Agent learner, Random rng) {
        long t0 = System.currentTimeMillis();
        Match match = new Match(newGame(rng), learner, new RandomAgent(), rng);
        long every = Math.max(1, trainSteps / 200);
        for (long t = 0; t < trainSteps; t++) {
            match.step(SoccerGame.TEAM_A);
            if (progress != null && t % every == 0) {
                progress.update("Обучение " + learner.name(), (double) t / trainSteps);
            }
        }
        System.out.printf("  обучение %s: %,d шагов за %.1f с%n",
                learner.name(), trainSteps, (System.currentTimeMillis() - t0) / 1000.0);
    }

    /** Тест: 100 000 шагов, на каждом шаге с вероятностью 0,1 объявляется ничья. */
    public Result evaluate(Agent teamA, Agent teamB, long testSeed) {
        Random rng = new Random(testSeed);
        Match match = new Match(newGame(rng), teamA, teamB, rng);
        Result res = new Result(teamA.name(), teamB.name());
        for (int t = 0; t < TEST_STEPS; t++) {
            int scorer = match.step(-1);
            if (scorer == SoccerGame.TEAM_A) {
                res.wins++;
            } else if (scorer == SoccerGame.TEAM_B) {
                res.losses++;
            } else if (rng.nextDouble() < DRAW_PROB) {
                res.draws++;
                match.game.reset();
            }
        }
        return res;
    }
}
