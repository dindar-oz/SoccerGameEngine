package live.movement.core;

import live.util.Vector2D;

/**
 * What a kinematic behavior asks for: the velocity (px/s) and rotation (rad/s) to move
 * with, right away.
 */
public record KinematicSteeringOutput(Vector2D velocity, double rotation) {

    /** Stand still. */
    public static final KinematicSteeringOutput STOP = new KinematicSteeringOutput(Vector2D.ZERO, 0);

    public static KinematicSteeringOutput velocity(Vector2D velocity) {
        return new KinematicSteeringOutput(velocity, 0);
    }
}
