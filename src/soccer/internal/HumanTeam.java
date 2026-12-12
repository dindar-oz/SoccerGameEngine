package soccer.internal;

import live.movement.behavior.KinematicBehavior;
import live.movement.behavior.MovementBehavior;
import live.movement.behavior.steering.Pursue;
import live.movement.core.KinematicSteeringOutput;
import live.util.Vector2D;
import soccer.api.DebugGraphics;
import soccer.api.GameView;
import soccer.api.Kick;
import soccer.api.PlayerAI;
import soccer.api.PlayerView;
import soccer.api.TeamFactory;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Locale;

import static soccer.api.GameRules.*;

/**
 * A team in which a person controls one player and another team's AI controls the rest, for
 * example {@code new HumanTeam(new TacticalTeam())}, or {@code human:tactical} on the command line.
 * <ul>
 *   <li>While the team has the ball (one of its players is nearer to it than every opponent),
 *       the person controls the teammate nearest to the ball, switching automatically.
 *       Otherwise the person keeps the selected player; Q switches to the teammate nearest to the
 *       ball (press again for the next nearest).</li>
 *   <li>W A S D or the arrow keys move. Hold the left mouse button to pass to the cursor (the ball
 *       stops near it), the right one to shoot towards the cursor at full power. While a button is
 *       held the player runs onto the ball by itself and kicks as soon as it can.</li>
 *   <li>The game's rules apply to the person's player as to any other: its acceleration and speed
 *       are limited, running costs stamina, and a fatigued player ignores the keys and slows down
 *       until it has recovered.</li>
 *   <li>The wrapped AI is still called for every player, also the controlled one (its result is
 *       ignored), so a team that keeps shared state keeps working while control moves around.</li>
 * </ul>
 * The person can only play when the match is shown in a window. Headless, the wrapped AI plays
 * all players, so the team is the same as the wrapped one.
 * <p>
 * Optionally, every tick in which the person controls a player is recorded to a CSV file
 * (the game state and the person's input), for example to learn from demonstration.
 */
public final class HumanTeam implements TeamFactory {
    /** The error message when both teams of a match are human teams. */
    public static final String ONLY_ONE = "Only one of the two teams can be a human team.";

    /** Another player becomes the controlled one only if it is this much nearer to the ball (px). */
    private static final double SWITCH_HYSTERESIS = 10;

    private final TeamFactory ai;
    private volatile HumanInput input;
    private Controller controller = new Controller();
    private PrintWriter recording;

    public HumanTeam(TeamFactory ai) {
        this.ai = ai;
    }

    @Override
    public String getTeamName() {
        return ai.getTeamName() + " (human)";
    }

    @Override
    public PlayerAI createPlayer(int index) {
        if (index == 0)
            controller = new Controller(); // new players for every half
        return new HumanPlayerAI(index, ai.createPlayer(index), controller);
    }

    /** Lets the person play through {@code input} (called by the game window). */
    void attach(HumanInput input) {
        this.input = input;
    }

    boolean isAttached() {
        return input != null;
    }

    /** Records every tick the person plays to a CSV file (appending). Off by default. */
    public void startRecording(File file) throws IOException {
        boolean header = !file.exists() || file.length() == 0;
        recording = new PrintWriter(new FileWriter(file, true));
        if (header)
            recording.println(recordHeader());
    }

    public void stopRecording() {
        if (recording != null) {
            recording.close();
            recording = null;
        }
    }

    // ------------------------------------------------------------------ the shared per-tick decision

    /** Decides once per tick which player the person controls. Runs on the team's AI thread. */
    private final class Controller {
        private int tick = -1, half = -1;
        private int controlled = -1;

        void update(PlayerView me, GameView game) {
            if (game.getElapsedTicks() == tick && game.getHalf() == half)
                return;
            tick = game.getElapsedTicks();
            half = game.getHalf();
            HumanInput in = input;
            if (in == null)
                return;

            int side = me.getTeam();
            Vector2D ball = game.getBallPosition();
            int nearest = nearest(game, side, ball, -1);
            boolean haveBall = distance(game, side, nearest, ball) <= nearestOpponent(game, side, ball);
            int switches = in.takeSwitchRequests();

            if (controlled < 0) {
                controlled = nearest;
            } else if (haveBall) {
                if (distance(game, side, controlled, ball) > distance(game, side, nearest, ball) + SWITCH_HYSTERESIS)
                    controlled = nearest;
            } else {
                for (int i = 0; i < switches; i++)
                    controlled = (controlled != nearest) ? nearest : nearest(game, side, ball, nearest);
            }
            in.controlledSide = side;
            in.controlledIndex = controlled;
            record(game, side, in);
        }

        boolean controls(int index) {
            return input != null && index == controlled;
        }
    }

    private static int nearest(GameView game, int side, Vector2D ball, int except) {
        int best = -1;
        for (int i = 0; i < game.getPlayerCount(side); i++)
            if (i != except && (best < 0 || distance(game, side, i, ball) < distance(game, side, best, ball)))
                best = i;
        return best;
    }

    private static double nearestOpponent(GameView game, int side, Vector2D ball) {
        int opp = game.opponent(side);
        double best = Double.MAX_VALUE;
        for (int i = 0; i < game.getPlayerCount(opp); i++)
            best = Math.min(best, distance(game, opp, i, ball));
        return best;
    }

    private static double distance(GameView game, int side, int index, Vector2D ball) {
        return game.getPlayer(side, index).getPosition().distanceTo(ball);
    }

    // ------------------------------------------------------------------ one player

    private final class HumanPlayerAI implements PlayerAI {
        private final int index;
        private final PlayerAI ai;
        private final Controller controller;

        HumanPlayerAI(int index, PlayerAI ai, Controller controller) {
            this.index = index;
            this.ai = ai;
            this.controller = controller;
        }

        @Override
        public void init(PlayerView me, GameView game) {
            ai.init(me, game);
        }

        @Override
        public MovementBehavior getBehavior(PlayerView me, GameView game) {
            controller.update(me, game);
            if (!controller.controls(index))
                return ai.getBehavior(me, game);
            try {
                ai.getBehavior(me, game); // keep the AI's own state up to date
            } catch (RuntimeException ignored) {
                // The AI's result is not used for this player.
            }
            HumanInput in = input;
            if (in.kickHeld())
                return new Pursue(game.getBall(), MAX_ACCELERATION); // run onto the ball
            Vector2D velocity = in.direction().times(MAX_SPEED);
            return (KinematicBehavior) character -> KinematicSteeringOutput.velocity(velocity);
        }

        @Override
        public Kick getKick(PlayerView me, GameView game) {
            if (!controller.controls(index))
                return ai.getKick(me, game);
            try {
                ai.getKick(me, game);
            } catch (RuntimeException ignored) {
                // The AI's result is not used for this player.
            }
            HumanInput in = input;
            Vector2D aim = in.aim;
            Vector2D ball = game.getBallPosition();
            if (aim == null || !in.kickHeld())
                return Kick.none();
            if (in.shoot)
                return Kick.towards(ball, aim, MAX_BALL_SPEED);
            // A pass: fast enough for the ball to roll to about where the cursor is.
            double d = aim.distanceTo(ball);
            return Kick.towards(ball, aim, Math.min(MAX_BALL_SPEED, Math.sqrt(2 * BALL_FRICTION * d) + 30));
        }

        @Override
        public String talk(PlayerView me, GameView game) {
            return ai.talk(me, game);
        }

        @Override
        public void hear(int senderIndex, String message) {
            ai.hear(senderIndex, message);
        }

        @Override
        public void debugDraw(PlayerView me, GameView game, DebugGraphics g) {
            ai.debugDraw(me, game, g);
        }
    }

    // ------------------------------------------------------------------ recording

    private static String recordHeader() {
        StringBuilder sb = new StringBuilder("half,tick,side,controlled,moveX,moveY,pass,shoot,aimX,aimY,"
                + "ballX,ballY,ballVX,ballVY");
        for (String who : new String[]{"own", "opp"})
            for (int i = 0; i < PLAYERS_PER_TEAM; i++)
                sb.append(String.format(",%s%dX,%s%dY,%s%dVX,%s%dVY", who, i, who, i, who, i, who, i));
        return sb.toString();
    }

    private void record(GameView game, int side, HumanInput in) {
        PrintWriter w = recording;
        if (w == null)
            return;
        Vector2D move = in.direction();
        Vector2D aim = in.aim;
        Vector2D bp = game.getBallPosition(), bv = game.getBallVelocity();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "%d,%d,%d,%d,%.0f,%.0f,%d,%d,%s,%s,%.2f,%.2f,%.2f,%.2f",
                game.getHalf(), game.getElapsedTicks(), side, in.controlledIndex, move.x(), move.y(),
                in.pass ? 1 : 0, in.shoot ? 1 : 0,
                aim == null ? "" : String.format(Locale.ROOT, "%.1f", aim.x()),
                aim == null ? "" : String.format(Locale.ROOT, "%.1f", aim.y()),
                bp.x(), bp.y(), bv.x(), bv.y()));
        for (int team : new int[]{side, game.opponent(side)}) {
            for (int i = 0; i < game.getPlayerCount(team); i++) {
                PlayerView p = game.getPlayer(team, i);
                sb.append(String.format(Locale.ROOT, ",%.2f,%.2f,%.2f,%.2f", p.getPosition().x(), p.getPosition().y(),
                        p.getVelocity().x(), p.getVelocity().y()));
            }
        }
        w.println(sb);
    }
}
