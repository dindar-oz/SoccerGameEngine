package live.movement.behavior.steering;

import live.movement.behavior.SteeringBehavior;
import live.movement.core.Agent;
import live.movement.core.SteeringOutput;
import live.util.Vector2D;

/**
 * Arrives at where the target will be, predicting its position from its current velocity
 * (Millington 3.3.8). The lookahead is the time the character needs to cover the distance
 * at its current speed, but at most maxPrediction seconds.
 */
public class Pursue implements SteeringBehavior {

    /** Seconds; the lookahead when the character is too slow for a shorter estimate. */
    public static final double DEFAULT_MAX_PREDICTION = 10;

    private final Agent target;
    private final Arrive arrive;
    private final double maxPrediction;

    /** @param maxAcceleration px/s^2 */
    public Pursue(Agent target, double maxAcceleration) {
        this(target, maxAcceleration, DEFAULT_MAX_PREDICTION);
    }

    /** @param maxAcceleration px/s^2;  @param maxPrediction s */
    public Pursue(Agent target, double maxAcceleration, double maxPrediction) {
        this.target = target;
        this.arrive = new Arrive(target, maxAcceleration);
        this.maxPrediction = maxPrediction;
    }

    @Override
    public SteeringOutput getSteering(Agent character) {
        Vector2D predicted = target.getPosition().plus(target.getVelocity().times(predictionTime(character)));
        arrive.setTarget(Agent.at(predicted));
        return arrive.getSteering(character);
    }

    /** Seconds to look ahead: distance / speed, at most maxPrediction. */
    double predictionTime(Agent character) {
        double distance = target.getPosition().distanceTo(character.getPosition());
        double speed = character.getVelocity().length();
        if (speed <= distance / maxPrediction)
            return maxPrediction;
        return distance / speed;
    }
}
