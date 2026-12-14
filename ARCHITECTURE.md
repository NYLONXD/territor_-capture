# Territory Conqueror: Architecture

A landscape, offline, single-player territory-capture arcade game for Android.
You play against two rule-based AI opponents on a fixed 60×60 grid.

This document covers the architecture, the directory layout, the game-state design,
the core algorithms and the implementation milestones.

---

## 1. Architecture overview

```
┌──────────────────────────── Android app ────────────────────────────┐
│                                                                      │
│  Jetpack Compose UI (MVVM)            Game runtime (own thread)      │
│  ─────────────────────────            ─────────────────────────      │
│  HomeScreen / Settings / Help         GameLoop (HandlerThread +      │
│  GameScreen ── HUD, joystick,           Choreographer, fixed 1/60 s  │
│     pause, game-over overlays           step, interpolated render)   │
│        │   ▲                               │        │                │
│        │   │ StateFlow<HudState>           │        ▼                │
│        ▼   │ StateFlow<GameOverlay>        │   GameRenderer          │
│  GameViewModel ◄── events / HUD ───────────┘   (SurfaceView canvas)  │
│        │                                   │                         │
│        │ joystick → InputState (volatile)  ▼                         │
│        │                          ┌─────────────────────────────┐    │
│        │                          │ core (pure Kotlin, JVM-test)│    │
│        │                          │  World: movement → collision│    │
│        │                          │  → trails → CaptureEngine   │    │
│        │                          │  Steering: Human / AI       │    │
│        │                          └─────────────────────────────┘    │
│        ▼                                                             │
│  data: DataStore (settings, stats)   audio: SoundPool + AudioTrack   │
│                                      feedback: Vibrator              │
└──────────────────────────────────────────────────────────────────────┘
```

Key decisions:

| Decision | Why |
| --- | --- |
| **`core` package is pure Kotlin** with no `android.*` imports | All game rules, the capture algorithm and the AI run in plain JUnit tests on the JVM, which keeps them fast and deterministic. |
| **One game thread** runs both simulation and rendering | The renderer always reads a consistent snapshot without locks: it draws between simulation steps on the same thread. Compose never touches the simulation. |
| **Fixed timestep (1/60 s)** with an accumulator, plus render interpolation | The same rules and speed on every device; it stays smooth on 90/120 Hz screens. |
| **SurfaceView + `lockHardwareCanvas`** | GPU-accelerated drawing that is isolated from Compose recomposition jank. |
| **Compose only for UI chrome** (HUD, joystick, menus) | Modern typography and transitions. The HUD is throttled to about 10 updates/s through a `StateFlow`. |
| **`Steering` interface** for both the human and the AI | The AI only *chooses a direction*. Movement, collisions and capture rules are shared and enforced in one place. |
| **Primitive `IntArray` grid** | 3,600 cells, no per-cell objects. Breadth-first search (BFS) uses pre-allocated queues, so nothing is allocated per tick. |

---

## 2. Project directory structure

```
app/src/main/java/com/territoryconqueror/
├── TerritoryApplication.kt      Application: creates AppContainer
├── AppContainer.kt              Manual dependency injection (repositories, audio, haptics)
├── MainActivity.kt              Single activity: immersive landscape, key input, Compose host
│
├── core/                        PURE KOTLIN: the game engine (unit-tested)
│   ├── model/                   Grid, Player, Direction, GameConfig, GameEvent, MatchResult, PlayerIds
│   ├── engine/                  World (tick pipeline), CaptureEngine (BFS), Steering,
│   │                            HumanSteering, MatchFactory, Reveal (animation timing)
│   ├── ai/                      AiController (EXPLORE/CAPTURE/RETURN/ESCAPE/ATTACK),
│   │                            AiProfile (Easy/Medium), DistanceField (BFS maps)
│   ├── input/                   DirectionInput, JoystickMath (normalise, dead zone, hysteresis)
│   └── layout/                  BoardLayout (shared by renderer + HUD)
│
├── game/                        Android runtime glue for a match
│   ├── GameLoop.kt              Fixed-timestep loop on a HandlerThread + Choreographer
│   ├── GameSession.kt           Owns loop + renderer; starts and restarts matches
│   ├── GameSurfaceView.kt       SurfaceView that hands its Surface to the loop
│   ├── InputState.kt            Thread-safe joystick/keyboard direction
│   ├── HudState.kt              Immutable HUD snapshot built from the World
│   ├── FeedbackDispatcher.kt    GameEvent → sound + haptics
│   └── render/                  GameRenderer, PlayerPalette, ColorMath
│
├── audio/                       SoundSynth (procedural PCM), WavWriter, SoundEngine, MusicPlayer
├── feedback/                    Haptics
├── data/                        GameSettings + SettingsRepository, PlayerStats + StatsRepository
└── ui/                          Compose
    ├── AppRoot.kt               Screen state + animated transitions
    ├── theme/                   Colours, typography, theme
    ├── components/              Buttons, logo mark, icons, backdrop, panels
    ├── home/                    HomeScreen + HomeViewModel
    ├── game/                    GameScreen, GameViewModel, Hud, Joystick, Pause/GameOver overlays
    ├── settings/                SettingsScreen + SettingsViewModel
    └── instructions/            InstructionsScreen

app/src/test/java/com/territoryconqueror/   JVM unit tests (engine, AI, stats, layout, audio)
```

---

## 3. Game-state design

### Grid (`core/model/Grid.kt`)
Parallel primitive arrays indexed by `index = y * width + x`:

| Array | Meaning |
| --- | --- |
| `owner: IntArray` | `-1` neutral, `0` human, `1` AI one, `2` AI two |
| `trail: IntArray` | `-1` none, otherwise the id of the player whose exposed trail covers the cell |
| `previousOwner: IntArray` | Owner before the last change (animation only) |
| `changeTick: IntArray` | Tick at which the last ownership change becomes visible (drives the capture ripple) |

`Grid` keeps per-player owned-cell counts up to date in `setOwner`, so territory percentages cost O(1).
A `version` counter tells the renderer when cached pixels are stale.

### Player (`core/model/Player.kt`)
* Position: `x, y` is the logical cell (the last cell centre reached). `direction` and `progress`
  (how far towards the next cell, between 0 and 1) give the continuous position:
  `renderX = x + dx * progress`.
* `prevRenderX/Y` is the position at the start of the tick, used for render interpolation.
* Trail: `trail: IntArray` (ordered cell indices) + `trailLength`, plus `trailAnchor`
  (the home cell it left from, so the glowing line starts at the territory edge).
* Match statistics: captured cells, peak cells, eliminations, eliminated by or at.

### World (`core/engine/World.kt`)
* `phase`: `COUNTDOWN → PLAYING → FINISHED`.
* `tick`, `remainingTicks`, `countdownTicksLeft`.
* An event queue (`GameEvent`) drained once per frame by the game loop for audio, haptics and game over.
* `result: MatchResult` once finished.

### UI state
* `HudState`: phase, countdown, seconds remaining, a per-player percentage, cells, and whether they are still alive.
* `GameOverlay`: `None | Paused | GameOver(result, stats)`.
* `GameSettings` and `PlayerStats` are persisted with DataStore and exposed as `StateFlow`.

---

## 4. Core algorithms

### 4.1 Tick pipeline (deterministic, players processed in id order)
```
step():
  1. Steering + movement: each living player asks its Steering for a direction,
     turns if legal, then advances `speed / 60` cells. Crossing progress ≥ 1 enters
     the next cell. Speed < 1 cell per tick is enforced, so no cell is ever skipped
     (each entry is processed, which works as a swept collision check).
  2. Collisions, resolved simultaneously against the trails as they were BEFORE this tick:
       entered a cell holding an opponent's trail → that opponent is eliminated
       entered a cell holding your own trail        → capture attempt invalidated
                                                      (or elimination, by rule)
       two players entered the same cell this tick  → whoever is not standing in their
                                                      own territory is eliminated
     All eliminations are applied together, so mutual trail cuts eliminate both players.
  3. Trails + captures for survivors:
       in own territory with a trail → close the trail (CaptureEngine)
       outside own territory         → append the cell to the trail
  4. Match end: human eliminated → defeat; both AIs eliminated → early victory;
     timer at zero → the highest territory wins (a tie is a draw).
```

### 4.2 Movement and turning
* A turn is accepted when the target cell is in bounds and the player is within the
  *turn window* (`progress ≤ 0.3`) of the current cell centre. The player then snaps back
  to the centre, so the drift is at most 0.3 of a cell and the turn feels immediate.
  Otherwise the input is buffered by `HumanSteering` and applied at the next cell.
* Reversing 180° is only allowed with no active trail, because it would immediately hit your own trail.
* A player that faces the board edge stops at the edge cell until it is steered away.

### 4.3 Territory capture (`CaptureEngine.closeTrail`), O(cells)
```
1. Convert every trail cell to the player's territory.
2. Barrier := all cells owned by the player (now including the old trail).
3. Flood-fill (BFS, 4-connected, pre-allocated IntArray queue) every connected
   component of non-barrier cells. The board edge also bounds components.
4. A component that contains a cell owned by an opponent is preserved.
   A component without opponent territory is enclosed: all of its cells are captured.
5. An opponent whose exposed trail lies inside a captured region is eliminated
   ("enclosed"), and so is an opponent left with zero territory.
```
Visited flags use a *stamp* counter, so there is no clearing between runs and no allocation.
Every captured cell gets a `changeTick` delayed by its Manhattan distance from the
closing point. The renderer turns this into a ripple that spreads out from where you closed the loop.

### 4.4 Rule-based AI (`AiController`)
Decisions are made once per cell. The AI only returns a direction.

| State | Behaviour |
| --- | --- |
| **EXPLORE** | Inside its own territory. It wanders briefly (randomised, so the AI doesn't repeat itself), then plans a sortie. If its territory border is far, it walks towards the nearest border using a BFS *frontier field*. |
| **CAPTURE** | Follows a planned rectangular loop: exit, go out *depth* cells, turn, go *width* cells. Candidate rectangles in 4 directions × 2 sides are scored by `(neutral + 0.6·enemy cells) / trail length`, are penalised near enemy heads, and get a random factor. |
| **RETURN** | Descends a BFS *home field*: the distance to its own territory, which never passes through its own trail. |
| **ESCAPE** | Triggered when `enemy distance to my trail (speed-scaled) ≤ my distance home + margin`. Goes straight home. |
| **ATTACK** | Chases a nearby exposed enemy trail (Medium is aggressive, Easy rarely attacks). |

Safety filters on every move: the AI stays in bounds, never steps on its own trail, never reverses
while it has a trail, never enters a pocket from which home is unreachable, and avoids head-on cells.

### 4.5 Rendering (`GameRenderer`)
* The territory is a **60×60 bitmap (1 px = 1 cell)** drawn scaled with nearest-neighbour
  filtering. It is updated with a single `setPixels` call only when the grid version changes or
  an animation is running.
* The rounded-tile look comes from a **static mask bitmap**: board-sized, opaque gaps with
  anti-aliased rounded holes. It is built once per surface size and drawn over the colour bitmap.
* Trails are polylines through cell centres, ending at the *interpolated* head. They are drawn
  twice: a wide translucent stroke for the glow, then a bright core.
* Heads, elimination bursts and a danger pulse on your trail are drawn on top.
  All `Paint`, `Path` and `Rect` objects are pre-allocated, so nothing is allocated per frame.

---

## 5. Implementation milestones

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Project scaffold, Gradle (AGP 9.4, Kotlin 2.2, Compose BOM), this document | ✅ |
| 1 | Core engine: grid, movement, trails, capture BFS, collisions, match rules, plus unit tests | ✅ |
| 2 | AI (Easy/Medium), game loop, renderer, joystick, HUD, pause and game over, playable match | ✅ |
| 3 | Home, settings and instructions screens, DataStore stats and settings, audio, haptics | ✅ |
| 4 | Visual polish: capture ripple, glow trails, logo and app icon, transitions | ✅ (first pass) |
| 5 | Future: unlockable skins, more modes, tuning from play-testing, localisation | ⏳ |

See `README.md` for how to build, run and test.
