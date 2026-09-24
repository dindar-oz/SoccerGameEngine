package soccer.internal;

import soccer.api.GameRules;

/** Settings of one match. */
public final class MatchConfig {
    public int halfDurationTicks = GameRules.DEFAULT_HALF_SECONDS * GameRules.TICKS_PER_SECOND;
    public long seed = System.nanoTime();
    /** Time a team's AI may use per tick, for all of its players together. */
    public long aiBudgetMillis = 20;
    /** Time a team's AI may use for {@code init} at the start of a half. */
    public long initBudgetMillis = 1000;
    /** A team that exceeds its time budget more often than this is disqualified. */
    public int maxTimeouts = 100;
    /** Whether to call {@code PlayerAI.debugDraw} (only useful when the game is drawn). */
    public boolean debugDraw = false;
    /** Print goals, half time and AI problems to the console. */
    public boolean verbose = true;

    public MatchConfig copy() {
        MatchConfig c = new MatchConfig();
        c.halfDurationTicks = halfDurationTicks;
        c.seed = seed;
        c.aiBudgetMillis = aiBudgetMillis;
        c.initBudgetMillis = initBudgetMillis;
        c.maxTimeouts = maxTimeouts;
        c.debugDraw = debugDraw;
        c.verbose = verbose;
        return c;
    }
}
