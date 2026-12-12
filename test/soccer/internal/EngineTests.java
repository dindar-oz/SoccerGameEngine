package soccer.internal;

import live.movement.behavior.MovementBehavior;
import live.movement.behavior.SteeringBehavior;
import live.movement.behavior.kinematic.KinematicSeek;
import live.movement.core.Agent;
import live.movement.core.SteeringOutput;
import live.util.Vector2D;
import soccer.api.*;
import soccer.teams.DummyTeam;
import soccer.teams.SimpleTeam;

import java.awt.geom.Rectangle2D;
import java.util.*;
import java.util.function.IntFunction;

import static soccer.api.GameRules.*;

/**
 * Engine tests. Plain Java (no test framework needed): run {@code soccer.internal.EngineTests};
 * the exit code is the number of failed tests.
 */
public class EngineTests {

    private static int failures;
    private static int passed;

    public static void main(String[] args) {
        run("ball stops completely and stays stopped", EngineTests::ballStops);
        run("ball friction noise does not curve the ball to one side", EngineTests::frictionIsSymmetric);
        run("goal is detected and everything is reset", EngineTests::goalDetection);
        run("a ball against a wall or in a corner can still be kicked", EngineTests::ballAtWallIsReachable);
        run("kinematic steering respects MAX_ACCELERATION", EngineTests::kinematicSteeringIsLimited);
        run("dynamic steering respects MAX_ACCELERATION", EngineTests::dynamicSteeringIsLimited);
        run("fatigue has hysteresis between FATIGUE_STAMINA and FATIGUE_RECOVER_STAMINA", EngineTests::fatigueHysteresis);
        run("Kick.none leaves the ball alone, Kick.stop stops it", EngineTests::kickSemantics);
        run("behaviours get read-only views; a bare MovementBehavior is reported", EngineTests::behaviourIsolation);
        run("messages reach all teammates but not the sender", EngineTests::messaging);
        run("AI exceptions are counted and the game goes on", EngineTests::exceptionsAreNotFatal);
        run("a slow AI is disqualified", EngineTests::slowAiIsDisqualified);
        run("the same seed replays the same match", EngineTests::determinism);
        run("teams swap sides at half time and goals add up", EngineTests::halves);
        run("kicks, goals, half time and full time are reported to the listener", EngineTests::matchEvents);
        run("team loader gives readable errors", EngineTests::teamLoaderErrors);
        run("a human team without a person plays exactly like its AI", EngineTests::humanTeamWithoutInput);
        run("the person moves one player; the others follow the AI", EngineTests::humanControlsOnePlayer);
        run("fatigue also stops the person's player", EngineTests::humanPlayerGetsTired);
        run("Q switches to the teammate nearest to the ball", EngineTests::humanSwitchesPlayer);
        run("two human teams in one match are refused", EngineTests::twoHumanTeamsAreRefused);
        run("the tactical team beats Simple within the default time budget", EngineTests::tacticalBeatsSimple);

        System.out.println();
        System.out.println(passed + " passed, " + failures + " failed");
        System.exit(failures);
    }

    // ------------------------------------------------------------------ tests

    private static void ballStops() {
        SoccerBall ball = newBall(1);
        ball.setState(new Vector2D(400, 360), new Vector2D(300, 0));
        for (int i = 0; i < 300; i++)
            ball.step();
        check(ball.getVelocity().length() == 0, "ball still moving: " + ball.getVelocity());
        Vector2D p = ball.getPosition();
        for (int i = 0; i < 100; i++)
            ball.step();
        check(ball.getPosition().equals(p), "ball moved after stopping");
    }

    private static void frictionIsSymmetric() {
        double sum = 0;
        int runs = 200;
        for (int seed = 0; seed < runs; seed++) {
            SoccerBall ball = newBall(seed);
            ball.setState(new Vector2D(400, 360), new Vector2D(300, 0));
            for (int i = 0; i < 200; i++)
                ball.step();
            sum += ball.getPosition().y() - 360;
        }
        double mean = sum / runs;
        check(Math.abs(mean) < 2, "ball drifts sideways on average by " + mean + " px");
    }

    private static void goalDetection() {
        SoccerWorld world = world(new DummyTeam(), new DummyTeam(), quietConfig());
        world.player(0, 3).setState(new Vector2D(700, 100), new Vector2D(0, 0));
        world.ball().setState(new Vector2D(PITCH_WIDTH - 20, PITCH_HEIGHT / 2), new Vector2D(300, 0));
        for (int i = 0; i < 10; i++)
            world.step();
        check(world.getGoals(0) == 1, "expected a goal for the left team, goals=" + world.getGoals(0));
        check(world.getGoals(1) == 0, "unexpected goal for the right team");
        check(world.ball().getPosition().equals(new Vector2D(PITCH_WIDTH / 2, PITCH_HEIGHT / 2)), "ball not reset");
        check(world.player(0, 3).getPosition().equals(initialPosition(0, 3)), "player not reset");
        world.shutdown();
    }

    private static void ballAtWallIsReachable() {
        Vector2D[] spots = {
                new Vector2D(-WALL_MARGIN + BALL_RADIUS, 200),                                  // left wall
                new Vector2D(400, -WALL_MARGIN + BALL_RADIUS),                                  // bottom wall
                new Vector2D(PITCH_WIDTH + WALL_MARGIN - BALL_RADIUS, PITCH_HEIGHT + WALL_MARGIN - BALL_RADIUS) // corner
        };
        for (Vector2D spot : spots) {
            Kick kick = Kick.withVelocity(new Vector2D(0, 0).minus(spot).plus(new Vector2D(PITCH_WIDTH / 2, PITCH_HEIGHT / 2)));
            SoccerWorld world = world(team(i -> ai((me, g) -> i == 1 ? new KinematicSeek(Agent.at(g.getBallPosition())) : null, kick)),
                    new DummyTeam(), quietConfig());
            world.ball().setState(spot, new Vector2D(0, 0));
            world.player(0, 1).setState(spot.plus(new Vector2D(spot.x() < PITCH_WIDTH / 2 ? 40 : -40, 40)), new Vector2D(0, 0));
            boolean kicked = false;
            for (int t = 0; t < 600 && !kicked; t++) {
                world.step();
                kicked = world.ball().getVelocity().length() > 0;
            }
            check(kicked, "nobody could kick the ball at " + spot);
            world.shutdown();
        }
    }

    private static void kinematicSteeringIsLimited() {
        SoccerWorld world = world(team(i -> ai((me, g) -> new KinematicSeek(Agent.at(new Vector2D(1000, 700))), null)),
                new DummyTeam(), quietConfig());
        world.step();
        double speed = world.player(0, 1).getVelocity().length();
        check(speed <= MAX_ACCELERATION * TICK_DT + 1e-9, "speed after one tick = " + speed);
        for (int i = 0; i < 30; i++)
            world.step();
        speed = world.player(0, 1).getVelocity().length();
        check(Math.abs(speed - MAX_SPEED) < 1e-6, "should reach MAX_SPEED, speed = " + speed);
        world.shutdown();
    }

    private static void dynamicSteeringIsLimited() {
        SteeringBehavior huge = character -> SteeringOutput.linear(new Vector2D(100000, 0));
        SoccerWorld world = world(team(i -> ai((me, g) -> huge, null)), new DummyTeam(), quietConfig());
        world.step();
        double speed = world.player(0, 1).getVelocity().length();
        check(speed <= MAX_ACCELERATION * TICK_DT + 1e-9, "speed after one tick = " + speed);
        world.shutdown();
    }

    private static void fatigueHysteresis() {
        PlayerEntity p = new PlayerEntity(0, 1, bounds());
        p.stamina = FATIGUE_STAMINA - 10;
        p.step(null, null);
        check(p.fatigued, "should be fatigued below FATIGUE_STAMINA");

        p.stamina = (FATIGUE_STAMINA + FATIGUE_RECOVER_STAMINA) / 2;
        p.step(null, null);
        check(p.fatigued, "should stay fatigued until FATIGUE_RECOVER_STAMINA");

        p.step(SteeringOutput.linear(new Vector2D(MAX_ACCELERATION, 0)), null);
        check(p.getVelocity().length() == 0, "a fatigued player must ignore its steering");

        p.stamina = FATIGUE_RECOVER_STAMINA;
        p.step(null, null);
        check(!p.fatigued, "should recover at FATIGUE_RECOVER_STAMINA");
    }

    private static void kickSemantics() {
        for (boolean stop : new boolean[]{false, true}) {
            Kick kick = stop ? Kick.stop() : Kick.none();
            SoccerWorld world = world(team(i -> ai((me, g) -> null, kick)), new DummyTeam(), quietConfig());
            world.player(0, 1).setState(new Vector2D(300, 300), new Vector2D(0, 0));
            world.ball().setState(new Vector2D(300.5, 300), new Vector2D(30, 0));
            world.step();
            double speed = world.ball().getVelocity().length();
            if (stop)
                check(speed == 0, "Kick.stop should stop the ball, speed=" + speed);
            else
                check(speed > 0, "Kick.none should not touch the ball");
            world.shutdown();
        }
    }

    private static void behaviourIsolation() {
        // The engine hands a behaviour the player's immutable PlayerView, never the physics state.
        List<Agent> seen = new ArrayList<>();
        SteeringBehavior spy = character -> {
            seen.add(character);
            return null;
        };
        SoccerWorld world = world(team(i -> ai((me, g) -> spy, null)), new DummyTeam(), quietConfig());
        world.step();
        check(seen.size() == PLAYERS_PER_TEAM, "behaviour called " + seen.size() + " times");
        check(seen.stream().allMatch(a -> a instanceof PlayerView), "behaviour got " + seen);
        world.shutdown();

        // A behaviour must be a SteeringBehavior or a KinematicBehavior.
        MovementBehavior bare = new MovementBehavior() {
        };
        MatchConfig config = quietConfig();
        config.halfDurationTicks = 1;
        MatchResult r = new Match(team(i -> ai((me, g) -> bare, null)), new DummyTeam(), config).playToEnd();
        check(r.errorsA == 2 * PLAYERS_PER_TEAM, "a bare MovementBehavior should be reported, errorsA = " + r.errorsA);
    }

    private static void messaging() {
        List<List<Integer>> heard = new ArrayList<>();
        TeamFactory talkers = team(i -> {
            List<Integer> mine = new ArrayList<>();
            heard.add(mine);
            return new PlayerAI() {
                @Override
                public MovementBehavior getBehavior(PlayerView me, GameView game) {
                    return null;
                }

                @Override
                public Kick getKick(PlayerView me, GameView game) {
                    return null;
                }

                @Override
                public String talk(PlayerView me, GameView game) {
                    return "hello from " + me.getIndex();
                }

                @Override
                public void hear(int sender, String message) {
                    check(message.equals("hello from " + sender), "wrong message: " + message);
                    mine.add(sender);
                }
            };
        });
        SoccerWorld world = world(talkers, new DummyTeam(), quietConfig());
        world.step();
        world.step();
        for (int i = 0; i < PLAYERS_PER_TEAM; i++) {
            List<Integer> h = heard.get(i);
            check(!h.contains(i), "player " + i + " heard itself");
            check(new HashSet<>(h).size() == PLAYERS_PER_TEAM - 1, "player " + i + " heard " + h);
        }
        world.shutdown();
    }

    private static void exceptionsAreNotFatal() {
        MatchConfig config = quietConfig();
        config.halfDurationTicks = 30;
        TeamFactory broken = team(i -> ai((me, g) -> {
            throw new IllegalStateException("student bug");
        }, null));
        MatchResult r = new Match(broken, new SimpleTeam(), config).playToEnd();
        check(r.errorsA == 2 * 30 * PLAYERS_PER_TEAM, "errorsA = " + r.errorsA);
        check(r.disqualified == null, "should not be disqualified for exceptions");
    }

    private static void slowAiIsDisqualified() {
        MatchConfig config = quietConfig();
        config.aiBudgetMillis = 5;
        config.maxTimeouts = 3;
        TeamFactory slow = team(i -> ai((me, g) -> {
            sleep(20);
            return null;
        }, null));
        long start = System.currentTimeMillis();
        MatchResult r = new Match(slow, new SimpleTeam(), config).playToEnd();
        check("A".equals(r.disqualified), "slow team should be disqualified: " + r);
        check(r.winner() == -1, "the other team should win");
        check(System.currentTimeMillis() - start < 5000, "disqualification took too long");
    }

    private static void determinism() {
        MatchConfig config = quietConfig();
        config.seed = 1234;
        config.halfDurationTicks = 600;
        List<Vector2D> first = trace(config);
        List<Vector2D> second = trace(config.copy());
        check(first.equals(second), "ball paths differ");
    }

    private static List<Vector2D> trace(MatchConfig config) {
        Match m = new Match(new SimpleTeam(), new SimpleTeam(), config);
        List<Vector2D> path = new ArrayList<>();
        while (!m.isFinished()) {
            m.step();
            path.add(m.getWorld().snapshot().getBallPosition());
        }
        return path;
    }

    private static void halves() {
        MatchConfig config = quietConfig();
        // Simple attacks whichever goal is the opponent's, so it should score in both halves.
        Match m = new Match(new SimpleTeam(), new DummyTeam(), config);
        check(m.teamOnSide(0) == 0, "team A should start on the left");
        int firstHalfGoals = -1;
        while (!m.isFinished()) {
            m.step();
            if (firstHalfGoals < 0 && m.getWorld().getHalf() == 2) {
                firstHalfGoals = m.getScore(0);
                check(m.teamOnSide(0) == 1, "team A should be on the right in the second half");
            }
        }
        MatchResult r = m.getResult();
        check(firstHalfGoals > 0, "team A should score in the first half");
        check(r.goalsA > firstHalfGoals, "team A should also score in the second half: " + r);
        check(r.goalsB == 0, "Dummy should not score: " + r);
    }

    private static void matchEvents() {
        MatchConfig config = quietConfig();
        config.halfDurationTicks = 1200;
        Match m = new Match(new SimpleTeam(), new DummyTeam(), config);
        int[] kicks = new int[1], goals = new int[1], halfTimes = new int[1], fullTimes = new int[1];
        double[] fastest = new double[1];
        m.setListener(new MatchListener() {
            @Override
            public void kick(double speed) {
                kicks[0]++;
                fastest[0] = Math.max(fastest[0], speed);
            }

            @Override
            public void goal(int side) {
                goals[0]++;
            }

            @Override
            public void halfTime() {
                halfTimes[0]++;
            }

            @Override
            public void fullTime() {
                fullTimes[0]++;
            }
        });
        MatchResult r = m.playToEnd();
        check(kicks[0] > 0, "no kicks reported");
        check(fastest[0] <= MAX_BALL_SPEED + 1e-9, "kick speed above MAX_BALL_SPEED: " + fastest[0]);
        check(goals[0] == r.goalsA + r.goalsB, goals[0] + " goals reported for " + r);
        check(halfTimes[0] == 1 && fullTimes[0] == 1, "half time " + halfTimes[0] + ", full time " + fullTimes[0]);
    }

    private static void teamLoaderErrors() {
        try {
            TeamLoader.load("no.such.Team");
            check(false, "expected an error");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("not found"), e.getMessage());
        }
        try {
            TeamLoader.load("java.lang.String");
            check(false, "expected an error");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().contains("does not implement"), e.getMessage());
        }
        check(TeamLoader.load("simple") instanceof SimpleTeam, "alias 'simple'");
    }

    private static void humanTeamWithoutInput() {
        MatchConfig config = quietConfig();
        config.seed = 77;
        config.halfDurationTicks = 900;
        List<Vector2D> ai = new ArrayList<>(), human = new ArrayList<>();
        for (List<Vector2D> trace : List.of(ai, human)) {
            TeamFactory a = trace == ai ? new SimpleTeam() : TeamLoader.load("human:simple");
            Match m = new Match(a, new DummyTeam(), config.copy());
            while (!m.isFinished()) {
                m.step();
                trace.add(m.getWorld().snapshot().getBallPosition());
            }
        }
        check(ai.equals(human), "human:simple without a person differs from simple");
    }

    private static void humanControlsOnePlayer() {
        HumanTeam team = new HumanTeam(new DummyTeam());
        HumanInput input = new HumanInput();
        team.attach(input);
        input.up = true;
        SoccerWorld world = world(team, new DummyTeam(), quietConfig());
        for (int i = 0; i < 60; i++)
            world.step();
        int me = input.controlledIndex;
        check(input.controlledSide == 0 && me >= 0, "no controlled player");
        Vector2D v = world.player(0, me).getVelocity();
        check(Math.abs(v.y() - MAX_SPEED) < 1e-6 && Math.abs(v.x()) < 1e-6, "controlled player should run up at MAX_SPEED: " + v);
        for (int i = 0; i < PLAYERS_PER_TEAM; i++)
            if (i != me)
                check(world.player(0, i).getVelocity().length() == 0, "Dummy player " + i + " should stand still");
        world.shutdown();
    }

    private static void humanPlayerGetsTired() {
        HumanTeam team = new HumanTeam(new DummyTeam());
        HumanInput input = new HumanInput();
        team.attach(input);
        SoccerWorld world = world(team, new DummyTeam(), quietConfig());
        world.step();
        int me = input.controlledIndex;
        world.player(0, me).stamina = FATIGUE_STAMINA - 20;
        input.right = true;
        for (int i = 0; i < 10; i++)
            world.step();
        check(world.player(0, me).fatigued, "should be fatigued");
        check(world.player(0, me).getVelocity().length() == 0, "a fatigued player must ignore the keys");
        world.shutdown();
    }

    private static void twoHumanTeamsAreRefused() {
        try {
            new Match(TeamLoader.load("human:simple"), TeamLoader.load("human:dummy"), quietConfig());
            check(false, "a match between two human teams should be refused");
        } catch (IllegalArgumentException e) {
            check(e.getMessage().equals(HumanTeam.ONLY_ONE), e.getMessage());
        }
    }

    private static void humanSwitchesPlayer() {
        HumanTeam team = new HumanTeam(new DummyTeam());
        HumanInput input = new HumanInput();
        team.attach(input);
        SoccerWorld world = world(team, new DummyTeam(), quietConfig());
        // The ball next to an opponent, so the human team does not have it: no automatic switching.
        Vector2D ball = initialPosition(1, 4).plus(new Vector2D(5, 0));
        world.ball().setState(ball, new Vector2D(0, 0));
        world.step();
        int first = input.controlledIndex;
        int[] byDistance = java.util.stream.IntStream.range(0, PLAYERS_PER_TEAM).boxed()
                .sorted(Comparator.comparingDouble(i -> world.player(0, i).getPosition().distanceTo(ball)))
                .mapToInt(Integer::intValue).toArray();
        check(first == byDistance[0], "should start with the player nearest to the ball");
        input.requestSwitch();
        world.step();
        check(input.controlledIndex == byDistance[1], "Q should switch to the next nearest, got " + input.controlledIndex);
        input.requestSwitch();
        world.step();
        check(input.controlledIndex == byDistance[0], "Q again should go back to the nearest, got " + input.controlledIndex);
        world.shutdown();
    }

    private static void tacticalBeatsSimple() {
        for (long seed = 1; seed <= 3; seed++) {
            MatchConfig config = new MatchConfig();
            config.verbose = false;
            config.seed = seed;
            MatchResult r = new Match(TeamLoader.load("tactical"), new SimpleTeam(), config).playToEnd();
            check(r.disqualified == null, "Tactical was disqualified: " + r);
            check(r.goalsA > r.goalsB, "Tactical did not win: " + r);
        }
    }

    // ------------------------------------------------------------------ helpers

    private interface BehaviorFn {
        MovementBehavior apply(PlayerView me, GameView game);
    }

    private static PlayerAI ai(BehaviorFn behavior, Kick kick) {
        return new PlayerAI() {
            @Override
            public MovementBehavior getBehavior(PlayerView me, GameView game) {
                return behavior.apply(me, game);
            }

            @Override
            public Kick getKick(PlayerView me, GameView game) {
                return kick;
            }
        };
    }

    private static TeamFactory team(IntFunction<PlayerAI> players) {
        return new TeamFactory() {
            @Override
            public String getTeamName() {
                return "Test";
            }

            @Override
            public PlayerAI createPlayer(int index) {
                return players.apply(index);
            }
        };
    }

    private static SoccerWorld world(TeamFactory left, TeamFactory right, MatchConfig config) {
        return new SoccerWorld(config, new TeamFactory[]{left, right}, 1, new int[2], new Random(config.seed));
    }

    private static MatchConfig quietConfig() {
        MatchConfig c = new MatchConfig();
        c.verbose = false;
        c.seed = 99;
        c.aiBudgetMillis = 2000; // generous, so a slow test machine never times out
        return c;
    }

    private static Rectangle2D bounds() {
        return new Rectangle2D.Double(-WALL_MARGIN, -WALL_MARGIN, PITCH_WIDTH + 2 * WALL_MARGIN, PITCH_HEIGHT + 2 * WALL_MARGIN);
    }

    private static SoccerBall newBall(long seed) {
        return new SoccerBall(new Vector2D(PITCH_WIDTH / 2, PITCH_HEIGHT / 2), bounds(), new Random(seed));
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static boolean currentOk;

    private static void check(boolean condition, String message) {
        if (!condition) {
            currentOk = false;
            System.out.println("    FAILED: " + message);
        }
    }

    private static void run(String name, Runnable test) {
        currentOk = true;
        try {
            test.run();
        } catch (Throwable t) {
            currentOk = false;
            System.out.println("    EXCEPTION: " + t);
            t.printStackTrace(System.out);
        }
        System.out.println((currentOk ? "PASS  " : "FAIL  ") + name);
        if (currentOk) passed++;
        else failures++;
    }
}
