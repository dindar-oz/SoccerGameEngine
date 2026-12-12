package soccer.internal;

import soccer.api.TeamFactory;
import util.RandomUtils;

import java.util.Random;

/**
 * A match of two halves between team A and team B. Team A starts on the left (side 0);
 * the teams swap sides for the second half. Each half gets freshly created players.
 */
public final class Match {
    private final TeamFactory teamA;
    private final TeamFactory teamB;
    private final MatchConfig config;
    private final Random rng;

    /** Goals of A and B. */
    private final int[] goals = new int[2];
    private final int[] timeouts = new int[2];
    private final int[] errors = new int[2];
    private String disqualified;

    private SoccerWorld world;
    private boolean finished;
    private MatchListener listener = MatchListener.NONE;

    /** @throws IllegalArgumentException if both teams are human teams (only one person can play) */
    public Match(TeamFactory teamA, TeamFactory teamB, MatchConfig config) {
        if (teamA instanceof HumanTeam && teamB instanceof HumanTeam)
            throw new IllegalArgumentException(HumanTeam.ONLY_ONE);
        this.teamA = teamA;
        this.teamB = teamB;
        this.config = config;
        this.rng = new Random(config.seed);
        RandomUtils.setSeed(config.seed);
        world = createHalf(1);
    }

    /** Which team plays on {@code side} in the current half: 0 for A, 1 for B. */
    public int teamOnSide(int side) {
        return (world.getHalf() == 1) ? side : 1 - side;
    }

    private SoccerWorld createHalf(int half) {
        TeamFactory[] bySide = (half == 1)
                ? new TeamFactory[]{teamA, teamB}
                : new TeamFactory[]{teamB, teamA};
        int[] prior = (half == 1) ? new int[]{0, 0} : new int[]{goals[1], goals[0]};
        if (config.verbose)
            System.out.println("--- Half " + half + ": " + bySide[0].getTeamName() + " (left) vs "
                    + bySide[1].getTeamName() + " (right)");
        SoccerWorld w = new SoccerWorld(config, bySide, half, prior, rng);
        w.setListener(listener);
        return w;
    }

    /** Tells {@code listener} about kicks, goals, half time and full time. */
    public void setListener(MatchListener listener) {
        this.listener = listener == null ? MatchListener.NONE : listener;
        world.setListener(this.listener);
    }

    /** Advances the match by one tick; moves on to the second half or ends the match when needed. */
    public void step() {
        if (finished)
            return;
        world.step();
        if (!world.isFinished())
            return;

        if (world.getHalf() == 1 && world.getDisqualifiedSide() < 0) {
            endHalf();
            if (config.verbose)
                System.out.println("HALF TIME: " + teamA.getTeamName() + " " + goals[0] + " - "
                        + goals[1] + " " + teamB.getTeamName());
            listener.halfTime();
            world = createHalf(2);
        } else {
            finish();
            listener.fullTime();
        }
    }

    /** Adds the current half's numbers to the match totals and stops its AI threads. */
    private void endHalf() {
        for (int side = 0; side < 2; side++) {
            int team = teamOnSide(side);
            goals[team] += world.getGoals(side);
            timeouts[team] += world.getTimeouts(side);
            errors[team] += world.getErrors(side);
        }
        int dq = world.getDisqualifiedSide();
        if (dq >= 0)
            disqualified = teamOnSide(dq) == 0 ? "A" : "B";
        world.shutdown();
    }

    /** Plays the rest of the match as fast as possible, without graphics. */
    public MatchResult playToEnd() {
        while (!finished)
            step();
        return getResult();
    }

    private void finish() {
        endHalf();
        finished = true;
    }

    /** Stops the match early (for example when the window is closed). */
    public void abort() {
        if (!finished)
            finish();
    }

    public boolean isFinished() {
        return finished;
    }

    public SoccerWorld getWorld() {
        return world;
    }

    public MatchConfig getConfig() {
        return config;
    }

    /** Team A (0) or team B (1). */
    public TeamFactory getTeam(int team) {
        return team == 0 ? teamA : teamB;
    }

    public String getTeamName(int team) {
        return team == 0 ? teamA.getTeamName() : teamB.getTeamName();
    }

    /** Goals of A (team 0) or B (team 1) so far, including the current half. */
    public int getScore(int team) {
        if (finished)
            return goals[team];
        int side = teamOnSide(0) == team ? 0 : 1;
        return goals[team] + world.getGoals(side);
    }

    public MatchResult getResult() {
        return new MatchResult(teamA.getTeamName(), teamB.getTeamName(), getScore(0), getScore(1),
                disqualified, config.seed, timeouts[0], timeouts[1], errors[0], errors[1]);
    }
}
