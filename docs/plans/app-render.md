# Plan: renderer (`app-render`) — version 2

Read `docs/ARCHITECTURE.md` first; §2, §4 (what you may read from the game) and §5 (the render
contract and planes in perspective) are binding. `docs/ORIGINAL_RESEARCH.md` describes the look
of the original: section G, and "Suggested re-implementation brief (PS3)" P1.

**This replaces the first version of this plan.** Gone: glow organisms by colour of direction,
a mouth sized by the creature's size, the title, pause and credits menus, the ending sequence,
the zooming camera. New: stacked planes in perspective, health circles, status tints, the food
kinds, the controls, logo and pool screens, credit text.

**Helper:** `app-render`
**Owns:** `app/src/main/kotlin/tv/flow/game/render/**`, and the reference images
`docs/art/*.png`. Nothing else.
**No tests of its own**: the first time this code runs is on the emulator in CI. So it must be
right by construction, and its look is fixed in advance by a prototype that is reviewed here.

## Goal

Draw the game so that it looks and feels like flOw on PS3: planes of water stacked in depth,
the one below smaller and dimmed through the water; white segmented creatures with health
circles, seen in one colour and tinted by their state; cells of food with dots, triangles,
puff-ball flowers, red and blue travel cells; and no interface while playing. Everything is
drawn with `android.graphics.Canvas` from bitmaps generated in code — the project contains no
image or font assets.

## Environment rules

- Working directory `/Volumes/source/projects/flOw`. Not a git repository: no git, no gh.
- **Do not build, compile or install anything, and install no npm or pip packages** (no JDK or
  SDK here, by the user's decision).
- **Small steps**: one file per Write call, about 200 lines per file at most; no whole-file
  Edits; short reasoning before each tool call.
- `core-sim` is writing `tv.flow.game.sim`. Read only what exists in `docs/ARCHITECTURE.md` §4,
  with the same names and types; never write or edit that package.
- `app-shell` writes the Gradle files, the manifest, the string and string-array resources,
  `GameView` and `MainActivity`. You only provide `Viewport` and `GameRenderer`.
- Bash runs in a sandbox and a moderator may refuse a command; if one is refused, do not repeat
  it unchanged.
- If unsure, stop and ask the orchestrator.

## Part 1 — a prototype to fix the look (do this first)

Nobody can see the Android output before CI. So first prove the design in a browser.

1. Write one self-contained file, `$TMPDIR/flow-art/prototype.html` (create the directory):
   classic `<script>`, no modules, no network, Canvas 2D, 1920×1080, **built in parts** (create
   it with the page, palette and helpers, then append each drawing routine with a small Edit
   that replaces the file's last line with that line plus the routine). It draws a still frame
   chosen by `?scene=`: `controls`, `logo`, `pool`, `level`, `dive`, `credits`. It contains the
   same drawing routines you will then write in Kotlin, with the constants of Part 2 and these
   stand-ins for the game: a small snake player with two circles and some stored dots; a
   jellyfish, a large snake and a puffer fish; every food kind; a plane below.
   - `level`: Snake campaign, level 4 of 16: the player, the creatures and food, the plane
     below at `d = 1`, the off-screen arrows for both travel cells.
   - `dive`: the same moment half a second into a dive (`cameraDepth` halfway): both planes
     visible in perspective.
2. Render each scene to `$TMPDIR/flow-art/<scene>.png` with the Playwright or Chrome DevTools
   browser tools (load them with `ToolSearch`; the page opens from a `file://` URL). If no
   browser tool works, say so and go on without the prototype.
3. Look at each image. Fix what is wrong (composition, legibility, contrast, softness, density,
   the sense of depth between the planes) until each scene matches Part 2. Copy the final
   images to `docs/art/<scene>.png`.

The prototype stays outside the repository; the images are the reference.

## Part 2 — art direction

### Frame

1920×1080 design frame, scaled uniformly to cover the view (crop the overflow). Order, back to
front:

1. **Water.** The colour is a cross-fade of the planes' `waterTop` and `waterBottom` weighted
   by their distance from `cameraDepth` (nearest plane dominant). A vertical `LinearGradient`
   between the blended top and bottom colours.
2. **Light shafts** on the first four levels of a campaign only (`levelIndex` 0 to 3), strength
   `(1 − levelIndex / 4) × 0.6`: five soft wedges from the top edge, tilted 10–20°, swaying
   slowly, white at 0.10 alpha, fading out by 70 % of the height, additive. None elsewhere.
3. **Plankton**, back to front: 40 dots of 4–10 px at 0.10 alpha (parallax 0.15), 28 of 8–22 px
   at 0.16 (0.35). White-blue `D8F0F0`. They drift slowly and wrap; positions come from a fixed
   hash of the dot index.
4. **The wordmark** on the logo screen (below).
5. **The planes** of `game.planes`, deepest first.
6. **Plankton** in front: 16 of 26–70 px at 0.07 (parallax 0.7), 10 of 60–140 px at 0.05 (1.3).
7. **Vignette**: black at 0.55 alpha at the corners, nothing in the middle.
8. **Edge arrows** for off-screen travel cells.
9. **Overlays** for events and states.
10. **Screens**: controls, hints, credit text.

### A plane in perspective

With `d = plane.depth − game.cameraDepth`: skip when `d < −1.2` or `d > 1.5`. Scale about the
screen centre `s = 600 / (600 + 300 d)`; alpha as §5 says. Transform:
`translate(centre)`, `scale(s)`, `translate(−camera.x, −camera.y)`. Apply alpha by multiplying
every paint's alpha — never `saveLayer`. A plane below is soft: with `soft = clamp(d, 0, 1)`,
its soft circles are drawn `1 + 0.5 soft` times larger and 30 % fainter, and without cilia
when `soft > 0.3`.

On a plane, in this order: credit text lines; food; eggs; computer creatures, largest first;
the player, last.

### Creatures

One colour: white `F4FBFF`. Status tints, eased over 0.66 s (keep one blend value per organism
id in an `android.util.SparseIntArray`-like structure; no boxing): hurt `00BFFF`, angry
`FF4C44`, stunned `FFE24A`. With evolution the white warms towards a colour per kind, by the
sum of stages over 40: Snake `9FD8FF`, Jelly Fish `FFB0C8`, Manta `9FFFE0`, Electric Eel
`F2FF8A`, Predator `FF8AA0`, others stay white.

- **Body**: a chain of soft circles, tail first — one 96×96 soft-circle bitmap per colour,
  scaled to 2.6 × radius, 0.55 alpha in the centre falling to 0 at the edge — so neighbours
  melt together. Undulation is visual only: segment `i` is drawn offset along its normal by
  `sin(wavePhase − 0.7 i) × radius × 0.22 × (0.25 + 0.75 × speed / cruise)`. When the world is
  not simulated, use `game.stateTime` in place of `wavePhase`.
- **Health circles**: on a segment with `hasCircle`, a ring of 0.6 × radius, stroke 0.12 ×
  radius: lit, white-cyan `CFF3FF` at 0.95 alpha with a soft glow inside; dim, `445566` at 0.3.
- **Stored dots**: white disks of 0.13 × radius set around the segment's centre at 0.4 ×
  radius, as many as `dots`, 0.85 alpha.
- **Food in transit**: a warm additive glow of 1.3 × radius on `segments[transitIndex]` while
  `dotsInTransit > 0`; gold when `evolutionsInTransit > 0`.
- **Head and mouth**: a dark wedge (the water colour darkened, 0.6 alpha) of ±(0.5 + 0.35 ×
  mouthOpen) radians and 1.05 × radius, then the head as two soft lobes of 0.8 × radius at
  ±0.45 × radius beside the axis — closed, they form one round head.
- **By body plan**:
  - `CHAIN`: as above.
  - `JELLY`: a bell of 2.2 × radius around the head with the head's health circle on its rim,
    the mouth at the centre; the thin segments are five tentacles, stroked curves swaying with
    a different phase each.
  - `MANTA`: a pointed mouth (a soft triangle), a soft wing lobe of 3 × radius on each side of
    segments 1–3 that beats with `wavePhase`, then the thin tail.
  - `PUFFER`: one sphere; `SPIKES` grow with `puff`.
- **Decorations**: `CILIA`, two thin hairs per side of every segment but the head, 0.6–0.9 ×
  radius, 0.32 alpha, waving; `FINS`, a small soft triangle on each side of segments 1–3;
  `WINGS` as for the manta; `SPOTS`, up to six yellow disks along the Electric Eel, as many lit
  as `charges`; while `cloaked` the body is drawn at a quarter of its alpha and only the spots
  stay clear; `TENTACLES`; `BARBS`, three short barbs on each side of a Predator's mouth;
  `SPIKES`.
- **Evolution shows**: a segment of stage 2 or more has longer cilia; 3 or more also fins; 4
  and 5 also small wing lobes and a brighter core.
- **The player** blinks at 4 Hz while `invulnerable > 0`.

### Food and eggs

| Kind | Look |
|---|---|
| Basic | a white cell of `r` (the simulation sets it from the dots) with the `dots` bumps on its rim and a faint glow |
| Evolution | a gold `FFD36A` triangle, outlined, turning slowly, soft glow |
| Flower | a white puff-ball: a disc and ten petal bumps around it |
| Red travel cell | a `FF4C44` disc of radius 24 with a white core, a waving flagellum, and three chevrons inside flashing at 2 Hz, pointing **down** — it dives |
| Blue travel cell | the same in `3FA9F5`, chevrons pointing **up** — it rises |
| Ball | radius 60: a white-gold sphere with two rings turning around it and a bright core |
| Credit circle | a white ring of radius 20 with a glow |
| Egg | a soft ellipse, 1 : 1.35, tinted with its creature's evolution colour, a small nucleus, bobbing gently |

**Edge arrows**: for a red or blue travel cell on the player's plane in `PLAY` whose screen
position lies outside the view, a chevron in its colour where the line from the screen centre
to it crosses a border inset by 60 pixels, pointing outwards, pulsing.

**Credit text**: line `i` of a credit plane sits at world `(200, (i − 1.5) × 170)` (the
simulation places its circle there). The simulation numbers each plane's lines 0 to 3, so the
text of line `i` on the plane of level `k` is `credits_lines[k × creditLines + i]`, which shows
all 24 lines in order over the six levels. Draw it right-aligned, ending 90 pixels left of the
circle, vertically centred on it, 36 pixels, white; at 0.22 alpha once the circle has been
eaten (it is no longer in the plane's food).

### Effects

Particles live in world space in fixed pools (no allocation per frame): spark, bubble, ring,
streak. Events arrive through `onEvents`:

| Event | Effect |
|---|---|
| `Eat` | a small burst of light and a ring at the spot |
| `Evolve` | a bright ring that runs down the body |
| `Grow` | a ring at the tail |
| `CircleTaken` | a bright spark and a ring |
| `CircleLost` | a blue flash over the player and a shake of 6 design pixels for 0.25 s |
| `CreatureDeath` | a ring and sparks in white, twice the size when `big` |
| `PlayerDefeated` | a shake and a blue-to-dark flash |
| `Dive`, `Rise` | streaks along the travel axis while the camera moves (1.2 s down, 0.5 s up) |
| `Ability` | by kind: Snake a run of bubbles from the tail; Jelly Fish swirl arcs; Manta red streaks; Electric Eel a cloak shimmer; Predator a line to the lunge target; otherwise bubbles |
| `Angry` | a red ring leaving the player |
| `Stunned` | yellow sparks turning around the player |
| `CampaignComplete` | a white bloom growing over 4 s |
| `Hatch` | the egg bursts in its creature's colour |
| `GameStart` | a ring |

### Screens

Typefaces: `sans-serif-thin` for the wordmark, `sans-serif-light` for everything else (create
them once with `Typeface.create`). Text only through the resources of §8; never hard-code
user-visible text.

- **Controls** (`CONTROLS`): the menu water; the three `controls_lines` centred, 44 pixels, at
  y = 480, 576 and 672, 0.9 alpha; `controls_hint` at y = 900, 0.5 alpha, slowly pulsing.
- **Logo** (`LOGO`): the wordmark — `app_name`, `fl0w` with a digit zero — centred at
  (960, 400), 170 pixels, letter spacing 0.04, white with a soft glow sprite behind it; the
  plane with the small fish and its food is drawn over it.
- **Pool** (`POOL`): `pool_hint` at y = 940 for the first 8 s of the state, fading in over
  1 s and out over the last 2 s. Nothing else.
- **Changing screens**: when `CONTROLS`, `LOGO` or `POOL` begins, a black overlay that clears
  over the first 0.5 s.
- **Nothing** while playing: no score, no text, no bar.

### Performance on a television

Reuse every `Paint`, `Path` and `RectF`; no object creation inside `draw`. Cache the gradients,
the vignette and the sprites. Do not use `saveLayer` or `MaskFilter` (unreliable on
hardware-accelerated canvases). Additive drawing through `PorterDuffXfermode` with `Mode.ADD`
or `Mode.SCREEN`, reset to null afterwards. If a frame takes longer than 24 ms for 60
consecutive frames, drop the front plankton layer and halve the middle one, and stop drawing
cilia on planes below the camera.

## Part 3 — code

```
app/src/main/kotlin/tv/flow/game/render/
  Viewport.kt          §5
  Sprites.kt           soft-circle bitmap cache, glow sprites, the vignette
  Background.kt        water cross-fade, light shafts, plankton
  PlaneDraw.kt         the perspective transform and alpha of a plane
  CreatureRenderer.kt  bodies by plan, status tint, health circles, dots, transit light
  CreatureParts.kt     cilia, fins, wings, spots, tentacles, barbs, spikes, the mouth
  FoodRenderer.kt      food kinds, eggs, edge arrows, credit text
  Fx.kt                particle pools, shakes, flashes, streaks, blooms
  Screens.kt           controls, logo wordmark, pool hint, screen fades
  GameRenderer.kt      §5: onEvents feeds Fx; draw runs the frame of Part 2
```

`GameRenderer` creates all paints, typefaces and sprites in its `init`. `release()` recycles the
bitmaps. `draw` never mutates the game. Confirm in the documentation every Canvas, Paint,
Shader, Bitmap, PorterDuff and Typeface call you use, and that it works on a
hardware-accelerated canvas (minimum API 26).

## Steps

1. Prototype in parts, then screenshots (Part 1).
2. `Viewport`, `Sprites`, `Background`.
3. `PlaneDraw`, `CreatureRenderer`, `CreatureParts`.
4. `FoodRenderer`, `Fx`.
5. `Screens`, `GameRenderer`.
6. Re-read everything once: every field you read from the game exists in §4 with the same name
   and type; every resource name exists in §8; every import is `android.graphics.*`,
   `android.content.Context`, `android.util.*` for primitive arrays, `tv.flow.game.*` or
   `kotlin.*`; nothing is allocated in `draw`.

## Return

Reply in at most 30 lines: files and line counts, which prototype scenes you rendered and
where the images are, the APIs you confirmed with URLs, any deviation from the contract, and
anything you could not decide. Longer notes go to `$TMPDIR/flow-app-render.md`; give the path.
