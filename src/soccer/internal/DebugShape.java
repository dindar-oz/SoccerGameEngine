package soccer.internal;

import math.geom2d.Vector2D;
import soccer.api.DebugGraphics;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One debug drawing recorded by an AI, drawn later by the renderer. */
public final class DebugShape {
    public enum Kind {LINE, CIRCLE, TEXT}

    public final Kind kind;
    public final Vector2D a;
    public final Vector2D b;
    public final double radius;
    public final String text;
    public final Color color;

    private DebugShape(Kind kind, Vector2D a, Vector2D b, double radius, String text, Color color) {
        this.kind = kind;
        this.a = a;
        this.b = b;
        this.radius = radius;
        this.text = text;
        this.color = color == null ? Color.WHITE : color;
    }

    /** Records the drawing calls of the AIs of one team during one tick. */
    static final class Recorder implements DebugGraphics {
        private static final int MAX_SHAPES = 500;
        private final List<DebugShape> shapes = new ArrayList<>();

        @Override
        public void line(Vector2D from, Vector2D to, Color color) {
            if (from != null && to != null)
                add(new DebugShape(Kind.LINE, from, to, 0, null, color));
        }

        @Override
        public void circle(Vector2D center, double radius, Color color) {
            if (center != null)
                add(new DebugShape(Kind.CIRCLE, center, null, radius, null, color));
        }

        @Override
        public void text(Vector2D position, String text, Color color) {
            if (position != null && text != null)
                add(new DebugShape(Kind.TEXT, position, null, 0, text, color));
        }

        private void add(DebugShape shape) {
            if (shapes.size() < MAX_SHAPES)
                shapes.add(shape);
        }

        List<DebugShape> shapes() {
            return Collections.unmodifiableList(new ArrayList<>(shapes));
        }
    }
}
