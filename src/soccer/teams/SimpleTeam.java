package soccer.teams;

import movement.steering.Seek;
import movement.steering.SteeringBehavior;
import soccer.api.*;

/** Reference team: every player runs to the ball and kicks it at the opponent's goal. */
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
        public SteeringBehavior getSteering(PlayerView me, GameView game) {
            return new Seek(game.getBallPosition());
        }

        @Override
        public Kick getKick(PlayerView me, GameView game) {
            return Kick.towards(game.getBallPosition(), game.getOpponentGoalCenter(me.getTeam()), GameRules.MAX_BALL_SPEED);
        }
    }
}
