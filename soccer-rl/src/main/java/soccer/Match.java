package soccer;

import java.util.Random;

/**
 * Матч между двумя командами: команда A (игроки 0..n/2-1) и команда B.
 * Все игроки одной команды используют одну стратегию (общую таблицу Q).
 * Используется и для обучения, и для тестирования.
 */
public final class Match {

    public final SoccerGame game;
    public final StateEncoder encoder;
    private final Agent[] teamAgent = new Agent[2];
    private final Random rng;

    /** Сбрасывать ли поле сразу после гола (окно выключает это, чтобы показать гол). */
    public boolean autoReset = true;

    private final int[] states;
    private final int[] adversary;
    private final Action[] viewActions;
    private final Action[] absActions;

    public Match(SoccerGame game, Agent teamA, Agent teamB, Random rng) {
        this.game = game;
        this.encoder = new StateEncoder(game);
        this.teamAgent[SoccerGame.TEAM_A] = teamA;
        this.teamAgent[SoccerGame.TEAM_B] = teamB;
        this.rng = rng;
        int n = game.players;
        this.states = new int[n];
        this.adversary = new int[n];
        this.viewActions = new Action[n];
        this.absActions = new Action[n];
    }

    /**
     * Один шаг игры.
     *
     * @param learningTeam команда, которая обучается на этом шаге (или −1 — никто не учится)
     * @return команда, забившая гол, или {@link SoccerGame#NO_GOAL}
     */
    public int step(int learningTeam) {
        boolean training = learningTeam >= 0;
        for (int p = 0; p < game.players; p++) {
            Agent ag = teamAgent[game.team(p)];
            states[p] = encoder.encode(p);
            adversary[p] = encoder.adversary(p);
            viewActions[p] = ag.chooseAction(states[p], training && game.team(p) == learningTeam, rng);
            absActions[p] = encoder.toAbsolute(p, viewActions[p]);
        }

        int scorer = game.step(absActions);
        boolean goal = scorer != SoccerGame.NO_GOAL;

        if (training) {
            for (int p = 0; p < game.players; p++) {
                if (game.team(p) != learningTeam) continue;
                double reward = goal ? (scorer == game.team(p) ? 1.0 : -1.0) : 0.0;
                int s2 = goal ? 0 : encoder.encode(p);
                Action o = encoder.toView(p, absActions[adversary[p]]);
                teamAgent[learningTeam].update(states[p], viewActions[p], o, reward, s2, goal);
            }
        }

        if (goal && autoReset) game.reset();
        return scorer;
    }

    /** Действия, сделанные на последнем шаге (для демонстрации). */
    public Action lastAction(int p) {
        return absActions[p];
    }
}
