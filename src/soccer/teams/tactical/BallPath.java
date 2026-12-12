package soccer.teams.tactical;

import live.util.Vector2D;

import static soccer.api.GameRules.*;

/**
 * Predicted future positions of the ball, tick by tick, using the same physics as the engine
 * (friction, speed limit, wall bounces) but without the random friction noise.
 * <p>
 * {@code x(0), y(0)} is the current position; {@code x(k), y(k)} is where the ball will be after
 * {@code k} more ticks.
 */
final class BallPath {
    private static final double MIN_X = -WALL_MARGIN + BALL_RADIUS;
    private static final double MAX_X = PITCH_WIDTH + WALL_MARGIN - BALL_RADIUS;
    private static final double MIN_Y = -WALL_MARGIN + BALL_RADIUS;
    private static final double MAX_Y = PITCH_HEIGHT + WALL_MARGIN - BALL_RADIUS;

    private final double[] xs;
    private final double[] ys;
    /** Tick at which a goal is scored, or -1. */
    final int goalTick;
    /** Side whose goal the ball enters (0 = left goal), or -1. */
    final int goalInto;
    /** Tick from which the ball is at rest (or the last tick if it never stops). */
    final int stopTick;

    private BallPath(double[] xs, double[] ys, int goalTick, int goalInto, int stopTick) {
        this.xs = xs;
        this.ys = ys;
        this.goalTick = goalTick;
        this.goalInto = goalInto;
        this.stopTick = stopTick;
    }

    static BallPath predict(Vector2D position, Vector2D velocity, int horizon) {
        return predict(position.x(), position.y(), velocity.x(), velocity.y(), horizon);
    }

    static BallPath predict(double x, double y, double vx, double vy, int horizon) {
        double speed = Math.hypot(vx, vy);
        if (speed > MAX_BALL_SPEED) {
            vx *= MAX_BALL_SPEED / speed;
            vy *= MAX_BALL_SPEED / speed;
        }
        double[] xs = new double[horizon + 1];
        double[] ys = new double[horizon + 1];
        xs[0] = x;
        ys[0] = y;
        int goalTick = -1, goalInto = -1, stopTick = horizon;
        int k = 1;
        for (; k <= horizon; k++) {
            speed = Math.hypot(vx, vy);
            if (speed <= MIN_BALL_SPEED) {
                stopTick = k - 1;
                break;
            }
            // As the framework's Kinematic.update: move with the current velocity, then slow down.
            x += vx * TICK_DT;
            y += vy * TICK_DT;
            double nvx = vx - vx / speed * BALL_FRICTION * TICK_DT;
            double nvy = vy - vy / speed * BALL_FRICTION * TICK_DT;
            if (nvx * vx + nvy * vy <= 0 || Math.hypot(nvx, nvy) < MIN_BALL_SPEED) {
                nvx = 0;
                nvy = 0;
            }
            vx = nvx;
            vy = nvy;

            boolean endWall = !isGoalMouth(y); // no wall between the goal posts
            if (endWall && ((x > MAX_X && vx > 0) || (x < MIN_X && vx < 0))) vx = -vx;
            if ((y > MAX_Y && vy > 0) || (y < MIN_Y && vy < 0)) vy = -vy;
            if (endWall) x = Math.max(MIN_X, Math.min(MAX_X, x));
            y = Math.max(MIN_Y, Math.min(MAX_Y, y));
            xs[k] = x;
            ys[k] = y;

            if (isGoalMouth(y)) {
                if (x + BALL_RADIUS > PITCH_WIDTH) {
                    goalTick = k;
                    goalInto = 1;
                } else if (x - BALL_RADIUS < 0) {
                    goalTick = k;
                    goalInto = 0;
                }
                if (goalTick >= 0) {
                    stopTick = k;
                    k++;
                    break;
                }
            }
        }
        // Ball at rest (or in the goal): it stays where it is.
        for (; k <= horizon; k++) {
            xs[k] = xs[k - 1];
            ys[k] = ys[k - 1];
        }
        return new BallPath(xs, ys, goalTick, goalInto, stopTick);
    }

    int horizon() {
        return xs.length - 1;
    }

    double x(int k) {
        return xs[Math.min(k, xs.length - 1)];
    }

    double y(int k) {
        return ys[Math.min(k, ys.length - 1)];
    }

    Vector2D at(int k) {
        return new Vector2D(x(k), y(k));
    }

    /** Last tick at which the ball can still be played (before it enters a goal). */
    int lastPlayableTick() {
        return goalTick >= 0 ? goalTick - 1 : horizon();
    }
}
