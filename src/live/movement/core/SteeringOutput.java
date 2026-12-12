package live.movement.core;

import live.util.Vector2D;

/**
 * What a steering (dynamic) behavior asks for: a linear acceleration (px/s^2)
 * and an angular acceleration (rad/s^2).
 */
public record SteeringOutput(Vector2D linear, double angular) {

    /** No acceleration at all: keep moving as before. */
    public static final SteeringOutput NONE = new SteeringOutput(Vector2D.ZERO, 0);

    public static SteeringOutput linear(Vector2D linear) {
        return new SteeringOutput(linear, 0);
    }

    public static SteeringOutput angular(double angular) {
        return new SteeringOutput(Vector2D.ZERO, angular);
    }
}
