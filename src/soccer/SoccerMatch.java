package soccer;


import soccer.api.TeamFactory;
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
        Match match = new Match(teamA, teamB, options.config);
        if (options.headless)
            match.playToEnd();
        else
            SoccerApp.run(match);

        MatchResult result = match.getResult();
        System.out.println(result);
        options.appendCsv(result);
    }
}
