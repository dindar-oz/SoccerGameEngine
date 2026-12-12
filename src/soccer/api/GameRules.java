package soccer.api;

import live.util.Vector2D;

/**
 * Every rule and physical constant of the game, in one place.
 *
 * <h2>Units and coordinates</h2>
 * <ul>
 *   <li>Positions are in pixels. The origin is the bottom-left corner of the pitch;
 *       x grows to the right and y grows upwards.</li>
 *   <li>Team (side) 0 defends the left goal (x = 0), team 1 defends the right goal (x = {@link #PITCH_WIDTH}).
 *       Teams switch sides at half time, so always use {@code me.getTeam()} and
 *       {@link GameView#getGoalCenter(int)} instead of hard-coding a direction.</li>
 *   <li>The units are the course framework's: pixels, seconds and radians. Speeds are in px/s,
 *       accelerations in px/s<sup>2</sup>, angles in radians (0 = along the x axis, counter-clockwise)
 *       and rotations in rad/s. Times are seconds of match time.</li>
 *   <li>The game advances in fixed ticks of {@link #TICK_DT} seconds ({@link #TICKS_PER_SECOND} per second),
 *       so an object moving at speed {@code v} travels {@code v * TICK_DT} pixels per tick.</li>
 * </ul>
 */
public final class GameRules {

    private GameRules() {
    }

    // ---------------------------------------------------------------- Time

    /** Simulation ticks per second of match time. */
    public static final int TICKS_PER_SECOND = 60;
    /** Seconds per tick. */
    public static final double TICK_DT = 1.0 / TICKS_PER_SECOND;
    /** Default length of one half, in seconds of match time. */
    public static final int DEFAULT_HALF_SECONDS = 60;

    // ---------------------------------------------------------------- Pitch

    public static final double PITCH_WIDTH = 1320;
    public static final double PITCH_HEIGHT = 720;
    /**
     * The ball bounces off walls this far outside the pitch lines. The goal lines between the
     * posts are open: there is no wall there, the ball goes into the goal.
     * Players are stopped where their centre is as close to a wall as the ball's centre can be,
     * so a player can always get to the ball, even in a corner.
     */
    public static final double WALL_MARGIN = 2;
    /** Size of the goal opening along the goal line (y axis), centred on the half-way height. */
    public static final double GOAL_WIDTH = 80;

    // Pitch markings (drawn only; they have no effect on the rules).
    public static final double CENTER_CIRCLE_RADIUS = 80;
    public static final double PENALTY_AREA_DEPTH = 200;
    public static final double PENALTY_AREA_WIDTH = 300;
    public static final double GOAL_AREA_DEPTH = 70;
    public static final double GOAL_AREA_WIDTH = 140;

    // ---------------------------------------------------------------- Players

    public static final int PLAYERS_PER_TEAM = 5;
    public static final double PLAYER_RADIUS = 10;
    /** Maximum player speed (px/s). */
    public static final double MAX_SPEED = 90;
    /**
     * Maximum player acceleration (px/s<sup>2</sup>). It applies to every kind of behaviour: the
     * velocity a KinematicBehavior asks for is turned into the acceleration needed to reach it,
     * limited to this value.
     */
    public static final double MAX_ACCELERATION = 900;
    /** Maximum rotation speed (rad/s). */
    public static final double MAX_ROTATION = 3;

    // ---------------------------------------------------------------- Stamina

    public static final double MAX_STAMINA = 200;
    public static final double MIN_STAMINA = 0;
    /** Stamina regained per second. */
    public static final double STAMINA_RECOVERY = 48;
    /**
     * Stamina lost per second, for every px/s of speed above {@link #FATIGUE_SPEED}
     * (in other words, per pixel run faster than that).
     */
    public static final double STAMINA_PENALTY = 0.1;
    /** Moving slower than this (px/s) costs no stamina. */
    public static final double FATIGUE_SPEED = 3;
    /** A player whose stamina drops below this becomes fatigued. */
    public static final double FATIGUE_STAMINA = 50;
    /** A fatigued player recovers once its stamina reaches this value. */
    public static final double FATIGUE_RECOVER_STAMINA = 60;
    /** While fatigued, a player ignores its AI and slows down with this deceleration (px/s<sup>2</sup>). */
    public static final double FATIGUE_DECELERATION = 540;

    // ---------------------------------------------------------------- Ball

    public static final double BALL_RADIUS = 5;
    /** Maximum ball speed (px/s). */
    public static final double MAX_BALL_SPEED = 450;
    /** Deceleration of a moving ball (px/s<sup>2</sup>). */
    public static final double BALL_FRICTION = 315;
    /**
     * Every tick the friction force is rotated by a random angle in
     * [-BALL_FRICTION_NOISE, BALL_FRICTION_NOISE] radians, so the ball's path is slightly unpredictable.
     */
    public static final double BALL_FRICTION_NOISE = 0.2;
    /** Below this speed (px/s) the ball stops. */
    public static final double MIN_BALL_SPEED = 0.003;

    // ---------------------------------------------------------------- Kicking

    /**
     * A player may kick when the distance between its centre and the ball's centre is less than this.
     * If several players can kick in the same tick, one of them is chosen at random.
     */
    public static final double KICK_DISTANCE = 2;

    /**
     * Probability that a kick attempt succeeds, given the kicker's current speed:
     * 1 when standing still, 0.5 at {@link #MAX_SPEED}.
     */
    public static double kickProbability(double playerSpeed) {
        double reference = 2 * MAX_SPEED;
        return Math.max(0, (reference - playerSpeed) / reference);
    }

    /**
     * A goal is scored when the ball is between the goal posts and its edge crosses the goal line
     * (the ball cannot cross completely because of the wall just behind the line).
     */
    public static boolean isGoalMouth(double y) {
        return y > (PITCH_HEIGHT - GOAL_WIDTH) / 2 && y < (PITCH_HEIGHT + GOAL_WIDTH) / 2;
    }

    // ---------------------------------------------------------------- Communication

    /** Longer messages are cut to this length. */
    public static final int MAX_MESSAGE_LENGTH = 256;

    // ---------------------------------------------------------------- Kick-off positions

    private static final double[][] LEFT_TEAM_START = {
            {60, 360}, {260, 160}, {260, 460}, {460, 160}, {460, 460}
    };

    /**
     * Kick-off position of a player. Player 0 starts in goal. The right team (side 1) uses
     * the mirror image of the left team's positions.
     */
    public static Vector2D initialPosition(int side, int index) {
        double[] p = LEFT_TEAM_START[index];
        double x = (side == 0) ? p[0] : PITCH_WIDTH - p[0];
        return new Vector2D(x, p[1]);
    }
}
