# Plan: GPU engine (`gl-engine`)

Read `docs/GPU_RENDERER.md` first and in full: section 2 says what a frame is, section 4 the
performance rules, section 5 what is yours, section 6 the contract, section 7 how this is
checked. `docs/ARCHITECTURE.md` section 4 is the simulation contract you read from and section 7
the platform behaviour you keep.

**Helper:** `gl-engine`
**Owns:** everything under `app/src/main/kotlin/tv/flow/game/gl/` **except** the sub-package
`gl/scene/`; and, for this task, `MainActivity.kt`, `GameView.kt`, `SmokeTest.kt`, and
`AndroidManifest.xml` only if GLES 3.0 must be declared optional.
**Not yours:** `app/src/main/kotlin/tv/flow/game/render/**` (the Canvas renderer: frozen, it
stays as the fallback), `gl/scene/**` (`gl-scene` is writing it now), everything in `core/`.

## Goal

The game drawn on the GPU: a `GLSurfaceView` in the app, the frame pipeline of section 2 with
the water of section 3, bloom, the tone curve and the grade, planes blurred by depth, the text
on top — first with the placeholder painter, so that the pipeline is on real screenshots as
soon as possible.

## Environment rules

- Working directory `/Volumes/source/projects/flOw`. It is a git repository now: do **not**
  commit, push or branch; the orchestrator does.
- **Do not build, compile or install anything** — no JDK or SDK here, by the user's rule.
  `CI` on GitHub Actions (https://github.com/Anoopnk/fl0w) is the compiler; the `TV smoke test`
  workflow is the first run, and its screenshots are the only way to see the picture.
- Work in small steps: one file per Write call, about 200 lines, GLSL kept in its own file as
  string constants where long; short reasoning before each tool call.
- Confirm every GL and platform call and constant against the official reference with the web
  tools (`GLES30`, `GLES20`, `GLES11ExtensionPack` if you need it, `GLSurfaceView`,
  `GLSurfaceView.Renderer`, `DeviceConfigurationInfo`), not from memory.
- Bash runs in a sandbox; if a command is refused, do not repeat it unchanged.
- If a contract item proves impossible, stop and ask the orchestrator.

## Steps

1. **The view.** `Gl.kt` with the helpers of section 6; `GameSurface.kt`: a `FrameLayout` holding
   the `GLSurfaceView` (ES 3, RGB 888, no depth, no stencil, context preserved across pause,
   continuous rendering) and `OverlayView` on top. It owns the `Game`, the `InputState` and the
   input mapping classes that already exist (`input/KeyMap.kt`, `InputMapper.kt`,
   `StickSelector.kt`), the `AudioEngine` and saving, exactly as `GameView.kt` does today — read
   it and keep its behaviour, section 7 of the architecture. Key and motion events arrive on the
   UI thread and are handed to the GL thread with `queueEvent`. The simulation steps on the GL
   thread in `onDrawFrame`, with the fixed-step loop of section 7. `val game: Game` is public.
2. **The shell.** Declare `interface GameHost { val game: Game }` in `GameSurface.kt`; make
   `GameView` implement it too. `MainActivity` sets a `GameSurface` when
   `deviceConfigurationInfo.reqGlEsVersion >= 0x00030000`, else the `GameView`. Both get the id
   `R.id.game_view`. In `SmokeTest.kt`, use `GameHost` instead of `GameView`, and take two more
   screenshots: `pool.png` when the pool is reached, before the red food is moved, and
   `level.png` five seconds after play begins (read them out like the others).
3. **The frame.** `GlRenderer.kt` with the order of section 2; `Views.kt`, `ScenePainter.kt`;
   `PlaceholderPainter.kt` that draws each segment and each food as a soft disc in a shader
   (instanced quads), so that something is on screen. A plane's `PlaneView`: scale
   `600 / (600 + 300 d)` about the screen centre, opacity as `docs/ARCHITECTURE.md` section 5
   says, camera `game.camera`, `designWidth` and `designHeight` from the viewport.
4. **Water.** `Water.kt`: the shader of section 3 — gradient, flow noise, shimmer, shafts, and
   the plankton layers (the near layer drawn at half size and scaled up, which blurs it).
5. **Depth.** A plane that needs blur is drawn into a layer target, blurred with a separable
   Gaussian whose radius follows `d`, then composed; the plane at the camera is drawn straight
   onto the scene target.
6. **Post.** `Post.kt`: the bright pass, the blur at half, quarter and eighth size, the bloom,
   the filmic curve, the grade towards the water colour, the vignette, the state overlays
   (hurt flash, the fade of a new screen), the final scaled draw to the default framebuffer.
7. **Text.** `OverlayView.kt`: the GL thread publishes a small reused snapshot each frame (the
   state, the state time, the wordmark's visibility, the pool hint's age, the credit lines with
   their screen position and alpha through the plane transform); the view draws it with Canvas
   — the three control lines, `app_name` as the wordmark, `pool_hint`, `credits_lines`. Reuse
   the typefaces and sizes of `render/Screens.kt` and `render/FoodGuides.kt` by reading them,
   not by editing them.
8. **Loss.** On a lost context (`onSurfaceCreated` again) everything is created anew and
   nothing is leaked; on a failure to make a GPU view at all, `GameSurface` falls back by
   telling the activity to show the `GameView` instead.
9. Re-read once: every GL call and constant against the reference; every name read from the
   game against `core/src/main/kotlin/tv/flow/game/sim/`; no allocation per frame outside
   reused buffers.

## Acceptance

- `CI` is green on your commit and the smoke test passes on the emulator with the GPU view
  (not the fallback).
- The screenshots show: water with visible soft movement and light shafts, a glow around the
  discs of the placeholder, planes at different sharpness, and the text of each screen.

## Return

Reply in at most 30 lines: files and line counts, what the pipeline does, the APIs you
confirmed with URLs, anything you could not decide. Longer notes go to `$TMPDIR/flow-gl-engine.md`.
