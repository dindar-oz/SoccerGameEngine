package live.movement.behavior.kinematic;

import live.movement.behavior.KinematicBehavior;
import live.movement.core.Agent;
import live.movement.core.KinematicSteeringOutput;


/**
 * Kinematic: moves straight towards the target at once, at a speed that would reach it
 * in one second, but at most the character's max speed (so it slows down in the last
 * stretch instead of overshooting).
 */
public class KinematicSeek implements KinematicBehavior {

    private Agent target;

    public KinematicSeek(Agent target) {
        this.target = target;
    }

    @Override
    public KinematicSteeringOutput getSteering(Agent character) {
        return KinematicSteeringOutput.velocity(
                target.getPosition().minus(character.getPosition()).truncate(character.getMaxSpeed()));
    }

    public void setTarget(Agent target) {
        this.target = target;
    }
}
