package soccer.api;

/**
 * Creates the players of a team. This is the class you hand in: the engine loads it by its
 * fully qualified class name, so it must be public and have a public no-argument constructor.
 * <p>
 * A new set of players is created for each half. You can give different players different AI
 * classes (for example a goalkeeper for index 0) and share data between them through fields of
 * this factory.
 */
public interface TeamFactory {

    /** Name shown on the scoreboard and in results. */
    String getTeamName();

    /**
     * Creates the AI of the player with this index, 0 to {@link GameRules#PLAYERS_PER_TEAM} - 1.
     * Player 0 starts in goal; see {@link GameRules#initialPosition(int, int)}.
     */
    PlayerAI createPlayer(int index);
}
