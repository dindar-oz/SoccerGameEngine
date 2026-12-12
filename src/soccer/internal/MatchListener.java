package soccer.internal;

/**
 * Hears what happens in a match, for example to play sounds. The simulation never depends on
 * a listener: headless matches and tournaments use {@link #NONE}.
 * Called on the thread that steps the match.
 */
public interface MatchListener {

    MatchListener NONE = new MatchListener() {
    };

    /** The ball was kicked; {@code speed} is its new speed (px/s). */
    default void kick(double speed) {
    }

    /** The team on {@code side} scored. */
    default void goal(int side) {
    }

    /** The first half is over; the second half starts on the next step. */
    default void halfTime() {
    }

    /** The match is over (played to the end or decided by a disqualification). */
    default void fullTime() {
    }
}
