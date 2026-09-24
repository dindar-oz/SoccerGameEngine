package movement;

import math.geom2d.Vector2D;

/** Bounces an entity off the walls of its bounds and keeps it inside them. */
public class SimpleCollision implements CollisionHandler{
    double radius;

    public SimpleCollision(double radius) {
        this.radius = radius;
    }


    @Override
    public void handle(MovingEntity movingEntity) {

        KinematicInfo kinematic = movingEntity.kinematicInfo;
        StaticInfo staticInfo = movingEntity.staticInfo;
        double minX = movingEntity.bounds.getMinX() + radius;
        double maxX = movingEntity.bounds.getMaxX() - radius;
        double minY = movingEntity.bounds.getMinY() + radius;
        double maxY = movingEntity.bounds.getMaxY() - radius;

        double x = staticInfo.position.x();
        double y = staticInfo.position.y();
        double vx = kinematic.velocity.x();
        double vy = kinematic.velocity.y();

        if ((x > maxX && vx > 0) || (x < minX && vx < 0))
            vx = -vx;
        if ((y > maxY && vy > 0) || (y < minY && vy < 0))
            vy = -vy;

        if (vx != kinematic.velocity.x() || vy != kinematic.velocity.y()) {
            kinematic.velocity = new Vector2D(vx, vy);
            staticInfo.setOrientation(Math.atan2(vy, vx));
        }

        // Without clamping, a large step could leave the entity outside the walls.
        double clampedX = Math.max(minX, Math.min(maxX, x));
        double clampedY = Math.max(minY, Math.min(maxY, y));
        if (clampedX != x || clampedY != y)
            staticInfo.position = new Vector2D(clampedX, clampedY);
    }
}
