package movement.steering;


import movement.KinematicInfo;
import movement.StaticInfo;
import util.RandomUtils;

import java.util.Random;


public class Friction implements SteeringBehavior {
    private static final double MinSpeed = 0.0001;
    /** Maximum deviation (radians) of the friction force from the direction opposite to the velocity. */
    public static final double NoiseRange = 0.2;
    private final double frictionCoefficient;
    private final Random rng;

    public Friction(double frictionCoefficient) {
        this(frictionCoefficient, RandomUtils.generator());
    }

    public Friction(double frictionCoefficient, Random rng) {
        this.frictionCoefficient = frictionCoefficient;
        this.rng = rng;
    }

    @Override
    public SteeringInfo getSteering(StaticInfo staticInfo, KinematicInfo kinematicInfo) {
        if (kinematicInfo.getVelocity().norm()>MinSpeed) {
            // Symmetric noise in [-NoiseRange, NoiseRange], so the ball does not curve to one side.
            double noise = NoiseRange * (2 * rng.nextDouble() - 1);
            return new SteeringInfo(kinematicInfo.getVelocity().opposite().normalize().times(frictionCoefficient).rotate(noise), 0, SteeringInfo.SteeringType.Dynamic);

        }
        return SteeringInfo.getNoSteering();
    }


}
