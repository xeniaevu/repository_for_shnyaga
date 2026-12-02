package soccer;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Рисует поле, ворота, игроков и мяч. Переход между шагами анимируется:
 * игроки плавно едут из старой клетки в новую, мяч — от старого владельца к новому.
 */
public final class FieldPanel extends JPanel {

    static final Color TEAM_A = new Color(0xE0, 0x4B, 0x3A);
    static final Color TEAM_B = new Color(0x2F, 0x6F, 0xD6);
    private static final Color GRASS_1 = new Color(0x3C, 0x8D, 0x40);
    private static final Color GRASS_2 = new Color(0x36, 0x82, 0x3A);
    private static final Color LINES = new Color(255, 255, 255, 170);

    private SoccerGame game;
    private double[] fromR, fromC, toR, toC;
    private int fromBall, toBall;
    private long animStart;
    private int animMs = 1;
    private String banner;
    private Color bannerColor = Color.WHITE;

    public FieldPanel() {
        setPreferredSize(new Dimension(640, 440));
        setBackground(new Color(0x1E, 0x24, 0x2B));
        // ~60 кадров в секунду, пока идёт анимация
        new Timer(16, e -> {
            if (System.currentTimeMillis() - animStart <= animMs + 20) repaint();
        }).start();
    }

    /** Новая игра на поле: показать текущую расстановку без анимации. */
    public void setGame(SoccerGame g) {
        this.game = g;
        int n = g.players;
        fromR = new double[n]; fromC = new double[n];
        toR = new double[n]; toC = new double[n];
        snap();
    }

    /** Мгновенно показать текущее состояние игры. */
    public void snap() {
        for (int p = 0; p < game.players; p++) {
            fromR[p] = toR[p] = game.row(p);
            fromC[p] = toC[p] = game.col(p);
        }
        fromBall = toBall = game.ballOwner();
        animMs = 1;
        animStart = 0;
        banner = null;
        repaint();
    }

    /** Запомнить позиции ДО шага. */
    public void beginStep() {
        for (int p = 0; p < game.players; p++) {
            fromR[p] = toR[p];
            fromC[p] = toC[p];
        }
        fromBall = toBall;
    }

    /**
     * Позиции ПОСЛЕ шага; анимация длится durationMs.
     *
     * @param goalPlayer игрок, занёсший мяч в ворота (или −1)
     * @param goalCol    столбец ворот (−1 или width), куда «въезжает» этот игрок
     */
    public void endStep(int durationMs, int goalPlayer, int goalCol) {
        for (int p = 0; p < game.players; p++) {
            toR[p] = game.row(p);
            toC[p] = game.col(p);
        }
        if (goalPlayer >= 0) toC[goalPlayer] = goalCol;
        toBall = game.ballOwner();
        animMs = Math.max(1, durationMs);
        animStart = System.currentTimeMillis();
        repaint();
    }

    public void setBanner(String text, Color color) {
        banner = text;
        bannerColor = color;
        repaint();
    }

    private double progress() {
        double t = (System.currentTimeMillis() - animStart) / (double) animMs;
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);   // плавный старт и остановка
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        if (game == null) return;
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int cols = game.width + 2;              // + по столбцу ворот слева и справа
        int rows = game.height;
        int cell = Math.min((getWidth() - 20) / cols, (getHeight() - 20) / rows);
        int ox = (getWidth() - cell * cols) / 2 + cell;   // левый верхний угол поля
        int oy = (getHeight() - cell * rows) / 2;

        // трава полосами
        for (int c = 0; c < game.width; c++) {
            g.setColor(c % 2 == 0 ? GRASS_1 : GRASS_2);
            g.fillRect(ox + c * cell, oy, cell, rows * cell);
        }
        // ворота
        int gr = game.height / 2 - 1;
        drawGoal(g, ox - cell, oy + gr * cell, cell, TEAM_A, "A");
        drawGoal(g, ox + game.width * cell, oy + gr * cell, cell, TEAM_B, "B");

        // сетка
        g.setColor(new Color(255, 255, 255, 45));
        for (int c = 1; c < game.width; c++) g.drawLine(ox + c * cell, oy, ox + c * cell, oy + rows * cell);
        for (int r = 1; r < rows; r++) g.drawLine(ox, oy + r * cell, ox + game.width * cell, oy + r * cell);
        // разметка
        g.setColor(LINES);
        g.setStroke(new BasicStroke(3f));
        g.drawRect(ox, oy, game.width * cell, rows * cell);
        g.setStroke(new BasicStroke(2f));
        int cx = ox + game.width * cell / 2;
        g.drawLine(cx, oy, cx, oy + rows * cell);
        g.drawOval(cx - cell / 2, oy + rows * cell / 2 - cell / 2, cell, cell);

        double t = progress();
        int rad = (int) (cell * 0.34);

        // игроки
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(12, cell / 3));
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        for (int p = 0; p < game.players; p++) {
            double r = fromR[p] + (toR[p] - fromR[p]) * t;
            double c = fromC[p] + (toC[p] - fromC[p]) * t;
            int px = (int) (ox + (c + 0.5) * cell);
            int py = (int) (oy + (r + 0.5) * cell);
            g.setColor(new Color(0, 0, 0, 70));
            g.fillOval(px - rad + 3, py - rad + 5, 2 * rad, 2 * rad);
            g.setColor(game.team(p) == SoccerGame.TEAM_A ? TEAM_A : TEAM_B);
            g.fillOval(px - rad, py - rad, 2 * rad, 2 * rad);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2f));
            g.drawOval(px - rad, py - rad, 2 * rad, 2 * rad);
            String name = game.playerName(p).toUpperCase();
            g.drawString(name, px - fm.stringWidth(name) / 2, py + fm.getAscent() / 2 - 2);
        }

        // мяч: от старого владельца к новому
        double br0 = fromR[fromBall], bc0 = fromC[fromBall];
        double br1 = toR[toBall], bc1 = toC[toBall];
        double br = br0 + (br1 - br0) * t;
        double bc = bc0 + (bc1 - bc0) * t;
        int bx = (int) (ox + (bc + 0.5) * cell + rad * 0.75);
        int by = (int) (oy + (br + 0.5) * cell + rad * 0.75);
        int ballR = Math.max(5, cell / 9);
        g.setColor(Color.WHITE);
        g.fillOval(bx - ballR, by - ballR, 2 * ballR, 2 * ballR);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1.5f));
        g.drawOval(bx - ballR, by - ballR, 2 * ballR, 2 * ballR);
        g.fillOval(bx - ballR / 3, by - ballR / 3, ballR * 2 / 3, ballR * 2 / 3);

        // надпись «ГОЛ!» / «Ничья»
        if (banner != null && t >= 0.6) {
            Font bf = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(24, cell * 2 / 3));
            g.setFont(bf);
            FontMetrics bm = g.getFontMetrics();
            int w = bm.stringWidth(banner) + 40;
            int h = bm.getHeight() + 16;
            int x = (getWidth() - w) / 2;
            int y = (getHeight() - h) / 2;
            g.setColor(new Color(0, 0, 0, 170));
            g.fillRoundRect(x, y, w, h, 20, 20);
            g.setColor(bannerColor);
            g.drawString(banner, x + 20, y + 8 + bm.getAscent());
        }
    }

    private void drawGoal(Graphics2D g, int x, int y, int cell, Color team, String label) {
        g.setColor(new Color(team.getRed(), team.getGreen(), team.getBlue(), 80));
        g.fillRect(x, y, cell, 2 * cell);
        g.setColor(new Color(255, 255, 255, 90));
        g.setStroke(new BasicStroke(1f));
        for (int i = 1; i < 6; i++) {   // сетка ворот
            g.drawLine(x + i * cell / 6, y, x + i * cell / 6, y + 2 * cell);
            g.drawLine(x, y + i * 2 * cell / 6, x + cell, y + i * 2 * cell / 6);
        }
        g.setColor(team.brighter());
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(11, cell / 6)));
        FontMetrics fm = g.getFontMetrics();
        String s = "забивает " + label;
        g.drawString(s, x + (cell - fm.stringWidth(s)) / 2, y - 6);
    }
}
