package soccer.internal;


import movement.KinematicInfo;
import movement.StaticInfo;
import movement.steering.SteeringBehavior;
import movement.steering.SteeringInfo;

import static soccer.api.GameRules.FATIGUE_DECELERATION;
import static soccer.api.GameRules.FATIGUE_SPEED;

/** Replaces the AI's steering while a player is fatigued: the player slows down to a stop. */
class FatigueBehavior implements SteeringBehavior {


    @Override
    public SteeringInfo getSteering(StaticInfo staticInfo, KinematicInfo kinematicInfo) {
        if (kinematicInfo.getVelocity().norm()> FATIGUE_SPEED)
        {
            return new SteeringInfo(kinematicInfo.getVelocity().opposite().normalize().times(FATIGUE_DECELERATION),0, SteeringInfo.SteeringType.Dynamic);
        }
        return SteeringInfo.getNoSteering();
    }


}
