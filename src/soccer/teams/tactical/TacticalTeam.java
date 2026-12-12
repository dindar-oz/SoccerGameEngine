package soccer.teams.tactical;

import soccer.api.PlayerAI;
import soccer.api.TeamFactory;

/**
 * A stronger reference team for students to beat.
 * <ul>
 *   <li>It predicts the ball's path with the engine's physics ({@link BallPath}) and sends the
 *       player who can intercept it first, instead of chasing the ball's current position.</li>
 *   <li>The others keep a formation: a goalkeeper between the ball and the goal, two defenders
 *       on the line from the ball to the goal, two attackers waiting for passes.</li>
 *   <li>Every kick is chosen by simulating many candidate kicks (shots, passes, dribbles,
 *       clearances) and checking who would reach the ball first ({@link KickPlanner}).</li>
 * </ul>
 * Press V in the game window to see its intercept targets, predicted ball path and kick choices.
 */
public class TacticalTeam implements TeamFactory {

    private TeamBrain brain;

    @Override
    public String getTeamName() {
        return "Tactical";
    }

    @Override
    public PlayerAI createPlayer(int index) {
        if (index == 0 || brain == null)
            brain = new TeamBrain(); // a fresh shared brain for every half
        return new TacticalPlayerAI(index, brain);
    }
}
