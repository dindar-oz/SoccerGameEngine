package soccer.teams.tactical;

import live.util.Vector2D;
import soccer.api.GameView;
import soccer.api.Kick;
import soccer.api.PlayerView;

import java.util.ArrayList;
import java.util.List;

import static soccer.api.GameRules.*;

/**
 * Chooses a kick by trying many candidates (shots, passes, dribbles, clearances) and simulating
 * each one: where does the ball go, and who can reach it first? Opponents are assumed to react
 * perfectly, so the plan is on the safe side.
 */
final class KickPlanner {
    private static final int HORIZON = 160;
    private static final double[] SPEEDS = {105, 180, 270, 360, MAX_BALL_SPEED};
    private static final int ANGLE_STEP_DEG = 15;
    private static final int MAX_ANGLE_DEG = 165;
    /** The kicker needs a few ticks before it can touch the ball again. */
    private static final int KICKER_MIN_TICK = 4;
    /** Shot targets, as offsets from the goal centre along the goal line. */
    private static final double[] SHOT_OFFSETS = {-30, -18, -6, 6, 18, 30};

    static final class Plan {
        final Vector2D velocity;
        final double score;
        final String label;

        Plan(Vector2D velocity, double score, String label) {
            this.velocity = velocity;
            this.score = score;
            this.label = label;
        }

        Kick toKick() {
            return Kick.withVelocity(velocity);
        }
    }

    private KickPlanner() {
    }

    static Plan plan(PlayerView me, GameView game) {
        int team = me.getTeam();
        Vector2D ball = game.getBallPosition();
        List<Vector2D> candidates = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        // Shots at several points of the goal.
        Vector2D goal = game.getOpponentGoalCenter(team);
        for (double off : SHOT_OFFSETS) {
            Vector2D target = new Vector2D(goal.x(), goal.y() + off);
            candidates.add(target.minus(ball).normalize().times(MAX_BALL_SPEED));
            labels.add("shot");
        }

        // Passes: aim at each teammate, fast enough to arrive just as the ball stops.
        for (int i = 0; i < game.getPlayerCount(team); i++) {
            if (i == me.getIndex())
                continue;
            Vector2D to = game.getPlayer(team, i).getPosition().minus(ball);
            double d = to.length();
            if (d < 1)
                continue;
            double speed = Math.min(MAX_BALL_SPEED, Math.sqrt(2 * BALL_FRICTION * d) + 30);
            candidates.add(to.normalize().times(speed));
            labels.add("pass to " + i);
        }

        // A fan of directions around the attacking direction, at several speeds.
        double forward = team == 0 ? 0 : Math.PI;
        for (int deg = -MAX_ANGLE_DEG; deg <= MAX_ANGLE_DEG; deg += ANGLE_STEP_DEG) {
            double a = forward + Math.toRadians(deg);
            for (double s : SPEEDS) {
                candidates.add(new Vector2D(Math.cos(a) * s, Math.sin(a) * s));
                labels.add(s < 150 ? "dribble" : "kick");
            }
        }

        Plan best = null;
        for (int c = 0; c < candidates.size(); c++) {
            Vector2D v = candidates.get(c);
            double score = evaluate(me, game, v);
            if (best == null || score > best.score)
                best = new Plan(v, score, labels.get(c));
        }
        return best;
    }

    /** How good is it for us if the ball gets this velocity now? */
    static double evaluate(PlayerView me, GameView game, Vector2D velocity) {
        int team = me.getTeam();
        int opp = game.opponent(team);
        Vector2D ball = game.getBallPosition();
        BallPath path = BallPath.predict(ball, velocity, HORIZON);

        // Each search stops once it cannot beat the best time found so far.
        int theirs = Integer.MAX_VALUE;
        for (int i = 0; i < game.getPlayerCount(opp); i++)
            theirs = Math.min(theirs, Reach.intercept(game.getPlayer(opp, i), path, 1, 0, theirs));
        int ours = Integer.MAX_VALUE;
        for (int i = 0; i < game.getPlayerCount(team); i++) {
            PlayerView p = game.getPlayer(team, i);
            int min = (i == me.getIndex()) ? KICKER_MIN_TICK : 1;
            ours = Math.min(ours, Reach.intercept(p, path, min, 0, ours));
        }

        if (path.goalTick >= 0) {
            boolean scores = path.goalInto == opp;
            int firstTouch = Math.min(ours, theirs);
            if (firstTouch > path.goalTick)
                return scores ? 10000 - path.goalTick : -10000;
        }

        if (ours < theirs) {
            double margin = Math.min(theirs - ours, 30);
            return 100 + value(team, path.x(ours), path.y(ours)) + 4 * margin;
        }
        // The opponents get there first (or at the same time): the further from our goal, the better.
        double margin = Math.min(ours == Integer.MAX_VALUE ? 30 : ours - theirs, 30);
        return -100 + value(team, path.x(theirs), path.y(theirs)) - 4 * margin;
    }

    /** Value of having the ball at (x, y): higher closer to the opponent's goal, and central there. */
    static double value(int team, double x, double y) {
        double progress = team == 0 ? x / PITCH_WIDTH : 1 - x / PITCH_WIDTH;
        double central = 1 - Math.abs(y - PITCH_HEIGHT / 2) / (PITCH_HEIGHT / 2);
        return 300 * progress + 60 * central * progress * progress;
    }
}
