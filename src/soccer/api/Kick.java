package soccer.api;

import math.geom2d.Vector2D;

/**
 * What a player does with the ball if it gets the chance to kick it this tick.
 * A kick sets the ball's velocity; speeds above {@link GameRules#MAX_BALL_SPEED} are reduced to it.
 */
public final class Kick {
    private static final Kick NONE = new Kick(null);

    private final Vector2D velocity;

    private Kick(Vector2D velocity) {
        this.velocity = velocity;
    }

    /** Do not touch the ball. Returning {@code null} from {@link PlayerAI#getKick} means the same. */
    public static Kick none() {
        return NONE;
    }

    /** Stop the ball dead. */
    public static Kick stop() {
        return new Kick(new Vector2D(0, 0));
    }

    /** Give the ball exactly this velocity. */
    public static Kick withVelocity(Vector2D velocity) {
        return new Kick(velocity);
    }

    /** Kick the ball from {@code ballPosition} towards {@code target} with the given speed. */
    public static Kick towards(Vector2D ballPosition, Vector2D target, double speed) {
        Vector2D direction = target.minus(ballPosition);
        if (direction.norm() == 0)
            return stop();
        return new Kick(direction.normalize().times(speed));
    }

    public boolean isNone() {
        return velocity == null;
    }

    /** The velocity to give the ball, or {@code null} for {@link #none()}. */
    public Vector2D getVelocity() {
        return velocity;
    }

    @Override
    public String toString() {
        return isNone() ? "Kick[none]" : "Kick[" + velocity + "]";
    }
}
