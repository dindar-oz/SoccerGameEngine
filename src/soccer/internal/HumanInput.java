package soccer.internal;

import live.util.Vector2D;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * The keyboard and mouse state of the person playing, shared between the game window (which
 * writes it on the Swing thread) and the {@link HumanTeam} (which reads it on its AI thread).
 * It only exists when a match has a human team and is shown in a window.
 */
final class HumanInput {
    volatile boolean up, down, left, right;
    /** Left mouse button: pass to the cursor. */
    volatile boolean pass;
    /** Right mouse button: shoot towards the cursor at full power. */
    volatile boolean shoot;
    /** The mouse cursor in pitch coordinates, or null if it is outside the window. */
    volatile Vector2D aim;

    /** Which player the person controls now (written by the team, read by the window to draw it). */
    volatile int controlledSide = -1, controlledIndex = -1;

    private final AtomicInteger switchRequests = new AtomicInteger();

    /** The direction of the movement keys, length 1, or zero if none (or opposite ones) are held. */
    Vector2D direction() {
        double x = (right ? 1 : 0) - (left ? 1 : 0);
        double y = (up ? 1 : 0) - (down ? 1 : 0); // pitch y grows upwards, like the screen's up key
        return new Vector2D(x, y).normalize();
    }

    boolean kickHeld() {
        return pass || shoot;
    }

    void requestSwitch() {
        switchRequests.incrementAndGet();
    }

    /** The number of switch requests (Q presses) since the last call. */
    int takeSwitchRequests() {
        return switchRequests.getAndSet(0);
    }

    /** Lets go of every key and button, for example when the window loses the focus. */
    void releaseAll() {
        up = down = left = right = false;
        pass = shoot = false;
    }
}
