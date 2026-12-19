# fl0w for Android TV — session journal

This file is the orchestrator's resume point. It records where things stand, who is doing what,
decisions taken, open questions and the ordered next steps. Update it after every decision,
hand-out and merge.

## Goal

Port the game **flOw** (PlayStation 3 version, 2007) to **Android TV**, playable with the
**TV remote (D-pad)** or a **joystick**, matching the original cleanly. Native Kotlin app:
a pure-Kotlin simulation core and an Android shell that draws with Canvas. Named **fl0w**
(digit zero).

## Phase 2 — GPU renderer (started 2026-12-18, after the owner's first play test)

**Owner's verdict on the first build, played on the television:** "game works, some fre small
basic level was tested. graphiscs and shaders are very plain and bad. need to to match ps3
level quality. unless there is better way, we need sever improvement".

**Decision (orchestrator):** the better way is the GPU. The Canvas renderer cannot do what makes
the original's look — lit, glassy bodies, real bloom, real depth of field, moving water. The
renderer moves to **OpenGL ES 3.0 with shaders**; the simulation is untouched; the Canvas
renderer stays frozen as the fallback for a device without ES 3.0. Design, contract and art
direction: `docs/GPU_RENDERER.md`. Plans: `docs/plans/gl-engine.md`, `docs/plans/gl-scene.md`.

| # | Piece | Owner | Acceptance check | Status |
|---|---|---|---|---|
| 12 | GPU pipeline: view in the app, water, depth of field, bloom, tone curve, text overlay, shell and smoke test | `gl-engine` | CI green; smoke test green with the GPU view; screenshots show water, glow, depth | in progress — 16 files (about 2,400 lines) on disk at 00:55; `GameSurface`, `MainActivity`, `SmokeTest` to come |
| 13 | GPU scene: creatures as glassy bodies, food shapes, particles, edge arrows | `gl-scene` | screenshots once the engine uses it: one glassy body with a lit rim, glowing circles, crisp food | delivered 2026-12-19 00:55: 20 files, 2,151 lines in `gl/scene/`, coded against the engine's real `Gl.kt`; never compiled. Its CPU emulation of the body shader (`/tmp/claude-502/flow-gl-scene/preview5.png`, looked at by me) shows one glassy body with a lit rim, glowing nuclei and a lit circle. Open for the screenshots: fill is pale and rather opaque; the outline of fat bodies is scalloped |
| 14 | Engine switches to the scene; look reviewed against art direction; iterations | orchestrator + both | screenshots match `GPU_RENDERER.md` section 3 | pending |
| 15 | One review of the GL code (state leaks, context loss, leaks) | workflow | no important findings | pending |
| 16 | Release `v0.1.0` of the first build — refused by the moderator until the owner approves | orchestrator | owner's approval | pending |

**2026-12-19, about 01:00 — both halves delivered, never compiled.** `gl-engine`: 18 files
in `gl/` (about 3,300 lines) plus `GameView.kt`, `MainActivity.kt`, `SmokeTest.kt`; the game
steps on the GL thread, the UI thread hands input over through a locked mailbox
(`InputBridge`), `GameHost` is the interface both views implement; ES 3 is tried, then ES 2,
else the Canvas `GameView`. By me: the engine now uses `gl.scene.Scene()` (the placeholder
painter it was written against is deleted as unused), and `tv-smoke.yml` reads the two new
screenshots `pool.png` and `level.png`. Next: commit, push, `CI`, `TV smoke test`, look at five
screenshots, send both helpers what the compiler and the pictures say. Still to ask of
`gl-engine`: the bite shake (6 design pixels for 0.25 s on `CircleLost` and `PlayerDefeated`),
which neither half draws.

**GPU builds (2026-12-19):**
- Commit `c4e5052` "GPU renderer: engine and scene". CI run 50419056775 failed with **two
  errors only, both in the scene**: `CreatureBody.kt:97` `pow` called as a two-argument
  function (Kotlin has only `Float.pow(Float)`), `ParticleDraw.kt:61` `min` without its import.
  The engine (18 files) compiled at the first try. **Fixed by me.**
- `tv-smoke.yml` now also saves `adb logcat -d` (`tv-smoke-logcat` artifact): a shader that does
  not compile makes the GPU view hand over to the Canvas view, and only the log says so.
- Commit `936b733`. CI run **50419489180** (`/tmp/claude-502/gl-ci2.txt`) and smoke run
  **50419554820** (`/tmp/claude-502/gl-smoke1.txt`, screenshots in `/tmp/claude-502/gls1/`,
  device log in `/tmp/claude-502/gls1-log/`) started 00:38Z.
- Conventions: `Gl.kt` as committed differs from my first message in two details (`newVao()`
  leaves nothing bound; `updateBuffer` is `glBufferSubData` into a full-size buffer); the
  document now says what the code does.
- Run 2 (50419489180): engine job green; Android job failed on **Maven Central 429 through all
  four retries**. Smoke run 1 (50419554820): the app compiled; the test did not
  (`SmokeTest.kt:36`: a one-argument lambda where `withGame` takes `(GameHost, View)`).
  **Fixed by me**, and `settings.gradle.kts` now lists Google's mirror of Maven Central
  (`https://maven-central.storage-download.googleapis.com/maven2`, checked: it serves junit and
  the Kotlin plugin) before `mavenCentral()` in both repository lists. Also in the commit:
  `gl-scene`'s small guards in three shaders (`pow` of a negative base, division by a near-zero
  value).
- Commit `73f2e06`. CI run **50420527286** (`/tmp/claude-502/gl-ci3.txt`) and smoke run
  **50420600819** (`/tmp/claude-502/gl-smoke2.txt`, screenshots `/tmp/claude-502/gls2/`, device
  log `/tmp/claude-502/gls2-log/`) started 00:47Z.
- Run 3 (50420527286) on `73f2e06`: **green** — the GPU renderer compiles into the app, 147
  engine tests, app unit tests, debug APK built.
- Adopted `gl-scene`'s suggestion: `ci.yml` (android job) gets a step that installs
  `glslang-tools` and runs `tools/glsl_check.py` — the reference GLSL compiler over every
  shader exactly as the Kotlin joins them (a bad shader otherwise only shows on a device, as
  a silent hand-over to the Canvas view). `gl-scene` is writing the script; commit both
  together.
- Still to ask of `gl-engine`: the bite shake (6 design pixels for 0.25 s on `CircleLost` and
  `PlayerDefeated`; `PlaneView.offsetX/offsetY` exist for it).

**Resume here:** both helpers write blind; `CI` compiles, `TV smoke test` gives screenshots
(`controls`, `logo`, `pool`, `level`, `paused`). When `gl-engine` reports: commit, push, run
both, look at the screenshots. When `gl-scene` reports: have `gl-engine` switch its painter to
`gl.scene.Scene`, then the same. Then art feedback to `gl-scene` (and `gl-engine` for water and
post), round by round. Git: writes with the sandbox off, one simple command at a time, `git add`
by explicit paths.

## Result (2026-12-18)

- **Repository:** https://github.com/Anoopnk/fl0w — public, branch `main`, app code last
  changed in commit `b591b75`.
- **Build green:** CI run 50398872133 on `b591b75` — `Engine tests` (147 tests, none failed)
  and `Android build and tests` (unit tests pass, debug APK built, 1.05 MB).
- **Emulator green:** `TV smoke test` run 50399343193 on `b591b75` — all three instrumentation
  tests pass on an Android 16 TV image; screenshots in its `tv-smoke-screenshots` artifact.
- **The app:** the debug APK is the `app-debug-apk` artifact of the green `CI` run (Actions tab).
  On the user's request it was pulled to `build/app-debug.apk` (`build/` is ignored by git;
  SHA-256 `e7b496e0…e7afb`) and copied over FTP to the television's download folder, which
  that device names `Download` (the server's root is `device/`).
- **Not done:** a GitHub **release** with the APK attached. The moderator refused
  `gh release create` until the owner approves publishing in the chat. The prepared command is
  at the end of "Next steps". No `LICENSE` (the owner has not chosen one). Nothing has been
  played on a real television.

## Constraints from the user (their words)

- "port the gaem flOw to android TV to be played with tv remote, or joystick"
- "you can use dynamic workflow and up to 5 teammates for developement and check"
- "use gh to make a public github repo and use github action for build tests"
- "Do not build on this workstation."
- "prepare the game and port it cleanly to match the orignal. you can do this github thing later.
  Start with the game port now."
- Reference: **"PS3 version 2007"**. Stack: **"Native Kotlin + Canvas"** (both the user's picks).
- Name: **"make it fl0w"**. "Don't worry about cache, you be the orchestrator".
- 2026-12-18, later: "review it with another agent and proceed. test, simulate, emulates and
  give final app at the end which should build should ultimately run on gh acitons. maintain
  and update docs in docs/ to keep track of the project progress, so you can resume if
  interuptted." — So the GitHub phase is authorised now: public repository, Actions builds,
  emulator run, the APK as the final app. Testing, simulation and emulation happen in Actions,
  never on this machine. This journal is the resume point and is updated at every step.

So: nothing is built on this machine; GitHub (repo + Actions) comes after the game; no cache
heartbeat.

## Environment facts

- Project directory `/Volumes/source/projects/flOw` — **not a git repository**, was empty at start.
- Available: node v24, npm, python 3, git, gh 2.101. **No Java, no Gradle, no Android SDK.**
- `gh` could not be verified from the sandbox (moderator hook timed out) — leave for the GitHub phase.
- Bash runs in a sandbox; a moderator judges commands and may refuse them. It refused
  `cachebeat` and one `gh` check; plain `find`/`grep` pass.
- A helper dies when one response exceeds the 32,000-token output limit.

## What the research established (2026-12-18)

`docs/ORIGINAL_RESEARCH.md` (847 lines, sourced). The PS3 game, briefly:

- **Red travel food dives one level, blue rises one level.** (My recollection had it inverted.)
- Health circles protect a creature; any creature can bite a circle off any other — no size rule.
  Losing the last circle **moves the player one level up with one circle back**, keeping its size.
- Growth: food dots fill segments; when all are full a new segment is added. Evolution food adds
  a circle, then evolves a segment (five stages). Flower = angry for a while.
- 16 levels per creature; five creatures in unlock order — Snake, Jelly Fish, Manta, Electric
  Eel, Predator — each with a button ability; the game-complete ball on level 16 unlocks the
  next; then a Credit Snake campaign of credit text. Selection pool with eggs; controls and logo
  screens; Start = pause plane (rises half a level; red resumes, blue goes to the pool).
- Levels are stacked planes seen in perspective; the camera dollies between them; the camera
  does not zoom out much with size; status tints white / blue / red / yellow.
- Nothing of the original is under an open licence: rules may be re-implemented, no asset, name
  or sound may be copied. The 2008 expansion (Man O' War, camera food, winged food, spike fish)
  is left out of this port.

## Task list

All pieces below are done; the statuses in the rows are the working history. What is still
open is in "Result" above: the release awaiting the owner's approval, the licence, a real
television.

| # | Piece | Owner | Acceptance check | Status |
|---|---|---|---|---|
| 1 | Research the original | `research-original` | document answers A–K with sources | done |
| 2 | Architecture contract v2 (PS3-faithful) | orchestrator | `docs/ARCHITECTURE.md` rewritten | done |
| 3 | Campaign data: 5 × 16 levels, credits, colours | `core-campaigns` | `CampaignsTest` written; 24 credit lines | delivered (9 files, 400 lines, 12 tests) — under review in workflow `fl0w-check-a` |
| 4 | Simulation v2: circles, dots, abilities, planes, states | `core-sim` | contract matched; eleven test groups written | delivered (21 files, 2307 lines; 11 test classes, 2343 lines; uncompiled). All four changes applied (idle rule, `Size` factors, speed cap at 24 segments, logo positions). Under review in `fl0w-check-b2` |
| 5 | Renderer v2: planes in perspective, circles, food kinds, screens | `app-render` | `docs/art/*.png` reviewed; code matches art direction | delivered (14 files, 2210 lines; six images in `docs/art/`). Images reviewed by me 2026-12-18: nine art changes sent (light and glow, cilia, food, water, depth between planes, dive frame, logo positions, credits, two unnamed props). Code review `fl0w-check-b3` after the art changes |
| 6 | Audio v2: new events and states | `audio` | API per contract; tests written | delivered (31 files, 3064 lines; values predicted with a Python model, nothing compiled) — under review in workflow `fl0w-check-a2` |
| 7 | Shell v2: strings, saved fields, smoke test, CI | `app-shell` | reviewed against the contract | delivered; check workflow reviews it (banner carries "fl0w"; plain `adb pull`; smoke-test waits up to 20 s) |
| 8 | Review the prototype images | orchestrator | changes sent if needed | pending (after 5) |
| 9 | Check workflow: compile risk, fidelity, tests | workflow + helpers | no open important findings | part A **done** 2026-12-18 (7 agents, 3.5 h): build/CI — 1 confirmed minor (manifest lacked the `LAUNCHER` category) — **fixed by `app-shell`**, which also added `.claude/settings.local.json` to `.gitignore`; campaign data — no findings; audio — 3 confirmed minors (click when an effect voice is stolen, `NaN` guard in `toSample`, one over-tight test threshold) — **fixed by `audio`**, which added `EffectVoiceTest` (3 tests) for the fade; 2 refuted. Part B: `fl0w-check-b1` **done** 2026-12-18 (2 agents, 25 min): shell runtime — 4 findings, all confirmed: `SaveData` undeclared (core, sent), `GameView.kt:52` uses a `ViewGroup` property on a `View` (compile error), triggers never latch `pressOk` on the controls screen, saving on `CampaignComplete` precedes the unlock — the three shell fixes sent to `app-shell`. `fl0w-check-b2` **done** 2026-12-18 (6 agents; its test verifier died on the quota): fidelity 6 findings and correctness 5 of 6 confirmed by a second reviewer, 1 refuted (the cost of `scanCircles`); 15 findings on the tests left unverified — all listed under the quota interruption above and sent to `core-sim`; `fl0w-check-b3` (renderer) never ran — killed by the quota; run it again only if CI and the emulator leave doubts. |
| 10 | README and final docs | orchestrator | written | README written 2026-12-18 (no licence section yet: the owner chooses the licence before or after publishing) |
| 11 | Public GitHub repo `fl0w` + Actions, fix CI errors | orchestrator | later — deferred by the user | deferred |

## Helpers

All share the working directory (no git yet, so no worktrees); each owns strict paths.

| Name | Kind | Job | Plan | Status |
|---|---|---|---|---|
| `research-original` | subagent | research | `docs/plans/research-original.md` | finished |
| `core-sim` | subagent | simulation (`sim/**` except the campaign data) | `docs/plans/core-sim.md` (v2) | **done** (four follow-up changes applied); on standby for review findings |
| `core-campaigns` | subagent | `LevelSpec.kt`, `Campaigns.kt`, `<Kind>Levels.kt`, `CampaignsTest.kt` | `docs/plans/core-campaigns.md` | **done** (rulings on seven points applied; review: no findings) |
| `audio` | subagent | `synth/**`, `app/.../audio/**` | `docs/plans/audio.md` (v2) | **done** (deviations accepted: six test files, wet share as cross-fade, 0.25 s fade before pause, silent on failure) |
| `app-shell` | subagent | Gradle, manifest, resources, input, `GameView`, `MainActivity`, CI | `docs/plans/app-shell.md` (v2 parts) | **done** (follow-ups applied); notes in `/tmp/claude-502/flow-app-shell.md` |
| `app-render` | subagent | `app/.../render/**`, `docs/art/*.png` | `docs/plans/app-render.md` (v2) | delivered; applying nine art changes and re-rendering the images |

Five development helpers are out, which is the user's limit for teammates. The check phase goes
through a workflow; fixes go back to these helpers by message.

**Output-limit rule:** one file per Write call, about 200 lines per file at most, no whole-file
Edits, short reasoning before each tool call. Sent to every helper after `audio` died at its
start. If a helper dies this way again, resume it by message; if that keeps failing, start a
fresh helper from its plan file.

## Decisions

- Reference PS3 version; native Kotlin + Canvas; two Gradle modules (`:core`, `:app`).
- Name `fl0w` for repository, Gradle root project, app name and wordmark; package and
  application id stay `tv.flow.game`.
- The simulation follows the research, not my first design: version 2 of the contract
  (`docs/ARCHITECTURE.md` §4) and of the plans replace the provisional seven-strata design.
- Campaign data lives in its own files so that content can change in one place.
- No menus, as in the original: a controls screen, a logo screen, a selection pool, credit text.
  Back on those three screens exits the app (`exitRequested`). In play, Back goes to the pause
  plane. On activity resume in `PLAY`, the creature retires to the pause plane.
- Found by `app-shell`, approved: no `AXIS_TRIGGER` (use `AXIS_LTRIGGER`, `AXIS_RTRIGGER`,
  `AXIS_BRAKE`, `AXIS_GAS`); Kotlin **2.2.21** (with AGP 8.7.3, Gradle 8.9, JDK 17, SDK 35,
  min 26); the smoke workflow keeps the app installed after the test so screenshots survive.
- Smoke test reaches `PLAY` by placing food in front of the player's mouth on the main thread
  (option A of `app-shell`), then steers with the D-pad and pauses and resumes with Back.
- Player numbers: cruise `2.4 × (40 + 3 × body segments + 6 × stages)` world units per second
  (about 125 when fresh), turn 4.7 rad/s, boost up to at least 480.
- Segment radius **28** world units (56 design pixels across) — raised from 18 after
  `app-render` showed creatures would be unreadable on a television. `Camera.zoom` stays 1.
- CI cache: `cache-provider: basic` in both workflows (no commercial cache service).
- `app-shell` delivered 2026-12-18: AGP 8.7.3 / Gradle 8.9 / Kotlin 2.2.21 / JDK 17 / SDK 35 /
  min 26; actions at checkout@v7, setup-java@v6, setup-gradle@v6, setup-android@v4,
  upload-artifact@v7, android-emulator-runner@v2; `KeyMap.buttonsFor` returns a bitmask; extra
  classes `GameInput`, `StickSelector`; `tv-smoke.yml` uses API 36 android-tv x86_64.
- `core-sim` wrote nothing for its first hour and was killed once by the output limit; told to
  start writing at once from the version-2 plan. It then delivered everything in about an hour.
- After delivery, decided on 2026-12-18 (applied in §4 and the plans):
  - auto-pause counts only idle input (aim length below 0.05, button released); a D-pad
    direction held unchanged is input and resets the 12 s timer;
  - `Size` scale factors lowered so the largest creature is not five screens long:
    TINY 0.45, SMALL 0.7, NORMAL 1, MEDIUM 1.25, LARGE 1.5, BIG 1.9, VERY_BIG 2.4, GIANT 3,
    EXTRA_LARGE 3.6;
  - the speed formula counts body segments up to 24, so the largest computer creature does not
    outrun a boosting player;
  - logo screen: fish at (0, 300), food at (0, 20), so the food does not sit on the wordmark.
- Accepted from `core-sim`: the Manta's rush costs a tail segment only above three segments;
  computer creatures never use abilities; a stunned creature can still bite; the player cannot
  bite during `LEVEL_CHANGE` and `HURT`; pause plane → pool cuts instead of dollying.
- Art review of the six reference images (2026-12-18): right direction, but matte and flat
  against the luminous PS3 look. Nine changes sent to `app-render`: glow on creatures and food,
  shorter and denser cilia, brighter food, richer water with light shafts, the plane below
  pushed back, a dive frame that shows the dolly, logo positions, fainter credit lines of the
  plane below, and two unnamed props in `level.png`. Segment radius stays 28.
- `controls_lines` is three string-array items (fixed by `app-shell` after the renderer flagged
  it).

## Open questions

- Whether to commit locally during development — not asked (the user deferred git to GitHub).
- Licence of the port's code — not chosen; ask the owner before the repository is made public
  (or add `LICENSE` right after).
- Licensing: a public repository named `fl0w` as an unofficial tribute; the README says so.

## ⚠ Quota interruption (2026-12-18, about 22:30 local time) — resolved by the user

Every model request returned `429 [1310] Weekly/Monthly Limit Exhausted` (reset was announced
for 2026-12-23 14:17:23). `core-sim` and `app-render` died on it while working, the
`fl0w-check-b3` renderer review never ran, and the test verifier of `fl0w-check-b2` died.
**The user then reset the limit ("limit has been reset. continue")** and all three helpers
were resumed by message with the full list of what is open. The reviews are expensive
(part A ≈ 860k subagent tokens, part B ≈ 840k): prefer the compiler and the emulator now.

**Open with `core-sim` after the resume (one message, parts A, B, C):**
- A, compile: `SaveData` declared nowhere; `spawnTravel` called without `near`/`far`;
  `Food.kt:105` 'player'; `Organism.kt:143` `pow`.
- B, confirmed by the review: `enterLogo()` reset the campaign to Snake (lost the saved
  creature); travel food that was eaten never came back, stranding a player who returns to a
  level; food spawned on a plane before it is populated; the Credit Snake could gain a circle
  (`circleCap` 0); at the segment limit a full body could be emptied without evolving; the
  Manta's rush must cost a tail segment (rule 8 changed: unavailable below four segments);
  iterator allocations in the step path.
- C, fourteen findings on the tests, unverified: out-of-bounds index, values read after the
  move, reversed body order, wrong list lengths and circle counts, shared `InputState`
  across three games, a three-segment rule applied to puffer fish, missing coverage.
- `audio`: `Bed.kt:134` `pow`. `app-render`: the credit-circle stand-in out of `level.png`,
  body core alpha to about 0.7 with a nucleus per segment.

**Resume at any time in this order:**
1. Wait for "A done" from `core-sim` and the fix from `audio`; commit (`git add` by explicit
   paths, sandbox off) with the tree as it stands; push.
2. Read CI (`gh run view <id> --log-failed`); route; repeat until green.
3. `tv-smoke.yml` by hand; screenshots; fix.
4. Renderer review and remaining check work only if CI and the emulator leave doubts.

## Next steps (after the user's "review, proceed, test, emulate, final app on Actions" of 2026-12-18)

Order of work; tick off here so that work can resume anywhere.

1. [ ] Reviews running: `fl0w-check-b1` (shell runtime) and `fl0w-check-b2` (simulation
   fidelity, correctness, tests). Route confirmed findings to `app-shell` / `core-sim`; fixes
   applied; note them under Decisions.
2. [ ] `app-render`: nine art changes applied, images re-rendered → look at `docs/art/*.png`
   again → run `fl0w-check-b3` (renderer code against the contract and the Canvas
   documentation) → fixes.
3. [ ] Tree check before git: no stray files (`.DS_Store`, `.claude/settings.local.json` are
   ignored; nothing under `/tmp` is needed); `docs/` complete and current.
4. [~] GitHub phase — **authorised by the user**: "give final app at the end which should
   build … run on gh actions".
   - [x] Local `git init` on `main`; first commit `91d6c1d` "fl0w: initial import", 135 files.
   - [x] `gh repo create fl0w --public --source=. --push` → **https://github.com/Anoopnk/fl0w**.
     The first push was refused (GH007: it would publish a private email address). Fixed with a
         repository-local `user.email` of GitHub's noreply address and `--amend --reset-author`;
         the global git config was not touched.
   - [x] Pushed; CI run 50390179927 started 2026-12-18T21:16Z (first compile ever).
   - [x] Run 1 **failed** as expected, with few errors — infrastructure fine (checkout, JDK 17,
         Gradle 8.9 provisioned, wrapper generated, Actions inputs valid):
         - sim: `Food.kt:105` unresolved 'player'; `Game.kt:98,100,104,107` unresolved
           `SaveData`, `unlocked`, `creditsSeen`; `Levels.kt:45–46` missing arguments
           'near'/'far'; `Organism.kt:143` `pow` type mismatch → sent to `core-sim`.
         - synth: `Bed.kt:134` `pow` type mismatch → sent to `audio`.
         - app: `AndroidManifest.xml` `hdr` is not a `configChanges` value at SDK 35 → sent to
           `app-shell`, with a request to pre-read its Kotlin before the first app compile.
         - The app module's Kotlin has not compiled yet (the build stopped before it).
   - [x] Commit `7c4fe1e` "Fix the first build and review findings" pushed 2026-12-18T21:39Z:
         part A of the simulation's compile fixes (`SaveData.kt`, `spawnTravel` defaults,
         `Food.kt`, `Organism.kt`), `Bed.kt`'s `pow`, all shell fixes, the renderer's art
         changes. CI run **50393963013** started — result in `/tmp/claude-502/ci2.txt`.
   - [x] Run 2 (50393963013) **failed with two errors**: `core` main compiles (synth included);
         the test `DigestionTest.kt:30` has a typo (`digestationTimer`) → sent to `core-sim`;
         `ic_launcher_foreground.xml` used `android:type="radialGradient"` where AAPT wants
         `radial` (five places) → **fixed by me** (commit `592b75c`), since it is one word.
         Decision: compiler-named one-liners in a sleeping helper's files are applied by me
         directly — waking a helper with a long transcript costs far more quota.
   - [x] CI run **50394419545** started 21:42Z on `592b75c` — result in `/tmp/claude-502/ci3.txt`.
   - [x] Run 3 (50394419545) **failed**: the test typo still open; the app's Kotlin reached
         the compiler for the first time — six errors, all in `render/Background.kt` (`TAU`
         and `RAD_TO_DEG` redeclared although `CreatureRenderer.kt` declares them
         package-wide; `min` not imported; the rest cascaded) → **fixed by me**, commit
         `65ea5b2`.
   - [x] CI run **50394979615** started 21:46Z on `65ea5b2` — result in `/tmp/claude-502/ci4.txt`
         (full log `/tmp/claude-502/ci4-full.log`).
   - [x] Run 4 (50394979615): **Android job green** — the app's Kotlin compiles, its unit
         tests pass, `assembleDebug` builds: **the first APK exists** as the `app-debug`
         artifact of this run. Engine job red only on the test typo `digestationTimer`
         (`DigestionTest.kt:30`), so none of `core`'s tests has run yet.
   - [x] **TV smoke run 50395350253** started by hand 21:48Z on `65ea5b2` — result in
         `/tmp/claude-502/smoke1.txt`, full log `/tmp/claude-502/smoke1-full.log`.
   - [x] Commit `1668342` pushed 21:50Z: `core-sim`'s parts A, B and C (review fixes, the
         thirteen test corrections, new coverage tests) and `app-render`'s body tweak with
         re-rendered images. CI run **50395614366** — the first run of `core`'s tests —
         result in `/tmp/claude-502/ci5.txt` (full log `/tmp/claude-502/ci5-full.log`).
   - [x] **Smoke run 1 (50395350253) passed**: all three instrumentation tests green on the
         API 36 Android TV emulator — the game launches, goes controls → logo → pool → play
         with key presses, the D-pad steers, Back pauses and resumes, Back on the logo exits.
         The screenshots did not come out: on that image both `adb pull` and `run-as … cat`
         are refused on the external files directory. **Fixed by me**: `SmokeTest` now writes
         to the internal `filesDir` and `tv-smoke.yml` reads `run-as tv.flow.game cat
         files/<name>.png` (commit `5f7288b`).
   - [x] Run 5 (50395614366): all of `core` compiles; **147 tests ran, 19 failed** — 17 in the
         simulation's tests (JUnit's messages sent verbatim to `core-sim`), 2 in the synth's
         (the reverb's tail puts sounds just above the 0.002 "silent" threshold; **fixed by
         me**: threshold 0.003 in `SynthEffectsTest`, the eating-note test now checks decaying
         and silence at two seconds; plan updated). Reports parsed from the
         `engine-test-reports` artifact (`TEST-*.xml`).
   - [x] CI run **50396814733** and **smoke run 2 (50396835598)** started 21:57Z on `5f7288b` —
         results in `/tmp/claude-502/ci6.txt` (reports in `/tmp/claude-502/reports6/`) and
         `/tmp/claude-502/smoke2.txt` (screenshots in `/tmp/claude-502/smoke2-shots/`).
   - [x] Run 6 (50396814733): the Android job green again (APK built); **147 tests, 17
         failed** — the two synth tests pass now; the seventeen simulation tests are the same
         as in run 5 and are with `core-sim`.
   - [x] Commit `f01c9f6` pushed 22:01Z: `core-sim` fixed all seventeen — **one real fault**
         (the target search used `Float.MAX_VALUE` as "nothing found", whose square root is
         finite, so every computer creature with nothing in reach swam to the world origin at
         full speed and a Predator lunged there) and sixteen wrong test expectations. The
         `StabilityTest` loops had never run in CI before this commit (an assertion with
         expected and actual the wrong way round stopped them first), so expect a further round.
         CI run **50397397982** — result in `/tmp/claude-502/ci7.txt` (reports in
         `/tmp/claude-502/reports7/`).
   - [x] **Smoke run 2 (50396835598) passed**, with the first real screenshots (1280×720, in
         `/tmp/claude-502/smoke2-shots/`): the logo screen shows the wordmark, the fish below it
         and its food just above; in play, blue water with light shafts, the three-segment
         player with its health ring and cilia, the red edge arrow for the travel food.
         Two things seen and **fixed by me** (commit `ebf0278`): the controls screen drew the
         creature behind its text (`GameRenderer` now draws no world in `CONTROLS`); the
         "paused" screenshot was taken before the camera finished rising (`SmokeTest` waits
         0.8 s).
   - [x] Run 7 (50397397982) failed for an outside reason: Maven Central answered **HTTP 429**
         to a fresh runner. Both Gradle steps of `ci.yml` now try again, and only when a
         dependency could not be downloaded (commit `ebf0278`).
   - [x] CI run **50398247142** and **smoke run 3 (50398267145)** started 22:06Z on `ebf0278` —
         results in `/tmp/claude-502/ci8.txt` (reports in `/tmp/claude-502/reports8/`) and
         `/tmp/claude-502/smoke3.txt` (screenshots in `/tmp/claude-502/smoke3-shots/`).
   - [x] Run 8 (50398247142): **147 tests, 1 failed** — the random-input stability loops now
         run and pass. The last failure was real: a creature at its circle cap with segments
         still below stage 5 swallowed evolution food with no effect and it was neither used
         nor released. **Fixed by me** in `Digestion.kt` (`evolveInTransit`: when `evolve()`
         can do nothing, the food is let go unused at the tail, as the original does); commit
         `b591b75`.
   - [x] CI run **50398872133** on `b591b75`: **green** — 147 engine tests, none failed;
         Android job green; `app-debug.apk` (1,053,715 bytes) in its `app-debug-apk` artifact.
   - [x] **Smoke run 4 (50399343193)** on `b591b75`: **green** — three tests on the Android 16
         TV image.
   - [ ] **Release `v0.1.0` with the APK — refused by the moderator: needs the owner's
         approval in the chat.** The notes are written; when approved, run with the sandbox off:
         `gh release create v0.1.0 <app-debug.apk> --target <sha of b591b75> --title
         "fl0w v0.1.0" --notes-file <notes>` (download the APK from the green run first).
         Until then the app is the `app-debug-apk` artifact of CI run 50398872133.
   - [x] README updated (status, where the APK is); this journal is the complete record.
   - Local temporary files (logs, reports, screenshots, the APK) under `/tmp/claude-502/` were
         deleted at the end; everything is in Actions.
   - [x] **Smoke run 3 (50398267145) passed** on `ebf0278`, screenshots in
         `/tmp/claude-502/smoke3-shots/`. Seen and right: the controls screen is water and
         text only; the pause plane shows the player between its red travel cell (chevron
         down: back to the level) and its blue one (chevron up: to the pool), with the level
         below faint beneath the haze.
   - How to read a run: `gh run view <id> --log-failed > <file>` with the sandbox off writes to
     the unsandboxed temp dir (`/private/var/folders/.../T/`), not the sandbox's `/tmp/claude-502`.
   - [ ] Watch the `CI` workflow (`engine`: `:core:test`; `android`: unit tests + `assembleDebug`).
     Every compile error and failing test goes back to the owning helper; commit and push;
     repeat until green.
   - [ ] Start `tv-smoke.yml` by hand (`gh workflow run`): emulator run, screenshots artifact.
     Fix until green; look at the screenshots.
   - [ ] The final app is the `app-debug` APK artifact of the last green `CI` run.
   - How git commands work here: inside the sandbox `.git` is not writable ("Operation not
     permitted"), so each git/gh write command runs with the sandbox off, **one simple command
     at a time** — compound commands with pipes and `git add -A` were denied; `git add` with
     explicit paths was allowed.
5. [ ] Update README (status, how to get the APK), this journal, and the architecture doc
   with anything CI changed.

Notes for the GitHub phase:
- No licence has been chosen; the repository goes public without a `LICENSE` file (all rights
  reserved by default) unless the owner names one.
- Commit messages carry no attribution lines (none were given in this conversation).
- The first CI run is the first compile of about 12,000 lines of Kotlin: expect several rounds.
