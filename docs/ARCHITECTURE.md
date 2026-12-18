# Architecture — fl0w for Android TV

**Project name: `fl0w` — with a digit zero.** Repository, app name and title wordmark all use
it (the user's choice). "flOw" is reserved for the original game.

A native Android TV app, written in Kotlin. Reference for gameplay and look: **flOw (PlayStation 3,
2007)**, as established in `docs/ORIGINAL_RESEARCH.md` — read its "Suggested re-implementation
brief (PS3)" and the PS3 parts of sections B to G before touching the simulation or the renderer.
The 2008 expansion (Man O' War, camera food, winged food, spike fish) is not part of this port.
Playable with the TV remote's D-pad or a joystick.

## 1. Shape of the system

```
core/    Kotlin/JVM library — NO Android imports, ever.
           tv.flow.game.sim     rules, creatures, food, planes, campaign states, input model
           tv.flow.game.synth   audio synthesis (pure DSP)
app/     Android TV application, depends on :core — a thin platform layer.
           tv.flow.game            MainActivity, GameView (loop, wiring)
           tv.flow.game.input      key and joystick mapping
           tv.flow.game.render     Canvas renderer, effects, screens
           tv.flow.game.audio      AudioTrack output for the synth
           tv.flow.game.save       preferences
```

- No assets: every sprite is generated at runtime as gradient bitmaps; every sound is
  synthesised. Nothing from the original game is copied — its rules are re-implemented.
- No Gradle wrapper is committed; CI generates it.
- Nothing is built on the developer workstation this project started on (no JDK/SDK there).
  All building and test-running happens in GitHub Actions.

## 2. Rules for every file

- Kotlin only, JVM target 17, tests with JUnit 4.
- **Work in small steps**: one file per Write call, about 200 lines per file at most, no
  whole-file Edits, short reasoning before each tool call. (A helper was killed by the 32,000-token
  output limit of a single response.)
- Core hot loop: mutate in place, no allocations per simulation step, no boxed numbers.
- Fixed simulation step `Tuning.STEP` (1/60 s); all randomness through `Rng`.
- Core never reads the clock. `Game.update(dt, input)` is the only entry point.
- The public names in §4 to §6 are a contract: implement them exactly. Additions are welcome,
  renames are not. If a contract item proves impossible, stop and tell the orchestrator.
- Comments are short and only where the code does not explain itself. No TODOs, no stubs.
- No deprecated APIs except where §7 names one.
- When overriding or calling Android methods whose Java parameters carry no nullability
  annotation, declare the Kotlin parameters non-null.

## 3. File ownership

Several helpers work in this directory at the same time. Only create or change files under
your own paths; read anything you like.

| Owner | Paths |
|---|---|
| `core-sim` | `core/src/main/kotlin/tv/flow/game/sim/**` and `core/src/test/kotlin/tv/flow/game/sim/**`, **except** `LevelSpec.kt`, `Campaigns.kt` and `CampaignsTest.kt` |
| `core-campaigns` | `core/src/main/kotlin/tv/flow/game/sim/LevelSpec.kt`, `.../sim/Campaigns.kt`, `core/src/test/kotlin/tv/flow/game/sim/CampaignsTest.kt` |
| `audio` | `core/src/main/kotlin/tv/flow/game/synth/**`, `core/src/test/kotlin/tv/flow/game/synth/**`, `app/src/main/kotlin/tv/flow/game/audio/**`, `app/src/test/kotlin/tv/flow/game/audio/**` |
| `app-shell` | `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `core/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, `app/src/main/kotlin/tv/flow/game/*.kt`, `app/src/main/kotlin/tv/flow/game/input/**`, `app/src/main/kotlin/tv/flow/game/save/**`, `app/src/test/kotlin/tv/flow/game/input/**`, `app/src/test/kotlin/tv/flow/game/save/**`, `app/src/androidTest/**`, `.github/workflows/**`, `.gitignore`, `tools/**` |
| `app-render` | `app/src/main/kotlin/tv/flow/game/render/**`, `docs/art/*.png` — frozen since the first play test |
| `gl-engine` | `app/src/main/kotlin/tv/flow/game/gl/**` except `gl/scene/**`; for the GPU task also `MainActivity.kt`, `GameView.kt`, `SmokeTest.kt`, and the manifest only if GLES 3.0 must be declared optional |
| `gl-scene` | `app/src/main/kotlin/tv/flow/game/gl/scene/**` |
| orchestrator | `README.md`, `docs/**` (except the research document and the images) |

## 4. Simulation contract (`core`, package `tv.flow.game.sim`)

### Input

```kotlin
/** Controller-agnostic input, filled in by the platform layer, read once per simulation step. */
class InputState {
    /** Steering vector, each component in -1..1, total length at most 1. Zero means "hold still". */
    var aimX: Float = 0f
    var aimY: Float = 0f

    /** True while the ability button is held. */
    var boost: Boolean = false

    /** One-shot presses raised by the platform since the previous step; the simulation clears them. */
    var pressUp: Boolean = false
    var pressDown: Boolean = false
    var pressLeft: Boolean = false
    var pressRight: Boolean = false
    var pressOk: Boolean = false
    var pressBack: Boolean = false

    fun clearPresses()
}
```

### Enums

```kotlin
/** A species. The first five and the last are playable, in unlock order. */
enum class CreatureKind { SNAKE, JELLYFISH, MANTA, ELECTRIC_EEL, PREDATOR, PUFFERFISH, FOOD_SPITTER, CREDIT_SNAKE }

enum class FoodType { BASIC, EVOLUTION, FLOWER, RED, BLUE, BALL, CREDIT }

/** White is normal. Blue: just bitten. Red: angry, after a flower. Yellow: stunned or dizzy. */
enum class Status { NORMAL, HURT, ANGRY, STUNNED }

enum class GameState { CONTROLS, LOGO, POOL, PLAY, LEVEL_CHANGE, HURT, COMPLETE, PAUSE }

enum class BodyPlan { CHAIN, JELLY, MANTA, PUFFER }
enum class Decoration { CILIA, FLAGELLUM, FINS, WINGS, SPOTS, TENTACLES, BARBS, SPIKES }
enum class Size(val scale: Float) {
    TINY(0.45f), SMALL(0.7f), NORMAL(1f), MEDIUM(1.25f), LARGE(1.5f),
    BIG(1.9f), VERY_BIG(2.4f), GIANT(3f), EXTRA_LARGE(3.6f)
}
```

### Events

```kotlin
sealed class GameEvent {
    abstract val x: Float
    abstract val y: Float

    /** The player swallowed food. `dots` is its nutrition, 0 for special food. */
    data class Eat(override val x: Float, override val y: Float, val food: FoodType, val dots: Int) : GameEvent()
    /** The player gained a health circle or an evolution stage. */
    data class Evolve(override val x: Float, override val y: Float) : GameEvent()
    /** The player grew a new segment. */
    data class Grow(override val x: Float, override val y: Float) : GameEvent()
    /** The player bit a health circle off another creature. */
    data class CircleTaken(override val x: Float, override val y: Float) : GameEvent()
    /** The player lost a health circle. */
    data class CircleLost(override val x: Float, override val y: Float) : GameEvent()
    /** A creature died and broke into food; `big` for a large one. */
    data class CreatureDeath(override val x: Float, override val y: Float, val big: Boolean) : GameEvent()
    /** The player lost its last circle and retreats one level up. */
    data class PlayerDefeated(override val x: Float, override val y: Float) : GameEvent()
    /** The camera moves between planes. Depths are level indices; −1 for the logo and pool. */
    data class Dive(override val x: Float, override val y: Float, val fromDepth: Int, val toDepth: Int) : GameEvent()
    data class Rise(override val x: Float, override val y: Float, val fromDepth: Int, val toDepth: Int) : GameEvent()
    /** The player used its creature's ability. */
    data class Ability(override val x: Float, override val y: Float, val kind: CreatureKind) : GameEvent()
    /** The player ate a flower and turned angry. */
    data class Angry(override val x: Float, override val y: Float) : GameEvent()
    /** The player became stunned or dizzy. */
    data class Stunned(override val x: Float, override val y: Float) : GameEvent()
    /** The player ate the game-complete ball: the campaign is finished. */
    data class CampaignComplete(override val x: Float, override val y: Float) : GameEvent()
    /** The player ate an egg in the selection pool and hatched that creature. */
    data class Hatch(override val x: Float, override val y: Float, val kind: CreatureKind) : GameEvent()
    /** The player left the selection pool for the first level. */
    data class GameStart(override val x: Float, override val y: Float, val kind: CreatureKind) : GameEvent()
}
```

`x` and `y` are world coordinates of the plane the player is on.

### Creatures

```kotlin
/** One circle of a creature's body. Index 0 of `Organism.segments` is the head. */
class Segment {
    var x: Float = 0f
    var y: Float = 0f
    var r: Float = 1f
    /** Direction, in radians, from this segment towards the one ahead of it. */
    var dir: Float = 0f
    /** Evolution stage, 0 (unevolved) to 5. */
    var stage: Int = 0
    /** Food dots stored here. An unevolved segment holds one, an evolved one up to five. */
    var dots: Int = 0
    var hasCircle: Boolean = false
    /** False once bitten: the circle stays dim until basic food recharges it. */
    var circleLit: Boolean = false
}

/** A creature: the player and every computer creature. */
class Organism(val id: Int, val kind: CreatureKind, val isPlayer: Boolean) {
    /** Head first. Never empty while alive. */
    val segments: ArrayList<Segment> = ArrayList()
    /** Heading of the head in radians. 0 = +x (right), +π/2 = +y (down the screen). */
    var angle: Float = 0f
    /** Current speed in world units per second. */
    var speed: Float = 0f
    /** Advances while swimming; drives the undulation drawing. */
    var wavePhase: Float = 0f
    /** 0 = closed, 1 = fully open. */
    var mouthOpen: Float = 0f
    var status: Status = Status.NORMAL
    /** Seconds left in a status other than NORMAL. */
    var statusTime: Float = 0f
    var alive: Boolean = true
    /** Seconds of remaining immunity (player only). */
    var invulnerable: Float = 0f
    /** Seconds until the food in transit reaches the next segment; 0 when nothing is in transit. */
    var digestionTimer: Float = 0f
    /** Dots still travelling down the body. */
    var dotsInTransit: Int = 0
    /** Index of the segment the food in transit is in; −1 when nothing is in transit. */
    var transitIndex: Int = -1
    /** Evolution food travelling down the body. */
    var evolutionsInTransit: Int = 0
    /** Seconds remaining of the running ability; 0 when idle. */
    var abilityTime: Float = 0f
    /** Stored charges: the Electric Eel's spots. */
    var charges: Int = 0
    /** The Electric Eel's cloak is active. */
    var cloaked: Boolean = false
    /** Puffer fish inflation: 0 flat, 1 puffed. */
    var puff: Float = 0f
    /** Size class multiplier: 1 for the player. */
    var scale: Float = 1f
        private set
    val bodyPlan: BodyPlan
    val decorations: Set<Decoration>

    val head: Segment get() = segments[0]
    val headRadius: Float get() = segments[0].r
    /** Two head radii; larger while angry or spinning. */
    val mouthRadius: Float
    /** Distance from the head to the centre of the last segment. */
    fun reach(): Float
    fun litCircles(): Int
    fun dimCircles(): Int
    /** Cruising speed in world units per second. */
    fun cruiseSpeed(): Float
    /** True when the ability button can start the ability now. */
    fun abilityReady(): Boolean
}
```

### Food, eggs, planes

```kotlin
class Food {
    var x: Float = 0f
    var y: Float = 0f
    var r: Float = 1f
    var type: FoodType = FoodType.BASIC
    /** Nutrition of basic food, 1..5; 0 for other food. */
    var dots: Int = 0
    /** Index of the credit line this circle belongs to, or −1. */
    var line: Int = -1
}

class Egg(val kind: CreatureKind, var x: Float, var y: Float)

/** One plane of water. A campaign's level k lies at depth k; the pause plane lies half a level above its level. */
class Plane(
    val depth: Float,
    /** Campaign level index, or −1 for the logo, pool and pause planes. */
    val levelIndex: Int,
    val waterTop: Int,
    val waterBottom: Int,
) {
    /** Computer creatures; excludes the player. */
    val creatures: List<Organism> = ArrayList()
    val food: List<Food> = ArrayList()
    val eggs: List<Egg> = ArrayList()
    /** Number of credit text lines; their circles are food of type CREDIT, in line order. */
    var creditLines: Int = 0
}

/** Camera position in world units. `zoom` converts world units to 1920×1080 design pixels (always 1). */
class Camera {
    var x: Float = 0f
    var y: Float = 0f
    var zoom: Float = 1f
}

data class SaveData(
    /** How many creatures are unlocked, 1 to 6: Snake, Jelly Fish, Manta, Electric Eel, Predator, Credit Snake. */
    val unlocked: Int = 1,
    val creditsSeen: Boolean = false,
)

object Tuning {
    /** Fixed simulation step in seconds. */
    const val STEP = 1f / 60f
}
```

### Game

```kotlin
class Game(seed: Long) {
    var state: GameState = GameState.CONTROLS
        private set
    /** Seconds spent in the current state; advances in every state. */
    var stateTime: Float = 0f
        private set
    /** The player's creature. */
    var campaign: CreatureKind = CreatureKind.SNAKE
        private set
    /** Campaign level, 0..15 (0..6 for the credits); −1 in the logo and pool. */
    var depth: Int = -1
        private set
    /** Where the camera looks, in planes: level k is k, the pause plane above it k − 0.5. Moves smoothly on a level change. */
    var cameraDepth: Float = 0f
        private set
    val camera: Camera = Camera()
    /** Every plane near the camera, deepest first. Always holds `playerPlane`. */
    val planes: List<Plane>
    var playerPlane: Plane
        private set
    var player: Organism
        private set
    /** Creatures available in the selection pool, in unlock order. */
    val unlocked: List<CreatureKind>
    /** True after Back on the controls, logo or pool screen, until `acknowledgeExit()`. The platform finishes the activity. */
    var exitRequested: Boolean = false
        private set

    /** Advance by one fixed step. */
    fun update(dt: Float, input: InputState)
    /** Returns the events raised since the last call and clears them. */
    fun drainEvents(): List<GameEvent>
    /** While playing, retires the creature to the pause plane — the game's own pause. No effect otherwise. */
    fun pause()
    fun acknowledgeExit()
    fun applySave(save: SaveData)
    fun toSave(): SaveData
}
```

### Levels (data, owned by `core-campaigns`)

```kotlin
/** Computer creatures of one kind on a level. */
data class Group(
    val kind: CreatureKind,
    val size: Size = Size.NORMAL,
    val count: Int = 1,
    /** Hunts the player from anywhere on the level. */
    val chases: Boolean = false,
    /** Never bites, whatever its kind. */
    val harmless: Boolean = false,
)

data class LevelSpec(
    val groups: List<Group> = emptyList(),
    /** Basic food kept on the plane. */
    val basicFood: Int = 8,
    val evolutionFood: Int = 0,
    val flowers: Int = 0,
    /** Basic food swims away from creatures. */
    val fleeingFood: Boolean = false,
    /** Credit text lines, each with a CREDIT circle in front of it. */
    val creditLines: Int = 0,
)

object Campaigns {
    /** Playable creatures in unlock order. */
    val order: List<CreatureKind>
    /** The sixteen levels of a creature (seven for the credits), first level first. */
    fun levels(kind: CreatureKind): List<LevelSpec>
    /** ARGB water colour at the top of the first and of the last level of a campaign. */
    fun waterTop(kind: CreatureKind): Int
    fun waterBottom(kind: CreatureKind): Int
    /** ARGB water colour of the logo and pool planes. */
    val menuWater: Int
}
```

### Rules the simulation must implement

1. **Bodies.** A creature is a chain of segments with the head first. The player starts as a
   head and two body segments, the head at stage 1 with a lit circle. Segment radius is
   28 × `scale` world units at stage 0 (56 design pixels across, so that it reads on a
   television) and grows 3 % per stage.
2. **Steering.** The creature turns towards the aim (4.7 rad/s, slower when large or stunned)
   and swims at `cruiseSpeed × aim length`. Speed rises with the body: about 96 world units per
   second for a fresh creature, plus 7 per body segment (counted up to 24) and 14 per evolution
   stage, times the square root of `scale`.
3. **Biting.** A creature that is not digesting bites the nearest food, or the nearest lit
   circle of another creature, that lies in front of it (within 90° of its heading), within
   15 head radii, and closer than its mouth radius. One bite removes one circle: the victim
   turns blue and flees from the attacker for 3 s at 1.8× speed; the eater is recharged (two
   dots in transit and, if it has a dim circle, that circle re-lit). A creature whose circles
   are all dim dies: each segment becomes basic food carrying its stored dots, the head becomes
   evolution food, a creature of ten or more body segments also leaves a flower. There is no
   size rule — a small creature can bite a big one. An immune player cannot be bitten.
   Computer creatures never touch red, blue, ball or credit food.
4. **Food.** Basic food carries 1 to 5 dots and re-lights one dim circle of the eater.
   Dots travel down the body, one segment every 0.25 s (0.125 s while angry or boosting),
   filling each segment to its capacity; when the last segment fills, every segment is
   emptied and one segment is added (24 body segments at most; past the limit the
   least-evolved segment evolves instead). Leftover dots are released as food at the tail.
   Evolution food travels the same way, then upgrades the first segment from the head that is
   below stage 5: one without a circle gains a lit circle, any other goes up one stage. A
   creature has at most 8 circles (3 for the Manta). A flower makes the eater angry for 12 s:
   mouth ×1.4, speed ×1.3.
5. **Being defeated.** When the player's last circle goes dim it retreats one level up (not
   above the first level), gets one circle back, keeps its size and is immune for 3 s; the
   Predator also loses its last segment. The Credit Snake has no circles and cannot be bitten.
6. **Level changes.** Red travel food dives one level, blue travel food rises one level. Every
   level has one of each, except no blue on the first level and no red on the last. The camera
   dollies: 1.2 s down, 0.5 s up; the player is immune until 2 s after arriving. The last
   level's centre holds the game-complete ball.
7. **Pause plane.** Back while playing, 12 s of idle input (aim length below 0.05 and the
   ability button released — a direction held unchanged is still input and resets the timer),
   or `pause()`: the creature rises half a level to an empty plane holding a red and a blue
   travel food. Back or the red food returns to the level; the blue food goes to the selection
   pool. The level below is still simulated.
8. **Abilities** (the OK button). Snake and Credit Snake: swim faster while held — accelerate
   to at least 480 world units per second. Jelly Fish: a 1.5 s spin that pulls in food and
   smaller creatures and widens the mouth, then 1.5 s dizzy. Manta: a 1 s rush at 3× speed that
   costs one tail segment, which regrows after 8 s — so the rush needs more than three
   segments and is unavailable to a creature that has none to spare. Electric Eel: cloak for up to 5 s or until
   a bite, which stuns the victim for 3 s; one of six spots is spent, spots return one every
   6 s. Predator: lunge at the nearest circle within reach for 0.6 s. A stunned creature cannot
   use its ability and is sluggish.
9. **Computer creatures.** All hunt food and circles as in rule 3, except puffer fish and
   food-spitting fish, which never bite. A puffer fish puffs up when another creature's head
   comes near and pushes it away; while puffed it cannot be bitten. A food-spitting fish
   releases five pieces of basic food when it loses a circle. Groups marked `chases` go for the
   player's circles from anywhere on the level. A bitten creature flees. Creatures stay within
   about 1.3 screen radii of the camera.
10. **Planes.** A campaign's levels are stacked planes that share one coordinate system. The
    player's plane and the one below it are simulated; a plane is populated from its `LevelSpec`
    when it comes near the camera. The pause plane holds only the player and two travel foods.
11. **Screens.** `CONTROLS`: OK goes to `LOGO`, Back sets `exitRequested`. `LOGO`: the creature,
    a fresh Snake at (0, 300) facing up, and one basic food at (0, 20) — under the wordmark;
    eating it goes to `POOL`. `POOL`: the player is the current creature;
    one egg per unlocked creature and a red travel food; eating an egg hatches that creature;
    eating the red food starts its first level; Back sets `exitRequested`. Eating the
    game-complete ball: `COMPLETE` for 4 s, the next creature is unlocked and hatched, back to
    `POOL`; after the credits' ball, back to `POOL` with `creditsSeen` set.
12. The simulation clears the input's presses at the end of every step.

## 5. Render contract (`app`, package `tv.flow.game.render`)

**Since the owner's first play test (2026-12-18) the game is drawn on the GPU: `docs/GPU_RENDERER.md` is
the design, contract and art direction of that renderer** (OpenGL ES 3.0, package
`tv.flow.game.gl`). The Canvas renderer described below stays as it is: it is the fallback for
a device without OpenGL ES 3.0, and nobody edits it.

```kotlin
/** Maps world units to pixels of a 1920×1080 design frame scaled to cover the view. */
class Viewport(val widthPx: Int, val heightPx: Int) {
    /** Pixels per design pixel. */
    val scale: Float
    /** World → screen. */
    fun screenX(worldX: Float, cameraX: Float, zoom: Float): Float
    fun screenY(worldY: Float, cameraY: Float, zoom: Float): Float
    /** The view's size in design pixels. */
    val designWidth: Float
    val designHeight: Float
}

class GameRenderer(context: Context) {
    /** Feeds gameplay events to the effects. Called before `draw` for the same step. */
    fun onEvents(events: List<GameEvent>)
    fun draw(canvas: Canvas, game: Game, widthPx: Int, heightPx: Int)
    fun release()
}
```

The renderer reads the game only through the public API in §4 and never mutates it.

**Planes in perspective** are the signature of the game. For each plane of `game.planes`, with
`d = plane.depth − game.cameraDepth`:

- scale about the screen centre: `600 / (600 + d × 300)` — 1 on the camera's plane, 0.667 one
  level below, 1.2 half a level above;
- alpha: 1 for the plane nearest the camera; for the others `1 − 0.7 × d` when below (0.3 one
  level down, 0 further) and `1 + d` when above (0 one level up), so planes fade in as the
  camera approaches them;
- planes below are drawn soft (larger, fainter sprites), planes above larger and clear.

Draw the deepest plane first. Positions on a plane are offset by the camera (`game.camera.x`,
`y`) and scaled by the plane's scale. The water colour is a cross-fade of the planes' colours
weighted by their distance from the camera. Idle motion (cilia, undulation, plankton) is driven
by `game.stateTime` when the world is not being simulated (`CONTROLS`).

## 6. Audio contract

```kotlin
// core, package tv.flow.game.synth — pure Kotlin
class SynthEngine(val sampleRate: Int) {
    /** Fills `pcm` with interleaved stereo 16-bit samples and returns the number of frames written. */
    fun render(pcm: ShortArray, frames: Int): Int
    fun setScene(depth: Int, maxDepth: Int, state: GameState)
    fun onEvent(event: GameEvent)
    fun setPaused(paused: Boolean)
    fun setMuted(muted: Boolean)
    fun release()
}

// app, package tv.flow.game.audio
class AudioEngine(context: Context) {
    /** Starts output on a background thread. Safe to call again. */
    fun start()
    fun pause()
    fun resume()
    fun release()
    fun onEvent(event: GameEvent)
    fun setScene(depth: Int, maxDepth: Int, state: GameState)
    fun setMuted(muted: Boolean)
}
```

## 7. Platform behaviour (`app`)

- One activity, `MainActivity`, theme `Theme.DeviceDefault.NoActionBar.Fullscreen`, landscape,
  immersive, `FLAG_KEEP_SCREEN_ON`. One child view: `GameView`.
- `GameView` owns the `Game`, the `InputState`, the `GameRenderer` and the `AudioEngine`, and runs
  the loop in `onDraw`: accumulate elapsed time, run fixed steps of `game.update` (before each
  step `mapper.update(input)`), drain events to renderer and audio, draw, then
  `postInvalidateOnAnimation()`. Everything stays on the UI thread. A frame contributes at most
  0.1 s and six steps.
- After the steps `GameView` also: sets the audio scene when depth or state changes
  (`audio.setScene(game.depth, 15, game.state)` — 6 for the credits, 0 outside a campaign);
  saves `game.toSave()` on `GameStart`, `CampaignComplete` and when the activity pauses; finishes
  the activity through a callback when `game.exitRequested` is true, then calls
  `game.acknowledgeExit()`.
- Lifecycle. `GameView.onPause()`: stop stepping, `mapper.clear()`, `audio.pause()`, save.
  `GameView.onResume()`: `game.pause()` if the state is `PLAY` (the creature retires to the safe
  pause plane while the app was away), `audio.resume()`, `audio.start()`, restart drawing.
- D-pad held keys form `aimX`/`aimY` (diagonals normalised). Joystick axes override the D-pad
  when a stick is deflected beyond a dead-zone of 0.18. OK-type buttons set `boost` while held.
  One-shot presses are latched until the simulation step consumes them; key repeats are ignored.
  The game view consumes every key in the table and never passes Back on.

| Input | Android key codes |
|---|---|
| Up | `DPAD_UP`, `DPAD_UP_LEFT`, `DPAD_UP_RIGHT` |
| Down | `DPAD_DOWN`, `DPAD_DOWN_LEFT`, `DPAD_DOWN_RIGHT` |
| Left | `DPAD_LEFT`, `DPAD_UP_LEFT`, `DPAD_DOWN_LEFT` |
| Right | `DPAD_RIGHT`, `DPAD_UP_RIGHT`, `DPAD_DOWN_RIGHT` |
| OK / ability | `DPAD_CENTER`, `ENTER`, `NUMPAD_ENTER`, `SPACE`, `BUTTON_A`, `BUTTON_X`, `BUTTON_L1`, `BUTTON_R1`, `BUTTON_L2`, `BUTTON_R2` |
| Back | `BACK`, `ESCAPE`, `BUTTON_B`, `BUTTON_START`, `BUTTON_SELECT`, `MENU` |

  Joystick (`MotionEvent`, source class joystick): left stick `AXIS_X`/`AXIS_Y`, right stick
  `AXIS_Z`/`AXIS_RZ`, D-pad hat `AXIS_HAT_X`/`AXIS_HAT_Y`; whichever is deflected most is used.
  `AXIS_LTRIGGER`, `AXIS_RTRIGGER`, `AXIS_BRAKE` or `AXIS_GAS` above 0.5 also count as OK.

- Minimum SDK 26, compile and target SDK 35, AGP 8.7.3, Gradle 8.9, Kotlin 2.2.21, JDK 17.
- `save/Preferences.kt` stores `SaveData` in `SharedPreferences` and hands it to `GameView`.
- Views: `GameView` has id `R.id.game_view`, takes focus, blocks focus for descendants, and
  exposes the game read-only (`val game: Game`) for instrumentation tests.

## 8. Resource contract

The renderer refers to these resources, which the shell helper defines in
`app/src/main/res/values/strings.xml` (English only):

| Name | Kind | Value |
|---|---|---|
| `app_name` | string | fl0w |
| `controls_lines` | string array | three items, in this order: "D-pad or stick: swim", "OK: special ability", "Back: pause" |
| `controls_hint` | string | Press OK |
| `pool_hint` | string | Swim into an egg to change creature · Eat the red food to begin |
| `credits_lines` | string array | exactly the 24 lines below, in this order |

`credits_lines`:

1. fl0w
2. an unofficial tribute
3. to the original flOw
4.
5. made by thatgamecompany
6. Jenova Chen — design
7. Nicholas Clark — design
8. Austin Wintory — music
9. Kellee Santiago — producer
10. John Edwards — engineering
11. published by Sony Computer Entertainment in 2007
12.
13. this port
14. built anew for Android TV
15. written in Kotlin
16. no original art, sound or code
17. everything drawn and synthesised while you play
18.
19. played with a remote or a joystick
20.
21. thank you for swimming
22.
23. flOw is the work of thatgamecompany
24. this fan port is not affiliated with it

## 9. Continuous integration

`.github/workflows/ci.yml` runs on every push and pull request:

1. `engine` job: JDK 17, Gradle provided by `gradle/actions/setup-gradle`, `gradle wrapper`,
   `./gradlew :core:test`; test reports uploaded.
2. `android` job: the same plus `android-actions/setup-android`, then
   `./gradlew :app:testDebugUnitTest :app:assembleDebug`; APK and test reports uploaded.

`.github/workflows/tv-smoke.yml` is started by hand only and runs the instrumentation tests on an
Android TV emulator, uploading screenshots.
