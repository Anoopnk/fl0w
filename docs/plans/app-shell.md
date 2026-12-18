# Plan: Android TV shell and CI (`app-shell`)

Read `docs/ARCHITECTURE.md` first; §2 and §7–§9 are binding.

**Helper:** `app-shell`
**Owns:** `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`,
`core/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`,
`app/src/main/res/**`, `app/src/main/kotlin/tv/flow/game/*.kt`,
`app/src/main/kotlin/tv/flow/game/input/**`, `app/src/main/kotlin/tv/flow/game/save/**`,
`app/src/test/kotlin/tv/flow/game/input/**`, `app/src/test/kotlin/tv/flow/game/save/**`,
`app/src/androidTest/**`, `.github/workflows/**`, `tools/**`. Nothing else.
**Test commands** (run later in GitHub Actions, never here):
`./gradlew :app:testDebugUnitTest :app:assembleDebug`.

## Goal

Everything around the game that makes it an Android TV app that installs, launches from the TV
home screen, reads the remote and joysticks, keeps the screen on, pauses and resumes correctly,
and is built and tested by GitHub Actions.

## Environment rules

- Working directory `/Volumes/source/projects/flOw`. It is not a git repository: no git, no gh,
  do not create the GitHub repository.
- **Do not build, compile or install anything** — no JDK, Gradle or Android SDK exists here by
  the user's decision. Your first CI run is the first compile. So: use only APIs you have
  confirmed in the official documentation, prefer plain well-known calls, and after writing
  each file re-read it for syntax and nullability. When overriding Android methods whose Java
  parameters carry no nullability annotation, declare the Kotlin parameters non-null.
- Three other helpers are writing `core/src/main/kotlin/tv/flow/game/sim/**`,
`core/src/main/kotlin/tv/flow/game/synth/**` with `app/.../audio/**`, and
`app/src/main/kotlin/tv/flow/game/render/**` right now. Code against the declarations in
`docs/ARCHITECTURE.md`; do not write or edit their files.
- Python 3 is available and may be used to generate image files. Bash runs in a sandbox and a
  moderator may refuse a command; if one is refused, do not repeat it unchanged.
- If unsure, stop and ask the orchestrator.

## Part 1 — build files

Use this combination unless the official compatibility tables say otherwise (check them and
note the URLs): Android Gradle plugin 8.7.3, Gradle 8.9, **Kotlin 2.2.21**, JDK 17, compile and
target SDK 35, minimum SDK 26. (Kotlin was 2.0.21 in the first version of this plan; the shell
helper found that its tested AGP range stops at 8.5 while SDK 35 needs 8.6.0 or later, and that
2.2.21's range covers AGP 8.7.3 and Gradle 8.9 — changed 2026-12-18.) Java and Kotlin targets
both 17, set through `kotlin { jvmToolchain(17) }`. No AndroidX library in the app itself.

- `settings.gradle.kts`: `pluginManagement` and `dependencyResolutionManagement` with `google()`
  and `mavenCentral()` (`FAIL_ON_PROJECT_REPOS`), `rootProject.name = "fl0w"` (digit zero),
  `include(":core", ":app")`.
- Root `build.gradle.kts`: the three plugins with `apply false`
  (`com.android.application`, `org.jetbrains.kotlin.android`, `org.jetbrains.kotlin.jvm`).
- `gradle.properties`: `org.gradle.jvmargs=-Xmx3g -Dfile.encoding=UTF-8`, `android.useAndroidX=true`,
  `android.nonTransitiveRClass=true`, `kotlin.code.style=official`.
- `core/build.gradle.kts`: Kotlin JVM plugin; `testImplementation("junit:junit:4.13.2")`.
- `app/build.gradle.kts`: namespace and application id `tv.flow.game`, version 0.1.0 (code 1),
  `buildConfig = false`, `implementation(project(":core"))`,
  `testImplementation("junit:junit:4.13.2")`, and for instrumentation tests
  `androidTestImplementation("androidx.test.ext:junit:1.2.1")`,
  `androidTestImplementation("androidx.test:runner:1.6.2")`,
  `androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")` with
  `testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"`. Lint runs but never
  fails the build.
- `.gitignore`: Gradle build output, `.gradle/`, local properties, IDE files, `*.iml`.

## Part 2 — manifest and resources

- Manifest exactly as the Android TV "TV apps" guide requires: `LEANBACK_LAUNCHER` category and
  banner, `android.software.leanback`, `android.hardware.touchscreen` and
  `android.hardware.gamepad` all optional, one exported `MainActivity`, landscape, immersive,
  `singleTask`, `configChanges` covering orientation, size, keyboard, navigation, UI mode and
  density so the activity is never recreated mid-game, `resizeableActivity="true"`.
- `res/values/strings.xml`: every string and string array in §8 of the architecture, nothing
  else. The game has no menus, so there are no menu strings.
- `res/values/themes.xml` (rename the file if the guides prefer `styles.xml`):
  `Theme.Flow`, parent `android:Theme.DeviceDefault.NoActionBar.Fullscreen`, black window
  background.
- `res/values/ids.xml`: `game_view`.
- Launcher icon as an adaptive icon made of vector drawables: a row of soft pale-cyan circles
  (a creature) on a deep-blue background.
- TV banner, 320×180 px, `res/drawable-xhdpi/tv_banner.png`: generate it with a small Python 3
  script in `tools/` that uses only the standard library (`zlib`, `struct`) to write a PNG —
  the same water gradient and creature motif. The script stays in the repository so the image
  can be regenerated.

## Part 3 — input (`app/src/main/kotlin/tv/flow/game/input/`)

Keep this package free of Android classes so that it unit-tests on the JVM.

```kotlin
enum class Button { UP, DOWN, LEFT, RIGHT, OK, BACK }

object KeyMap {
    /** Android key code → button, or null when the key is not one of ours. */
    fun buttonFor(keyCode: Int): Button?
    /** Every key code the game claims. */
    val allKeyCodes: Set<Int>
}

class InputMapper {
    fun press(button: Button)
    fun release(button: Button)
    fun setStick(x: Float, y: Float)     // raw axes, −1..1
    fun setTrigger(value: Float)         // 0..1, 0 when released
    fun clear()                          // on pause, focus loss, device removal
    /** Writes aim, boost and latched presses into `input`; call it once per simulation step. */
    fun update(input: InputState)
}
```

- `KeyMap` holds the Android key codes as its own `const val`s with the values from the
  `KeyEvent` reference (confirm each number). Mapping per the table in §7. Diagonal codes count
  for both directions.
- `InputMapper` keeps held buttons in a `BooleanArray` and latches one-shot presses. `update`
  or-latches the presses into `input` and then forgets them, so exactly one simulation step
  sees each press. Aim: the stick when its length is beyond a radial dead-zone of 0.18
  (rescaled to 0..1), otherwise the held D-pad directions as a vector of length at most 1.
  Boost: an OK-type button held or the trigger above 0.5.
- Tests (`app/src/test/.../input/`): every key code in the §7 table maps to the right button
  and `KeyMap.DPAD_UP` etc. equal the documented numbers; a direction key also matches its
  diagonals; D-pad diagonals give equal components of length 1; stick dead-zone and rescale;
  stick overrides the D-pad; a press latches for one step only; `clear` releases everything.

## Part 4 — the view and the activity

`app/src/main/kotlin/tv/flow/game/save/Preferences.kt`:

```kotlin
class Preferences(context: Context) {
    fun load(): SaveData
    fun save(data: SaveData)
}
```

`app/src/main/kotlin/tv/flow/game/GameView.kt`, per §7:

- Constructor `(context: Context, attrs: AttributeSet? = null)`. In `init`: `id = R.id.game_view`,
  focusable, focus in touch mode, `FOCUS_BLOCK_DESCENDANTS`, background black.
- Fields: `val game: Game` (seed from `System.currentTimeMillis()`), `renderer`, `audio`,
  `input`, `mapper`, `prefs`. On construction apply the saved data and set the scene.
- `onDraw`: the fixed-step loop of §7 (clamp a frame to 0.1 s, at most six steps, drop leftover
  time after six), before each step `mapper.update(input)`; after the steps deliver events:
  `renderer.onEvents(events)`, `audio.onEvent(e)` for each; save on `GameStart` and
  `CampaignComplete`; `audio.setScene(game.depth, 6 for the credits, 15 for any other campaign,
  0 outside a campaign, game.state)` whenever depth or state changed; if `game.exitRequested`,
  tell the activity to finish through a callback and call `game.acknowledgeExit()`;
  `renderer.draw(canvas, game, width, height)`; `postInvalidateOnAnimation()`.
- Key and motion callbacks on the view (`onKeyDown`, `onKeyUp`, `onGenericMotionEvent`), using
  `KeyMap` and `InputMapper`. Ignore key repeats. Joystick axes per §7: choose the stick or hat
  with the largest deflection. Triggers from `AXIS_LTRIGGER`, `AXIS_RTRIGGER`, `AXIS_BRAKE` and
  `AXIS_GAS`, taking the maximum. The view consumes every key of the §7 table and never passes
  Back on.
- `onPause()`: stop stepping, `mapper.clear()`, `audio.pause()`, save. `onResume()`:
  `game.pause()` if the state is `PLAY` (the creature retires to the safe pause plane while the
  app was away), `audio.resume()`, `audio.start()`, restart drawing. Also restart drawing from
  `onWindowVisibilityChanged` when visible.
- `onDetachedFromWindow`: `audio.release()`, `renderer.release()`.

`app/src/main/kotlin/tv/flow/game/MainActivity.kt`:

- `onCreate`: the immersive full-screen theme per §7 (hide the system bars with
  `WindowInsetsController` on API 30+, the legacy flags below), `FLAG_KEEP_SCREEN_ON`,
  `setContentView(GameView(this))`.
- Forwards `onPause`/`onResume` to the view. `onBackPressed` delivers a Back press to the view
  if the focused view is not the game view, so Back always reaches the game.
- `onGenericMotionEvent` offers joystick events to the view first.

## Part 5 — instrumentation test and CI

`app/src/androidTest/kotlin/tv/flow/game/SmokeTest.kt` (JUnit 4 through `AndroidJUnit4`).

The way from launch to play is controls screen → logo screen → selection pool → play, and on
the last two the creature must eat. Steering there with the D-pad would be flaky, so the test
moves the food instead of the creature: on the main thread, in one `runOnMainSync` block per
action, it sets the food's `x` and `y` to 10 units in front of the player's mouth
(`(head.x, head.y − 10)` — the player faces up on both screens).

1. Launch `MainActivity` with `ActivityScenario`. Wait for the view; assert `CONTROLS`.
2. Press `KEYCODE_DPAD_CENTER`; poll until `LOGO`.
3. Put the logo plane's one food in front of the mouth; poll until `POOL`.
4. Poll until `player.dotsInTransit == 0` (a creature cannot bite while digesting; allow 2 s).
   Put the pool's `RED` food — the first food of `game.playerPlane.food` of that type — in
   front of the mouth; poll until `PLAY` (≤ 5 s; the level change takes 1.2 s).
5. Record the head's x; send `ACTION_DOWN` for `KEYCODE_DPAD_RIGHT`; poll on the main thread
   until `game.stateTime` has grown by at least 0.5 s (a fresh creature makes about 125 world
   units per second and the first 0.33 s is the turn from facing up, so expect about 40); send
   `ACTION_UP`; assert the head's x grew by more than 20 world units.
6. Press Back; assert `PAUSE`; save a screenshot; press Back; poll until `PLAY`.
7. A second test, keys only: launch, screenshot of the controls screen, OK → `LOGO`, Back sets
   `game.exitRequested` and the activity finishes.
8. A third test asserting `KeyMap.allKeyCodes` equals the real `KeyEvent` constants of the
   same names.

Screenshots through `UiDevice.takeScreenshot(File)` into the app's external files directory.
Write it as simply as you can; it is first compiled and run in CI.

`.github/workflows/ci.yml` per §9. Steps for both jobs: checkout, JDK 17 (`actions/setup-java`),
`gradle/actions/setup-gradle` providing Gradle 8.9, `gradle wrapper --gradle-version 8.9`,
then the Gradle tasks with `--no-daemon`; upload test reports always, the APK from
`app/build/outputs/apk/debug/`. The Android job adds `android-actions/setup-android` before
Gradle. Confirm the inputs of each action in its README.

`.github/workflows/tv-smoke.yml`: `workflow_dispatch` only; same setup; the
`reactivecircus/android-emulator-runner` action with an Android TV system image (look up which
API level and tag exist), `./gradlew :app:connectedDebugAndroidTest
-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true` (otherwise AGP uninstalls the
app afterwards, which deletes the screenshots with it), `adb pull` of the screenshots — check
that scoped storage allows it on that image, and if not pull through `adb exec-out run-as
tv.flow.game cat <path>` — and upload them. Mark this file as not yet validated in a comment at
its top.

## Steps

1. Look up and note down: the AGP/Gradle/Kotlin compatibility, the key code values, the TV
   manifest requirements, the action inputs, the TV emulator image name.
2. Build files; manifest and resources; the banner script and PNG.
3. `KeyMap`, `InputMapper` and tests.
4. `Preferences`, `GameView`, `MainActivity`.
5. `SmokeTest`, the two workflows.
6. Re-read every file once against the architecture and this plan.

## Return

Reply in at most 30 lines: files and line counts, the versions you settled on and why,
documentation URLs you confirmed, any deviation from the contract, and anything you could not
decide. Longer notes go to `$TMPDIR/flow-app-shell.md`; give the path.
