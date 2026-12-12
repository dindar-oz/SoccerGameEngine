package live.movement.behavior.steering;

import live.movement.behavior.SteeringBehavior;
import live.movement.core.Agent;
import live.movement.core.SteeringOutput;
import live.util.Vector2D;

/**
 * Moves towards the target and slows down to stop on it: full speed outside the
 * slow-down radius, proportionally slower inside it, and stop within the target radius.
 * The full speed is the character's max speed.
 */
public class Arrive implements SteeringBehavior {

    private Agent target;
    private final double maxAcceleration;

    private double targetRadius = 1;          // px
    private double slowDownRadius = 50;       // px
    private double timeToTarget = 0.01;       // s: how fast to reach the wanted velocity

    /** @param maxAcceleration px/s^2 */
    public Arrive(Agent target, double maxAcceleration) {
        this.target = target;
        this.maxAcceleration = maxAcceleration;
    }

    @Override
    public SteeringOutput getSteering(Agent character) {
        Vector2D direction = target.getPosition().minus(character.getPosition());
        double distance = direction.length();

        double targetSpeed;
        if (distance < targetRadius)
            targetSpeed = 0;
        else if (distance < slowDownRadius)
            targetSpeed = character.getMaxSpeed() * distance / slowDownRadius;
        else
            targetSpeed = character.getMaxSpeed();

        Vector2D targetVelocity = direction.normalize().times(targetSpeed);

        Vector2D linear = targetVelocity.minus(character.getVelocity()).times(1 / timeToTarget);
        return SteeringOutput.linear(linear.truncate(maxAcceleration));
    }

    public void setTarget(Agent target) {
        this.target = target;
    }
}
