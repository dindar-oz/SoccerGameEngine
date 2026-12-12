package soccer.internal;

import live.util.Vector2D;
import soccer.api.GameView;
import soccer.api.PlayerView;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import static soccer.api.GameRules.*;

/**
 * Draws a {@link Match} in a Swing window. The simulation runs at a fixed
 * {@link soccer.api.GameRules#TICKS_PER_SECOND} whatever the frame rate, so a match plays the same
 * on every machine. The picture is scaled to fit the window.
 * <p>
 * Keys: SPACE pause, V debug drawings, M sound on/off, 1-4 speed (1x, 2x, 4x, 8x).
 * With a {@link HumanTeam}: W A S D or arrows move, mouse buttons pass / shoot at the cursor,
 * Q switches player. Without one, no mouse or movement input is read at all.
 * <p>
 * After a goal and at half time the window holds play for a moment (a banner, the crowd or the
 * whistle), then the referee whistles for the kick-off. This only delays the simulation, so the
 * match itself is the same as without a window.
 */
@SuppressWarnings("serial") // Swing components are never serialized here
public final class SoccerApp extends JPanel {

    /** Size of the drawing in logical pixels: the pitch plus a frame around it. */
    public static final int FRAME_WIDTH = 40;
    public static final int VIEW_WIDTH = (int) PITCH_WIDTH + 2 * FRAME_WIDTH;
    public static final int VIEW_HEIGHT = (int) PITCH_HEIGHT + 2 * FRAME_WIDTH;

    private static final double MS_PER_TICK = 1000.0 / TICKS_PER_SECOND;
    private static final int MAX_TICKS_PER_FRAME = 16;
    private static final int END_SCREEN_MS = 3000;
    private static final double GOAL_HOLD_MS = 2500;
    private static final double HALF_TIME_HOLD_MS = 3000;
    /** Kick sounds only up to this speed-up; faster, they would rattle. */
    private static final int MAX_SPEED_WITH_KICK_SOUNDS = 2;

    /** Colour of team A and team B; a team keeps its colour when the sides swap. */
    private static final Color[] TEAM_COLORS = {Color.RED, new Color(60, 120, 255)};
    private static final Color BACKGROUND = Color.BLACK;
    private static final Color FRAME_COLOR = Color.ORANGE;
    private static final Color MEASURE_LINE_COLOR = Color.LIGHT_GRAY;
    private static final Color STAMINA_COLOR = Color.YELLOW;
    private static final Color FATIGUE_COLOR = Color.RED;
    private static final Color PLAIN_PITCH = new Color(40, 120, 40);
    private static final double MEASURE_LINE_LENGTH = 3;
    private static final double GOAL_MARGIN = 2;

    private static final Font LABEL_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 11);
    private static final Font PLAYER_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 10);
    private static final Font DEBUG_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 11);
    private static final Font HEADER_FONT = new Font(Font.MONOSPACED, Font.BOLD, 15);
    private static final Font BANNER_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 56);
    private static final Color BANNER_BACKGROUND = new Color(0, 0, 0, 150);

    private static final Stroke THIN = new BasicStroke(1f);
    private static final Stroke PITCH_LINE = new BasicStroke(3f);
    private static final Stroke GOAL_LINE = new BasicStroke(8f);
    private static final Stroke HUMAN_RING = new BasicStroke(2f);
    private static final Stroke AIM_LINE = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
            1f, new float[]{6f, 5f}, 0f);

    private final Match match;
    private final BufferedImage grass;
    private final SoundEffects sounds;
    /** The person's input if one of the teams is a HumanTeam, otherwise null. */
    private final HumanInput input;
    private final Timer timer;
    private final CountDownLatch closed = new CountDownLatch(1);

    private long lastFrameNanos;
    private double accumulatedMs;
    private int speed = 1;
    private boolean paused;
    private boolean showDebug = true;
    private int endScreenMs;
    /** Time (ms of match time) play is held after a goal or at half time; then the kick-off whistle. */
    private double holdMs;
    private String banner;
    private Color bannerColor = Color.WHITE;
    private JFrame frame;

    private SoccerApp(Match match) {
        this.match = match;
        this.grass = loadImage("res/grass2.jpg");
        this.sounds = new SoundEffects("res/sounds");
        match.setListener(new MatchListener() {
            @Override
            public void kick(double ballSpeed) {
                if (speed <= MAX_SPEED_WITH_KICK_SOUNDS)
                    sounds.kick(ballSpeed);
            }

            @Override
            public void goal(int side) {
                sounds.goal();
                hold(GOAL_HOLD_MS, "GOAL!  " + match.getWorld().getTeamName(side), TEAM_COLORS[match.teamOnSide(side)]);
            }

            @Override
            public void halfTime() {
                sounds.halfTimeWhistle();
                hold(HALF_TIME_HOLD_MS, "HALF TIME", Color.WHITE);
            }

            @Override
            public void fullTime() {
                sounds.fullTimeWhistle();
            }
        });
        this.input = attachHuman(match);
        setBackground(BACKGROUND);
        setPreferredSize(initialSize());
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                onKey(e.getKeyCode());
                if (input != null)
                    onMoveKey(e.getKeyCode(), true);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                if (input != null)
                    onMoveKey(e.getKeyCode(), false);
            }
        });
        if (input != null)
            listenToMouse();
        timer = new Timer(1000 / TICKS_PER_SECOND, e -> onFrame());
        timer.setCoalesce(true);
    }

    /** Opens the window and plays the match; returns when it is over or the window is closed. */
    public static void run(Match match) throws InterruptedException, InvocationTargetException {
        SoccerApp[] app = new SoccerApp[1];
        SwingUtilities.invokeAndWait(() -> {
            app[0] = new SoccerApp(match);
            app[0].open();
        });
        app[0].closed.await();
        match.abort();
    }

    private void open() {
        frame = new JFrame("Soccer");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                timer.stop();
                sounds.close();
                match.abort();
                closed.countDown();
            }
        });
        frame.add(this);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        requestFocusInWindow();
        lastFrameNanos = System.nanoTime();
        timer.start();
        sounds.whistle(); // kick-off
    }

    /** Lets the person play if one team is a HumanTeam (a Match never has two). */
    private static HumanInput attachHuman(Match match) {
        for (int team = 0; team < 2; team++) {
            if (match.getTeam(team) instanceof HumanTeam human) {
                HumanInput in = new HumanInput();
                human.attach(in);
                return in;
            }
        }
        return null;
    }

    private void onMoveKey(int key, boolean down) {
        switch (key) {
            case KeyEvent.VK_W, KeyEvent.VK_UP -> input.up = down;
            case KeyEvent.VK_S, KeyEvent.VK_DOWN -> input.down = down;
            case KeyEvent.VK_A, KeyEvent.VK_LEFT -> input.left = down;
            case KeyEvent.VK_D, KeyEvent.VK_RIGHT -> input.right = down;
            case KeyEvent.VK_Q -> {
                if (down)
                    input.requestSwitch();
            }
            default -> {
            }
        }
    }

    private void listenToMouse() {
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                input.aim = toPitch(e.getX(), e.getY());
                if (e.getButton() == MouseEvent.BUTTON1)
                    input.pass = true;
                else if (e.getButton() == MouseEvent.BUTTON3)
                    input.shoot = true;
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1)
                    input.pass = false;
                else if (e.getButton() == MouseEvent.BUTTON3)
                    input.shoot = false;
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                input.aim = toPitch(e.getX(), e.getY());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                input.aim = toPitch(e.getX(), e.getY());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                input.aim = null;
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                input.releaseAll(); // keys released in another window never reach us
            }
        });
    }

    /** Window pixel to pitch coordinates (the inverse of the drawing transform). */
    private Vector2D toPitch(int px, int py) {
        double scale = Math.min(getWidth() / (double) VIEW_WIDTH, getHeight() / (double) VIEW_HEIGHT);
        double vx = (px - (getWidth() - VIEW_WIDTH * scale) / 2) / scale;
        double vy = (py - (getHeight() - VIEW_HEIGHT * scale) / 2) / scale;
        return new Vector2D(vx - FRAME_WIDTH, FRAME_WIDTH + PITCH_HEIGHT - vy);
    }

    private void hold(double ms, String text, Color color) {
        holdMs = ms;
        banner = text;
        bannerColor = color;
    }

    /** The full drawing size, shrunk if needed so the window fits on the screen (e.g. with display scaling). */
    private static Dimension initialSize() {
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        double scale = Math.min(1.0, Math.min((screen.width - 40) / (double) VIEW_WIDTH,
                (screen.height - 60) / (double) VIEW_HEIGHT));
        return new Dimension((int) (VIEW_WIDTH * scale), (int) (VIEW_HEIGHT * scale));
    }

    private static BufferedImage loadImage(String path) {
        try {
            return ImageIO.read(new File(path));
        } catch (IOException e) {
            System.out.println("Could not load " + path + "; drawing a plain pitch instead.");
            return null;
        }
    }

    private void onKey(int key) {
        if (key == KeyEvent.VK_SPACE) {
            paused = !paused;
            sounds.setPaused(paused);
        } else if (key == KeyEvent.VK_M)
            sounds.setMuted(!sounds.isMuted());
        else if (key == KeyEvent.VK_V)
            showDebug = !showDebug;
        else if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_4)
            speed = 1 << (key - KeyEvent.VK_1);
    }

    /** Called by the Swing timer on the event thread, about 60 times per second. */
    private void onFrame() {
        long now = System.nanoTime();
        double deltaMs = (now - lastFrameNanos) / 1e6;
        lastFrameNanos = now;

        if (match.isFinished()) {
            endScreenMs += (int) deltaMs;
            if (endScreenMs > END_SCREEN_MS) {
                frame.dispose();
                return;
            }
        } else if (!paused && holdMs > 0) {
            holdMs -= deltaMs * speed;
            if (holdMs <= 0) {
                banner = null;
                sounds.whistle(); // kick-off
            }
        } else if (!paused) {
            accumulatedMs += deltaMs * speed;
            int ticks = 0;
            while (accumulatedMs >= MS_PER_TICK && !match.isFinished() && holdMs <= 0) {
                match.step();
                accumulatedMs -= MS_PER_TICK;
                if (++ticks == MAX_TICKS_PER_FRAME) {
                    accumulatedMs = 0; // too slow to keep up: drop the backlog instead of spiralling
                    break;
                }
            }
            if (holdMs > 0)
                accumulatedMs = 0; // a goal or half time: play is held, start afresh afterwards
        }
        repaint();
    }

    // ------------------------------------------------------------------ drawing

    /** Pitch x to logical view x. */
    private static double sx(double x) {
        return FRAME_WIDTH + x;
    }

    /** Pitch y (upwards) to logical view y (downwards). */
    private static double sy(double y) {
        return FRAME_WIDTH + PITCH_HEIGHT - y;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            // Scale the logical view to fit the panel, keeping its aspect ratio, and centre it.
            double scale = Math.min(getWidth() / (double) VIEW_WIDTH, getHeight() / (double) VIEW_HEIGHT);
            g.translate((getWidth() - VIEW_WIDTH * scale) / 2, (getHeight() - VIEW_HEIGHT * scale) / 2);
            g.scale(scale, scale);

            SoccerWorld world = match.getWorld();
            GameView view = world.snapshot();

            drawMeasureLines(g);
            drawPitch(g);
            drawEntities(g, view);
            if (input != null)
                drawHuman(g, view);
            if (showDebug && match.getConfig().debugDraw)
                drawDebug(g, world);
            drawScoreBoard(g, world);
            if (banner != null && !match.isFinished())
                drawBanner(g);
        } finally {
            g.dispose();
        }
    }

    private void drawPitch(Graphics2D g) {
        Rectangle2D pitch = new Rectangle2D.Double(sx(0), sy(PITCH_HEIGHT), PITCH_WIDTH, PITCH_HEIGHT);
        if (grass != null) {
            AffineTransform t = new AffineTransform();
            t.translate(pitch.getX(), pitch.getY());
            t.scale(PITCH_WIDTH / grass.getWidth(), PITCH_HEIGHT / grass.getHeight());
            g.drawImage(grass, t, null);
        } else {
            g.setColor(PLAIN_PITCH);
            g.fill(pitch);
        }

        double w = PITCH_WIDTH, h = PITCH_HEIGHT, r = CENTER_CIRCLE_RADIUS;
        g.setColor(Color.WHITE);
        g.setStroke(PITCH_LINE);
        g.draw(pitch);
        g.draw(new Line2D.Double(sx(w / 2), sy(0), sx(w / 2), sy(h)));
        g.draw(new Ellipse2D.Double(sx(w / 2) - r, sy(h / 2) - r, 2 * r, 2 * r));
        drawBox(g, 0, PENALTY_AREA_DEPTH, PENALTY_AREA_WIDTH);
        drawBox(g, w - PENALTY_AREA_DEPTH, PENALTY_AREA_DEPTH, PENALTY_AREA_WIDTH);
        drawBox(g, 0, GOAL_AREA_DEPTH, GOAL_AREA_WIDTH);
        drawBox(g, w - GOAL_AREA_DEPTH, GOAL_AREA_DEPTH, GOAL_AREA_WIDTH);
        g.fill(new Ellipse2D.Double(sx(w / 2) - 5, sy(h / 2) - 5, 10, 10));

        // Each goal in the colour of the team defending it.
        g.setStroke(GOAL_LINE);
        double top = sy((h + GOAL_WIDTH) / 2) - GOAL_MARGIN;
        double bottom = sy((h - GOAL_WIDTH) / 2) + GOAL_MARGIN;
        g.setColor(TEAM_COLORS[match.teamOnSide(0)]);
        g.draw(new Line2D.Double(sx(0), top, sx(0), bottom));
        g.setColor(TEAM_COLORS[match.teamOnSide(1)]);
        g.draw(new Line2D.Double(sx(w), top, sx(w), bottom));
        g.setStroke(THIN);
    }

    private void drawBox(Graphics2D g, double x, double depth, double width) {
        g.draw(new Rectangle2D.Double(sx(x), sy((PITCH_HEIGHT + width) / 2), depth, width));
    }

    private void drawMeasureLines(Graphics2D g) {
        g.setColor(MEASURE_LINE_COLOR);
        g.setStroke(THIN);
        g.setFont(LABEL_FONT);
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < PITCH_WIDTH; i += 50) {
            String label = "" + i;
            g.draw(new Line2D.Double(sx(i), sy(0) - MEASURE_LINE_LENGTH, sx(i), sy(0) + MEASURE_LINE_LENGTH));
            drawString(g, label, sx(i) - fm.stringWidth(label) / 2.0, sy(0) + 2 * MEASURE_LINE_LENGTH + fm.getAscent());
            if (i < PITCH_HEIGHT) {
                g.draw(new Line2D.Double(sx(0) - MEASURE_LINE_LENGTH, sy(i), sx(0) + MEASURE_LINE_LENGTH, sy(i)));
                drawString(g, label, sx(0) - fm.stringWidth(label) - 2 * MEASURE_LINE_LENGTH,
                        sy(i) + (fm.getAscent() - fm.getDescent()) / 2.0);
            }
        }
    }

    private void drawEntities(Graphics2D g, GameView view) {
        for (int side = 0; side < 2; side++) {
            Color color = TEAM_COLORS[match.teamOnSide(side)];
            for (int i = 0; i < view.getPlayerCount(side); i++)
                drawPlayer(g, view.getPlayer(side, i), color);
        }
        Vector2D ball = view.getBallPosition();
        double r = BALL_RADIUS;
        g.setColor(Color.BLACK);
        g.fill(new Ellipse2D.Double(sx(ball.x()) - r, sy(ball.y()) - r, 2 * r, 2 * r));
    }

    private void drawPlayer(Graphics2D g, PlayerView p, Color color) {
        double r = PLAYER_RADIUS;
        double x = sx(p.getPosition().x()), y = sy(p.getPosition().y());
        g.setColor(color);
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        g.setColor(Color.BLACK);
        g.setStroke(THIN);
        g.draw(new Line2D.Double(x, y, x + r * Math.cos(p.getOrientation()), y - r * Math.sin(p.getOrientation())));

        g.setFont(PLAYER_FONT);
        String label = "" + p.getIndex();
        drawString(g, label, x - g.getFontMetrics().stringWidth(label) / 2.0, y + r + g.getFontMetrics().getAscent());

        g.setColor(p.isFatigued() || p.getStamina() < FATIGUE_STAMINA ? FATIGUE_COLOR : STAMINA_COLOR);
        g.fill(new Rectangle2D.Double(x - r, y - r - 7, 2 * r * p.getStamina() / MAX_STAMINA, 4));
    }

    private void drawDebug(Graphics2D g, SoccerWorld world) {
        g.setStroke(THIN);
        g.setFont(DEBUG_FONT);
        for (int side = 0; side < 2; side++) {
            List<DebugShape> shapes = world.getDebugShapes(side);
            for (DebugShape s : shapes) {
                g.setColor(s.color);
                switch (s.kind) {
                    case LINE:
                        g.draw(new Line2D.Double(sx(s.a.x()), sy(s.a.y()), sx(s.b.x()), sy(s.b.y())));
                        break;
                    case CIRCLE:
                        double r = s.radius;
                        g.draw(new Ellipse2D.Double(sx(s.a.x()) - r, sy(s.a.y()) - r, 2 * r, 2 * r));
                        break;
                    case TEXT:
                        drawString(g, s.text, sx(s.a.x()), sy(s.a.y()));
                        break;
                }
            }
        }
    }

    private void drawScoreBoard(Graphics2D g, SoccerWorld world) {
        int remaining = Math.max(0, match.getConfig().halfDurationTicks - world.getTick()) / TICKS_PER_SECOND;
        String clock = String.format("%02d:%02d", remaining / 60, remaining % 60);
        String status = match.isFinished() ? "FULL TIME" : "Half " + world.getHalf() + "  " + clock;
        if (paused)
            status += "  PAUSED";
        if (speed > 1)
            status += "  x" + speed;
        if (sounds.isMuted())
            status += "  MUTED";

        String left = world.getTeamName(0) + "  " + match.getScore(match.teamOnSide(0));
        String right = match.getScore(match.teamOnSide(1)) + "  " + world.getTeamName(1);

        g.setFont(HEADER_FONT);
        FontMetrics fm = g.getFontMetrics();
        double center = VIEW_WIDTH / 2.0;
        double y = (FRAME_WIDTH + fm.getAscent() - fm.getDescent()) / 2.0;
        g.setColor(TEAM_COLORS[match.teamOnSide(0)]);
        drawString(g, left, center - 20 - fm.stringWidth(left), y);
        g.setColor(Color.WHITE);
        drawString(g, "-", center - fm.stringWidth("-") / 2.0, y);
        g.setColor(TEAM_COLORS[match.teamOnSide(1)]);
        drawString(g, right, center + 20, y);

        g.setColor(FRAME_COLOR);
        drawString(g, status, FRAME_WIDTH, y);
        String help = "SPACE pause  V debug  M sound  1-4 speed";
        drawString(g, help, VIEW_WIDTH - FRAME_WIDTH - fm.stringWidth(help), y);
    }

    /** The controlled player's ring, the aim line while a mouse button is held, and the controls. */
    private void drawHuman(Graphics2D g, GameView view) {
        int side = input.controlledSide, index = input.controlledIndex;
        if (side >= 0 && index >= 0 && index < view.getPlayerCount(side)) {
            Vector2D p = view.getPlayer(side, index).getPosition();
            double r = PLAYER_RADIUS + 5;
            g.setColor(Color.YELLOW);
            g.setStroke(HUMAN_RING);
            g.draw(new Ellipse2D.Double(sx(p.x()) - r, sy(p.y()) - r, 2 * r, 2 * r));
        }
        Vector2D aim = input.aim;
        if (aim != null && input.kickHeld()) {
            Vector2D ball = view.getBallPosition();
            g.setColor(input.shoot ? Color.RED : Color.YELLOW);
            g.setStroke(AIM_LINE);
            g.draw(new Line2D.Double(sx(ball.x()), sy(ball.y()), sx(aim.x()), sy(aim.y())));
        }
        g.setStroke(THIN);
        g.setFont(LABEL_FONT);
        g.setColor(FRAME_COLOR);
        String help = "W A S D move   hold left button: pass to the cursor   hold right button: shoot   Q switch player";
        drawString(g, help, VIEW_WIDTH - FRAME_WIDTH - g.getFontMetrics().stringWidth(help), VIEW_HEIGHT - 4);
    }

    private void drawBanner(Graphics2D g) {
        g.setFont(BANNER_FONT);
        FontMetrics fm = g.getFontMetrics();
        double w = fm.stringWidth(banner) + 60, h = fm.getHeight() + 20;
        double cx = VIEW_WIDTH / 2.0, cy = VIEW_HEIGHT / 2.0;
        g.setColor(BANNER_BACKGROUND);
        g.fill(new java.awt.geom.RoundRectangle2D.Double(cx - w / 2, cy - h / 2, w, h, 20, 20));
        g.setColor(bannerColor);
        drawString(g, banner, cx - fm.stringWidth(banner) / 2.0, cy + (fm.getAscent() - fm.getDescent()) / 2.0);
    }

    private static void drawString(Graphics2D g, String text, double x, double y) {
        g.drawString(text, (float) x, (float) y);
    }
}
