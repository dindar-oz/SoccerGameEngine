package soccer.internal;

/** Final result of a match between team A and team B. */
public final class MatchResult {
    public final String teamA;
    public final String teamB;
    public final int goalsA;
    public final int goalsB;
    /** "A" or "B" if that team was disqualified, otherwise null. */
    public final String disqualified;
    public final long seed;
    public final int timeoutsA, timeoutsB;
    public final int errorsA, errorsB;

    MatchResult(String teamA, String teamB, int goalsA, int goalsB, String disqualified, long seed,
                int timeoutsA, int timeoutsB, int errorsA, int errorsB) {
        this.teamA = teamA;
        this.teamB = teamB;
        this.goalsA = goalsA;
        this.goalsB = goalsB;
        this.disqualified = disqualified;
        this.seed = seed;
        this.timeoutsA = timeoutsA;
        this.timeoutsB = timeoutsB;
        this.errorsA = errorsA;
        this.errorsB = errorsB;
    }

    /** 1 if A won, -1 if B won, 0 for a draw. A disqualified team always loses. */
    public int winner() {
        if ("A".equals(disqualified))
            return -1;
        if ("B".equals(disqualified))
            return 1;
        return Integer.compare(goalsA, goalsB);
    }

    public static String csvHeader() {
        return "teamA,teamB,goalsA,goalsB,disqualified,seed,timeoutsA,timeoutsB,errorsA,errorsB";
    }

    public String toCsv() {
        return csv(teamA) + "," + csv(teamB) + "," + goalsA + "," + goalsB + ","
                + (disqualified == null ? "" : disqualified) + "," + seed + ","
                + timeoutsA + "," + timeoutsB + "," + errorsA + "," + errorsB;
    }

    private static String csv(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    @Override
    public String toString() {
        String s = "MATCH SCORE: [" + teamA + "] " + goalsA + " - " + goalsB + " [" + teamB + "]";
        if (disqualified != null)
            s += "  (" + ("A".equals(disqualified) ? teamA : teamB) + " disqualified, "
                    + ("A".equals(disqualified) ? teamB : teamA) + " wins by forfeit)";
        return s + "  seed=" + seed;
    }
}
