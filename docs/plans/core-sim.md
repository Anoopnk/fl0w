# Plan: game simulation (`core-sim`) — version 2

Read `docs/ARCHITECTURE.md` first. §2 (rules for every file), §4 (the simulation contract and
the twelve rules) are binding. `docs/ORIGINAL_RESEARCH.md` is the source for what the original
does: read "Suggested re-implementation brief (PS3)" and the PS3 parts of sections B to E.

**This replaces the first version of this plan.** Everything about mass-based growth, eating by
size, glow organisms, seven strata, menus, an ending sequence and `Strata.kt` is dropped. `Rng`,
`Input`, and the spine-following and turning code of `Organism` carry over.

**Helper:** `core-sim`
**Owns:** `core/src/main/kotlin/tv/flow/game/sim/**` and `core/src/test/kotlin/tv/flow/game/sim/**`,
**except** `LevelSpec.kt`, `Campaigns.kt`, `CampaignsTest.kt` and any file named `<Kind>Levels.kt`
— those belong to `core-campaigns`, which is writing them now from `docs/plans/core-campaigns.md`.
Code against `Group`, `LevelSpec` and `Campaigns` exactly as declared in §4; do not define them.
**Test command** (run later in GitHub Actions, never here): `./gradlew :core:test`.

## Goal

The complete, deterministic, Android-free simulation of flOw as the PS3 game plays: creatures
with health circles, food dots that fill the body, evolution, biting without a size rule,
retreat one level up instead of dying, five playable creatures with their abilities, seven
computer kinds, sixteen-level campaigns on stacked planes with a camera that dollies between
them, the pause plane, the selection pool, the credits, and saving — each rule proven by a test.

## Environment rules

- Working directory `/Volumes/source/projects/flOw`. Not a git repository: no git, no gh.
- **Do not build, compile or install anything.** This machine has no JDK or Gradle by the
  user's decision. Your tests first run in GitHub Actions, so write code that is correct by
  construction and think every test through to its predicted result before writing it.
- **Small steps**: one file per Write call, about 200 lines per file at most; split a larger
  design into more files; no whole-file Edits; short reasoning before each tool call.
- Only create files under your owned paths. Bash runs in a sandbox and a moderator may refuse a
  command; if one is refused, do not repeat it unchanged.
- If a contract item is impossible, or you are unsure, stop and ask the orchestrator.

## Files

Create in this order, each with its tests before moving on:

| File | Contents |
|---|---|
| `Events.kt` | `CreatureKind`, `FoodType`, `Status`, `GameState`, `BodyPlan`, `Decoration`, `Size`, `GameEvent` — copy §4 verbatim |
| `Input.kt` | `InputState` |
| `Rng.kt` | `nextFloat`, `range`, `int`, `chance`, `nextLong` |
| `Tuning.kt` | every number below, as `const val` |
| `Segment.kt`, `Organism.kt` | §4 declarations plus the body logic of D1–D3 |
| `Bestiary.kt`, `Creatures.kt` | per-kind data; factories that build a fresh player and a computer creature |
| `Food.kt` | the `Food` class and its drifting |
| `Digestion.kt` | food in transit, growth, evolution |
| `Combat.kt` | targets, biting, circle loss, death into food |
| `Abilities.kt` | the five abilities (split in two files if long) |
| `Ai.kt` | computer behaviour |
| `Plane.kt` | `Plane`, `Egg` |
| `Levels.kt` | populating and maintaining a plane from its `LevelSpec` |
| `Camera.kt` | `Camera` and its following |
| `Game.kt`, `GameLevels.kt`, `GameScreens.kt` | `Game`: state machine, the stack of planes, level changes, and the controls, logo, pool and credits screens |

## Design

Coordinates: world units, +x right, +y down; one unit is one design pixel of a 1920×1080 frame
at `zoom` 1. The view's half-diagonal is 1101 units. All planes of a campaign share one
coordinate system; the player keeps its x and y when it changes plane.

### D1. Bodies

`Size.scale` multiplies every radius. Segment radius is `28 × scale × (1 + 0.03 × stage)`
(56 design pixels across for the player — chosen so that cilia, dots and health circles read on
a television).
A fresh player is a head (stage 1, lit circle) and two body segments (stage 0); the Credit
Snake has no circle. A computer creature is built for a `Size` and starts with 1 to 6 circles
according to the size index (`TINY` and `SMALL` 1, `NORMAL` and `MEDIUM` 2, `LARGE` and `BIG` 3,
`VERY_BIG` 4, `GIANT` 5, `EXTRA_LARGE` 6), produced by applying that many evolution steps
minus one, times five (see D4) at creation.

| Kind | Body plan | Decorations | Segments (head included) for TINY … EXTRA_LARGE | Taper |
|---|---|---|---|---|
| Snake, Credit Snake | CHAIN | CILIA | 4, 6, 10, 14, 20, 26, 32, 40, 48 | 0.75 |
| Jelly Fish | JELLY | TENTACLES | head of 1.8× radius and 8 thin segments, at every size | 0.15 |
| Manta | MANTA | WINGS | 6, 8, 10, 12, 14, 16, 18, 20, 22 | 0.25 |
| Electric Eel | CHAIN | SPOTS, FINS | 8, 12, 16, 20, 24, 28, 32, 40, 44 | 0.5 |
| Predator | CHAIN | BARBS, FINS | 6, 8, 12, 16, 22, 28, 34, 42, 50 | 0.7 |
| Puffer fish | PUFFER | SPIKES | 2, at every size | 0.8 |
| Food-spitting fish | CHAIN | FINS | 4, at every size | 0.5 |

Taper is the last segment's radius as a fraction of the first body segment's.

### D2. Moving

```
magnitude = min(1, length of aim)
turn      = 4.7 × scale^(−0.3) × (stunned ? 0.4 : 1) × (boosting ? 0.75 : 1)
if magnitude > 0.05: angle = rotateTowards(angle, atan2(aimY, aimX), turn × dt)
cruise    = 2.4 × (base + 3 × min(body segments, 24) + 6 × sum of stages) × sqrt(scale)
            × (stunned ? 0.35 : 1) × (cloaked ? 0.5 : 1) × (angry ? 1.3 : 1)
```

`base` in the original's pixels per second: Snake and Credit Snake 40, Jelly Fish 30, Manta 45,
Electric Eel 42, Predator 46, Puffer fish 20, Food-spitting fish 35. A fresh player makes about
125 world units per second. Speed approaches its target exponentially at 6 per second, except
for the Snake's boost (D6). Then the spine: segment `i` keeps `0.7 × (r[i−1] + r[i])` behind
segment `i−1`, links bend by at most 0.6 rad, `dir` points from `i` towards `i−1`, and a
zero-length link is placed straight behind. `wavePhase += speed × dt / headRadius × 0.55`.
`mouthOpen` rises towards 1 while a biteable thing is within twice the mouth radius, else falls.

The mouth radius is `2 × headRadius`, ×1.4 while angry, ×1.6 while the Jelly Fish spins.

### D3. Biting

A creature can bite when nothing is in transit (`dotsInTransit == 0` and
`evolutionsInTransit == 0`). Its targets are food it may eat and lit circles of other living,
non-immune creatures on its plane, each within 15 head radii and within 90° of its heading. It
bites the nearest target once its centre is inside the mouth radius.

- **Food.** Remove it. Basic: `dotsInTransit += dots` and re-light one dim circle of the eater.
  Evolution: `evolutionsInTransit += 1`. Flower: angry for 12 s. For the player only: red dives,
  blue rises, the ball completes the campaign, a credit circle adds a segment (`Grow`). Raise
  `Eat` for everything the player eats, `Angry` for a flower.
- **A circle.** It goes dim. The victim turns `HURT` and flees from the attacker for 3 s at 1.8×
  cruise. The eater is recharged: `dotsInTransit += 2` and one dim circle re-lit. If the victim
  has no lit circle left it dies: every segment becomes basic food carrying
  `max(1, min(5, dots))` dots, thrown outwards; the head also yields evolution food; a creature
  with ten or more body segments also yields a flower. Raise `CreatureDeath` (with `big`) when
  it happens on the player's plane, `CircleTaken` when the eater is the player, `CircleLost`
  when the victim is the player.
- A bite by a cloaked Electric Eel also stuns the victim for 3 s (`Stunned` when the victim is
  the player).

The player's targets include food of every type. Computer creatures never touch red, blue, ball
or credit food. A creature with no lit circle is never a target.

### D4. Digestion and growth

Food in transit sits in segment `transitIndex` (0 when swallowed) and moves one segment further
every 0.25 s (0.125 s while angry or boosting). On arriving in a segment it leaves there as many
dots as the segment lacks: a segment holds `max(1, stage)` dots. When the packet would leave the
last segment, the rest is released at the tail as basic food. Whenever a deposit fills the last
segment and every segment is full: clear all dots and add one unevolved segment at the tail
(`Grow` for the player), or, at 24 body segments, evolve the least-evolved segment instead.

Evolution food takes effect 0.25 s after each segment it passes... simpler and equivalent for
the player: it takes effect after `0.25 × (target index + 1)` seconds on the first segment from
the head that is below stage 5: one without a circle gains a lit circle and stage 1 if the
creature is under its cap (8 circles, 3 for the Manta), otherwise one with a circle goes up one
stage; a creature whose segments are all at stage 5 releases the food unused at its tail.
`Evolve` for the player.

### D5. Being defeated

When the player's last lit circle goes dim: `PlayerDefeated`; state `HURT`. If `depth > 0`, go
one level up (`Rise` with the two depths). Re-light the head's circle, or the first circle
there is. The Predator also loses its last segment if it has more than four. Keep every size.
Immune for 3 s. `HURT` lasts 1.5 s, then `PLAY`. The Credit Snake cannot be bitten.

### D6. Abilities — `input.boost`

The Snake and Credit Snake: while held, speed rises by 960 units per second up to
`max(480, 2.5 × cruise)`; on release it falls back to cruise exponentially at 1.5 per second.
The others start on the press (boost false in the previous step, true now) when `abilityReady()`:

| Kind | Effect | Afterwards |
|---|---|---|
| Jelly Fish | 1.5 s spin: food and creatures no larger than itself within 6 mouth radii are pulled towards it (food up to 300 units/s, creatures up to 200); mouth ×1.6 | 1.5 s dizzy (`STUNNED`, `Stunned`) |
| Manta | 1 s rush at 3× speed, red while it lasts, steering at a third of the turn rate; loses its last segment | the segment regrows after 8 s (`Grow`) |
| Electric Eel | cloak for up to 5 s or until its first bite; spends one of six spots (`charges`) | a spot returns every 6 s |
| Predator | 0.6 s lunge straight at the nearest lit circle within 15 head radii, at 4× cruise | — |

Each start raises `Ability` with the kind. A stunned creature cannot start its ability.

### D7. Computer creatures

Each step a creature on a simulated plane picks its aim:

1. `HURT`: away from the attacker, at 1.8× cruise.
2. A group with `chases`: the nearest lit circle of the player, at any distance, if the player
   is on this plane.
3. Otherwise the nearest target of D3 (food it may eat, or a circle — unless `harmless`, or a
   puffer fish or food-spitting fish, which never bite), at full cruise.
4. Otherwise wander: the heading random-walks (`±1.5 rad/s`, new turns drawn from `Rng`) at
   0.35× cruise.

A creature further than 1431 units from the camera steers back towards it. Puffer fish: when
another creature's head is within 2.5 of its radius, `puff` rises to 1 in 0.2 s and the intruder
is pushed out to that distance; it cannot be bitten while `puff > 0.5`; `puff` falls 2 s after
the last intruder leaves. A food-spitting fish that loses a circle releases five pieces of basic
food (1 or 2 dots) around itself.

### D8. Planes and levels

A campaign holds one `Plane` per level (`depth` and `levelIndex` equal to the level number).
Its colours interpolate from `Campaigns.waterTop(kind)` at the first level to
`Campaigns.waterBottom(kind)` at the last, by level number; `waterBottom` of a plane is its top
colour darkened to 80 %. The logo, pool and pause planes use `Campaigns.menuWater` (darkened
to 75 % for the bottom); the pause plane takes the colours of its level instead.

`game.planes` holds every plane within one level of `cameraDepth`, deepest first, and always the
player's plane. A plane is populated when it first appears in that list during a campaign:

- each `Group`: `count` creatures of that kind and size, `chases` and `harmless` remembered,
  at 700–1500 units from the camera position in random directions;
- basic food to its `basicFood` (dots drawn with the odds 30, 25, 20, 15, 10 % for 1 to 5),
  evolution food and flowers to their counts;
- one red and one blue travel food 500–900 units out — no blue on level 0, no red on the last
  level;
- on the last level, the ball at the origin;
- for a level with `creditLines`: that many credit circles of type `CREDIT`, line `i` at
  `(200, (i − 1.5) × 170)`.

Food appears anywhere within 1210 units of the camera and disappears beyond 1980; travel food
that drifts beyond 1210 is placed again 600–900 units out. Creatures are never respawned.

Each step, the player's plane and the one below it are simulated: food drifts, creatures behave
and bite each other by the rules above. Creatures more than one level from the player's plane do
nothing.

Food radii: basic `8 + 3 × dots`, evolution 18, flower 22, red and blue 24, ball 60, credit 20.
Food drifts at its radius in units per second, heading random-walking; fleeing food flees from
the nearest creature within 300 units at four times its drift.

### D9. Screens and states

| State | What happens |
|---|---|
| `CONTROLS` | Nothing is simulated. OK → `LOGO`. Back sets `exitRequested`. |
| `LOGO` | One plane at depth −1: the player, a fresh Snake at `(0, 300)` facing up, and one basic food of 3 dots at `(0, 20)` (under the wordmark, which the renderer centres at design (960, 400)). Eating it → `POOL`. Back sets `exitRequested`. |
| `POOL` | One plane at depth −1: the player (the current creature, fresh) at `(0, 120)`; one egg per unlocked creature on an arc 320 units above it, `0.6` rad apart, centred; a red travel food at `(0, −420)`. Eating an egg replaces the player by a fresh creature of that kind, in the same place (`Hatch`). Eating the red food starts that creature's campaign: `GameStart`, `Dive(−1, 0)`, `LEVEL_CHANGE`. Back sets `exitRequested`. |
| `POOL`, entered from a pause plane | The player keeps the creature it is, body and circles included, placed at `(0, 120)`. |
| `PLAY` | The rules above. Red food: `Dive(k, k+1)`, `LEVEL_CHANGE`. Blue: `Rise(k, k−1)`, `LEVEL_CHANGE`. Ball: `CampaignComplete`, `COMPLETE`. Last circle lost: `PlayerDefeated`, `HURT`. Back, or 12 s of idle input (aim length below 0.05 and the ability button released — a direction held unchanged is still input and resets the timer), or `pause()`: build the pause plane at depth `k − 0.5` holding a red and a blue travel food 260 units above and 200 to each side of the player, move the player onto it, `Rise(k, k)`, `PAUSE`. |
| `PAUSE` | The camera eases to `k − 0.5`. The level below is still simulated. The player steers on the pause plane. Back or the red food: `Dive(k, k)`, `LEVEL_CHANGE` back to the level. Blue food: `Rise(k, −1)` and `POOL`. |
| `LEVEL_CHANGE` | `cameraDepth` eases (smoothstep) from the old depth to the new: 1.2 s down, 0.5 s up. The player steers and is immune. Then `PLAY`, with immunity for 2 more seconds. |
| `HURT` | See D5. |
| `COMPLETE` | 4 s. The creature is left on its level and the player becomes an egg. Then the next creature of `Campaigns.order` is unlocked (at most all six) and hatched in the pool: `POOL` with that creature as the player and `Hatch`. After the credits' ball: `POOL` with the Credit Snake, and `creditsSeen` set. |

Outside a campaign `depth` is −1 and `cameraDepth` is −1. The pause plane is reported with its
level's number in `Rise` and `Dive`.

### D10. Camera and saving

The camera follows the head with a look-ahead of 0.12 s of travel, approaching exponentially at
4 per second; `zoom` stays 1. `toSave()` gives the number of unlocked creatures and
`creditsSeen`; `applySave` clamps the count to 1..6, takes that many creatures of
`Campaigns.order`, and makes the last of them the pool's current creature.

## Tests (JUnit 4, `org.junit.Assert`)

Tests drive the game through `update(Tuning.STEP, input)` and set up situations by moving
segments and food directly (they are public). No wall clock. Required:

1. **`RngTest`** — same seed, same sequence; values in range.
2. **`OrganismTest`** — link lengths and bend limits hold over 120 steps of steering; no NaN;
   the heading changes by at most `turn × dt` per step; a fresh player has three segments and
   one lit circle; `cruiseSpeed` rises with segments and stages; radius grows with stage.
3. **`DigestionTest`** — a 1-dot food fills only the head; a 5-dot food reaches further
   segments at one per 0.25 s; filling every segment adds one and clears the dots; leftover
   leaves at the tail; at 24 body segments the least-evolved segment evolves; evolution food
   gives a circle, then stages, and stops at the cap; the Manta stops at three circles.
4. **`CombatTest`** — one bite dims exactly one circle and recharges the eater; the victim is
   `HURT` and moves away; the last circle kills and leaves one food per segment plus evolution
   food, plus a flower for ten or more segments; no bite while digesting; a target behind the
   head or out of reach is ignored; an immune player is not bitten; a cloaked eel's bite stuns;
   a puffed puffer fish cannot be bitten; a food-spitter spits; the Credit Snake is never a
   target.
5. **`AbilityTest`** — each of the five: the event, the effect, the limit, and that a stunned
   creature cannot start it.
6. **`AiTest`** — a creature reaches food placed in front of it; a `chases` group goes for the
   player; a `harmless` one never bites; a bitten creature moves away from its attacker.
7. **`LevelsTest`** — a plane populated from a `LevelSpec` holds the groups and food counts;
   no blue on level 0, no red on the last; the ball on the last level; credit circles at the
   stated positions.
8. **`GameFlowTest`** — controls → logo → pool; an egg hatches; the red food starts level 1
   with `GameStart`; red food → `LEVEL_CHANGE` → depth + 1 → `PLAY` with the same body; blue
   → depth − 1; Back → `PAUSE` with two travel foods → Back → `PLAY`; blue there → `POOL`;
   defeat → `HURT` → one level up, one lit circle, same segment count, and no change of level
   on level 0; the ball on level 16 → `COMPLETE` → `POOL` with the next creature hatched;
   the sixth unlocks the credits; the credits' ball sets `creditsSeen`; Back on the three top
   screens sets `exitRequested` and `acknowledgeExit` clears it; 12 s without input → `PAUSE`.
9. **`DeterminismTest`** — two games, same seed and 600-step input script: identical positions,
   depth and state.
10. **`StabilityTest`** — 3600 steps of random input as each creature in turn: no NaN or
    infinity, no negative counts, a living player always has at least three segments.
11. **`SaveTest`** — round trip; clamping.

## Steps

1. Replace `Events.kt`; keep `Input.kt`, `Rng.kt`. Write `Tuning.kt`.
2. `Segment.kt`, `Organism.kt`, `Bestiary.kt`, `Creatures.kt` + `OrganismTest`.
3. `Food.kt`, `Digestion.kt` + `DigestionTest`.
4. `Combat.kt` + `CombatTest`. Delete the old `Mote.kt`, `Ai.kt`, `Strata.kt`, `World.kt`.
5. `Abilities.kt` + `AbilityTest`; `Ai.kt` + `AiTest`.
6. `Plane.kt`, `Levels.kt`, `Camera.kt` + `LevelsTest`.
7. `Game.kt`, `GameLevels.kt`, `GameScreens.kt` + `GameFlowTest`, `DeterminismTest`,
   `StabilityTest`, `SaveTest`.
8. Re-read everything once against §4 and this plan: every public name of §4 exists with the
   same type; every import is `kotlin.*` or your own package.

## Return

Reply in at most 30 lines: files and line counts, any deviation from the contract (there should
be none), what is uncertain, and anything you could not decide. Longer notes go to
`$TMPDIR/flow-core-sim.md`; give the path.
