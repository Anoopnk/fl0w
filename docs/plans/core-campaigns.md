# Plan: campaign data (`core-campaigns`)

Read `docs/ARCHITECTURE.md` first; §2 is binding and §4 "Levels (data)" holds the declarations
you implement. The content comes from `docs/ORIGINAL_RESEARCH.md`, section D, table "Level
contents by campaign" — read that table and the lines under it before writing.

**Helper:** `core-campaigns`
**Owns exactly three files:**
`core/src/main/kotlin/tv/flow/game/sim/LevelSpec.kt`,
`core/src/main/kotlin/tv/flow/game/sim/Campaigns.kt`,
`core/src/test/kotlin/tv/flow/game/sim/CampaignsTest.kt`. Nothing else.
**Test command** (run later in GitHub Actions, never here): `./gradlew :core:test`.

## Goal

The content of the game as pure data: what lives on each of the sixteen levels of each of the
five creatures, the seven levels of the credits, the unlock order, and each campaign's water
colours. `core-sim` reads it through `Campaigns`; the renderer reads the colours through the
planes the game builds.

## Environment rules

- Working directory `/Volumes/source/projects/flOw`. It is not a git repository: no git, no gh.
- **Do not build, compile or install anything** — no JDK or Gradle here, by the user's decision.
  Your test first runs in GitHub Actions; think it through to its predicted result.
- Other helpers are writing the rest of `core/` and `app/` right now. Do not touch their files;
  in particular do not create or edit anything else in `tv.flow.game.sim` — `core-sim` is
  writing there.
- Work in small steps: one file per Write call, about 200 lines per file at most. `Campaigns.kt`
  will be long because of five sixteen-level tables: split the tables across more files if
  needed (for example `SnakeLevels.kt` … you may create extra files named `<Kind>Levels.kt` in
  the same package for that purpose) — but `LevelSpec.kt`, `Campaigns.kt` and
  `CampaignsTest.kt` are the names other code relies on.
- Bash runs in a sandbox and a moderator may refuse a command; if one is refused, do not repeat
  it unchanged.
- If unsure, stop and ask the orchestrator.

## Part 1 — declarations

Copy `Group`, `LevelSpec` and `Campaigns` from `docs/ARCHITECTURE.md` §4 verbatim into
`LevelSpec.kt` and `Campaigns.kt`. Add a private colour helper in `Campaigns.kt`:

```kotlin
private fun rgb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
```

`Size` is declared by `core-sim` in the `sim` package — use it, do not declare it.

## Part 2 — reading the guide's table

Translate each cell of the research table into a `LevelSpec`:

- A creature named in a cell becomes a `Group`. Words naming size pick the `Size`:
  tiny → `TINY`, small → `SMALL`, (none) → `NORMAL`, medium → `MEDIUM`, large or long(er) →
  `LARGE`, big → `BIG`, very big → `VERY_BIG`, giant → `GIANT`, extra-large → `EXTRA_LARGE`.
- "chases" and "fast" set `chases = true`. "(chases)" in the guide means the creature hunts
  the player from anywhere.
- Creatures of the last level, and the harmless fish of the credits, get `harmless = true`.
- Food words set counts: "food only" 10 basic; "little food" 4; "food" 8; "mixed food" 10;
  "rich food" 14; "fleeing food" 10 with `fleeingFood = true`; "often empty" 2.
  "evolution food" 3 evolution and 3 basic; "evolution food + few basic" 2 and 4;
  "food + evolution food" 2 and 8; "flowers + food" 4 flowers and 6 basic;
  "food + flowers" 3 and 8.
- **Bosses.** Every creature of `VERY_BIG` or more, and every swarm, has `chases = true`.
  A swarm is six creatures; the cells name their kind and size ("swarm of small snakes" is
  `SNAKE SMALL × 6`, "swarm of angry snakes" `SNAKE NORMAL × 6` — "angry" has no field and is
  dropped, "swarm of small predators" `PREDATOR SMALL × 6`, "predator swarm"
  `PREDATOR NORMAL × 6`, "big predator + swarm" `PREDATOR BIG × 1` and `PREDATOR NORMAL × 6`).
  A level that holds such a creature or a swarm has `basicFood = 4`.
  Snake 13, "3 predators", is `PREDATOR LARGE × 3` with `chases = true`; "predators below" on
  Snake 12 refers to those, so Snake 12 has no creature.
- Creatures without a number: "puffer fish" on Manta 8 is 2, "food-spitting fish" on Electric
  Eel 5 is 3. A bare plural is 4, except "food-spitters + 1 jellyfish" on Predator 9, which is 3.
- "very large" is `VERY_BIG`.
- Words about what is "below" ("mantas below", "predators below", "big predator below") describe
  the next level and are not content of this one.
- The last level of every campaign: harmless tiny creatures around the game-complete ball
  (the simulation places the ball itself; you only list the creatures and food).
- The credits: seven levels. Levels 1 to 6 have `creditLines = 4` each — 24 lines in all,
  matching the 24 strings the shell helper writes — no basic food, and two tiny harmless
  snakes each. Level 7 has four basic food and three tiny harmless snakes.

Where the guide gives a range ("5–6", "~7", "several"), take the upper bound, or 4 for
"several". Where a cell names a creature the game does not have ("one six-circle fish that
shoots tiny fish"), use the closest: a `SNAKE` of `EXTRA_LARGE` with `chases = true`.

## Part 3 — colours

Each campaign has its own palette; levels darken with depth. ARGB, through `rgb`:

| Creature | Top of the first level | Top of the last level |
|---|---|---|
| Snake | `1F6FB0` deep blue | `03101F` near-black blue |
| Jelly Fish | `C96A2A` amber | `1A0708` dark brown-red |
| Manta | `1F9C8A` teal green | `03140F` near-black green |
| Electric Eel | `6E7C20` olive | `0A0F03` near-black olive |
| Predator | `8A1F3A` crimson | `12020A` near-black crimson |
| Credit Snake | `0A1428` darkest blue | `02040A` almost black |

`waterTop`/`waterBottom` for `PUFFERFISH` and `FOOD_SPITTER` return the Snake colours.
`menuWater` is `103A5C`.

## Part 4 — test

`CampaignsTest.kt` (JUnit 4, `org.junit.Assert`):

1. `order` is exactly `[SNAKE, JELLYFISH, MANTA, ELECTRIC_EEL, PREDATOR, CREDIT_SNAKE]`.
2. Every playable creature has 16 levels; the credits have 7.
3. Every `Group` has `count >= 1`, and a kind that is not `CREDIT_SNAKE`.
4. No group of any last level has `chases = true`, and every last level's groups are
   `harmless`.
5. Snake 11 and Snake 15 hold a group with `chases = true` and `EXTRA_LARGE`; Snake 13 holds
   a group with `chases = true` and `LARGE`; no group before level 11 (index 10) has
   `chases = true` except where the table says "fast" or "(chases)".
6. No count is negative; `basicFood <= 14`.
7. The credits' `creditLines` sum to 24, each of the first six levels has 4, the last 0.
8. Every colour has alpha 255; the two kinds outside `order` (`PUFFERFISH`, `FOOD_SPITTER`)
   return the Snake colours, and `levels()` returns an empty list for them.

## Steps

1. Read the research table. Make a scratch list of the five campaigns (in your head or on
   paper; do not write it into the repository).
2. `LevelSpec.kt`.
3. `Campaigns.kt` (plus `<Kind>Levels.kt` files if it would grow past 200 lines).
4. `CampaignsTest.kt`.
5. Re-read once against §4 and this plan: names, types and default values match the contract.

## Return

Reply in at most 20 lines: files and line counts, the groups you had to interpret, anything
you could not decide.
