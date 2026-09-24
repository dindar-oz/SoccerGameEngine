package soccer.api;

import movement.steering.SteeringBehavior;

/**
 * The brain of one player. The engine creates one instance per player (see {@link TeamFactory})
 * and calls it once per tick, in this order:
 * <ol>
 *   <li>{@link #hear} for every message a teammate sent in the previous tick,</li>
 *   <li>{@link #getSteering}, then the returned behaviour is evaluated to get the movement,</li>
 *   <li>{@link #getKick},</li>
 *   <li>{@link #talk},</li>
 *   <li>{@link #debugDraw} (only when the game is drawn on screen).</li>
 * </ol>
 *
 * <h2>Time limit</h2>
 * All calls for all players of a team share a time budget per tick (20 ms by default, see
 * {@code --ai-budget-ms}). If a team goes over it, its players do nothing for that tick.
 * A team that goes over too often (see {@code --max-timeouts}) is disqualified.
 *
 * <h2>Exceptions</h2>
 * An exception thrown by any method is printed with its stack trace and counted. The player
 * does nothing for that part of the tick and the game continues.
 *
 * <h2>Threads</h2>
 * All the players of one team are called from the same thread, one after another, so they can
 * safely share data (for example an object created in your {@link TeamFactory}).
 */
public interface PlayerAI {

    /** Called once, before the first tick of each half. */
    default void init(PlayerView me, GameView game) {
    }

    /**
     * How the player should move this tick. The engine evaluates the behaviour with a copy of the
     * player's current state, so changing that state inside the behaviour has no effect.
     * Returning {@code null} means no steering.
     */
    SteeringBehavior getSteering(PlayerView me, GameView game);

    /**
     * What to do with the ball if this player can kick it this tick
     * (see {@link GameRules#KICK_DISTANCE} and {@link GameRules#kickProbability}).
     * Returning {@code null} or {@link Kick#none()} leaves the ball alone.
     */
    Kick getKick(PlayerView me, GameView game);

    /**
     * A message for your teammates, delivered to all of them (not to yourself) before the next tick.
     * Return {@code null} or an empty string to say nothing.
     */
    default String talk(PlayerView me, GameView game) {
        return null;
    }

    /** Receives a message that the teammate with index {@code senderIndex} sent in the previous tick. */
    default void hear(int senderIndex, String message) {
    }

    /** Draw debug information on the pitch. Called only when the game is shown on screen. */
    default void debugDraw(PlayerView me, GameView game, DebugGraphics g) {
    }
}
