package soccer.teams.tactical;

import math.geom2d.Vector2D;
import movement.steering.SteeringBehavior;
import movement.steering.SteeringInfo;
import soccer.api.*;

import java.awt.Color;

import static soccer.api.GameRules.*;

/**
 * One player of the tactical team. Player 0 keeps goal, 1 and 2 defend, 3 and 4 attack.
 * Whoever can reach the ball first goes for it; the others hold their formation position.
 */
final class TacticalPlayerAI implements PlayerAI {
    /** Only plan a kick when the ball could be within reach after this tick's move. */
    private static final double PLAN_DISTANCE = KICK_DISTANCE + MAX_SPEED * TICK_DT + 2;
    /** Braking deceleration used when arriving somewhere (a little below the maximum, for safety). */
    private static final double BRAKING = 0.9 * MAX_ACCELERATION;

    private final int index;
    private final TeamBrain brain;
    private Vector2D target;
    private KickPlanner.Plan lastPlan;

    TacticalPlayerAI(int index, TeamBrain brain) {
        this.index = index;
        this.brain = brain;
    }

    @Override
    public SteeringBehavior getSteering(PlayerView me, GameView game) {
        brain.update(me, game);
        if (index == brain.chaser || index == brain.supporter) {
            target = brain.interceptPoint(index);
        } else if (index == 0 && brain.threat) {
            target = brain.interceptPoint(0);
        } else {
            target = brain.formationTarget(index, game);
        }
        return goTo(target);
    }

    @Override
    public Kick getKick(PlayerView me, GameView game) {
        lastPlan = null;
        if (me.getPosition().minus(game.getBallPosition()).norm() > PLAN_DISTANCE)
            return Kick.none();
        lastPlan = brain.kickPlan(game);
        return lastPlan.toKick();
    }

    /** Runs to {@code target} as fast as possible and stops on it. */
    private static SteeringBehavior goTo(Vector2D target) {
        return (staticInfo, kinematicInfo) -> {
            Vector2D d = target.minus(staticInfo.getPosition());
            double dist = d.norm();
            if (dist < 1e-6)
                return new SteeringInfo(new Vector2D(0, 0), 0, SteeringInfo.SteeringType.Kinematic);
            double speed = Math.min(MAX_SPEED, Math.min(Math.sqrt(2 * BRAKING * dist), dist / TICK_DT));
            return new SteeringInfo(d.times(speed / dist), 0, SteeringInfo.SteeringType.Kinematic);
        };
    }

    @Override
    public void debugDraw(PlayerView me, GameView game, DebugGraphics g) {
        if (target == null)
            return;
        boolean chasing = index == brain.chaser || index == brain.supporter;
        g.line(me.getPosition(), target, chasing ? Color.YELLOW : new Color(255, 255, 255, 60));
        if (chasing)
            g.circle(target, 4, Color.YELLOW);
        if (index == brain.chaser) {
            // The predicted ball path.
            BallPath path = brain.path;
            for (int k = 5; k <= Math.min(path.stopTick, 60); k += 5)
                g.circle(path.at(k), 1.5, Color.WHITE);
        }
        if (lastPlan != null)
            g.text(me.getPosition().plus(new Vector2D(12, 12)), lastPlan.label, Color.CYAN);
    }
}
