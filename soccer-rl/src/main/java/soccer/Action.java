package soccer;

/**
 * Пять действий игрока: С (север, вверх), Ю (юг, вниз), В (восток, вправо),
 * З (запад, влево) и «стоять».
 */
public enum Action {
    N(-1, 0, "С"),
    S(1, 0, "Ю"),
    E(0, 1, "В"),
    W(0, -1, "З"),
    STAND(0, 0, "Стоять");

    public static final Action[] ALL = values();
    public static final int COUNT = ALL.length;

    public final int dRow;
    public final int dCol;
    public final String ru;

    Action(int dRow, int dCol, String ru) {
        this.dRow = dRow;
        this.dCol = dCol;
        this.ru = ru;
    }

    /**
     * Действие, «повёрнутое на 180°». Нужно, чтобы игрок команды B видел поле
     * так же, как игрок команды A (см. {@link StateEncoder}).
     */
    public Action mirror() {
        switch (this) {
            case N: return S;
            case S: return N;
            case E: return W;
            case W: return E;
            default: return STAND;
        }
    }
}
