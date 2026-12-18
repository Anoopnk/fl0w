# Plan: procedural audio (`audio`) — version 2

Read `docs/ARCHITECTURE.md` first; §2 and §6 are binding. The events and states you react to
are declared in §4 ("Enums" and "Events").

**Helper:** `audio`
**Owns:**
`core/src/main/kotlin/tv/flow/game/synth/**`, `core/src/test/kotlin/tv/flow/game/synth/**`,
`app/src/main/kotlin/tv/flow/game/audio/**`, `app/src/test/kotlin/tv/flow/game/audio/**`.
Nothing else.
**Test commands** (run later in GitHub Actions, never here):
`./gradlew :core:test :app:testDebugUnitTest`.

## Goal

All sound of the game, synthesised in code: a slow, warm ambient score that changes with depth
and with what happens, and soft, glassy effects for eating, evolving, biting, being hurt,
changing level and finishing a campaign. The original's score is an orchestral, meditative
piece; the aim is the same mood — a few sustained voices, lots of space, no rhythm — not an
imitation. In the original, eating a cell produces a small light and a musical note: so the
eating sounds must be musical, pitched in the scale of the current level.

## Environment rules

- Working directory `/Volumes/source/projects/flOw`. Not a git repository: no git, no gh.
- **Do not build, compile or install anything** (no JDK here, by the user's decision). Write code
  that is correct by construction and confirm every Android API you use against the official
  documentation with the web tools.
- **Small steps**: one file per Write call, about 200 lines per file at most, split a larger
  design into more files, no whole-file Edits, short reasoning before each tool call.
- `core-sim` and `core-campaigns` are writing `tv.flow.game.sim` right now. Use exactly the
  declarations in `docs/ARCHITECTURE.md` §4; do not write or edit that package.
- Bash runs in a sandbox and a moderator may refuse a command; if one is refused, do not repeat
  it unchanged.
- If unsure, stop and ask the orchestrator.

## Part 1 — `SynthEngine` (core, package `tv.flow.game.synth`)

```kotlin
class SynthEngine(val sampleRate: Int) {
    fun render(pcm: ShortArray, frames: Int): Int   // interleaved stereo 16-bit
    /** Same as render, in floats before conversion. For tests and diagnostics. */
    fun renderFloat(out: FloatArray, frames: Int): Int
    fun setScene(depth: Int, maxDepth: Int, state: GameState)
    fun onEvent(event: GameEvent)
    fun setPaused(paused: Boolean)
    fun setMuted(muted: Boolean)
    /** Test hook: 0..1 level of the ambient bed. */
    fun setBedLevel(level: Float)
    fun release()
}
```

Rules: all state in fields and primitive arrays; no allocation inside `render`; deterministic
(own seeded noise, never the clock); after `release`, `render` returns 0.

### Signal flow

```
bed voices ──► low-pass ──┐
                          ├─► mix ─► soft limiter ─► mute/pause gain ─► output
effect voices ────────────┤        │
                          └─► reverb (comb + all-pass network), wet share 0.45
```

- **Bed**: six sustained voices, each two slightly detuned sines and a triangle an octave
  below, multiplied by its own slow sine LFO (0.03–0.09 Hz) so that voices swell and fade.
- **Harmony**: a root note and a scale that follow `depth / maxDepth`. Root falls from A3
  (MIDI 57) at the first level to D2 (38) at the last. Scale: major pentatonic in the top
  quarter of the levels, Dorian in the second, minor pentatonic in the third, Phrygian in the
  last. Every 14 s the voices glide (over 4 s) to the next chord of a four-chord progression.
  When `maxDepth` is 0 (logo and pool) use the first level's harmony.
- **Tone by depth**: low-pass cutoff falls from 2400 Hz at the first level to 500 Hz at the last.
- **Tone by state** (applied smoothly over about one second):
  `CONTROLS`, `LOGO` and `POOL`: bed at −6 dB.
  `PLAY`: full bed.
  `PAUSE` and `HURT`: −8 dB, cutoff at a third.
  `LEVEL_CHANGE`: ducked to −10 dB; the glide carries the moment.
  `COMPLETE`: a 4 s crescendo — bed rises by an octave, cutoff opens to 6000 Hz, +4 dB — in a
  bright major harmony.
- **Soft limiter**: `x / (1 + |x|)`, then ×0.9.

### Effects (each a small voice state machine from a fixed pool of 24)

Pitched effects use the scale of the current level, one to two octaves above the bed.

| Event | Sound |
|---|---|
| `Eat` | a glassy note; more `dots` give a fuller, lower note (0 dots: the plain high note); special food (`RED`, `BLUE`, `BALL`, `CREDIT`) gets a clearer bell; 0.5 s |
| `Evolve` | a rising chime of two notes |
| `Grow` | a soft low pluck |
| `CircleTaken` | a bright tick with a short tail |
| `CircleLost` | a soft low thud: sine dropping 90 → 50 Hz, a touch of noise |
| `CreatureDeath` | a wide pop and a small cascade of notes; `big` adds a deep tone and a longer tail |
| `PlayerDefeated` | a deep boom, 60 → 28 Hz over 2.5 s, long tail |
| `Dive` | a two-octave downward glide over 1.2 s over a low rumble |
| `Rise` | a two-octave upward glide over 0.5 s with a high shimmer |
| `Ability` | one short characterful cue per `kind`: `SNAKE` and `CREDIT_SNAKE` a breath of filtered noise swelling for 0.9 s; `JELLYFISH` a swirling wide sweep; `MANTA` a fast rising whoosh; `ELECTRIC_EEL` a crackling hum; `PREDATOR` a sharp snap; the other kinds fall back to the breath |
| `Angry` | a hot swell with a rough edge |
| `Stunned` | a wobbling, dull tone, 1.5 s |
| `CampaignComplete` | a long warm swell, 4 s |
| `Hatch` | a gentle two-note figure |
| `GameStart` | a low swell and one soft chime |

Louder events never push the limiter input above about 2.

### Tests (JUnit 4, `core/src/test/.../synth/SynthEngineTest.kt`)

With the bed at 0 where an effect is under test.

1. `renderFloat` fills `frames × 2` values and returns `frames`; all finite; peak ≤ 1.0.
2. After one second of scene `PLAY` at depth 0 the bed is audible: peak above 0.02.
3. Muted output is all zeros; paused output falls below 0.001 within one second.
4. Each effect in the table (for `Ability` each of the five playable kinds): output below 0.001
   before the event, peak above 0.02 within its first 200 ms, below 0.003 again two seconds
   after the event (−50 dBFS; the first CI run showed the reverb's tail puts the longer effects
   just above 0.002, which is equally inaudible). `PlayerDefeated`, `CampaignComplete` and
   `Stunned` are checked only for
   being finite, starting silent, becoming audible, and staying below 1.0.
5. All effects at once stay below 1.0.
6. Two engines fed the same calls produce identical buffers.
7. After `release`, `render` returns 0.

## Part 2 — `AudioEngine` (app, package `tv.flow.game.audio`)

```kotlin
class AudioEngine(context: Context) {
    fun start(); fun pause(); fun resume(); fun release()
    fun onEvent(event: GameEvent)
    fun setScene(depth: Int, maxDepth: Int, state: GameState)
    fun setMuted(muted: Boolean)
}
```

- Streams with `AudioTrack` in `MODE_STREAM`, 44.1 kHz, 16-bit stereo, `AudioAttributes` of
  `USAGE_GAME` and `CONTENT_TYPE_MUSIC`, on one background thread that renders blocks of 1024
  frames with `WRITE_BLOCKING`. Rebuild the track if `start` follows `release`.
- Requests audio focus with an `AudioFocusRequest` (API 26) on `start`, abandons it on `pause`
  and `release`, and pauses itself when focus is lost for good.
- `onEvent`, `setScene` and `setMuted` may be called from any thread: they hand the call to the
  synth thread through a bounded queue (never block the UI thread; drop the oldest queued
  effect when full).
- Silence on any failure: catch `AudioTrack` construction or write errors, log once, keep
  running silently. Sound must never be able to crash the game.
- `start` and `pause` are idempotent.

Put whatever logic you can separate from Android classes (the queue, block size maths, focus
state) into plain classes and test those in `app/src/test/kotlin/tv/flow/game/audio/`.

## Steps

1. Confirm the Android APIs (`AudioTrack.Builder`, `AudioFocusRequest.Builder`,
   `AudioManager.requestAudioFocus`, `AudioTrack.write`) in the official documentation.
2. `SynthEngine` in small files: maths, oscillators, filters, reverb, scales, bed, pitched
   effects, noise effects, effect pool, engine.
3. Tests, one group at a time, thinking each one through to a predicted value before writing it.
4. `AudioEngine`.
5. Re-read everything once: imports, nullability of overrides, API levels (minimum 26), no
   allocation in `render`, and every `GameEvent` variant of §4 handled in `onEvent`.

## Return

Reply in at most 30 lines: files and line counts, APIs confirmed with their documentation
URLs, any deviation from the contract, and anything you could not decide. Longer notes go to
`$TMPDIR/flow-audio.md`; give the path.
