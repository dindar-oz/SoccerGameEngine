package soccer.student;


import movement.steering.SteeringBehavior;
import soccer.api.*;

import java.awt.Color;

public class YourAI implements PlayerAI {


    @Override
    public void init(PlayerView me, GameView game) {
        // TODO: Whatever you want to do at the beginning of each half do here
    }

    @Override
    public SteeringBehavior getSteering(PlayerView me, GameView game) {
        // TODO: Returns the steering behavior (movement) of the player
        //       Currently it always returns no steering (null).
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
        // Example: draw a line from this player to the ball. Press D in the game window to toggle.
        g.line(me.getPosition(), game.getBallPosition(), Color.WHITE);
    }
}
