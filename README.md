# Soccer Game Engine

A 5-a-side soccer simulation for the *AI for Games* course. You write the AI of the players
and your team plays matches against other teams.

## Requirements

- JDK 8 or newer (`java` and `javac` on your `PATH`). Nothing else: the graphics use Java2D/Swing,
  which comes with the JDK, so it runs on Windows, Linux and macOS (including Apple Silicon).

## Running

| What | Windows | Linux / macOS |
|---|---|---|
| Watch a match | `soccer.bat run simple yourteam` | `./soccer.sh run simple yourteam` |
| Match without graphics | `soccer.bat run --headless simple yourteam` | `./soccer.sh run --headless simple yourteam` |
| Round-robin tournament | `soccer.bat tournament simple dummy yourteam` | `./soccer.sh tournament simple dummy yourteam` |
| Engine tests | `soccer.bat test` | `./soccer.sh test` |

In IntelliJ IDEA, open the folder and use the `SoccerMatch`, `Tournament` and `EngineTests` run configurations.

Teams are given as a `TeamFactory` class name (for example `soccer.student.YourTeam`) or as an alias.
The first team starts on the left and the teams swap sides at half time.

| Alias | Team | Level |
|---|---|---|
| `dummy` | Players stand still and kick the ball at goal if it reaches them. | Target practice |
| `simple` | Everyone chases the ball and kicks it at the goal. | Easy |
| `tactical` | Goalkeeper, defenders and attackers. It predicts the ball's path, sends whoever can intercept first, and simulates candidate kicks before kicking. | Hard: beat this one |
| `yourteam` | The template in `soccer.student`. | Yours |

Press D while watching `tactical` to see its intercept targets, predicted ball path and kick decisions.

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

Keys in the game window: **SPACE** pause, **D** show/hide debug drawings, **1–4** speed ×1/×2/×4/×8.
The window can be resized; the pitch scales to fit.

## Writing your team

Start from [`src/soccer/student`](src/soccer/student):

- [`YourTeam`](src/soccer/student/YourTeam.java) implements `TeamFactory`. It names your team and
  creates one `PlayerAI` per player. Player 0 starts in goal. You can create different AIs for
  different players.
- [`YourAI`](src/soccer/student/YourAI.java) implements `PlayerAI`, the brain of one player.

Everything you need is in [`soccer.api`](src/soccer/api) and the steering behaviours in
[`movement.steering`](src/movement/steering) (`Seek`, `Arrive`, `Face`, `Align`, `Wander`, ... or your own).

Every tick (60 per second) the engine calls each of your players in this order:

1. `hear(sender, message)`: messages your teammates sent last tick.
2. `getSteering(me, game)`: how to move. Return a `SteeringBehavior`.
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
- **Movement:** the maximum speed is `MAX_SPEED` and the maximum acceleration is `MAX_ACCELERATION`.
  Kinematic steering (a requested velocity) is also limited by `MAX_ACCELERATION`.
- **Stamina:** running costs stamina and it regenerates over time. Below `FATIGUE_STAMINA` a player
  is *fatigued*: it ignores its AI and slows down until its stamina is back to `FATIGUE_RECOVER_STAMINA`.
- **Kicking:** you can kick when your centre is within `KICK_DISTANCE` of the ball's centre. If
  several players can kick, one is picked at random. A kick succeeds with probability
  `kickProbability(speed)`: always when standing still, half the time at full speed. Ball speed is
  limited to `MAX_BALL_SPEED`.
- **Ball:** it slows down by `BALL_FRICTION` with a little random noise and bounces off the walls.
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
  movement/          physics and steering behaviours
  util/              RandomUtils (seeded per match), VectorUtils
test/                engine tests (plain Java, run with "soccer test")
lib/                 javaGeom (the Vector2D class)
res/                 pitch texture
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
