# Territory Conqueror

A minimalist, fully offline territory-capture game for Android, written in Kotlin. Leave your
territory, draw a trail, close the loop, and everything you enclosed becomes yours. Watch out:
while you are outside, your trail is your weak spot.

- **Mode:** Classic Conquest. You play against two rule-based AI rivals on a 60 × 60 board for
  2, 3 (default) or 5 minutes.
- **Stack:** Kotlin, Jetpack Compose (UI), a custom `SurfaceView` renderer on its own game thread,
  MVVM with `StateFlow`, Preferences DataStore, and JUnit.
- **No engines and no network:** no Unity, Godot, Flutter or WebView, and no INTERNET permission.
  Every sound is synthesised in code.

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for the design, the algorithms and the milestones.

---

## Build and run

Requirements:

- **JDK 17.** The Gradle wrapper needs JDK 17–21. If `java -version` shows something newer, point
  `JAVA_HOME` at a JDK 17.
- **Android SDK** with platform 37 installed. `local.properties` points at it.

Run these from the project root in PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"

.\gradlew.bat assembleDebug          # -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat installDebug           # install on a connected device or running emulator
.\gradlew.bat testDebugUnitTest      # run the unit tests (68 tests, about 15 s)
```

You can also open the folder in Android Studio and press **Run**. The game needs Android 8.0
(API 26) or newer and runs in landscape.

## Controls

| Input | Action |
|---|---|
| Drag anywhere in the **left panel** | Floating joystick. Up, down, left and right only; your heading persists when you let go. |
| Arrow keys / WASD / D-pad | Steer (hardware keyboards, gamepads, emulator) |
| Pause button, **Back**, Esc, P, gamepad Start | Pause / resume |

## Rules (Classic Conquest)

- Each player starts with a small home territory. Outside your territory you leave a trail.
- **Capture:** re-enter your own territory to convert your trail and every region it encloses.
  Regions that contain a rival's territory are not taken. The board edge counts as a wall.
- **Trail cut:** touching a rival's trail eliminates that rival. Their land returns to neutral.
- **Head-on:** two heads entering the same cell. Whoever is standing on their own territory
  survives; otherwise both are out.
- **Own trail:** touching your own trail wipes it with no capture and no elimination. This is
  configurable through `SelfTrailRule`.
- **Enclosure:** a rival whose trail or head you enclose is eliminated.
- **End of match:** the highest share when time runs out wins. Eliminating both rivals is an early
  victory; being eliminated is a defeat.

## Project layout

```
app/src/main/java/com/territoryconqueror/
  core/        pure Kotlin, no Android imports, fully unit-tested
    model/       Grid, Player, Direction, GameConfig, GameEvent, MatchResult
    engine/      World (tick pipeline, collisions, match rules), CaptureEngine (flood fill),
                 HumanSteering, MatchFactory, Reveal
    ai/          AiController (EXPLORE/CAPTURE/RETURN/ESCAPE/ATTACK), AiProfile, DistanceField
    input/       JoystickMath, DirectionInput
    layout/      BoardLayout (shared by the renderer and the HUD)
  game/        GameLoop (fixed-step loop on its own thread), GameSurfaceView, GameSession,
               InputState, HudState, FeedbackDispatcher
    render/      GameRenderer, PlayerPalette, ColorMath
  audio/       SoundSynth (procedural sounds and music), SoundEngine (SoundPool),
               MusicPlayer (AudioTrack), WavWriter
  feedback/    Haptics
  data/        SettingsRepository, StatsRepository (DataStore), GameSettings, PlayerStats
  ui/          Compose: theme, components, home, game (HUD, joystick, overlays), settings,
               instructions, AppRoot
app/src/test/  68 JVM unit tests (capture, movement, trails, collisions, match rules, input,
               AI, layout, stats, audio)
```

## Tuning knobs

| What | Where |
|---|---|
| Board size, speeds, match length, countdown, turn window, self-trail rule, early victory | `core/model/GameConfig.kt` |
| AI behaviour per difficulty: loop sizes, caution, aggression | `core/ai/AiProfile.kt` |
| Colours and rival names | `game/render/PlayerPalette.kt` (UI colours follow automatically) |
| Animation timings: capture ripple, bursts, danger pulse | constants in `game/render/GameRenderer.kt` and `core/engine/Reveal.kt` |
| Sounds and music | `audio/SoundSynth.kt` (bump `CACHE_DIR` in `SoundEngine` after changing them) |
| Joystick dead zone and hysteresis | `core/input/JoystickMath.kt` |

## Testing

- **Unit tests** cover the game engine end to end: capture correctness (enclosures,
  preserved regions, board edges), movement and turning, trails, every collision case, match
  end conditions, input mapping, and AI behaviour. The AI tests include 10 full simulated AI-only
  matches that check invariants, stalls and self-collisions, plus checks that AI play is
  deterministic, that the AI escapes threats and that it attacks exposed trails. There are also
  tests for board layout, statistics, sound synthesis and the WAV cache.
- **Manual checklist on a device:** play a match on each difficulty; pause and resume via the
  button, Back and the home button; let the timer run out; get eliminated; eliminate both AIs;
  change every setting and check that it persists after restarting the app.

## Known limitations

These are reported honestly:

- **No audio focus handling.** Music pauses when the app is in the background but does not duck
  for other apps, such as a navigation prompt, while the game is open.
- **UI strings are literals in Compose** rather than `strings.xml`, so the app is not localised yet.
- **One game mode** (Classic Conquest) and one visual theme. Skins and more modes are not built.
- **Release signing is not configured.** `assembleRelease` produces an unsigned, minified APK.
- **No instrumented (on-device) UI tests.** Only the JVM unit tests are automated.
- **Process death mid-match** returns you to the home screen rather than restoring the match.
- On API 26–28, the cross-fade between screens can briefly show the `SurfaceView` hole at its edges.
