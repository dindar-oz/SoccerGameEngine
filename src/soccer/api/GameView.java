package soccer.api;

import live.movement.core.Agent;
import live.util.Vector2D;

/**
 * Read-only snapshot of the whole game, taken at the start of the current tick.
 * Every player of both teams sees the same snapshot. Changing it has no effect on the game.
 */
public final class GameView {
    private final Vector2D ballPosition;
    private final Vector2D ballVelocity;
    private final PlayerView[][] players;
    private final int[] score;
    private final int half;
    private final int elapsedTicks;
    private final int halfDurationTicks;

    public GameView(Vector2D ballPosition, Vector2D ballVelocity, PlayerView[][] players,
                    int[] score, int half, int elapsedTicks, int halfDurationTicks) {
        this.ballPosition = ballPosition;
        this.ballVelocity = ballVelocity;
        this.players = new PlayerView[][]{players[0].clone(), players[1].clone()};
        this.score = score.clone();
        this.half = half;
        this.elapsedTicks = elapsedTicks;
        this.halfDurationTicks = halfDurationTicks;
    }

    public Vector2D getBallPosition() {
        return ballPosition;
    }

    public Vector2D getBallVelocity() {
        return ballVelocity;
    }

    /** The ball as a movement target, for example {@code new Pursue(game.getBall(), MAX_ACCELERATION)}. */
    public Agent getBall() {
        return new Agent() {
            @Override
            public Vector2D getPosition() {
                return ballPosition;
            }

            @Override
            public double getOrientation() {
                return ballVelocity.angle();
            }

            @Override
            public Vector2D getVelocity() {
                return ballVelocity;
            }

            @Override
            public double getRotation() {
                return 0;
            }

            @Override
            public double getMaxSpeed() {
                return GameRules.MAX_BALL_SPEED;
            }
        };
    }

    public int getPlayerCount(int team) {
        return players[team].length;
    }

    public PlayerView getPlayer(int team, int index) {
        return players[team][index];
    }

    /** Returns the other team. */
    public int opponent(int team) {
        return 1 - team;
    }

    /** Centre of the goal that {@code team} defends. */
    public Vector2D getGoalCenter(int team) {
        return new Vector2D(team == 0 ? 0 : GameRules.PITCH_WIDTH, GameRules.PITCH_HEIGHT / 2);
    }

    /** Centre of the goal that {@code team} attacks. */
    public Vector2D getOpponentGoalCenter(int team) {
        return getGoalCenter(opponent(team));
    }

    public double getWidth() {
        return GameRules.PITCH_WIDTH;
    }

    public double getHeight() {
        return GameRules.PITCH_HEIGHT;
    }

    /** Goals scored in the whole match (both halves) by the team currently playing as {@code team}. */
    public int getScore(int team) {
        return score[team];
    }

    /** 1 for the first half, 2 for the second. */
    public int getHalf() {
        return half;
    }

    /** Ticks played in the current half. */
    public int getElapsedTicks() {
        return elapsedTicks;
    }

    /** Ticks left in the current half. */
    public int getRemainingTicks() {
        return halfDurationTicks - elapsedTicks;
    }

    public int getHalfDurationTicks() {
        return halfDurationTicks;
    }
}
