package soccer.api;

import math.geom2d.Vector2D;

import java.awt.Color;

/**
 * Draws on top of the pitch, in pitch coordinates, to help you see what your AI is thinking.
 * Drawings last for one tick only; draw them again in every {@link PlayerAI#debugDraw} call.
 * Press D in the game window to show or hide them.
 */
public interface DebugGraphics {
    void line(Vector2D from, Vector2D to, Color color);

    void circle(Vector2D center, double radius, Color color);

    void text(Vector2D position, String text, Color color);
}
