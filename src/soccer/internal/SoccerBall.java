package soccer.internal;

import live.movement.core.Kinematic;
import live.movement.core.SteeringOutput;
import live.util.Vector2D;

import java.awt.geom.Rectangle2D;
import java.util.Random;

import static soccer.api.GameRules.*;

/**
 * The ball: a framework {@link Kinematic} slowed down by friction. The friction force is turned
 * by a small random angle every tick, so the ball's path is slightly unpredictable.
 */
final class SoccerBall {

    private final Vector2D initialPosition;
    private final Walls walls;
    private final Random rng;
    private final Kinematic kinematic;

    SoccerBall(Vector2D initialPosition, Rectangle2D bounds, Random rng) {
        this.initialPosition = initialPosition;
        this.walls = new Walls(bounds, true);
        this.rng = rng;
        this.kinematic = new Kinematic(initialPosition);
    }

    Vector2D getPosition() {
        return kinematic.getPosition();
    }

    Vector2D getVelocity() {
        return kinematic.getVelocity();
    }

    void step() {
        Vector2D before = kinematic.getVelocity();
        kinematic.update(friction(before), MAX_BALL_SPEED, TICK_DT);

        // Friction slows the ball down but must never push it backwards: stop it instead.
        Vector2D after = kinematic.getVelocity();
        if (after.length() < MIN_BALL_SPEED || after.dot(before) <= 0)
            kinematic.setVelocity(Vector2D.ZERO);

        walls.handle(kinematic, BALL_RADIUS);
    }

    /** BALL_FRICTION against the velocity, turned by a random angle in [-BALL_FRICTION_NOISE, BALL_FRICTION_NOISE]. */
    private SteeringOutput friction(Vector2D velocity) {
        if (velocity.length() <= MIN_BALL_SPEED)
            return SteeringOutput.NONE;
        double angle = velocity.angle() + Math.PI + BALL_FRICTION_NOISE * (2 * rng.nextDouble() - 1);
        return SteeringOutput.linear(Vector2D.fromAngle(angle, BALL_FRICTION));
    }

    /** Gives the ball this velocity (limited to MAX_BALL_SPEED); returns false if it is not a valid velocity. */
    boolean kick(Vector2D velocity) {
        if (velocity == null || !Double.isFinite(velocity.x()) || !Double.isFinite(velocity.y()))
            return false;
        Vector2D v = velocity.truncate(MAX_BALL_SPEED);
        kinematic.setVelocity(v.length() < MIN_BALL_SPEED ? Vector2D.ZERO : v);
        kinematic.setRotation(0);
        return true;
    }

    void resetToKickOff() {
        kinematic.set(new Kinematic(initialPosition));
    }

    // Test hook.
    void setState(Vector2D position, Vector2D velocity) {
        kinematic.setPosition(position);
        kinematic.setVelocity(velocity);
    }
}
