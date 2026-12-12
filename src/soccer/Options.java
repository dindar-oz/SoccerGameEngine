package soccer;

import soccer.api.GameRules;
import soccer.internal.MatchConfig;
import soccer.internal.MatchResult;
import soccer.internal.TeamLoader;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/** Command-line options shared by {@link SoccerMatch} and {@link Tournament}. */
final class Options {
    final MatchConfig config = new MatchConfig();
    final List<String> teams = new ArrayList<>();
    boolean headless;
    boolean seedGiven;
    int rounds = 1;
    String outFile;
    /** CSV file to record a human player's game to, or null (the default) for no recording. */
    String recordFile;

    static final String COMMON_HELP =
            "  --seed N           random seed (a match with the same seed and teams can be replayed)\n"
                    + "  --half-seconds S   length of each half in match seconds (default " + GameRules.DEFAULT_HALF_SECONDS + ")\n"
                    + "  --ai-budget-ms N   AI time per team per tick (default 20)\n"
                    + "  --max-timeouts N   timeouts allowed before disqualification (default 100)\n"
                    + "  --out FILE         append results to a CSV file\n"
                    + "  --quiet            print only results\n"
                    + "Teams are TeamFactory class names or one of: " + TeamLoader.aliasList() + "\n";

    static Options parse(String[] args) {
        Options o = new Options();
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            switch (a) {
                case "--headless":
                    o.headless = true;
                    break;
                case "--seed":
                    o.config.seed = Long.parseLong(value(args, ++i, a));
                    o.seedGiven = true;
                    break;
                case "--half-seconds":
                    o.config.halfDurationTicks = (int) Math.round(Double.parseDouble(value(args, ++i, a)) * GameRules.TICKS_PER_SECOND);
                    break;
                case "--ai-budget-ms":
                    o.config.aiBudgetMillis = Long.parseLong(value(args, ++i, a));
                    break;
                case "--max-timeouts":
                    o.config.maxTimeouts = Integer.parseInt(value(args, ++i, a));
                    break;
                case "--rounds":
                    o.rounds = Integer.parseInt(value(args, ++i, a));
                    break;
                case "--out":
                    o.outFile = value(args, ++i, a);
                    break;
                case "--record":
                    o.recordFile = value(args, ++i, a);
                    break;
                case "--quiet":
                    o.config.verbose = false;
                    break;
                default:
                    if (a.startsWith("--"))
                        throw new IllegalArgumentException("Unknown option: " + a);
                    o.teams.add(a);
            }
        }
        return o;
    }

    private static String value(String[] args, int i, String option) {
        if (i >= args.length)
            throw new IllegalArgumentException(option + " needs a value");
        return args[i];
    }

    void appendCsv(MatchResult result) {
        if (outFile == null)
            return;
        File file = new File(outFile);
        boolean writeHeader = !file.exists() || file.length() == 0;
        try (PrintWriter w = new PrintWriter(new FileWriter(file, true))) {
            if (writeHeader)
                w.println(MatchResult.csvHeader());
            w.println(result.toCsv());
        } catch (IOException e) {
            System.err.println("Could not write " + outFile + ": " + e.getMessage());
        }
    }
}
