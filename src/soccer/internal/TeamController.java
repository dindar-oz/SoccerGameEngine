package soccer.internal;

import live.movement.behavior.KinematicBehavior;
import live.movement.behavior.MovementBehavior;
import live.movement.behavior.SteeringBehavior;
import live.movement.core.KinematicSteeringOutput;
import live.movement.core.SteeringOutput;
import soccer.api.GameRules;
import soccer.api.GameView;
import soccer.api.Kick;
import soccer.api.PlayerAI;
import soccer.api.PlayerView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;

/**
 * Runs the AIs of one team.
 * <p>
 * All AI code of a team runs on one dedicated daemon thread. Every tick the game thread hands it
 * a snapshot of the game, then waits at most {@link MatchConfig#aiBudgetMillis} for the decisions.
 * A team that is too slow does nothing for that tick; if its previous work is still running, it
 * is not given new work, so late decisions are skipped instead of queuing up. Exceptions thrown by
 * AI code are reported and counted but do not stop the game.
 */
final class TeamController {

    /**
     * The decisions of all players of the team for one tick. A player's movement is in
     * {@code steering} (from a SteeringBehavior) or in {@code kinematic} (from a KinematicBehavior);
     * both are null if it asked for nothing.
     */
    static final class Decision {
        final SteeringOutput[] steering;
        final KinematicSteeringOutput[] kinematic;
        final Kick[] kicks;
        final List<Message> messages = new ArrayList<>();
        List<DebugShape> debugShapes = Collections.emptyList();

        Decision(int players) {
            steering = new SteeringOutput[players];
            kinematic = new KinematicSteeringOutput[players];
            kicks = new Kick[players];
        }
    }

    static final class Message {
        final int sender;
        final String text;

        Message(int sender, String text) {
            this.sender = sender;
            this.text = text;
        }
    }

    private static final int MAX_REPORTED_ERRORS = 3;
    private static final int MAX_REPORTED_TIMEOUTS = 5;

    private final String teamName;
    private final PlayerAI[] ais;
    private final MatchConfig config;
    private final ExecutorService executor;

    /** Work that ran past its budget and is still running on the AI thread, if any. */
    private Future<?> busy;
    private List<Message> inbox = new ArrayList<>();
    private List<DebugShape> debugShapes = Collections.emptyList();

    private int timeouts;
    private int errors;
    private boolean disqualified;

    TeamController(String teamName, PlayerAI[] ais, MatchConfig config) {
        this.teamName = teamName;
        this.ais = ais;
        this.config = config;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "AI-" + teamName);
            t.setDaemon(true);
            return t;
        });
    }

    /** Calls {@code init} on every player. */
    void init(GameView game, PlayerView[] views) {
        Future<?> task = executor.submit(() -> {
            for (int i = 0; i < ais.length; i++) {
                try {
                    ais[i].init(views[i], game);
                } catch (Throwable t) {
                    reportError(i, "init", t);
                }
            }
        });
        try {
            task.get(config.initBudgetMillis, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            // Remember the unfinished init so the team gets no tick work until it completes.
            busy = task;
            timeout("init took longer than " + config.initBudgetMillis + " ms");
        } catch (ExecutionException e) {
            reportError(-1, "init", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Asks every player for its decisions for this tick. Never takes much longer than the budget. */
    Decision decide(GameView game, PlayerView[] views) {
        if (disqualified)
            return new Decision(ais.length);

        if (busy != null && !busy.isDone()) {
            timeout("still busy with an earlier tick");
            return new Decision(ais.length);
        }
        busy = null;

        List<Message> messages = inbox;
        inbox = new ArrayList<>();
        Future<Decision> task = executor.submit(() -> compute(game, views, messages));
        try {
            Decision d = task.get(config.aiBudgetMillis, TimeUnit.MILLISECONDS);
            inbox = d.messages;
            debugShapes = d.debugShapes;
            return d;
        } catch (TimeoutException e) {
            busy = task;
            timeout("took longer than " + config.aiBudgetMillis + " ms");
        } catch (ExecutionException e) {
            reportError(-1, "tick", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new Decision(ais.length);
    }

    /** Runs on the AI thread. */
    private Decision compute(GameView game, PlayerView[] views, List<Message> messages) {
        Decision d = new Decision(ais.length);
        DebugShape.Recorder recorder = config.debugDraw ? new DebugShape.Recorder() : null;

        for (int i = 0; i < ais.length; i++) {
            PlayerAI ai = ais[i];
            PlayerView me = views[i];

            for (Message m : messages) {
                if (m.sender == i)
                    continue;
                try {
                    ai.hear(m.sender, m.text);
                } catch (Throwable t) {
                    reportError(i, "hear", t);
                }
            }

            try {
                MovementBehavior behavior = ai.getBehavior(me, game);
                // The player is passed as its read-only view, so a behaviour cannot move it directly.
                if (behavior instanceof SteeringBehavior steering)
                    d.steering[i] = steering.getSteering(me);
                else if (behavior instanceof KinematicBehavior kinematic)
                    d.kinematic[i] = kinematic.getSteering(me);
                else if (behavior != null)
                    throw new IllegalArgumentException(behavior.getClass().getName()
                            + " must implement SteeringBehavior or KinematicBehavior");
            } catch (Throwable t) {
                reportError(i, "getBehavior", t);
            }

            try {
                d.kicks[i] = ai.getKick(me, game);
            } catch (Throwable t) {
                reportError(i, "getKick", t);
            }

            try {
                String text = ai.talk(me, game);
                if (text != null && !text.isEmpty()) {
                    if (text.length() > GameRules.MAX_MESSAGE_LENGTH)
                        text = text.substring(0, GameRules.MAX_MESSAGE_LENGTH);
                    d.messages.add(new Message(i, text));
                }
            } catch (Throwable t) {
                reportError(i, "talk", t);
            }

            if (recorder != null) {
                try {
                    ai.debugDraw(me, game, recorder);
                } catch (Throwable t) {
                    reportError(i, "debugDraw", t);
                }
            }
        }
        if (recorder != null)
            d.debugShapes = recorder.shapes();
        return d;
    }

    private void timeout(String reason) {
        timeouts++;
        if (config.verbose && timeouts <= MAX_REPORTED_TIMEOUTS)
            System.out.println("[" + teamName + "] AI " + reason + "; its players do nothing this tick."
                    + " (timeout " + timeouts + "/" + config.maxTimeouts + ")");
        if (timeouts > config.maxTimeouts && !disqualified) {
            disqualified = true;
            System.out.println("[" + teamName + "] DISQUALIFIED: exceeded the AI time budget "
                    + timeouts + " times.");
        }
    }

    private synchronized void reportError(int player, String method, Throwable t) {
        errors++;
        if (!config.verbose)
            return;
        if (errors <= MAX_REPORTED_ERRORS) {
            System.out.println("[" + teamName + "] exception in " + method
                    + (player >= 0 ? " of player " + player : "") + ":");
            t.printStackTrace(System.out);
        } else if (errors == MAX_REPORTED_ERRORS + 1) {
            System.out.println("[" + teamName + "] more AI exceptions; they are no longer printed but still counted.");
        }
    }

    String getTeamName() {
        return teamName;
    }

    boolean isDisqualified() {
        return disqualified;
    }

    int getTimeouts() {
        return timeouts;
    }

    synchronized int getErrors() {
        return errors;
    }

    List<DebugShape> getDebugShapes() {
        return debugShapes;
    }

    void shutdown() {
        executor.shutdownNow();
    }
}
