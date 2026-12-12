package soccer.teams;

import live.movement.behavior.MovementBehavior;
import live.movement.behavior.steering.Pursue;
import soccer.api.*;

/** Reference team: every player pursues the ball and kicks it at the opponent's goal. */
public class SimpleTeam implements TeamFactory {

    @Override
    public String getTeamName() {
        return "Simple";
    }

    @Override
    public PlayerAI createPlayer(int index) {
        return new SimplePlayerAI();
    }

    static class SimplePlayerAI implements PlayerAI {

        @Override
        public MovementBehavior getBehavior(PlayerView me, GameView game) {
            return new Pursue(game.getBall(), GameRules.MAX_ACCELERATION);
        }

        @Override
        public Kick getKick(PlayerView me, GameView game) {
            return Kick.towards(game.getBallPosition(), game.getOpponentGoalCenter(me.getTeam()), GameRules.MAX_BALL_SPEED);
        }
    }
}
