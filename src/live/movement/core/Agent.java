package live.movement.core;

import live.util.Vector2D;

/**
 * A read-only view of something that moves: what a movement behavior may look at,
 * both for the character it steers and for its targets.
 *
 * A MovingEntity is an Agent. For a fixed point as a target, use Agent.at(position).
 */
public interface Agent {

    Vector2D getPosition();

    /** Radians, 0 = facing along the x axis, counter-clockwise. */
    double getOrientation();

    Vector2D getVelocity();

    double getRotation();

    /** The agent never moves faster than this (px/s). */
    double getMaxSpeed();

    /** A target that stays at one point. */
    static Agent at(Vector2D position) {
        return new FixedPoint(position);
    }

    /** An agent standing still at a fixed position. */
    record FixedPoint(Vector2D position) implements Agent {

        @Override
        public Vector2D getPosition() {
            return position;
        }

        @Override
        public double getOrientation() {
            return 0;
        }

        @Override
        public Vector2D getVelocity() {
            return Vector2D.ZERO;
        }

        @Override
        public double getRotation() {
            return 0;
        }

        @Override
        public double getMaxSpeed() {
            return 0;
        }
    }
}
