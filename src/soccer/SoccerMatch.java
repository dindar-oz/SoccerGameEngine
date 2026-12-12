package soccer;


import soccer.api.TeamFactory;
import soccer.internal.HumanTeam;
import soccer.internal.Match;
import soccer.internal.MatchResult;
import soccer.internal.SoccerApp;
import soccer.internal.TeamLoader;

/** Plays one match, in a window or headless. */
public class SoccerMatch {

    private static final String USAGE =
            "Usage: SoccerMatch [options] [teamA] [teamB]\n"
                    + "  (default teams: simple yourteam)\n"
                    + "  --headless         no window; play as fast as possible\n"
                    + "  --record FILE      with a human:<team>, append what the person sees and does every tick to a CSV file\n"
                    + Options.COMMON_HELP;

    public static void main(String[] args) throws Exception {
        Options options;
        TeamFactory teamA, teamB;
        try {
            options = Options.parse(args);
            if (options.teams.size() > 2)
                throw new IllegalArgumentException("Give at most two teams");
            // TODO: You can change the default teams here
            String a = options.teams.size() > 0 ? options.teams.get(0) : "simple";
            String b = options.teams.size() > 1 ? options.teams.get(1) : "yourteam";
            teamA = TeamLoader.load(a);
            teamB = TeamLoader.load(b);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.err.println(USAGE);
            System.exit(2);
            return;
        }

        options.config.debugDraw = !options.headless;
        HumanTeam recorded = null;
        if (options.recordFile != null) {
            recorded = teamA instanceof HumanTeam h ? h : teamB instanceof HumanTeam h ? h : null;
            if (recorded == null || options.headless) {
                System.out.println("--record needs a human team (human:<team>) and a window; nothing is recorded.");
                recorded = null;
            } else {
                recorded.startRecording(new java.io.File(options.recordFile));
            }
        }
        Match match = new Match(teamA, teamB, options.config);
        try {
            if (options.headless)
                match.playToEnd();
            else
                SoccerApp.run(match);
        } finally {
            if (recorded != null)
                recorded.stopRecording();
        }

        MatchResult result = match.getResult();
        System.out.println(result);
        options.appendCsv(result);
    }
}
