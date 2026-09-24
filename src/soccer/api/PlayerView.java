package soccer.api;

import math.geom2d.Vector2D;

/**
 * Read-only snapshot of one player, taken at the start of the current tick.
 * Changing it has no effect on the game.
 */
public final class PlayerView {
    private final int team;
    private final int index;
    private final Vector2D position;
    private final Vector2D velocity;
    private final double orientation;
    private final double stamina;
    private final boolean fatigued;
    private final Vector2D initialPosition;

    public PlayerView(int team, int index, Vector2D position, Vector2D velocity, double orientation,
                      double stamina, boolean fatigued, Vector2D initialPosition) {
        this.team = team;
        this.index = index;
        this.position = position;
        this.velocity = velocity;
        this.orientation = orientation;
        this.stamina = stamina;
        this.fatigued = fatigued;
        this.initialPosition = initialPosition;
    }

    /** The side this player plays on this half: 0 defends the left goal, 1 the right goal. */
    public int getTeam() {
        return team;
    }

    /** Index of the player in its team, 0 to {@link GameRules#PLAYERS_PER_TEAM} - 1. */
    public int getIndex() {
        return index;
    }

    public Vector2D getPosition() {
        return position;
    }

    public Vector2D getVelocity() {
        return velocity;
    }

    /** Facing direction in radians. */
    public double getOrientation() {
        return orientation;
    }

    public double getStamina() {
        return stamina;
    }

    /** True while the player is too tired to follow its AI (see {@link GameRules#FATIGUE_STAMINA}). */
    public boolean isFatigued() {
        return fatigued;
    }

    /** Kick-off position; players return here after every goal. */
    public Vector2D getInitialPosition() {
        return initialPosition;
    }

    @Override
    public String toString() {
        return "Player[team=" + team + ", index=" + index + ", pos=" + position + "]";
    }
}
