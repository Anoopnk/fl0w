# GPU renderer — design, contract and art direction

Version 3 of the renderer, 2026-12-18. It replaces section 5 of `docs/ARCHITECTURE.md` for
devices with OpenGL ES 3.0; the Canvas renderer described there stays as it is and becomes the
fallback.

## 1. Why

The owner played the first build on a television: "game works … graphics and shaders are very
plain and bad. need to match PS3 level quality." The Canvas renderer draws pre-made soft
sprites: it has no real bloom, no real blur, no lighting on a body, and a flat background. The
original's look — "high-dynamic-range lighting and water-like motion", "depth of field is the
main effect", "every object carries a glow in its own colour" (`docs/ORIGINAL_RESEARCH.md`,
section G) — is a rendered look: lit surfaces and post-processing. On Android that means the
GPU: OpenGL ES 3.0 with shaders. Every Android TV device in use has it; a device that does not,
or on which the GPU context cannot be made, gets the Canvas renderer.

## 2. What is drawn

One frame, in this order:

1. **Water** — a full-screen shader: the campaign's colour as a vertical gradient; slow, large
   luminance waves (flow noise) so that the water moves; a shimmer near the top of the upper
   levels; soft light shafts from above whose strength falls with the level.
2. **Planes**, deepest first — each visible plane is drawn into its own layer, blurred and dimmed
   in proportion to its distance from the camera, then laid over the water. The level below is
   out of focus, darker and bluer; a level above, while the camera rises to it, is larger and
   clears as it comes.
3. **On a plane**: credit text positions, food, eggs, computer creatures largest first, the
   player last.
4. **Edge arrows** and world-space effects: sparks, bubbles, rings, streaks.
5. **Post-processing**: a bright pass, a blur at three scales, the bloom added back; a filmic
   tone curve; a colour grade that leans shadows towards the water's colour; a vignette.
6. **Text** — an ordinary transparent view on top of the GPU view draws the controls screen,
   the wordmark, the pool hint and the credit lines.

## 3. Art direction

### Water

- The top of the screen is about 20 % lighter than the bottom, the bottom being the campaign's
  water colour. The colour is richer than today: at least 70 % saturation on the first level.
- **Motion**: two octaves of flowing noise, stretched vertically, drifting down and sideways at
  about 12 pixels per second, change the luminance by ±6 %. They must be visible on a still
  frame as soft, uneven light in the water, never as a pattern.
- **Shimmer**: on levels 0 to 3 a fine bright caustic texture (thin, warped cells) near the top
  third of the screen, fading downwards, at 6–10 %.
- **Light shafts**: five to seven wedges from the top, 10–20° from vertical, their edges soft,
  their intensity changing slowly and independently, fading out by 70 % of the height. Strength
  0.5 on level 0, falling to 0 on level 4. Additive.
- **Plankton**: four layers of soft dots (40, 28, 16, 10), the far layers small and sharp, the
  near layer large and blurred, all slowly drifting with parallax.

### Creatures

A body is one continuous, translucent, glassy shape, not a row of circles.

- **Field.** Every segment adds a smooth falloff to a field; wings and the bell add flattened
  or enlarged falloffs; the open mouth subtracts a wedge in front of the head. The body is
  where the field crosses a threshold, with a soft edge of about one pixel.
- **Shading.** The surface normal comes from the field's slope. The body is filled with its
  colour at 45–60 % opacity, brighter where the field is high (a soft inner light), with a
  bright rim where the normal turns away (Fresnel) — the rim is what makes it glow.
- **Colour.** White `F4FBFF` that warms towards the creature's colour with evolution: Snake
  `9FD8FF`, Jelly Fish `FFB0C8`, Manta `9FFFE0`, Electric Eel `F2FF8A`, Predator `FF8AA0`.
  Status overrides it: hurt `00BFFF`, angry `FF4C44`, stunned `FFE24A`, eased over 0.4 s.
- **Inside.** Each segment shows a nucleus, a small bright dot. Stored food shows as glowing
  white points. While food travels, a warm light moves from segment to segment; evolution food
  is gold.
- **Health circles.** Rings of 0.6 × radius on the segments that carry one: lit, a bright ring
  with a soft halo; lost, a faint dark ring.
- **Cilia.** Fine luminous hairs along the body, two to three per side per segment, 0.4–0.55 ×
  radius, waving with a travelling wave; brighter on the player.
- **By kind.** Jelly Fish: a bell around the head with circles on its rim and tentacles as five
  thin waving lines. Manta: pointed mouth, a wing on each side that beats, a thin tail. Electric
  Eel: up to six glowing spots. Predator: barbs at the mouth. Puffer fish: a sphere with spikes
  that grow as it puffs.
- **The player** has a faint aura and blinks while immune. A boost leaves bubbles and brightens
  the rim.

### Food

Drawn as exact shapes (signed-distance fields), crisp at any size with a one-pixel soft edge,
each with a glow that the bloom picks up: basic cells with their dots on the rim, the gold
triangle, the white puff-ball, the red and blue travel cells with their flashing chevrons and
flagellum, the game-complete ball with two turning rings, credit circles, eggs.

### Depth

- A plane one level below the camera: blur radius 10 design pixels, opacity 0.35, colour pushed
  towards the water colour by 40 %. Between camera and one level, all three interpolate.
- Halfway through a dive or a rise, both planes are partly blurred and partly transparent, so
  the focus racks from one to the other.
- The nearest layer of plankton is blurred like an out-of-focus foreground.

### Post-processing

- Bright pass above 0.72; blur at half, quarter and eighth resolution, weighted 0.5, 0.35, 0.25;
  bloom added at 0.6 strength. Small bright things (food, circles, sparks) get a halo about
  three times their size.
- Tone curve: filmic, shoulder from 0.8, so that highlights roll off instead of clipping.
- Grade: shadows tinted towards the water colour by 15 %, highlights towards warm white by 8 %.
- Vignette: 0.45 at the corners.
- State overlays: blue flash when a circle is lost, red edge glow while hurt, the white bloom
  of a completed campaign, the dark-to-clear fade of a new screen.

### Text

The overlay draws with Canvas as before (wordmark, controls, hints, credit lines). Credit lines
are placed with the same plane transform as the GPU view.

## 4. Performance

- The whole pipeline renders at an internal size of at most 1920 × 1080 design pixels, whatever
  the panel's resolution; the final pass scales to the surface. The creature field and the
  bloom start at half that.
- If a frame takes longer than 20 ms for 90 consecutive frames, the internal size drops to
  1280 × 720; if frames then stay under 14 ms for 300 frames, it goes back up.
- No allocation per frame outside reused buffers; all GPU objects are created once and on
  contexts recreated after a context loss.

## 5. Structure and ownership

```
app/src/main/kotlin/tv/flow/game/gl/            owner: gl-engine
  Gl.kt              GLES 3.0 helpers: programs, buffers, instanced quads, render targets
  Views.kt           PlaneView, FrameView: the transforms handed to a painter
  ScenePainter.kt    the interface between the engine and the scene
  (Target.kt, Programs.kt, FrameState.kt, PlaneStack.kt, InputBridge.kt, EglSetup.kt,
  GameThread.kt — split out of the files above to keep each near 200 lines)
  GlRenderer.kt      GLSurfaceView.Renderer: the frame of section 2
  Water.kt           the water, shimmer, shafts and plankton shaders
  Post.kt            bright pass, bloom, tone curve, grade, vignette, state overlays
  OverlayView.kt     the text on top
  GameSurface.kt     the container: the GPU view, the overlay, the loop, input, audio, saving
app/src/main/kotlin/tv/flow/game/gl/scene/      owner: gl-scene
  Scene.kt           ScenePainter: planes and screen effects
  CreatureField.kt   the field pass: segments, wings, bell, mouth
  CreatureBody.kt    the shading pass: rim, inner light, nuclei, food, circles, cilia
  FoodShapes.kt      the food, eggs and travel cells
  Particles.kt       sparks, bubbles, rings, streaks; edge arrows
```

Also `gl-engine`'s: `MainActivity.kt` (it chooses `GameSurface` when GLES 3.0 is available and
`GameView` otherwise), `GameView.kt` (only what the choice needs), `AndroidManifest.xml` (only
if GLES 3.0 must be declared optional), `SmokeTest.kt` (it must work with either view and take
more screenshots). The Canvas renderer under `render/` is frozen: nobody edits it.

## 6. Contract

```kotlin
package tv.flow.game.gl

/** GLES 3.0 helpers. One instance per GPU context; every method runs on the GL thread. */
class Gl {
    /** Compiles and links; throws IllegalStateException with the shader log on failure. */
    fun program(vertexSource: String, fragmentSource: String): Int
    fun use(program: Int)
    fun location(program: Int, name: String): Int
    fun newVao(): Int
    fun deleteVao(vao: Int)
    fun newBuffer(data: FloatArray): Int
    fun updateBuffer(buffer: Int, data: FloatArray, floats: Int)
    fun deleteBuffer(buffer: Int)
    fun attribute(location: Int, size: Int, strideBytes: Int, offsetBytes: Int, divisor: Int = 0)
    fun drawQuads(vao: Int, instances: Int)      // GL_TRIANGLE_STRIP of 4 vertices, instanced
    fun drawLines(vao: Int, vertices: Int)       // GL_LINES
    fun drawTriangles(vao: Int, vertices: Int)   // GL_TRIANGLES
    fun target(width: Int, height: Int, hdr: Boolean): Target
    /** Binds `target` and sets the viewport to it; null is the default framebuffer. */
    fun bindTarget(target: Target?)
    /** The target bound now; null for the default framebuffer. */
    val bound: Target?
    fun clear(r: Float, g: Float, b: Float, a: Float)
    fun blendNormal()                            // premultiplied: ONE, ONE_MINUS_SRC_ALPHA
    fun blendAdd()                               // ONE, ONE
    fun blendOff()
    fun texNearest(texture: Int); fun texLinear(texture: Int)
    fun bindTexture(texture: Int, unit: Int)
    fun release()
}

/** An off-screen render target: its colour texture is what was drawn. hdr asks for 16-bit floats. */
class Target {
    val width: Int
    val height: Int
    val texture: Int
    val hdr: Boolean                              // false when 16-bit floats were refused
    fun release()
}

/** Where a plane is to be drawn. World units → design pixels: */
/**   x = designWidth / 2 + (worldX − cameraX) * scale + offsetX, the same for y. */
class PlaneView(
    val scale: Float, val offsetX: Float, val offsetY: Float,
    val alpha: Float,                              // 0..1
    val cameraX: Float, val cameraY: Float,
    val designWidth: Float, val designHeight: Float,
)

/** The frame as a whole, in design pixels. */
class FrameView(val designWidth: Float, val designHeight: Float)

interface ScenePainter {
    /** Draws one plane's content in world units through `view`, into the bound target. */
    fun drawPlane(gl: Gl, game: Game, plane: Plane, view: PlaneView, time: Float)
    /** Draws what belongs to no plane: edge arrows and world-space effects during a level change. */
    fun drawOverlay(gl: Gl, game: Game, view: FrameView, time: Float)
    fun onEvents(events: List<GameEvent>)
    fun release(gl: Gl)
}
```

Conventions, binding for both (asked by `gl-scene`, settled 2026-12-18):

- `newVao()` creates a vertex array and returns it; nothing is left bound (`gl-engine`'s
  implementation; the painter binds it with `glBindVertexArray`). `newBuffer(data)` creates a
  buffer, uploads `data` to `GL_ARRAY_BUFFER` and leaves it bound. `attribute(...)` then records
  `glVertexAttribPointer` and enables the location on the bound vertex array, reading the bound
  array buffer. A painter therefore sets up its own arrays: `newVao()`, bind it, `newBuffer(corners)`,
  `attribute(0, 2, 8, 0)`, `newBuffer(instances)`, `attribute(1, …, divisor = 1)`; it keeps both
  buffers alive until `release`.
- A quad is a painter's own four corners at attribute location 0 as a triangle strip —
  (0, 0), (1, 0), (0, 1), (1, 1) — in its own buffer; `drawQuads(vao, instances)` issues
  `glDrawArraysInstanced(GL_TRIANGLE_STRIP, 0, 4, instances)`. Per-instance data is a second
  buffer with divisor 1.
- Uniforms are set through `GLES30.glUniform*` with `gl.location(program, name)`; `Gl` has no
  setters for them.
- `updateBuffer(buffer, data, floats)` replaces the content with the first `floats` floats and
  leaves the buffer bound (`glBufferSubData` into a buffer made at its full size, so nothing is
  reallocated; a caller never uploads more floats than the buffer was made for).
- World units and design pixels grow downwards in y. The mapping to the target is the painter's:
  `ndcX = x / width * 2 − 1`, `ndcY = 1 − y / height * 2`, with the size of `gl.bound` (of the
  frame when it is null).
- `bindTarget` binds the framebuffer and sets the viewport; it touches nothing else. Blend and
  texture state are the painter's to set and restore.
- Colours are premultiplied everywhere. A target with `hdr` true holds 16-bit floats, so a
  shader may output values above 1 for the bloom; where `hdr` is false they are clipped.
  `view.alpha` is applied by the painter.
- A painter uses texture units 0 to 3 for its own samplers and sets their uniforms itself;
  `bindTexture(texture, unit)` binds to `GL_TEXTURE_2D` on that unit.
- The scene is `class Scene : ScenePainter` with a constructor without arguments.

Rules for both helpers:

- Only `android.opengl.GLSurfaceView`, `GLES30`, `EGLConfig` and `javax.microedition.khronos.egl`
  constants; no library.
- The scene never binds the default framebuffer and never changes the viewport; it draws into
  whatever target is bound, with `view` as its transform. It may create its own targets through
  `Gl.target` for its own passes (the creature field) and must restore the target it was given.
- Colours are premultiplied; `Gl.blendNormal` is ONE, ONE_MINUS_SRC_ALPHA.
- Everything that touches the `Game` runs on the GL thread; the UI thread only posts input to it
  (`GLSurfaceView.queueEvent`) and draws text from a snapshot that the GL thread publishes.
- The simulation (`core/`) is not changed, except if a public field the renderer needs is
  missing — then ask the orchestrator.
- Work in small steps (one file per Write call, about 200 lines), confirm every GL call and its
  constants against the official reference (https://developer.android.com/reference/android/opengl/GLES30,
  `GLES20`, `GLSurfaceView`) with the web tools.

## 7. How it is checked

Nothing is built here. `CI` compiles; `TV smoke test` runs the game on the emulator and saves
screenshots, which the orchestrator looks at. The smoke test saves: the controls screen, the
logo, the pool, the first level after five seconds of play, the pause plane. GPU rendering on the
emulator is software (SwiftShader): it proves that the picture is right, not how fast it is.

## 8. Stages

1. **Pipeline** (`gl-engine`): the GPU view in the app, water, bloom, tone curve, text overlay,
   planes with the placeholder painter. First screenshots.
2. **Scene** (`gl-scene`): creatures, food, particles; the engine switches to it.
3. **Look**: the orchestrator reviews screenshots against section 3; the helpers adjust.
4. **Check**: one review of the GL code (state leaks, context loss, leaks), then the owner plays.
