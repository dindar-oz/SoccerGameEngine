package live.movement.behavior;

import live.movement.core.Agent;
import live.movement.core.SteeringOutput;

/**
 * A steering (dynamic) movement algorithm: it decides how the character should
 * accelerate; the velocity then changes gradually.
 *
 * Implement getSteering; the character is passed read-only.
 */
public interface SteeringBehavior extends MovementBehavior {

    SteeringOutput getSteering(Agent character);
}
