package live.movement.behavior.steering;

import live.movement.behavior.SteeringBehavior;
import live.movement.core.Agent;
import live.movement.core.SteeringOutput;
import live.util.Vector2D;

/**
 * Accelerates towards the target: the acceleration (px/s^2) is the vector to the
 * target, limited to maxAcceleration.
 */
public class Seek implements SteeringBehavior {

    private Agent target;
    private final double maxAcceleration;

    /** @param maxAcceleration px/s^2 */
    public Seek(Agent target, double maxAcceleration) {
        this.target = target;
        this.maxAcceleration = maxAcceleration;
    }

    @Override
    public SteeringOutput getSteering(Agent character) {
        Vector2D linear = target.getPosition().minus(character.getPosition()).truncate(maxAcceleration);
        return SteeringOutput.linear(linear);
    }

    public void setTarget(Agent target) {
        this.target = target;
    }
}
