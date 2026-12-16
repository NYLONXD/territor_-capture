# Territory Conqueror: Architecture

A landscape territory-capture arcade game for Android on a fixed 60×60 grid. Solo, you play
against two rule-based AI opponents, fully offline. Online, up to four players share a room on a
small authoritative server that runs the same engine.

This document covers the architecture, the directory layout, the game-state design,
the core algorithms, online rooms (section 6) and the implementation milestones.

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
│  data: DataStore (settings, stats,   audio: SoundPool + AudioTrack   │
│        profile: coins + items)       feedback: Vibrator              │
└──────────────────────────────────────────────────────────────────────┘
```

Key decisions:

| Decision | Why |
| --- | --- |
| **`:core` module is pure Kotlin/JVM** with no `android.*` imports | All game rules, the capture algorithm and the AI run in plain JUnit tests on the JVM, which keeps them fast and deterministic. The online server runs the very same engine. |
| **One game thread** runs both simulation and rendering | The renderer always reads a consistent snapshot without locks: it draws between simulation steps on the same thread. Compose never touches the simulation. |
| **Fixed timestep (1/60 s)** with an accumulator, plus render interpolation | The same rules and speed on every device; it stays smooth on 90/120 Hz screens. |
| **SurfaceView + `lockHardwareCanvas`** | GPU-accelerated drawing that is isolated from Compose recomposition jank. |
| **Compose only for UI chrome** (HUD, joystick, menus) | Modern typography and transitions. The HUD is throttled to about 10 updates/s through a `StateFlow`. |
| **One immutable `GameTheme`** holds every colour | Compose reads it from `LocalGameTheme`; the renderer is handed its own copy when a match starts, so a theme change never reaches a running match and the renderer never reads Compose state. |
| **Coins and purchases change only inside `dataStore.edit`** | Each change reads and writes the profile in one step, one at a time, so a double tap on "Buy" can't spend the same coins twice. The rules (prices, rewards, levels) are pure functions with plain unit tests. |
| **`Steering` interface** for both the human and the AI | The AI only *chooses a direction*. Movement, collisions and capture rules are shared and enforced in one place. |
| **Primitive `IntArray` grid** | 3,600 cells, no per-cell objects. Breadth-first search (BFS) uses pre-allocated queues, so nothing is allocated per tick. |

---

## 2. Project directory structure

```
core/src/main/kotlin/com/territoryconqueror/core/   PURE KOTLIN: engine + protocol (unit-tested)
├── model/                       Grid, Player, Direction, GameConfig, GameEvent, MatchResult, PlayerIds
├── engine/                      World (tick pipeline), CaptureEngine (BFS), Steering,
│                                HumanSteering, MatchFactory, Reveal (animation timing)
├── ai/                          AiController (EXPLORE/CAPTURE/RETURN/ESCAPE/ATTACK),
│                                AiProfile (Easy/Medium), DistanceField (BFS maps)
├── input/                       DirectionInput, JoystickMath (normalise, dead zone, hysteresis)
├── layout/                      BoardLayout (shared by renderer + HUD)
└── net/                         Protocol, Wire (ByteWriter/ByteReader), Snapshot (encoder,
                                 frame, applier), RemoteInput, SeatSteering

server/src/main/kotlin/com/territoryconqueror/server/   Ktor online server
├── Main.kt                      Netty + WebSockets, /ws and /health
├── RoomManager.kt               Rooms by code, codes and tokens from SecureRandom
├── Room.kt                      One actor coroutine per room: seats, host, 60 Hz match loop
└── ClientConnection.kt          One WebSocket: validation, rate limit, ordered send queue

app/src/main/java/com/territoryconqueror/
├── TerritoryApplication.kt      Application: creates AppContainer
├── AppContainer.kt              Manual dependency injection (repositories, audio, haptics, online)
├── MainActivity.kt              Single activity: immersive landscape, key input, Compose host
│
├── game/                        Android runtime glue for a match
│   ├── GameLoop.kt              Vsync loop on a HandlerThread + Choreographer
│   ├── WorldDriver.kt           LocalDriver: fixed-timestep simulation (solo)
│   ├── NetworkDriver.kt         Shows the server's world from snapshots (online)
│   ├── GameSession.kt           Owns loop + renderer; starts solo or online matches
│   ├── GameSurfaceView.kt       SurfaceView that hands its Surface to the loop
│   ├── InputState.kt            Thread-safe joystick/keyboard direction
│   ├── HudState.kt              Immutable HUD snapshot built from the World
│   ├── FeedbackDispatcher.kt    GameEvent → sound + haptics (for the local player)
│   └── render/                  GameRenderer, PlayerPalette, ColorMath
│
├── online/                      OnlineRepository (OkHttp WebSocket, auto-reconnect),
│                                NetworkMatch, ServerAddress
├── audio/                       SoundSynth (procedural PCM), WavWriter, SoundEngine, MusicPlayer
├── feedback/                    Haptics
├── data/                        GameSettings + SettingsRepository, PlayerStats + StatsRepository,
│                                PlayerProfile + ProfileRepository (coins, items, levels), CoinRewards
├── store/                       StoreCatalog: what is for sale and the prices (themes so far)
├── theme/                       GameTheme (all colours, immutable) + GameThemes (the themes, lookup by id)
└── ui/                          Compose
    ├── AppRoot.kt               Screen state + animated transitions (also driven by the room)
    ├── theme/                   Colours, typography, theme
    ├── components/              Buttons, text input, logo mark, icons, backdrop, panels
    ├── home/                    HomeScreen + HomeViewModel
    ├── game/                    GameScreen, GameViewModel, Hud, Joystick, Pause/GameOver overlays
    ├── online/                  OnlineScreen (create/join), LobbyScreen, OnlineViewModel
    ├── settings/                SettingsScreen + SettingsViewModel, ThemePicker
    ├── store/                   StoreScreen + StoreViewModel
    ├── profile/                 ProfileScreen + ProfileViewModel
    └── instructions/            InstructionsScreen

core/src/test, server/src/test, app/src/test   JVM unit and integration tests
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
* `GameOverlay`: `None | Paused | GameOver(result, stats, reward)`.
* `GameSettings`, `PlayerStats` and `PlayerProfile` are persisted with DataStore and exposed as `StateFlow`.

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
4. Classic rule: a component that contains a cell owned by an opponent is preserved.
   A component without opponent territory is enclosed: all of its cells are captured.
   Capture-enemy rule (GameConfig.captureEnemyTerritory): measure every component first;
   the largest one (the open board; ties all kept) is preserved and every other component
   is captured, rival cells included.
5. An opponent whose exposed trail lies inside a captured region is eliminated
   ("enclosed"), and so is an opponent left with zero territory.
```
"Largest component" is what makes the capture-enemy rule well-defined: a loop always splits the
board into an outside (big) and inside (small) part, and the outside is never yours to take.
Components are separated by the player's own cells, so capturing one never changes another.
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
* Colours come from a `PlayerPalette` built from the match's `GameTheme` when the match starts
  (`GameLoop.setDriver`), so drawing only reads ready-made colour arrays.

---

## 5. Implementation milestones

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Project scaffold, Gradle (AGP 9.4, Kotlin 2.2, Compose BOM), this document | ✅ |
| 1 | Core engine: grid, movement, trails, capture BFS, collisions, match rules, plus unit tests | ✅ |
| 2 | AI (Easy/Medium), game loop, renderer, joystick, HUD, pause and game over, playable match | ✅ |
| 3 | Home, settings and instructions screens, DataStore stats and settings, audio, haptics | ✅ |
| 4 | Visual polish: capture ripple, glow trails, logo and app icon, transitions | ✅ (first pass) |
| 5 | Capture-enemy-territory rule; 2–4 players; online rooms (protocol, Ktor server, lobby UI) | ✅ |
| 6 | Themes (five), a store paid in coins earned by playing, player profile and levels | ✅ |
| 7 | Future: client-side prediction, more store items, more modes, localisation | ⏳ |

---

## 6. Online rooms

```
 phone A ──┐                  ┌───────────── server (Ktor) ─────────────┐
 phone B ──┼── WebSocket ────►│ ClientConnection ──► Room (actor)        │
 phone C ──┘  binary frames   │   validate, rate     │ seats, host        │
                              │   limit, ordered     │ World.step() 60 Hz │
              ◄── snapshots ──│   send queue    ◄────┘ SnapshotEncoder    │
                              └─────────────────────────────────────────┘
```

**Authoritative server, same engine.** The server runs `World` exactly as the phone does in solo
play. Human seats are steered by `HumanSteering(RemoteInput)`, bots by `AiController`. A phone only
sends its held direction when it changes (`Input`). `RemoteInput` latches a press, so a quick
flick that starts and ends between two ticks still turns the player. When a phone disconnects,
`SeatSteering` hands its player to a fresh bot until the phone rejoins with its token.

**Snapshots.** Every 2 ticks (30 Hz) the room encodes one delta that every in-sync member
receives byte for byte:
- the match clock and phase;
- every player's position, flags and stats, plus its trail as "keep the first *k* cells, append
  these";
- the cells whose owner changed, with their `changeTick`, so capture ripples animate identically;
- the events since the last snapshot (sounds, eliminations, the result).

A typical delta is well under 600 bytes. A member who joins mid-match, or whose send queue backs up
(more than ~2 s of snapshots waiting), gets one full snapshot instead and then follows the
deltas again. Control messages (room updates, match start, the final snapshot) are never dropped,
and one ordered queue per connection keeps them in order with the snapshots.

**On the phone.** `NetworkDriver` applies snapshots to a mirror `World` through `SnapshotApplier`,
so the regular renderer and HUD draw it unchanged. It shows the world about 5 ticks (≈80 ms)
behind the newest snapshot and interpolates positions between the last two snapshots. The delay
grows when snapshots arrive late and shrinks on a steady connection. After a long gap (the app
was in the background) it jumps to the present and drops the stale sounds. Nothing is predicted
locally, which keeps the client simple and always correct, at the cost of visible input latency.

**Protocol hygiene.** Every message has a type byte and is decoded with bounds checks. Anything
malformed is a `ProtocolException`, and the server closes that connection; the codec is fuzzed in
tests. Client frames are capped at 512 bytes and at 120 messages a second. Names are cleaned and
made unique within a room. Room codes use 31 unambiguous characters (no 0/O, 1/I/L), and codes
and rejoin tokens come from `SecureRandom`.

See `README.md` for how to build, run and test.
