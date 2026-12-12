package soccer;

import soccer.internal.Match;
import soccer.internal.MatchResult;
import soccer.internal.TeamLoader;

import java.util.*;

/**
 * Round-robin tournament without graphics: every team plays every other team.
 * Win 3 points, draw 1, loss 0 (a disqualified team loses).
 */
public class Tournament {

    private static final String USAGE =
            "Usage: Tournament [options] team1 team2 [team3 ...]\n"
                    + "  --rounds N         play each pairing N times (default 1)\n"
                    + Options.COMMON_HELP;

    private static final class Row {
        final String name;
        int played, won, drawn, lost, goalsFor, goalsAgainst, disqualified;

        Row(String name) {
            this.name = name;
        }

        int points() {
            return 3 * won + drawn;
        }
    }

    public static void main(String[] args) {
        Options options;
        try {
            options = Options.parse(args);
            if (options.teams.size() < 2)
                throw new IllegalArgumentException("Give at least two teams");
            int humans = 0;
            for (String t : options.teams)
                if (TeamLoader.load(t) instanceof soccer.internal.HumanTeam) // fail early on a bad name
                    humans++;
            if (humans > 1)
                throw new IllegalArgumentException("A tournament may have at most one human team.");
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(2);
            return;
        }

        Random seeds = new Random(options.config.seed);
        System.out.println("Tournament seed: " + options.config.seed);
        Map<String, Row> table = new LinkedHashMap<>();
        List<String> teams = options.teams;

        for (int round = 0; round < options.rounds; round++) {
            for (int i = 0; i < teams.size(); i++) {
                for (int j = i + 1; j < teams.size(); j++) {
                    // Alternate who starts on the left.
                    boolean swap = (round % 2 == 1);
                    String a = swap ? teams.get(j) : teams.get(i);
                    String b = swap ? teams.get(i) : teams.get(j);

                    soccer.internal.MatchConfig config = options.config.copy();
                    config.seed = seeds.nextLong();
                    MatchResult r = new Match(TeamLoader.load(a), TeamLoader.load(b), config).playToEnd();
                    System.out.println(r);
                    options.appendCsv(r);
                    record(table, a, r.teamA, r, true);
                    record(table, b, r.teamB, r, false);
                }
            }
        }

        printTable(table);
    }

    private static void record(Map<String, Row> table, String key, String name, MatchResult r, boolean isA) {
        Row row = table.computeIfAbsent(key, k -> new Row(name));
        int result = isA ? r.winner() : -r.winner();
        row.played++;
        if (result > 0) row.won++;
        else if (result == 0) row.drawn++;
        else row.lost++;
        row.goalsFor += isA ? r.goalsA : r.goalsB;
        row.goalsAgainst += isA ? r.goalsB : r.goalsA;
        if ((isA ? "A" : "B").equals(r.disqualified))
            row.disqualified++;
    }

    private static void printTable(Map<String, Row> table) {
        List<Row> rows = new ArrayList<>(table.values());
        rows.sort(Comparator.comparingInt(Row::points).reversed()
                .thenComparing(Comparator.comparingInt((Row r) -> r.goalsFor - r.goalsAgainst).reversed())
                .thenComparing(Comparator.comparingInt((Row r) -> r.goalsFor).reversed()));

        System.out.println();
        System.out.println(String.format("%-4s %-24s %3s %3s %3s %3s %4s %4s %4s %4s %3s",
                "#", "Team", "P", "W", "D", "L", "GF", "GA", "GD", "Pts", "DQ"));
        int pos = 1;
        for (Row r : rows)
            System.out.println(String.format("%-4d %-24s %3d %3d %3d %3d %4d %4d %4d %4d %3d",
                    pos++, r.name, r.played, r.won, r.drawn, r.lost, r.goalsFor, r.goalsAgainst,
                    r.goalsFor - r.goalsAgainst, r.points(), r.disqualified));
    }
}
