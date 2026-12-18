# fl0w

**fl0w** is an unofficial fan port of **flOw** (thatgamecompany, PlayStation 3, 2007) for
**Android TV**, played with the remote's D-pad or a joystick.

It is a re-implementation in Kotlin. Nothing of the original game is used: every sprite is
drawn and every sound is synthesised while the game runs, and the project contains no image,
font or audio files.

> flOw is the work of Jenova Chen, Nicholas Clark and thatgamecompany, published by Sony in
> 2007. This project is not affiliated with them and ships none of their art, sound or code.

## The game

You are a small creature in water that is stacked in layers. Eat to grow, bite health circles
off other creatures, and dive or rise between the levels.

- **Health circles** protect a creature. One bite removes one circle and recharges the biter.
  Any creature can bite any other if it gets a circle into its mouth — size does not matter.
- **Food dots** travel down the body and fill the segments; when every segment is full the
  creature grows one. **Evolution food** (the triangle) adds a circle, then evolves a segment.
  A **flower** turns the creature angry for a while: larger mouth, faster.
- **Red travel food dives one level. Blue travel food rises one level.**
- Lose your last circle and you retreat one level up with one circle back, keeping your size.
- Each of the **five creatures** has sixteen levels and its own ability, and the
  game-complete ball on the last level unlocks the next: Snake, Jelly Fish, Manta, Electric Eel,
  Predator — then a credits swim.

### Controls

| Input | TV remote | Gamepad |
|---|---|---|
| Swim | D-pad | Left or right stick, D-pad |
| Ability | OK / centre | A, X, L1, R1, L2, R2 |
| Pause | Back | B, Start, Select, Menu |

The Snake swims faster while the button is held. The Jelly Fish spins and pulls food in; the
Manta rushes; the Electric Eel cloaks and stuns with its bite; the Predator lunges at a circle.

Pause is the game's own: the creature rises half a level to an empty plane. Back or the red
food returns to the level; the blue food takes it to the selection pool. The creature also
retires there by itself after twelve seconds without input.

## Status

- Everything is built and tested in GitHub Actions: 147 engine tests (the rules of the
  simulation, the campaign data, the synthesiser), the app's unit tests (keys and joystick,
  preferences, the audio queue), and a smoke test on an Android 16 TV emulator that launches
  the game, plays from the controls screen into the first level with key presses, steers with
  the D-pad, pauses and resumes.
- **It has not been played on a real television.** Frame rate, sound, the feel of the controls
  and the look on an actual set are unverified.
- The APK is a debug build, signed with the debug key: right for installing over ADB, not for a
  store.

## Getting it onto a television

1. Download `app-debug.apk` from the **Releases** page, or open the **Actions** tab, choose the
   latest **CI** run and download its `app-debug-apk` artifact.
2. Install it over ADB: `adb install app-debug.apk`. Unknown sources must be allowed on the TV.

The game needs Android 8.0 (API 26) or later. It is built for TVs and also installs on phones
and tablets, where it needs a gamepad.

## Building and testing

GitHub Actions does the building. On every push, the **CI** workflow runs the unit tests of
both modules and builds the debug APK. The **TV smoke** workflow is started by hand: it runs
the instrumentation tests on an Android TV emulator and uploads screenshots.

To build locally you need JDK 17 and an Android SDK with platform 35. The Gradle wrapper is
not committed; create it once:

```sh
gradle wrapper --gradle-version 8.9
./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
```

| Test task | What it covers |
|---|---|
| `:core:test` | The rules of the simulation, the campaign data, the synthesiser |
| `:app:testDebugUnitTest` | Key and joystick mapping, preferences, the audio queue and focus |
| `:app:connectedDebugAndroidTest` | Launch on a TV emulator, reach the first level with key presses, steer, pause and resume |

## Layout

```
core/   pure Kotlin, no Android: the simulation (tv.flow.game.sim) and the synthesiser (…synth)
app/    the Android TV app: activity, view loop, input, Canvas renderer, audio output
docs/   the architecture contract, research on the original, the development journal, reference images
tools/  the script that draws the TV banner
```

- `docs/ARCHITECTURE.md` is the contract between the simulation, the renderer, the audio and
  the platform layer.
- `docs/ORIGINAL_RESEARCH.md` records how the original works, with sources.
- `docs/current_session.md` is the development journal.
- `docs/art/` holds the reference images the renderer is built to match.

## What is left out

- The 2008 expansion: the Man O' War creature, camera food, winged food and spike fish.
- Online statistics and further players joining during a game.
- Computer creatures never use an ability.
