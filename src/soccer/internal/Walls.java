package soccer.internal;

import live.movement.core.Kinematic;
import live.util.Vector2D;

import java.awt.geom.Rectangle2D;

import static soccer.api.GameRules.isGoalMouth;

/** Bounces a body off the walls around the pitch and keeps it inside them. */
final class Walls {
    private final Rectangle2D bounds;
    private final boolean openGoalMouths;

    /** @param openGoalMouths if true, there is no wall between the goal posts (for the ball) */
    Walls(Rectangle2D bounds, boolean openGoalMouths) {
        this.bounds = bounds;
        this.openGoalMouths = openGoalMouths;
    }

    /** Reverses the velocity component that points out of the walls and puts the body back inside. */
    void handle(Kinematic body, double radius) {
        double minX = bounds.getMinX() + radius, maxX = bounds.getMaxX() - radius;
        double minY = bounds.getMinY() + radius, maxY = bounds.getMaxY() - radius;
        Vector2D p = body.getPosition();
        Vector2D v = body.getVelocity();
        double vx = v.x(), vy = v.y();
        // The end walls have an opening between the posts: the ball goes into the goal there.
        boolean endWall = !(openGoalMouths && isGoalMouth(p.y()));

        if (endWall && ((p.x() > maxX && vx > 0) || (p.x() < minX && vx < 0)))
            vx = -vx;
        if ((p.y() > maxY && vy > 0) || (p.y() < minY && vy < 0))
            vy = -vy;
        if (vx != v.x() || vy != v.y()) {
            body.setVelocity(new Vector2D(vx, vy));
            body.setOrientation(Math.atan2(vy, vx));
        }

        // Without clamping, a large step could leave the body outside the walls.
        double x = endWall ? Math.max(minX, Math.min(maxX, p.x())) : p.x();
        double y = Math.max(minY, Math.min(maxY, p.y()));
        if (x != p.x() || y != p.y())
            body.setPosition(new Vector2D(x, y));
    }
}
