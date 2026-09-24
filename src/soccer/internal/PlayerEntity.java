package soccer.internal;

import math.geom2d.Vector2D;
import movement.KinematicInfo;
import movement.MovingEntity;
import movement.SimpleCollision;
import movement.StaticInfo;
import movement.steering.SteeringBehavior;
import movement.steering.SteeringInfo;
import soccer.api.PlayerView;

import java.awt.geom.Rectangle2D;

import static soccer.api.GameRules.*;

/** The physical player on the pitch. It applies the game's limits to whatever its AI asks for. */
final class PlayerEntity extends MovingEntity {
    private static final SteeringBehavior FATIGUE_STEERING = new FatigueBehavior();

    final int team;
    final int index;
    private final Vector2D initialPosition;
    double stamina = MAX_STAMINA;
    boolean fatigued = false;

    PlayerEntity(int team, int index, Rectangle2D bounds) {
        super(new StaticInfo(initialPosition(team, index), 0, StaticInfo.OrientationType.VelocityBased),
                KinematicInfo.Zero(), bounds);
        setCollisionHandler(new SimpleCollision(PLAYER_RADIUS));
        this.team = team;
        this.index = index;
        this.initialPosition = initialPosition(team, index);
    }

    PlayerView view() {
        return new PlayerView(team, index, getPosition(), getVelocity(), getOrientation(),
                stamina, fatigued, initialPosition.clone());
    }

    StaticInfo staticInfoCopy() {
        return staticInfo.copy();
    }

    KinematicInfo kinematicInfoCopy() {
        return kinematicInfo.copy();
    }

    /** Advances the player by one tick. {@code requested} is the AI's steering (may be null). */
    void step(SteeringInfo requested) {
        updateStamina();
        SteeringInfo steering = fatigued
                ? FATIGUE_STEERING.getSteering(staticInfo, kinematicInfo)
                : limit(requested);
        integrate(steering, TICK_DT, MAX_SPEED, MAX_ROTATION);
    }

    private void updateStamina() {
        double speed = kinematicInfo.getVelocity().norm();
        stamina += STAMINA_RECOVERY_PER_TICK;
        if (speed > FATIGUE_SPEED)
            stamina -= STAMINA_PENALTY * (speed - FATIGUE_SPEED);
        stamina = Math.max(MIN_STAMINA, Math.min(MAX_STAMINA, stamina));

        if (stamina < FATIGUE_STAMINA)
            fatigued = true;
        else if (stamina >= FATIGUE_RECOVER_STAMINA)
            fatigued = false;
    }

    /**
     * Turns the AI's steering into a dynamic steering that respects {@code MAX_ACCELERATION}.
     * A Kinematic steering is a requested velocity; it becomes the acceleration needed to reach it.
     */
    private SteeringInfo limit(SteeringInfo s) {
        if (s == null || s.linear == null || s.steeringType == null
                || !isFinite(s.linear.x()) || !isFinite(s.linear.y()) || !isFinite(s.angular))
            return SteeringInfo.getNoSteering();

        Vector2D linear;
        double angular;
        if (s.steeringType == SteeringInfo.SteeringType.Kinematic) {
            Vector2D target = clampLength(s.linear, MAX_SPEED);
            linear = target.minus(kinematicInfo.getVelocity()).times(1 / TICK_DT);
            double targetRotation = Math.max(-MAX_ROTATION, Math.min(MAX_ROTATION, s.angular));
            angular = (targetRotation - kinematicInfo.getRotation()) / TICK_DT;
        } else {
            linear = s.linear;
            angular = s.angular;
        }
        return new SteeringInfo(clampLength(linear, MAX_ACCELERATION), angular, SteeringInfo.SteeringType.Dynamic);
    }

    private static Vector2D clampLength(Vector2D v, double max) {
        double n = v.norm();
        return n > max ? v.times(max / n) : v;
    }

    private static boolean isFinite(double d) {
        return !Double.isNaN(d) && !Double.isInfinite(d);
    }

    void resetToKickOff() {
        staticInfo.setPosition(initialPosition.clone());
        kinematicInfo = KinematicInfo.Zero();
        stamina = MAX_STAMINA;
        fatigued = false;
    }

    // Test hooks.
    void setState(Vector2D position, Vector2D velocity) {
        staticInfo.setPosition(position);
        kinematicInfo = new KinematicInfo(velocity, 0);
    }
}
