package soccer.student;


import live.movement.behavior.MovementBehavior;
import soccer.api.*;

import java.awt.Color;

public class YourAI implements PlayerAI {


    @Override
    public void init(PlayerView me, GameView game) {
        // TODO: Whatever you want to do at the beginning of each half do here
    }

    @Override
    public MovementBehavior getBehavior(PlayerView me, GameView game) {
        // TODO: Return the movement behaviour of the player: a SteeringBehavior or a
        //       KinematicBehavior of the course framework, e.g.
        //           return new Seek(Agent.at(game.getBallPosition()), GameRules.MAX_ACCELERATION);
        //       (imports: live.movement.behavior.steering.Seek, live.movement.core.Agent)
        //       Currently it returns null: no acceleration.
        return null;
    }

    @Override
    public Kick getKick(PlayerView me, GameView game) {
        // TODO: Returns what the player does with the ball when it can kick it
        //       Currently it never kicks.
        return Kick.none();
    }

    @Override
    public String talk(PlayerView me, GameView game) {
        // TODO: Return a message for your teammates when certain conditions are true
        //       (null or "" means say nothing)
        return null;
    }

    @Override
    public void hear(int senderIndex, String message) {
        // TODO: Implement the necessary updates (if any)
        //       when the player hears a message from the teammate with senderIndex
    }

    @Override
    public void debugDraw(PlayerView me, GameView game, DebugGraphics g) {
        // Example: draw a line from this player to the ball. Press V in the game window to toggle.
        g.line(me.getPosition(), game.getBallPosition(), Color.WHITE);
    }
}
