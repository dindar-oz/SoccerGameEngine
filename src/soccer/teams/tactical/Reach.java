package soccer.teams.tactical;

import soccer.api.PlayerView;

import static soccer.api.GameRules.*;

/** How fast players can get somewhere, and when they can meet a moving ball. */
final class Reach {
    /** Speed gain per tick at full acceleration. */
    private static final double DV = MAX_ACCELERATION * TICK_DT;
    /** A player only needs to get this close to the ball's centre to kick it (with a small safety margin). */
    private static final double CONTACT = KICK_DISTANCE - 0.5;

    private Reach() {
    }

    /**
     * Number of ticks a player needs to get within kicking distance of (x, y), running straight
     * there at full acceleration. The part of its velocity that points elsewhere is ignored.
     */
    static int ticksTo(PlayerView p, double x, double y) {
        double dx = x - p.getPosition().x(), dy = y - p.getPosition().y();
        double d = Math.hypot(dx, dy) - CONTACT;
        if (d <= 0)
            return 0;
        double v = (p.getVelocity().x() * dx + p.getVelocity().y() * dy) / (d + CONTACT);
        double covered = 0;
        int ticks = 0;
        // As the framework's Kinematic.update: move with the current velocity, then accelerate.
        while (v < MAX_SPEED) {
            covered += v * TICK_DT;
            v = Math.min(MAX_SPEED, v + DV);
            ticks++;
            if (covered >= d)
                return ticks;
        }
        return ticks + (int) Math.ceil((d - covered) / (MAX_SPEED * TICK_DT));
    }

    /**
     * Earliest tick {@code k >= minTick} at which the player can be at the ball's predicted
     * position {@code path(k)}. Kicking the ball at {@code path(k)} needs {@code k + 1} moves
     * from now ({@code k + lag}, in general). Returns {@link Integer#MAX_VALUE} if the ball goes
     * into a goal first.
     */
    static int intercept(PlayerView p, BallPath path, int minTick, int lag) {
        return intercept(p, path, minTick, lag, Integer.MAX_VALUE);
    }

    /** Like {@link #intercept(PlayerView, BallPath, int, int)}, but gives up (returns {@code giveUp}) after tick {@code giveUp - 1}. */
    static int intercept(PlayerView p, BallPath path, int minTick, int lag, int giveUp) {
        int last = path.lastPlayableTick();
        double px = p.getPosition().x(), py = p.getPosition().y();
        double stepMax = MAX_SPEED * TICK_DT;
        for (int k = minTick; k <= last; k++) {
            if (k >= giveUp)
                return giveUp;
            // Cheap lower bound first: even at full speed the player cannot be there in time.
            double d = Math.hypot(path.x(k) - px, path.y(k) - py) - CONTACT;
            if (d > (k + lag) * stepMax)
                continue;
            if (ticksTo(p, path.x(k), path.y(k)) <= k + lag)
                return k;
        }
        if (path.goalTick >= 0)
            return Integer.MAX_VALUE;
        // The ball stops within the horizon: the player just has to run there.
        return Math.min(giveUp, Math.max(last, ticksTo(p, path.x(last), path.y(last))));
    }
}
