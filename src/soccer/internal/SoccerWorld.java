package soccer.internal;

import live.util.Vector2D;
import soccer.api.GameView;
import soccer.api.Kick;
import soccer.api.PlayerAI;
import soccer.api.PlayerView;
import soccer.api.TeamFactory;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static soccer.api.GameRules.*;

/**
 * The simulation of one half. It has no graphics and advances in fixed ticks, so the same seed
 * and the same (deterministic) AIs always give the same game, on any machine.
 * <p>
 * Team index = side: team 0 defends the left goal, team 1 the right goal.
 */
public final class SoccerWorld {

    private final MatchConfig config;
    private final int half;
    private final int[] priorScore;
    private final int[] goals = new int[2];
    private final Random rng;

    private final SoccerBall ball;
    private final PlayerEntity[][] players = new PlayerEntity[2][PLAYERS_PER_TEAM];
    private final TeamController[] controllers = new TeamController[2];
    private int tick;
    private MatchListener listener = MatchListener.NONE;

    /**
     * @param teams      the team playing on each side
     * @param half       1 or 2
     * @param priorScore goals scored in earlier halves by the team now on each side
     */
    SoccerWorld(MatchConfig config, TeamFactory[] teams, int half, int[] priorScore, Random rng) {
        this.config = config;
        this.half = half;
        this.priorScore = priorScore.clone();
        this.rng = rng;

        Rectangle2D bounds = new Rectangle2D.Double(-WALL_MARGIN, -WALL_MARGIN,
                PITCH_WIDTH + 2 * WALL_MARGIN, PITCH_HEIGHT + 2 * WALL_MARGIN);
        // Players' centres may go as close to the walls as the ball's centre, so a player can
        // always get to the ball, also when it lies against a wall or in a corner.
        double grow = PLAYER_RADIUS - BALL_RADIUS;
        Rectangle2D playerBounds = new Rectangle2D.Double(bounds.getX() - grow, bounds.getY() - grow,
                bounds.getWidth() + 2 * grow, bounds.getHeight() + 2 * grow);
        ball = new SoccerBall(new Vector2D(PITCH_WIDTH / 2, PITCH_HEIGHT / 2), bounds, rng);

        for (int side = 0; side < 2; side++) {
            PlayerAI[] ais = new PlayerAI[PLAYERS_PER_TEAM];
            for (int i = 0; i < PLAYERS_PER_TEAM; i++) {
                players[side][i] = new PlayerEntity(side, i, playerBounds);
                ais[i] = createPlayer(teams[side], i);
            }
            controllers[side] = new TeamController(teams[side].getTeamName(), ais, config);
        }

        GameView view = snapshot();
        for (int side = 0; side < 2; side++)
            controllers[side].init(view, inputs(view, side));
    }

    private static PlayerAI createPlayer(TeamFactory team, int index) {
        PlayerAI ai;
        try {
            ai = team.createPlayer(index);
        } catch (RuntimeException e) {
            throw new IllegalStateException(team.getClass().getName() + ".createPlayer(" + index + ") failed", e);
        }
        if (ai == null)
            throw new IllegalStateException(team.getClass().getName() + ".createPlayer(" + index + ") returned null");
        return ai;
    }

    /** Advances the game by one tick. */
    public void step() {
        if (isFinished())
            return;

        GameView view = snapshot();
        TeamController.Decision[] decisions = new TeamController.Decision[2];
        for (int side = 0; side < 2; side++)
            decisions[side] = controllers[side].decide(view, inputs(view, side));

        for (int side = 0; side < 2; side++)
            for (int i = 0; i < PLAYERS_PER_TEAM; i++)
                players[side][i].step(decisions[side].steering[i], decisions[side].kinematic[i]);

        resolveKicks(decisions);
        ball.step();
        checkGoal();
        tick++;
    }

    private void resolveKicks(TeamController.Decision[] decisions) {
        List<PlayerEntity> kickers = new ArrayList<>();
        List<Kick> kicks = new ArrayList<>();
        Vector2D ballPosition = ball.getPosition();
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < PLAYERS_PER_TEAM; i++) {
                Kick kick = decisions[side].kicks[i];
                PlayerEntity p = players[side][i];
                if (kick != null && !kick.isNone()
                        && p.getPosition().minus(ballPosition).length() < KICK_DISTANCE) {
                    kickers.add(p);
                    kicks.add(kick);
                }
            }
        }
        if (kickers.isEmpty())
            return;

        int chosen = rng.nextInt(kickers.size());
        double speed = kickers.get(chosen).getVelocity().length();
        if (rng.nextDouble() <= kickProbability(speed) && ball.kick(kicks.get(chosen).getVelocity()))
            listener.kick(ball.getVelocity().length());
    }

    private void checkGoal() {
        Vector2D p = ball.getPosition();
        if (!isGoalMouth(p.y()))
            return;
        if (p.x() + BALL_RADIUS > PITCH_WIDTH)
            goalScored(0);
        else if (p.x() - BALL_RADIUS < 0)
            goalScored(1);
    }

    private void goalScored(int side) {
        goals[side]++;
        listener.goal(side);
        if (config.verbose)
            System.out.println("GOAL! " + controllers[side].getTeamName() + "  (" + scoreText() + ")");
        ball.resetToKickOff();
        for (PlayerEntity[] team : players)
            for (PlayerEntity p : team)
                p.resetToKickOff();
    }

    private String scoreText() {
        return controllers[0].getTeamName() + " " + (priorScore[0] + goals[0]) + " - "
                + (priorScore[1] + goals[1]) + " " + controllers[1].getTeamName();
    }

    /** A read-only snapshot of the current state, as the AIs see it. */
    public GameView snapshot() {
        PlayerView[][] views = new PlayerView[2][PLAYERS_PER_TEAM];
        for (int side = 0; side < 2; side++)
            for (int i = 0; i < PLAYERS_PER_TEAM; i++)
                views[side][i] = players[side][i].view();
        int[] score = {priorScore[0] + goals[0], priorScore[1] + goals[1]};
        return new GameView(ball.getPosition(), ball.getVelocity(), views, score, half, tick,
                config.halfDurationTicks);
    }

    /** The players of one side, as their AIs see them (the same objects as in {@code view}). */
    private static PlayerView[] inputs(GameView view, int side) {
        PlayerView[] in = new PlayerView[PLAYERS_PER_TEAM];
        for (int i = 0; i < PLAYERS_PER_TEAM; i++)
            in[i] = view.getPlayer(side, i);
        return in;
    }

    void setListener(MatchListener listener) {
        this.listener = listener == null ? MatchListener.NONE : listener;
    }

    public boolean isFinished() {
        return tick >= config.halfDurationTicks || getDisqualifiedSide() >= 0;
    }

    /** The side that was disqualified, or -1. */
    public int getDisqualifiedSide() {
        for (int side = 0; side < 2; side++)
            if (controllers[side].isDisqualified())
                return side;
        return -1;
    }

    /** Goals scored in this half by the team on {@code side}. */
    public int getGoals(int side) {
        return goals[side];
    }

    public int getTick() {
        return tick;
    }

    public int getHalf() {
        return half;
    }

    public String getTeamName(int side) {
        return controllers[side].getTeamName();
    }

    public List<DebugShape> getDebugShapes(int side) {
        return controllers[side].getDebugShapes();
    }

    int getTimeouts(int side) {
        return controllers[side].getTimeouts();
    }

    int getErrors(int side) {
        return controllers[side].getErrors();
    }

    void shutdown() {
        for (TeamController c : controllers)
            c.shutdown();
    }

    // Test hooks.
    SoccerBall ball() {
        return ball;
    }

    PlayerEntity player(int side, int index) {
        return players[side][index];
    }
}
