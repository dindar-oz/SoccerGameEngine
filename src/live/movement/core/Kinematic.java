package live.movement.core;

import live.util.Vector2D;

/**
 * The movement state of a character: where it is (position, orientation) and how
 * it moves (velocity, rotation). Units: pixels, seconds, radians: position in px,
 * velocity in px/s, orientation in rad (0 = along the x axis, counter-clockwise),
 * rotation in rad/s. Times passed to update are in seconds.
 *
 * The two update methods move the state forward in time, for the two kinds of
 * movement algorithms:
 * <ul>
 *   <li>steering (dynamic) behaviors give accelerations: the velocity changes gradually;</li>
 *   <li>kinematic behaviors give velocities: the velocity changes at once.</li>
 * </ul>
 */
public class Kinematic {

    private Vector2D position;
    private double orientation;
    private Vector2D velocity;
    private double rotation;

    public Kinematic(Vector2D position) {
        this(position, 0, Vector2D.ZERO, 0);
    }

    public Kinematic(Vector2D position, double orientation, Vector2D velocity, double rotation) {
        this.position = position;
        this.orientation = orientation;
        this.velocity = velocity;
        this.rotation = rotation;
    }

    /** An independent copy of this state. */
    public Kinematic copy() {
        return new Kinematic(position, orientation, velocity, rotation);
    }

    /** Makes this state equal to the other one. */
    public void set(Kinematic other) {
        position = other.position;
        orientation = other.orientation;
        velocity = other.velocity;
        rotation = other.rotation;
    }

    /**
     * Steering (dynamic) movement: moves with the current velocity and rotation,
     * then changes them by the accelerations (Newton-Euler integration).
     * The speed is limited to maxSpeed.
     */
    public void update(SteeringOutput steering, double maxSpeed, double time) {
        position = position.plus(velocity.times(time));
        orientation += rotation * time;

        velocity = velocity.plus(steering.linear().times(time)).truncate(maxSpeed);
        rotation += steering.angular() * time;
    }

    /**
     * Kinematic movement: takes the requested velocity and rotation at once
     * (the speed limited to maxSpeed), then moves with them.
     */
    public void update(KinematicSteeringOutput steering, double maxSpeed, double time) {
        velocity = steering.velocity().truncate(maxSpeed);
        rotation = steering.rotation();

        position = position.plus(velocity.times(time));
        orientation += rotation * time;
    }

    public Vector2D getPosition() {
        return position;
    }

    public void setPosition(Vector2D position) {
        this.position = position;
    }

    public double getOrientation() {
        return orientation;
    }

    public void setOrientation(double orientation) {
        this.orientation = orientation;
    }

    public Vector2D getVelocity() {
        return velocity;
    }

    public void setVelocity(Vector2D velocity) {
        this.velocity = velocity;
    }

    public double getRotation() {
        return rotation;
    }

    public void setRotation(double rotation) {
        this.rotation = rotation;
    }
}
