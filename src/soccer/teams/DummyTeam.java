package soccer.teams;

import live.movement.behavior.MovementBehavior;
import soccer.api.*;

/** Reference team: players stand still and kick the ball at the opponent's goal if it reaches them. */
public class DummyTeam implements TeamFactory {

    @Override
    public String getTeamName() {
        return "Dummy";
    }

    @Override
    public PlayerAI createPlayer(int index) {
        return new PlayerAI() {
            @Override
            public MovementBehavior getBehavior(PlayerView me, GameView game) {
                return null;
            }

            @Override
            public Kick getKick(PlayerView me, GameView game) {
                return Kick.towards(game.getBallPosition(), game.getOpponentGoalCenter(me.getTeam()), GameRules.MAX_BALL_SPEED);
            }
        };
    }
}
