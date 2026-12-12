package soccer.internal;

import live.movement.core.Kinematic;
import live.movement.core.KinematicSteeringOutput;
import live.movement.core.SteeringOutput;
import live.util.Vector2D;
import soccer.api.PlayerView;

import java.awt.geom.Rectangle2D;

import static soccer.api.GameRules.*;

/**
 * The physical player on the pitch: a framework {@link Kinematic} moved by the game's rules.
 * Whatever its AI asks for, the acceleration is limited to MAX_ACCELERATION and the speed to
 * MAX_SPEED, and a fatigued player only slows down.
 */
final class PlayerEntity {
    final int team;
    final int index;
    private final Vector2D initialPosition;
    private final Walls walls;
    private final Kinematic kinematic;
    double stamina = MAX_STAMINA;
    boolean fatigued = false;

    PlayerEntity(int team, int index, Rectangle2D bounds) {
        this.team = team;
        this.index = index;
        this.initialPosition = initialPosition(team, index);
        this.walls = new Walls(bounds, false);
        this.kinematic = new Kinematic(initialPosition);
    }

    PlayerView view() {
        return new PlayerView(team, index, kinematic.getPosition(), kinematic.getVelocity(),
                kinematic.getOrientation(), kinematic.getRotation(), stamina, fatigued, initialPosition);
    }

    Vector2D getPosition() {
        return kinematic.getPosition();
    }

    Vector2D getVelocity() {
        return kinematic.getVelocity();
    }

    /**
     * Advances the player by one tick. The AI asked for {@code steering} (an acceleration) or
     * {@code kinematicRequest} (a velocity); both may be null.
     */
    void step(SteeringOutput steering, KinematicSteeringOutput kinematicRequest) {
        updateStamina();
        SteeringOutput applied = fatigued ? fatigueSteering() : limit(steering, kinematicRequest);
        kinematic.update(applied, MAX_SPEED, TICK_DT);

        double rotation = kinematic.getRotation();
        if (Math.abs(rotation) > MAX_ROTATION)
            kinematic.setRotation(Math.signum(rotation) * MAX_ROTATION);
        // A player faces the direction it moves in, as the framework's MovingEntity does by default.
        if (kinematic.getVelocity().length() > 1e-3)
            kinematic.setOrientation(kinematic.getVelocity().angle());

        walls.handle(kinematic, PLAYER_RADIUS);
    }

    private void updateStamina() {
        double speed = kinematic.getVelocity().length();
        double perSecond = STAMINA_RECOVERY;
        if (speed > FATIGUE_SPEED)
            perSecond -= STAMINA_PENALTY * (speed - FATIGUE_SPEED);
        stamina = Math.max(MIN_STAMINA, Math.min(MAX_STAMINA, stamina + perSecond * TICK_DT));

        if (stamina < FATIGUE_STAMINA)
            fatigued = true;
        else if (stamina >= FATIGUE_RECOVER_STAMINA)
            fatigued = false;
    }

    /** Brakes with FATIGUE_DECELERATION, but never so hard that the player moves backwards. */
    private SteeringOutput fatigueSteering() {
        Vector2D v = kinematic.getVelocity();
        double speed = v.length();
        if (speed <= FATIGUE_SPEED)
            return SteeringOutput.NONE;
        double braking = Math.min(FATIGUE_DECELERATION, speed / TICK_DT);
        return SteeringOutput.linear(v.normalize().times(-braking));
    }

    /**
     * Turns what the AI asked for into an acceleration that respects MAX_ACCELERATION.
     * A requested velocity becomes the acceleration needed to reach it in one tick.
     */
    private SteeringOutput limit(SteeringOutput s, KinematicSteeringOutput k) {
        Vector2D linear;
        double angular;
        if (s != null && s.linear() != null && isFinite(s.linear()) && Double.isFinite(s.angular())) {
            linear = s.linear();
            angular = s.angular();
        } else if (k != null && k.velocity() != null && isFinite(k.velocity()) && Double.isFinite(k.rotation())) {
            Vector2D target = k.velocity().truncate(MAX_SPEED);
            linear = target.minus(kinematic.getVelocity()).times(1 / TICK_DT);
            double targetRotation = Math.max(-MAX_ROTATION, Math.min(MAX_ROTATION, k.rotation()));
            angular = (targetRotation - kinematic.getRotation()) / TICK_DT;
        } else {
            return SteeringOutput.NONE;
        }
        return new SteeringOutput(linear.truncate(MAX_ACCELERATION), angular);
    }

    private static boolean isFinite(Vector2D v) {
        return Double.isFinite(v.x()) && Double.isFinite(v.y());
    }

    void resetToKickOff() {
        kinematic.set(new Kinematic(initialPosition));
        stamina = MAX_STAMINA;
        fatigued = false;
    }

    // Test hooks.
    void setState(Vector2D position, Vector2D velocity) {
        kinematic.setPosition(position);
        kinematic.setVelocity(velocity);
        kinematic.setRotation(0);
    }
}
