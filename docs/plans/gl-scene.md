# Plan: GPU scene (`gl-scene`)

Read `docs/GPU_RENDERER.md` first and in full: section 2 says what a frame is, section 3 the
art direction you must reach, section 6 the contract, section 7 how this is checked.
`docs/ARCHITECTURE.md` section 4 is the simulation contract you read from.

**Helper:** `gl-scene`
**Owns:** `app/src/main/kotlin/tv/flow/game/gl/scene/**` only.
**Not yours:** the rest of `gl/` (`gl-engine` is writing it now — `Gl.kt`, `Target`, `PlaneView`,
`FrameView`, `ScenePainter`), `render/**` (frozen), `core/`.

## Goal

Everything that lives in the water, drawn on the GPU as section 3 describes: creatures as one
continuous glassy body with a lit rim, food as exact glowing shapes, the effects, the edge
arrows — through the `ScenePainter` interface.

## Environment rules

- Working directory `/Volumes/source/projects/flOw`. It is a git repository now: do **not**
  commit, push or branch.
- **Do not build, compile or install anything** — no JDK or SDK here, by the user's rule. The
  first compile is `CI` on GitHub Actions; the first pictures come from the `TV smoke test`
  once `gl-engine` has switched to your scene.
- Work in small steps: one file per Write call, about 200 lines, each GLSL shader as string
  constants in the file that uses it (split the file if it grows); short reasoning before each
  tool call.
- Code against the declarations of section 6. If `Gl.kt` is not on disk when you start, that is
  expected: do not create it. If it exists, read it and use the real names.
- Confirm every GLSL built-in and GLES 3.0 constant you use against the official reference with
  the web tools (https://developer.android.com/reference/android/opengl/GLES30 and the OpenGL ES
  Shading Language 3.00 specification), not from memory.
- Bash runs in a sandbox; if a command is refused, do not repeat it unchanged.
- If a contract item proves impossible, stop and ask the orchestrator.

## What you may read from the game

Only what `docs/ARCHITECTURE.md` section 4 declares (and what is on disk in `core/.../sim/`):
`Game.state`, `stateTime`, `cameraDepth`, `camera`, `playerPlane`, `planes`, `player`, `campaign`,
`depth`; a `Plane`'s `depth`, `levelIndex`, `creatures`, `food`, `eggs`, `creditLines`, colours;
an `Organism`'s segments, `angle`, `speed`, `wavePhase`, `mouthOpen`, `status`, `statusTime`,
`alive`, `invulnerable`, `transitIndex`, `dotsInTransit`, `evolutionsInTransit`, `abilityTime`,
`charges`, `cloaked`, `puff`, `scale`, `bodyPlan`, `decorations`, `kind`; a `Segment`'s position,
radius, `dir`, `stage`, `dots`, `hasCircle`, `circleLit`; a `Food`'s position, radius, `type`,
`dots`, `line`. The Canvas renderer under `render/` shows which of these matter for what: read
`CreatureRenderer.kt`, `CreatureParts.kt`, `FoodRenderer.kt`, `FoodGuides.kt`, `Fx.kt`,
`FxEvents.kt` — for information only.

## Steps

1. `FoodShapes.kt`: one shader for every food kind, eggs and credit circles — signed-distance
   shapes in an instanced quad, a one-pixel soft edge from the screen derivative, an additive
   halo for the bloom to pick up.
2. `CreatureField.kt`: for one creature, a field target at the size of its bounding box (made
   through `Gl.target`, kept and resized, released in `release`): every segment adds a smooth
   falloff from an instanced quad; the bell, the wings and the spikes add their own; the open
   mouth subtracts a wedge. Restore the target that was bound.
3. `CreatureBody.kt`: one quad over the creature reads the field: the threshold with its soft
   edge, the normal from the slope, the rim light, the inner light, the colour by kind and
   status, the nuclei, the stored dots, the travelling light; then the health circles as rings
   and the cilia as lines whose vertices wave in the vertex shader; the kind's own parts.
4. `Particles.kt`: sparks, bubbles, rings and streaks in one instanced system fed by
   `onEvents`, exactly the events and effects listed in `render/FxEvents.kt`; and the edge
   arrows for red and blue travel cells that lie outside the view (`render/FoodGuides.kt` says
   the rule).
5. `Scene.kt`: `ScenePainter` — a plane: its food, eggs, computer creatures largest first, the
   player last; `drawOverlay`: edge arrows and the streaks of a level change.
6. Re-read once: every GL call and constant; every field you read from the game; no allocation
   in a draw outside reused buffers and targets.

## Acceptance

Judged from the emulator's screenshots once the engine uses your scene: a creature reads as one
glassy body with a bright rim and visible nuclei; health circles glow; food is crisp and
glowing; the player is the brightest thing on its level; nothing is a flat disc.

## Return

Reply in at most 30 lines: files and line counts, what each shader does, the GLSL you were least
sure of, anything you could not decide. Longer notes go to `$TMPDIR/flow-gl-scene.md`.
