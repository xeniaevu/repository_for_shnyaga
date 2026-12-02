package soccer;

/**
 * Превращает положение на поле в номер состояния для таблицы Q с точки зрения
 * конкретного игрока.
 *
 * <p><b>Взгляд «от себя».</b> Игроки команды B смотрят на поле, повёрнутое на 180°.
 * Тогда для ЛЮБОГО игрока «свои» ворота для атаки — слева, а начальная расстановка
 * выглядит одинаково. Благодаря этому одну и ту же обученную стратегию можно ставить
 * играть и за A, и за B (нужно для матча MR против QR).
 *
 * <p><b>Что входит в состояние</b>:
 * <ul>
 *   <li>своя клетка;</li>
 *   <li>мяч: «у меня» / у партнёра в клетке X / у соперника в клетке X;</li>
 *   <li>клетка ближайшего соперника — он считается «противником» в матричной
 *       игре minimax-Q, его действие и есть o в Q(s, a, o).</li>
 * </ul>
 * Для игры 1 на 1 это ПОЛНОЕ описание состояния (позиции обоих и владение мячом).
 * Для 2 на 2 это сжатое представление: полное состояние 42^4·4 ≈ 12 млн, а с
 * совместными действиями таблица не поместилась бы в память. Положение партнёра
 * без мяча при этом не учитывается — это сознательное упрощение.
 */
public final class StateEncoder {

    private final SoccerGame g;
    private final int cells;
    private final int ballCodes;
    public final int numStates;

    public StateEncoder(SoccerGame g) {
        this.g = g;
        this.cells = g.width * g.height;
        this.ballCodes = 1 + 2 * cells;
        this.numStates = cells * ballCodes * cells;
    }

    private int viewCell(int viewer, int target) {
        int r = g.row(target);
        int c = g.col(target);
        if (g.team(viewer) == SoccerGame.TEAM_B) {
            r = g.height - 1 - r;
            c = g.width - 1 - c;
        }
        return r * g.width + c;
    }

    /** Ближайший (по Манхэттену) игрок другой команды; при равенстве — с меньшим номером. */
    public int adversary(int p) {
        int best = -1;
        int bestDist = Integer.MAX_VALUE;
        for (int q = 0; q < g.players; q++) {
            if (g.team(q) == g.team(p)) continue;
            int d = Math.abs(g.row(q) - g.row(p)) + Math.abs(g.col(q) - g.col(p));
            if (d < bestDist) {
                bestDist = d;
                best = q;
            }
        }
        return best;
    }

    public int encode(int p) {
        int me = viewCell(p, p);
        int owner = g.ballOwner();
        int ball;
        if (owner == p) {
            ball = 0;
        } else {
            int side = g.team(owner) == g.team(p) ? 0 : 1;
            ball = 1 + side * cells + viewCell(p, owner);
        }
        int opp = viewCell(p, adversary(p));
        return (me * ballCodes + ball) * cells + opp;
    }

    /** Действие «в системе координат игрока» → действие на настоящем поле. */
    public Action toAbsolute(int p, Action viewAction) {
        return g.team(p) == SoccerGame.TEAM_B ? viewAction.mirror() : viewAction;
    }

    /** Настоящее действие (чьё угодно) → как его видит игрок p. */
    public Action toView(int p, Action absAction) {
        return g.team(p) == SoccerGame.TEAM_B ? absAction.mirror() : absAction;
    }
}
