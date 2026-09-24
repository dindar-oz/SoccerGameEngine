package movement;

import math.geom2d.Vector2D;


public class StaticInfo {


    public enum OrientationType {VelocityBased, Explicit};

    Vector2D position;
    double orientation;
    OrientationType orientationType;

    public StaticInfo(Vector2D position, double orientation, OrientationType orientationType) {
        this.position = position;
        this.orientation = orientation;
        this.orientationType = orientationType;
    }

    public StaticInfo(Vector2D position, double orientation) {
        this(position, orientation, OrientationType.Explicit);
    }

    /** Returns an independent copy; changing the copy never affects the original. */
    public StaticInfo copy() {
        return new StaticInfo(position.clone(), orientation, orientationType);
    }

    public OrientationType getOrientationType() {
        return orientationType;
    }

    public void setOrientationType(OrientationType orientationType) {
        this.orientationType = orientationType;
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

    /**
     * Semi-implicit Euler step: the velocity in {@code kinematicInfo} has already been updated
     * for this step, so the position simply advances by {@code velocity * time}.
     */
    public void update(KinematicInfo kinematicInfo, double time) {
        position = position.plus(kinematicInfo.velocity.times(time));
        if (orientationType == OrientationType.VelocityBased && kinematicInfo.velocity.norm() > 0)
            orientation = Math.atan2(kinematicInfo.velocity.y(), kinematicInfo.velocity.x());
        else
            orientation += kinematicInfo.rotation * time;

        assert !Double.isNaN(position.x());
        assert !Double.isNaN(position.y());
    }
}
