package soccer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Окно программы.
 *
 * <ul>
 *   <li>Сверху — выбор поля и стратегий команд, кнопки «Играть», «Шаг», «Сброс»,
 *       скорость, кнопки тестов.</li>
 *   <li>В центре — поле с анимацией.</li>
 *   <li>Справа — счёт, последние ходы, вероятности ходов игрока a в текущей позиции
 *       и таблица результатов тестов.</li>
 * </ul>
 * При выборе поля MR и QR обучаются в фоне против случайного соперника
 * (как в консольном режиме); обученные стратегии запоминаются.
 */
public final class SoccerApp extends JFrame {

    private static final String MR = "MR (minimax-Q)";
    private static final String QR = "QR (Q-обучение)";
    private static final String RND = "Случайная";
    private static final String FIELD_2 = "5×4, 1 на 1";
    private static final String FIELD_4 = "7×6, 2 на 2";

    private final JComboBox<String> fieldBox = new JComboBox<>(new String[]{FIELD_2, FIELD_4});
    private final JComboBox<String> teamABox = new JComboBox<>(new String[]{MR, QR, RND});
    private final JComboBox<String> teamBBox = new JComboBox<>(new String[]{RND, MR, QR});
    private final JButton playBtn = new JButton("▶ Играть");
    private final JButton stepBtn = new JButton("Шаг");
    private final JButton resetBtn = new JButton("Сброс");
    private final JButton testBtn = new JButton("Тест 100 000 шагов");
    private final JButton fullBtn = new JButton("Все тесты из задания");
    private final JSlider speed = new JSlider(1, 20, 4);
    private final JCheckBox drawBox = new JCheckBox("ничья с вероятностью 0,1", false);

    private final FieldPanel field = new FieldPanel();
    private final JLabel scoreLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel infoLabel = new JLabel(" ");
    private final JLabel actionsLabel = new JLabel(" ");
    private final PolicyView policyView = new PolicyView();
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new String[]{"Поле", "A", "B", "Игры", "% побед A", "Ничьи"}, 0) {
        @Override
        public boolean isCellEditable(int r, int c) {
            return false;
        }
    };
    private final JProgressBar progressBar = new JProgressBar(0, 1000);
    private final JLabel statusLabel = new JLabel("Готово");

    private final Map<String, Experiment> experiments = new HashMap<>();
    private Experiment ex;
    private SoccerGame game;
    private Match match;
    private final Random rng = new Random();
    private final Timer timer;
    private boolean pendingReset;
    private boolean busy;
    private int goalsA, goalsB, draws, steps;

    public static void launch() {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // стандартный вид тоже подойдёт
            }
            new SoccerApp().setVisible(true);
        });
    }

    private SoccerApp() {
        super("Футбол: minimax-Q (MR) против Q-обучения (QR)");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        timer = new Timer(250, e -> tick());

        // ---- верхняя панель ----
        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        row1.add(new JLabel("Поле:"));
        row1.add(fieldBox);
        row1.add(Box.createHorizontalStrut(10));
        row1.add(colored("Команда A:", FieldPanel.TEAM_A));
        row1.add(teamABox);
        row1.add(colored("Команда B:", FieldPanel.TEAM_B));
        row1.add(teamBBox);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        row2.add(playBtn);
        row2.add(stepBtn);
        row2.add(resetBtn);
        row2.add(new JLabel("  Скорость:"));
        speed.setPreferredSize(new Dimension(140, speed.getPreferredSize().height));
        row2.add(speed);
        row2.add(drawBox);
        row2.add(Box.createHorizontalStrut(10));
        row2.add(testBtn);
        row2.add(fullBtn);

        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(row1);
        top.add(row2);

        // ---- правая панель ----
        scoreLabel.setFont(scoreLabel.getFont().deriveFont(Font.BOLD, 26f));
        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        right.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        right.setPreferredSize(new Dimension(380, 600));
        scoreLabel.setAlignmentX(LEFT_ALIGNMENT);
        infoLabel.setAlignmentX(LEFT_ALIGNMENT);
        actionsLabel.setAlignmentX(LEFT_ALIGNMENT);
        policyView.setAlignmentX(LEFT_ALIGNMENT);
        right.add(section("Счёт", scoreLabel));
        right.add(infoLabel);
        right.add(Box.createVerticalStrut(6));
        right.add(section("Ходы на последнем шаге", actionsLabel));
        right.add(Box.createVerticalStrut(6));
        right.add(section("Как игрок a выбирает ход сейчас", policyView));
        right.add(Box.createVerticalStrut(6));
        JTable table = new JTable(tableModel);
        table.setFillsViewportHeight(true);
        JScrollPane sp = new JScrollPane(table);
        sp.setPreferredSize(new Dimension(360, 200));
        right.add(section("Результаты тестов (100 000 шагов, ничья 0,1)", sp));

        // ---- нижняя строка ----
        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        bottom.add(statusLabel, BorderLayout.CENTER);
        progressBar.setPreferredSize(new Dimension(260, 16));
        bottom.add(progressBar, BorderLayout.EAST);

        getContentPane().setLayout(new BorderLayout());
        add(top, BorderLayout.NORTH);
        add(field, BorderLayout.CENTER);
        add(right, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        // ---- действия ----
        fieldBox.addActionListener(e -> selectField());
        teamABox.addActionListener(e -> newMatch());
        teamBBox.addActionListener(e -> newMatch());
        playBtn.addActionListener(e -> togglePlay());
        stepBtn.addActionListener(e -> {
            stopPlay();
            tick();
        });
        resetBtn.addActionListener(e -> newMatch());
        speed.addChangeListener(e -> timer.setDelay(1000 / speed.getValue()));
        timer.setDelay(1000 / speed.getValue());
        testBtn.addActionListener(e -> runTests(false));
        fullBtn.addActionListener(e -> runTests(true));

        setSize(1180, 720);
        setLocationRelativeTo(null);
        selectField();
    }

    // ====================== поле и обучение ======================

    private void selectField() {
        stopPlay();
        String key = (String) fieldBox.getSelectedItem();
        Experiment e = experiments.get(key);
        if (e == null) {
            e = FIELD_2.equals(key)
                    ? new Experiment(5, 4, 2, 1_000_000, 42)
                    : new Experiment(7, 6, 4, 5_000_000, 1042);
            experiments.put(key, e);
        }
        ex = e;
        if (ex.mr == null) {
            trainInBackground();
        } else {
            newMatch();
        }
    }

    private void trainInBackground() {
        setBusy(true);
        Experiment target = ex;
        // пока идёт обучение, показываем поле со случайными игроками в покое
        game = target.newGame(rng);
        field.setGame(game);
        policyView.clear();
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                target.progress = (phase, f) -> SwingUtilities.invokeLater(() -> {
                    statusLabel.setText(phase + ": " + Math.round(f * 100) + "%  ("
                            + String.format("%,d", target.trainSteps) + " шагов против случайного)");
                    progressBar.setValue((int) (f * 1000));
                });
                target.train();
                target.progress = null;
                return null;
            }

            @Override
            protected void done() {
                setBusy(false);
                progressBar.setValue(1000);
                statusLabel.setText("Обучение завершено: MR и QR готовы. Нажмите «Играть».");
                if (target == ex) newMatch();
            }
        }.execute();
    }

    private Agent agentFor(String name) {
        if (MR.equals(name)) return ex.mr;
        if (QR.equals(name)) return ex.qr;
        return new RandomAgent();
    }

    private String shortName(String name) {
        return MR.equals(name) ? "MR" : QR.equals(name) ? "QR" : "Случайный";
    }

    private void newMatch() {
        if (busy || ex == null || ex.mr == null) return;
        stopPlay();
        game = ex.newGame(rng);
        match = new Match(game, agentFor((String) teamABox.getSelectedItem()),
                agentFor((String) teamBBox.getSelectedItem()), rng);
        match.autoReset = false;
        pendingReset = false;
        goalsA = goalsB = draws = steps = 0;
        field.setGame(game);
        actionsLabel.setText(" ");
        updateInfo();
    }

    // ====================== игра ======================

    private void togglePlay() {
        if (timer.isRunning()) stopPlay();
        else if (match != null) {
            timer.start();
            playBtn.setText("❚❚ Пауза");
        }
    }

    private void stopPlay() {
        timer.stop();
        playBtn.setText("▶ Играть");
    }

    private void tick() {
        if (match == null || busy) return;
        int anim = (int) (timer.getDelay() * 0.8);

        if (pendingReset) {
            // после гола/ничьей — новая партия из начальной расстановки
            game.reset();
            pendingReset = false;
            field.snap();
            updateInfo();
            return;
        }

        field.beginStep();
        int scorer = match.step(-1);
        steps++;

        StringBuilder acts = new StringBuilder("<html>");
        for (int p = 0; p < game.players; p++) {
            Color c = game.team(p) == SoccerGame.TEAM_A ? FieldPanel.TEAM_A : FieldPanel.TEAM_B;
            acts.append(String.format("<b><font color='#%06x'>%s</font></b>: %s &nbsp;&nbsp;",
                    c.getRGB() & 0xFFFFFF, game.playerName(p), match.lastAction(p).ru));
        }
        actionsLabel.setText(acts.append("</html>").toString());

        if (scorer != SoccerGame.NO_GOAL) {
            int who = game.lastGoalPlayer();
            field.endStep(anim, who, scorer == SoccerGame.TEAM_A ? -1 : game.width);
            if (scorer == SoccerGame.TEAM_A) goalsA++; else goalsB++;
            boolean own = game.team(who) != scorer;
            field.setBanner(own ? "Автогол! Очко " + (scorer == 0 ? "A" : "B")
                            : "ГОЛ! Забила команда " + (scorer == 0 ? "A" : "B"),
                    scorer == 0 ? FieldPanel.TEAM_A.brighter() : FieldPanel.TEAM_B.brighter());
            pendingReset = true;
        } else {
            field.endStep(anim, -1, 0);
            if (drawBox.isSelected() && rng.nextDouble() < Experiment.DRAW_PROB) {
                draws++;
                field.setBanner("Ничья", Color.LIGHT_GRAY);
                pendingReset = true;
            }
        }
        updateInfo();
    }

    private void updateInfo() {
        scoreLabel.setText(String.format("<html><font color='#%06x'>A %d</font> : <font color='#%06x'>%d B</font></html>",
                FieldPanel.TEAM_A.getRGB() & 0xFFFFFF, goalsA, FieldPanel.TEAM_B.getRGB() & 0xFFFFFF, goalsB));
        infoLabel.setText(String.format("Шагов: %d    ничьих: %d    A: %s, B: %s",
                steps, draws, shortName((String) teamABox.getSelectedItem()),
                shortName((String) teamBBox.getSelectedItem())));
        updatePolicy();
    }

    /** Вероятности действий игрока a (команда A) в текущей позиции. */
    private void updatePolicy() {
        if (pendingReset || ex == null || ex.mr == null) {
            policyView.clear();
            return;
        }
        int s = new StateEncoder(game).encode(0);
        String a = (String) teamABox.getSelectedItem();
        double[] probs = new double[Action.COUNT];
        String note;
        if (MR.equals(a)) {
            probs = ex.mr.policy(s);
            note = "MR: смешанная стратегия, решение матричной игры";
        } else if (QR.equals(a)) {
            probs[ex.qr.chooseAction(s, false, rng).ordinal()] = 1.0;
            note = "QR: всегда одно лучшее действие";
        } else {
            java.util.Arrays.fill(probs, 1.0 / Action.COUNT);
            note = "Случайный: всё по 1/5";
        }
        policyView.show(probs, note);
    }

    // ====================== тесты ======================

    private void runTests(boolean full) {
        if (busy || ex == null || ex.mr == null) return;
        stopPlay();
        setBusy(true);
        Experiment target = ex;
        String fieldName = target.width + "×" + target.height;
        String aName = (String) teamABox.getSelectedItem();
        String bName = (String) teamBBox.getSelectedItem();
        statusLabel.setText("Идёт тест...");
        progressBar.setIndeterminate(true);

        new SwingWorker<Void, Object[]>() {
            @Override
            protected Void doInBackground() {
                RandomAgent r = new RandomAgent();
                Agent[][] pairs = full
                        ? new Agent[][]{{target.mr, r}, {target.qr, r}, {r, r}, {target.mr, target.qr}, {target.qr, target.mr}}
                        : new Agent[][]{{agentFor(aName), agentFor(bName)}};
                long seed = System.nanoTime();
                for (Agent[] pair : pairs) {
                    Experiment.Result res = target.evaluate(pair[0], pair[1], seed++);
                    publish(new Object[]{fieldName, res.teamA, res.teamB, res.games(),
                            String.format("%.1f", res.winPercent()), res.draws});
                }
                return null;
            }

            @Override
            protected void process(java.util.List<Object[]> rows) {
                for (Object[] row : rows) tableModel.addRow(row);
            }

            @Override
            protected void done() {
                progressBar.setIndeterminate(false);
                setBusy(false);
                statusLabel.setText("Тест завершён. «Игры» — партии, закончившиеся голом.");
            }
        }.execute();
    }

    private void setBusy(boolean b) {
        busy = b;
        for (JComponent c : new JComponent[]{fieldBox, teamABox, teamBBox, playBtn, stepBtn, resetBtn, testBtn, fullBtn}) {
            c.setEnabled(!b);
        }
    }

    // ====================== мелочи оформления ======================

    private static JLabel colored(String text, Color c) {
        JLabel l = new JLabel(text);
        l.setForeground(c.darker());
        l.setFont(l.getFont().deriveFont(Font.BOLD));
        return l;
    }

    private static JPanel section(String title, JComponent content) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder(title));
        p.add(content, BorderLayout.CENTER);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height + 400));
        return p;
    }

    /** Столбики вероятностей пяти действий. */
    private static final class PolicyView extends JComponent {
        private double[] probs;
        private String note = "";

        PolicyView() {
            setPreferredSize(new Dimension(340, 150));
        }

        void show(double[] p, String n) {
            probs = p;
            note = n;
            repaint();
        }

        void clear() {
            probs = null;
            note = "";
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (probs == null) {
                g.setColor(Color.GRAY);
                g.drawString("—", 10, 20);
                return;
            }
            String[] labels = {"↑ С", "↓ Ю", "→ В", "← З", "• Стоять"};
            FontMetrics fm = g.getFontMetrics();
            int labelW = 80;
            int barMax = getWidth() - labelW - 60;
            int rowH = 22;
            for (int a = 0; a < Action.COUNT; a++) {
                int y = 6 + a * rowH;
                g.setColor(getForeground());
                g.drawString(labels[a], 8, y + fm.getAscent());
                int w = (int) Math.round(probs[a] * barMax);
                g.setColor(new Color(0xE0, 0x4B, 0x3A, 60));
                g.fillRoundRect(labelW, y, barMax, rowH - 6, 6, 6);
                g.setColor(FieldPanel.TEAM_A);
                if (w > 0) g.fillRoundRect(labelW, y, w, rowH - 6, 6, 6);
                g.setColor(getForeground());
                g.drawString(String.format("%.2f", probs[a]), labelW + barMax + 6, y + fm.getAscent());
            }
            g.setColor(Color.GRAY);
            g.drawString(note, 8, 6 + Action.COUNT * rowH + fm.getAscent());
        }
    }
}
