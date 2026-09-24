package movement;

import movement.steering.SteeringInfo;
import math.geom2d.Vector2D;

import java.awt.geom.Rectangle2D;

/**
 * A physical body that moves inside a rectangular area. It holds physics state only;
 * drawing is done separately by the renderer, so the simulation can also run headless.
 */
public class MovingEntity
{
    protected StaticInfo staticInfo;
    protected KinematicInfo kinematicInfo;
    protected Rectangle2D bounds;
    protected CollisionHandler collisionHandler;


    public MovingEntity(StaticInfo staticInfo, KinematicInfo kinematicInfo, Rectangle2D bounds) {
        this.staticInfo = staticInfo;
        this.kinematicInfo = kinematicInfo;
        this.bounds = bounds;
    }

    /** Advances the entity by one step of length {@code time} using the given steering. */
    protected void integrate(SteeringInfo steeringInfo, double time, double maxVelocity, double maxRotation) {
        kinematicInfo.update(steeringInfo, time, maxVelocity, maxRotation);
        staticInfo.update(kinematicInfo, time);

        if (collisionHandler != null)
            collisionHandler.handle(this);
    }

    public void setCollisionHandler(CollisionHandler collisionHandler)
    {
        this.collisionHandler = collisionHandler;
    }

    public Vector2D getPosition() {
        return staticInfo.getPosition().clone();
    }

    public Vector2D getVelocity() {
        return kinematicInfo.getVelocity().clone();
    }

    public double getOrientation() {
        return staticInfo.getOrientation();
    }
}
