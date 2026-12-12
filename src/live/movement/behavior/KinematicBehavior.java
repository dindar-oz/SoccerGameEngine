package live.movement.behavior;

import live.movement.core.Agent;
import live.movement.core.KinematicSteeringOutput;

/**
 * A kinematic movement algorithm: it decides the velocity the character should move
 * with, which is taken at once (no acceleration).
 *
 * Implement getSteering; the character is passed read-only.
 */
public interface KinematicBehavior extends MovementBehavior {

    KinematicSteeringOutput getSteering(Agent character);
}
