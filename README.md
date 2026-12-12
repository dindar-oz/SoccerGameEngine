# Soccer Game Engine

A 5-a-side soccer simulation for the *AI for Games* course. You write the AI of the players
and your team plays matches against other teams.

## Requirements

- JDK 17 or newer (`java` and `javac` on your `PATH`). Nothing else: the graphics use Java2D/Swing,
  which comes with the JDK, so it runs on Windows, Linux and macOS (including Apple Silicon).

## Running

| What | Windows | Linux / macOS |
|---|---|---|
| Watch a match | `soccer.bat run simple yourteam` | `./soccer.sh run simple yourteam` |
| Match without graphics | `soccer.bat run --headless simple yourteam` | `./soccer.sh run --headless simple yourteam` |
| Round-robin tournament | `soccer.bat tournament simple dummy yourteam` | `./soccer.sh tournament simple dummy yourteam` |
| Engine tests | `soccer.bat test` | `./soccer.sh test` |

In IntelliJ IDEA, open the folder and use the `SoccerMatch`, `PlayYourself`, `Tournament` and `EngineTests` run configurations.
`SoccerMatch` has no program arguments, so it plays the default teams set in `SoccerMatch.main`;
team names given as program arguments replace those defaults.

Teams are given as a `TeamFactory` class name (for example `soccer.student.YourTeam`) or as an alias.
The first team starts on the left and the teams swap sides at half time.

| Alias | Team | Level |
|---|---|---|
| `dummy` | Players stand still and kick the ball at goal if it reaches them. | Target practice |
| `simple` | Everyone chases the ball and kicks it at the goal. | Easy |
| `tactical` | Goalkeeper, defenders and attackers. It predicts the ball's path, sends whoever can intercept first, and simulates candidate kicks before kicking. | Hard: beat this one |
| `yourteam` | The template in `soccer.student`. | Yours |
| `human:<team>` | You control one player, `<team>`'s AI the others (see below). `human` alone is `human:simple`. | Debugging |

Press V while watching `tactical` to see its intercept targets, predicted ball path and kick decisions.

Options:

| Option | Meaning |
|---|---|
| `--seed N` | Random seed. The same seed and the same teams replay exactly the same match. The seed is printed with every result. |
| `--half-seconds S` | Length of each half (default 60). |
| `--ai-budget-ms N` | AI time per team per tick (default 20). |
| `--max-timeouts N` | Timeouts allowed before a team is disqualified (default 100). |
| `--out FILE` | Append results to a CSV file. |
| `--quiet` | Print results only. |
| `--rounds N` | (tournament) Play each pairing N times, alternating sides. |
| `--record FILE` | (match with a `human:` team, in a window) Append every tick you play to a CSV file: the positions and velocities of the ball and all players, and your input. Off by default. |

Keys in the game window: **SPACE** pause, **V** show/hide debug drawings, **M** sound on/off,
**1–4** speed ×1/×2/×4/×8.

### Play yourself

`soccer.bat run human:tactical simple` (or `new HumanTeam(new TacticalTeam())` in code): you
control one player, the team's AI controls the other four. Useful to test your AI against
situations you create, and to record demonstrations (`--record`).

- **W A S D** or the arrow keys move. Your player has a yellow ring.
- Hold the **left mouse button** to pass to the cursor (the ball stops near it), the **right
  button** to shoot towards the cursor at full power. While a button is held your player runs
  onto the ball by itself and kicks as soon as it can.
- While your team has the ball (one of yours is nearer to it than every opponent), you always
  control the player nearest to it. Otherwise you keep your player; **Q** switches to the
  teammate nearest to the ball.
- The rules are the same as for the AI: speed and acceleration limits, stamina and fatigue.

Only one of the two teams can be human (two human teams are refused, also in a tournament), and
only in a window: headless (and in tournaments) the team's AI plays all five players. Without a human team none of this input is read, so AI matches are
not slowed down.

The window plays sounds: the referee's whistle at kick-offs, half time and full time, a kick
sound for firm kicks (slower than 200 px/s, such as dribbling touches, stays silent; none above ×2
speed) and the crowd after a goal. After a goal and at half time play is held for a moment, then
the referee whistles for the kick-off. This only happens on screen; headless matches and
tournaments are silent and the simulation is the same either way. The sounds are WAV files in
`res/sounds`; replace them to change the sounds.
The window can be resized; the pitch scales to fit.

## Writing your team

Start from [`src/soccer/student`](src/soccer/student):

- [`YourTeam`](src/soccer/student/YourTeam.java) implements `TeamFactory`. It names your team and
  creates one `PlayerAI` per player. Player 0 starts in goal. You can create different AIs for
  different players.
- [`YourAI`](src/soccer/student/YourAI.java) implements `PlayerAI`, the brain of one player.

Everything you need is in [`soccer.api`](src/soccer/api) and in the movement code of the course
framework, which is included under [`src/live`](src/live) exactly as in the labs:

- `live.util.Vector2D`: the immutable vector (`plus`, `minus`, `times`, `length`, `normalize`,
  `truncate`, `distanceTo`, `angle`, `Vector2D.fromAngle`, ...).
- `live.movement.core`: `Agent`, `Kinematic`, `SteeringOutput`, `KinematicSteeringOutput`.
- `live.movement.behavior`: `SteeringBehavior` and `KinematicBehavior`, with `Seek`, `Arrive` and
  `Pursue` (steering) and `KinematicSeek` (kinematic). Write your own behaviours, or bring the ones
  from the labs, by implementing one of the two interfaces.

`me` is an `Agent`, and so is the ball (`game.getBall()`), so they work as characters and targets:
`new Pursue(game.getBall(), GameRules.MAX_ACCELERATION)`, `new Arrive(Agent.at(point), ...)`.

Every tick (60 per second) the engine calls each of your players in this order:

1. `hear(sender, message)`: messages your teammates sent last tick.
2. `getBehavior(me, game)`: how to move. Return a `SteeringBehavior` or a `KinematicBehavior`; the
   engine calls its `getSteering(me)` and applies the result under the rules below.
3. `getKick(me, game)`: what to do with the ball if you can reach it: `Kick.towards(...)`,
   `Kick.withVelocity(...)`, `Kick.stop()` or `Kick.none()`.
4. `talk(me, game)`: a message for your teammates, or `null`.
5. `debugDraw(me, game, g)`: optional lines, circles and text on the pitch (only when the game is drawn).

`me` (`PlayerView`) and `game` (`GameView`) are read-only snapshots of the start of the tick;
every player of both teams sees the same snapshot.

### Rules to know

All numbers are in [`GameRules`](src/soccer/api/GameRules.java). In short:

- **Coordinates:** the origin is at the bottom left; the pitch is 1320 × 720. Team 0 defends the
  left goal and team 1 the right one. **You change sides at half time**, so use `me.getTeam()`,
  `game.getGoalCenter(team)` and `game.getOpponentGoalCenter(team)`; never hard-code a direction.
- **Units:** as in the framework, pixels, seconds and radians: speeds in px/s, accelerations in
  px/s², rotations in rad/s. One tick is `TICK_DT` = 1/60 s.
- **Movement:** the maximum speed is `MAX_SPEED` (90 px/s) and the maximum acceleration is
  `MAX_ACCELERATION` (900 px/s²). The velocity a `KinematicBehavior` asks for is also reached
  with at most `MAX_ACCELERATION`. Players move like the framework's `Kinematic.update`: first
  with their current velocity, then the acceleration changes the velocity. A player always faces
  the direction it moves in.
- **Stamina:** running costs stamina and it regenerates over time. Below `FATIGUE_STAMINA` a player
  is *fatigued*: it ignores its AI and slows down until its stamina is back to `FATIGUE_RECOVER_STAMINA`.
- **Kicking:** you can kick when your centre is within `KICK_DISTANCE` of the ball's centre. If
  several players can kick, one is picked at random. A kick succeeds with probability
  `kickProbability(speed)`: always when standing still, half the time at full speed. Ball speed is
  limited to `MAX_BALL_SPEED`.
- **Ball:** it slows down by `BALL_FRICTION` with a little random noise and bounces off the walls.
  The goal mouths are open (no wall between the posts). Players can get as close to a wall as the
  ball, so a ball against a wall or in a corner can always be played.
  There are no throw-ins; a goal counts when the ball touches the goal line between the posts.
- **After a goal**, everyone returns to their kick-off positions.
- **Time limit:** a team's players together get `--ai-budget-ms` per tick. A slow team does nothing
  for that tick; one that is slow too often is **disqualified** and loses.
- **Exceptions** in your code are printed with a stack trace and counted; the player just does
  nothing for that part of the tick. Fix them; they cost you.

The players of one team are always called from the same thread, one after another, so they can
share data safely, for example through an object created in your `TeamFactory`.

## Project layout

```
src/
  soccer/api/        what students program against (PlayerAI, TeamFactory, views, GameRules, Kick)
  soccer/student/    template for your team
  soccer/teams/      reference teams (Simple, Dummy; tactical/ is the strong one)
  soccer/internal/   the engine: simulation, AI runner, Java2D renderer (do not depend on it)
  soccer/            command-line entry points (SoccerMatch, Tournament)
  util/              RandomUtils (seeded per match)
  live/              the part of the course framework's movement code the game uses (Vector2D,
                     Agent, Kinematic, steering outputs, Seek, Arrive, Pursue, KinematicSeek)
test/                engine tests (plain Java, run with "soccer test")
res/                 pitch texture, sounds/ (WAV files)
```

## For the instructor

- Grade with the headless tournament, for example
  `soccer.bat tournament --quiet --out results.csv teamA.Team teamB.Team ...`.
  A 2 × 60 s match takes about a second. The CSV has the seed of every match, so a disputed
  match can be replayed on screen with `run --seed N`.
- Timeouts and exception counts per team are in the CSV too.
- Students' AIs run in the same JVM as the engine. The API only hands out copies, so a team
  cannot change the game through the objects it is given, but determined cheating through
  reflection is not prevented. Review submissions for it.
