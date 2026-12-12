package soccer.teams.tactical;

import live.util.Vector2D;
import soccer.api.GameView;
import soccer.api.PlayerView;

import static soccer.api.GameRules.*;

/**
 * Analysis shared by all players of the team, computed once per tick: the ball's predicted path,
 * who of us (and of them) can reach it first, and who should go for it.
 * <p>
 * All players of a team are called from the same thread, so sharing this object is safe.
 */
final class TeamBrain {
    static final int HORIZON = 160;
    /** Another player takes over the ball only if it is at least this many ticks faster. */
    private static final int CHASER_HYSTERESIS = 3;
    /** A second player joins when the opponents can reach the ball within this many ticks of us. */
    private static final int CONTEST_WINDOW = 3;

    private int cachedHalf = -1, cachedTick = -1;

    int team;
    BallPath path;
    /** Tick at which each of our players can reach the ball's path. */
    final int[] intercept = new int[PLAYERS_PER_TEAM];
    int opponentsBest;
    int chaser = -1;
    /** A second player who also goes for the ball when it is contested, or -1. */
    int supporter = -1;
    /** True if the ball is on its way into our goal. */
    boolean threat;

    void update(PlayerView me, GameView game) {
        if (game.getHalf() == cachedHalf && game.getElapsedTicks() == cachedTick)
            return;
        cachedHalf = game.getHalf();
        cachedTick = game.getElapsedTicks();
        if (team != me.getTeam() || game.getElapsedTicks() == 0)
            chaser = -1;
        team = me.getTeam();

        path = BallPath.predict(game.getBallPosition(), game.getBallVelocity(), HORIZON);
        threat = path.goalInto == team;

        for (int i = 0; i < PLAYERS_PER_TEAM; i++) {
            PlayerView p = game.getPlayer(team, i);
            intercept[i] = Reach.intercept(p, path, 0, 1);
            // The goalkeeper only leaves its area for balls it can get inside the penalty area.
            if (i == 0 && intercept[i] != Integer.MAX_VALUE
                    && !inOwnPenaltyArea(path.x(intercept[i]), path.y(intercept[i])))
                intercept[i] = Integer.MAX_VALUE;
        }
        int opp = game.opponent(team);
        opponentsBest = Integer.MAX_VALUE;
        for (int i = 0; i < game.getPlayerCount(opp); i++)
            opponentsBest = Math.min(opponentsBest, Reach.intercept(game.getPlayer(opp, i), path, 0, 1));

        int best = 0;
        for (int i = 1; i < PLAYERS_PER_TEAM; i++)
            if (intercept[i] < intercept[best])
                best = i;
        if (intercept[best] == Integer.MAX_VALUE) {
            // Nobody can get it before it enters a goal: the outfield player nearest to the ball tries anyway.
            best = nearestOutfield(game);
        } else if (chaser >= 0 && intercept[chaser] != Integer.MAX_VALUE
                && intercept[chaser] <= intercept[best] + CHASER_HYSTERESIS) {
            best = chaser;
        }
        chaser = best;

        supporter = -1;
        if (opponentsBest <= intercept[chaser] + CONTEST_WINDOW) {
            for (int i = 1; i < PLAYERS_PER_TEAM; i++)
                if (i != chaser && (supporter < 0 || intercept[i] < intercept[supporter]))
                    supporter = i;
        }
    }

    private int planTick = -1, planHalf = -1;
    private KickPlanner.Plan plan;

    /**
     * The kick to make if one of us can touch the ball this tick. It is planned once per tick, for
     * the player nearest to the ball, and shared by any teammate who is also close enough.
     */
    KickPlanner.Plan kickPlan(GameView game) {
        if (planTick != game.getElapsedTicks() || planHalf != game.getHalf()) {
            planTick = game.getElapsedTicks();
            planHalf = game.getHalf();
            Vector2D ball = game.getBallPosition();
            int nearest = 0;
            for (int i = 1; i < PLAYERS_PER_TEAM; i++)
                if (game.getPlayer(team, i).getPosition().minus(ball).length()
                        < game.getPlayer(team, nearest).getPosition().minus(ball).length())
                    nearest = i;
            plan = KickPlanner.plan(game.getPlayer(team, nearest), game);
        }
        return plan;
    }

    private int nearestOutfield(GameView game) {
        Vector2D ball = game.getBallPosition();
        int best = 1;
        for (int i = 2; i < PLAYERS_PER_TEAM; i++)
            if (game.getPlayer(team, i).getPosition().minus(ball).length()
                    < game.getPlayer(team, best).getPosition().minus(ball).length())
                best = i;
        return best;
    }

    /** Where player {@code index} should go for the ball this tick. */
    Vector2D interceptPoint(int index) {
        int k = intercept[index];
        if (k == Integer.MAX_VALUE)
            k = Math.max(0, path.lastPlayableTick());
        return path.at(k);
    }

    // ------------------------------------------------------------------ team-relative geometry

    /** Distance from our goal line to x. */
    double depth(double x) {
        return team == 0 ? x : PITCH_WIDTH - x;
    }

    /** Pitch x at the given distance from our goal line. */
    double xAt(double depth) {
        return team == 0 ? depth : PITCH_WIDTH - depth;
    }

    boolean inOwnPenaltyArea(double x, double y) {
        return depth(x) < PENALTY_AREA_DEPTH && Math.abs(y - PITCH_HEIGHT / 2) < PENALTY_AREA_WIDTH / 2;
    }

    // ------------------------------------------------------------------ formation

    /** Position of a player that is not going for the ball. */
    Vector2D formationTarget(int index, GameView game) {
        Vector2D ball = game.getBallPosition();
        double bDepth = depth(ball.x()), by = ball.y();
        switch (index) {
            case 0:
                return keeperPosition(ball);
            case 1:
                return onGoalLine(ball, 0.55, 70, 420, 18);
            case 2:
                return onGoalLine(ball, 0.30, 50, 240, -18);
            default: {
                double side = index == 3 ? -1 : 1;
                double depth = clamp(bDepth + 250, 450, PITCH_WIDTH - 170);
                double y = PITCH_HEIGHT / 2 + side * 150 + 0.25 * (by - PITCH_HEIGHT / 2);
                if (bDepth > 0.6 * PITCH_WIDTH) {
                    depth = PITCH_WIDTH - 200;
                    y = PITCH_HEIGHT / 2 + side * 110;
                }
                return new Vector2D(xAt(depth), clamp(y, 40, PITCH_HEIGHT - 40));
            }
        }
    }

    /**
     * A point on the line from our goal centre to the ball: {@code fraction} of the way, kept between
     * {@code min} and {@code max} from the goal and always goal-side of the ball, shifted sideways a little.
     */
    private Vector2D onGoalLine(Vector2D ball, double fraction, double min, double max, double sideways) {
        Vector2D goal = new Vector2D(xAt(0), PITCH_HEIGHT / 2);
        Vector2D toBall = ball.minus(goal);
        double d = toBall.length();
        if (d < 1)
            return goal;
        Vector2D dir = toBall.times(1 / d);
        double t = Math.min(clamp(d * fraction, min, max), Math.max(min, d - 25));
        Vector2D p = goal.plus(dir.times(t)).plus(new Vector2D(-dir.y(), dir.x()).times(sideways));
        return new Vector2D(clamp(p.x(), 15, PITCH_WIDTH - 15), clamp(p.y(), 15, PITCH_HEIGHT - 15));
    }

    /** On the line from the goal centre to the ball, just in front of the goal, inside the posts. */
    private Vector2D keeperPosition(Vector2D ball) {
        double gx = xAt(0), gy = PITCH_HEIGHT / 2;
        double dx = ball.x() - gx, dy = ball.y() - gy;
        double d = Math.hypot(dx, dy);
        double out = 22;
        double y = d < 1 ? gy : gy + dy / d * out * 3;
        y = clamp(y, gy - GOAL_WIDTH / 2 + 6, gy + GOAL_WIDTH / 2 - 6);
        return new Vector2D(xAt(out), y);
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
