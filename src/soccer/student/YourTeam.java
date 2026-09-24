package soccer.student;

import soccer.api.PlayerAI;
import soccer.api.TeamFactory;

/**
 * Your team. Run it with: run yourteam simple   (or: soccer.student.YourTeam)
 */
public class YourTeam implements TeamFactory {

    @Override
    public String getTeamName() {
        // TODO: Change it to your team name
        return "Your Team";
    }

    @Override
    public PlayerAI createPlayer(int index) {
        // TODO: You may return different AIs for different players,
        //       e.g. a goalkeeper for index 0 (who starts in goal).
        return new YourAI();
    }
}
