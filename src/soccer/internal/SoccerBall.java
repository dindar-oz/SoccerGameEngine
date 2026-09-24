package soccer.internal;


import math.geom2d.Vector2D;
import movement.KinematicInfo;
import movement.MovingEntity;
import movement.SimpleCollision;
import movement.StaticInfo;
import movement.steering.Friction;
import movement.steering.SteeringInfo;

import java.awt.geom.Rectangle2D;
import java.util.Random;

import static soccer.api.GameRules.*;

final class SoccerBall extends MovingEntity {

    private final Vector2D initialPosition;
    private final Friction friction;

    SoccerBall(Vector2D initialPosition, Rectangle2D bounds, Random rng) {
        super(new StaticInfo(initialPosition.clone(), 0), KinematicInfo.Zero(), bounds);
        setCollisionHandler(new SimpleCollision(BALL_RADIUS));
        this.friction = new Friction(BALL_FRICTION, rng);
        this.initialPosition = initialPosition;
    }

    void step() {
        Vector2D before = kinematicInfo.getVelocity();
        SteeringInfo steering = friction.getSteering(staticInfo, kinematicInfo);
        kinematicInfo.update(steering, TICK_DT, MAX_BALL_SPEED, MAX_ROTATION);

        // Friction slows the ball down but must never push it backwards: stop it instead.
        Vector2D after = kinematicInfo.getVelocity();
        if (after.norm() < MIN_BALL_SPEED || after.dot(before) <= 0)
            kinematicInfo = KinematicInfo.Zero();

        staticInfo.update(kinematicInfo, TICK_DT);
        collisionHandler.handle(this);
    }

    void kick(Vector2D velocity) {
        if (velocity == null || Double.isNaN(velocity.x()) || Double.isNaN(velocity.y())
                || Double.isInfinite(velocity.x()) || Double.isInfinite(velocity.y()))
            return;
        double speed = velocity.norm();
        if (speed < MIN_BALL_SPEED)
            kinematicInfo = KinematicInfo.Zero();
        else if (speed > MAX_BALL_SPEED)
            kinematicInfo = new KinematicInfo(velocity.times(MAX_BALL_SPEED / speed), 0);
        else
            kinematicInfo = new KinematicInfo(velocity.clone(), 0);
    }

    void resetToKickOff() {
        staticInfo.setPosition(initialPosition.clone());
        kinematicInfo = KinematicInfo.Zero();
    }

    // Test hook.
    void setState(Vector2D position, Vector2D velocity) {
        staticInfo.setPosition(position);
        kinematicInfo = new KinematicInfo(velocity, 0);
    }
}
