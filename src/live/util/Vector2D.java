package live.util;

/**
 * An immutable 2D vector, also used for positions. All operations return a new vector.
 */
public record Vector2D(double x, double y) {

    public static final Vector2D ZERO = new Vector2D(0, 0);

    /** A vector of the given length pointing in the given direction (radians, counter-clockwise from the x axis). */
    public static Vector2D fromAngle(double angle, double length) {
        return new Vector2D(Math.cos(angle) * length, Math.sin(angle) * length);
    }

    public Vector2D plus(Vector2D other) {
        return new Vector2D(x + other.x, y + other.y);
    }

    public Vector2D minus(Vector2D other) {
        return new Vector2D(x - other.x, y - other.y);
    }

    public Vector2D times(double factor) {
        return new Vector2D(x * factor, y * factor);
    }

    public double length() {
        return Math.sqrt(x * x + y * y);
    }

    public double lengthSquared() {
        return x * x + y * y;
    }

    public double distanceTo(Vector2D other) {
        return minus(other).length();
    }

    public double dot(Vector2D other) {
        return x * other.x + y * other.y;
    }

    /** The direction of the vector in radians, in (-pi, pi]; 0 for the zero vector. */
    public double angle() {
        return Math.atan2(y, x);
    }

    /** The vector with length 1 in the same direction; the zero vector stays zero (no NaN). */
    public Vector2D normalize() {
        double length = length();
        return length == 0 ? ZERO : new Vector2D(x / length, y / length);
    }

    /** The same vector, but not longer than maxLength. */
    public Vector2D truncate(double maxLength) {
        double length = length();
        return length > maxLength ? times(maxLength / length) : this;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ")";
    }
}
