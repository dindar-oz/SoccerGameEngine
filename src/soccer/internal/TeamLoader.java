package soccer.internal;

import soccer.api.TeamFactory;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Creates a {@link TeamFactory} from a short alias or a fully qualified class name.
 * {@code human:<team>} (or just {@code human}, meaning {@code human:simple}) is a {@link HumanTeam}
 * in which a person controls one player and {@code <team>}'s AI the others.
 */
public final class TeamLoader {
    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    static {
        ALIASES.put("simple", "soccer.teams.SimpleTeam");
        ALIASES.put("dummy", "soccer.teams.DummyTeam");
        ALIASES.put("tactical", "soccer.teams.tactical.TacticalTeam");
        ALIASES.put("yourteam", "soccer.student.YourTeam");
    }

    private TeamLoader() {
    }

    public static String aliasList() {
        return String.join(", ", ALIASES.keySet()) + ", human:<team>";
    }

    /** @throws IllegalArgumentException with a readable message if the team cannot be created */
    public static TeamFactory load(String nameOrAlias) {
        if (nameOrAlias.equalsIgnoreCase("human"))
            return new HumanTeam(load("simple"));
        if (nameOrAlias.toLowerCase().startsWith("human:"))
            return new HumanTeam(load(nameOrAlias.substring("human:".length())));
        String className = ALIASES.getOrDefault(nameOrAlias.toLowerCase(), nameOrAlias);
        Class<?> type;
        try {
            type = Class.forName(className);
        } catch (ClassNotFoundException e) {
            throw new IllegalArgumentException("Team class not found: " + className
                    + " (known aliases: " + aliasList() + ")");
        }
        if (!TeamFactory.class.isAssignableFrom(type))
            throw new IllegalArgumentException(className + " does not implement " + TeamFactory.class.getName());
        try {
            return (TeamFactory) type.getConstructor().newInstance();
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException(className + " needs a public no-argument constructor");
        } catch (ReflectiveOperationException | RuntimeException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            throw new IllegalArgumentException("Could not create " + className + ": " + cause, cause);
        }
    }
}
