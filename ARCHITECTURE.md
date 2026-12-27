# Scribblands: Architecture

A landscape territory-capture arcade game for Android on a round page. Solo, you play
against two rule-based AI opponents, simulated on the phone (the game still asks for a connection, for
the account and its cloud save). Online, up to four players share a room on a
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
│  cloud: Firestore users/{uid}        auth: Firebase Auth (Google)    │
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
| **The phone's DataStore stays the save the game plays with; Firestore holds the account's copy** | Play never waits for the network. A sync merges the two three ways, against the copy both had at the last sync, inside a Firestore transaction: counts add what each side earned or spent, bests take the higher value, items are united. So two phones, or a guest who signs in, never lose progress. |
| **Character perks live in `:core`**, keyed by character id | The engine applies them (speed, turn rate, line width, trail reach and guard, home size, rim speed) the same way on the phone and on the server, which already knows every seat's character: no protocol change. The app only adds the coin bonus. |
| **`Steering` interface** for both the human and the AI | The AI only *chooses a heading*. Movement, collisions and capture rules are shared and enforced in one place. |
| **Free movement over a fine ownership grid** | Players move with fractional positions in any direction. Who owns what is kept on a 200×200 `IntArray` underneath, which makes captures simple, exact and cheap. Nobody sees those cells: `TerritoryOutline` draws smooth curves around them. |

---

## 2. Project directory structure

```
core/src/main/kotlin/com/genoma/territoryconqueror/core/   PURE KOTLIN: engine + protocol (unit-tested)
├── model/                       Grid, Player, Trail, Heading, Direction (keys), GameConfig,
│                                GameEvent, MatchResult, PlayerIds, Perk + CharacterPerks
├── engine/                      World (tick pipeline), CaptureEngine (BFS), Steering,
│                                HumanSteering, MatchFactory, Geometry
├── ai/                          AiController (EXPLORE/CAPTURE/RETURN/ESCAPE/ATTACK),
│                                AiProfile (Easy/Medium), HomeField (the way home)
├── geometry/                    TerritoryOutline (ownership → smooth curves)
├── input/                       HeadingInput, JoystickMath (dead zone), SwipeStick (swipe anywhere)
├── layout/                      ArenaCamera (follows the player)
└── net/                         Protocol, Wire (ByteWriter/ByteReader), Snapshot (encoder,
                                 frame, applier), RemoteInput, SeatSteering

server/src/main/kotlin/com/genoma/territoryconqueror/server/   Ktor online server
├── Main.kt                      Netty + WebSockets, /ws and /health
├── RoomManager.kt               Rooms by code, codes and tokens from SecureRandom
├── Room.kt                      One actor coroutine per room: seats, host, 60 Hz match loop
└── ClientConnection.kt          One WebSocket: validation, rate limit, ordered send queue

app/src/main/java/com/genoma/territoryconqueror/
├── TerritoryApplication.kt      Application: creates AppContainer
├── AppContainer.kt              Manual dependency injection (repositories, audio, haptics, online)
├── MainActivity.kt              Single activity: immersive landscape, key input, Compose host
│
├── game/                        Android runtime glue for a match
│   ├── GameLoop.kt              Vsync loop on a HandlerThread + Choreographer
│   ├── WorldDriver.kt           LocalDriver: fixed-timestep simulation (solo), FixedSteps
│   ├── NetworkDriver.kt         Shows the server's world from snapshots (online)
│   ├── GameSession.kt           Owns loop + renderer; starts solo or online matches
│   ├── GameSurfaceView.kt       SurfaceView that hands its Surface to the loop
│   ├── DemoMatch.kt             Four bots playing behind the menus
│   ├── InputState.kt            Thread-safe joystick/keyboard heading
│   ├── HudState.kt              Immutable HUD snapshot built from the World
│   ├── KnockoutNotice.kt        GameEvent → "You got Ember!" or "You're out!"
│   ├── LastSeconds.kt           When the clock ticks at the end of a match
│   ├── FeedbackDispatcher.kt    GameEvent → sound + haptics (for the local player)
│   ├── FrameMeter.kt            Debug builds: logs frame rate and frame times
│   └── render/                  GameRenderer (camera, trails, heads, mini-map),
│                                LandPainter (page + land), LandPattern (what is printed on it),
│                                MapPainter, MapArt, MapScenes (ground, decorations, border), HeadPainter (characters, shadow, crown; how
│                                they feel is in Moods), KnockoutPainter (players bursting into
│                                paint, with TrailMemory for their line), Impact (screen shake, slow
│                                motion), Danger (the warning on your line), Particles (fixed pools: confetti, drops, pieces),
│                                PlayerPalette, ColorMath
├── effects/                     EffectsConfig: every size and timing of the match effects
├── tutorial/                    TutorialMatch: the first match's six steps, a WorldDriver on a
│                                PracticeArena (a small real World whose rival follows a script,
│                                placed by RivalPlanner). It never reports a finished match, so
│                                nothing is recorded. GuidePlanner decides what the arrows point
│                                at; the renderer's GuidePainter draws them on the page.
│                                TutorialConfig: timings, looks and the reward
│
├── online/                      OnlineRepository (OkHttp WebSocket, auto-reconnect),
│                                NetworkMatch, ServerAddress, InternetMonitor (is the phone online?)
├── audio/                       SoundSynth (procedural PCM), WavWriter, SoundEngine, MusicPlayer
├── feedback/                    Haptics
├── auth/                        AccountRepository: Google sign-in (Credential Manager + Firebase Auth),
│                                PlayerId ("K7QM-2XPA", from the uid; saved for a later player search)
├── cloud/                       CloudSave: the signed-in player's Firestore document, users/{uid},
│                                and the sync of their save; SaveGame, SaveMerge (three-way merge),
│                                SaveCodec (the Firestore format). Rules: firestore.rules at the root
├── data/                        GameSettings + SettingsRepository, PlayerStats + StatsRepository,
│                                PlayerProfile + ProfileRepository (coins, items, levels), CoinRewards,
│                                DailyReward and Missions (both pure functions of the day),
│                                TutorialRecord (who still needs the tutorial; its coins, once)
├── character/                   CharacterArt (reads the SVG files in assets/characters),
│                                CharacterSprite (draws one in any player's colours),
│                                CharacterLibrary, GameCharacters (the list)
├── store/                       StoreCatalog: what is for sale, prices and rarity
├── theme/                       GameTheme (all colours, immutable) + GameThemes (the themes, lookup by id)
└── ui/                          Compose
    ├── AppRoot.kt               Screen state + animated transitions (also driven by the room)
    ├── theme/                   Colours, typography, theme
    ├── components/              Buttons, Playful (squash, popups popping up), text input, app logo, icons, panels, CharacterImage,
    │                            LiveBackdrop (the match behind the menus), BusyOverlay (the small
    │                            loading badge whose logo mark closes its loop while the app waits),
    │                            Skeleton (shimmering placeholders while the account's save or a room
    │                            is on its way over a slow connection)
    ├── home/                    HomeScreen + HomeViewModel, HomeHill (the curved bottom),
    │                            DailyCards (gift and missions)
    ├── game/                    GameScreen, GameViewModel, Hud, Joystick, SwipeArea, ControlStylePicker,
    │                            TutorialLayer (replaces the HUD in the tutorial: one line of text that
    │                            TextSpot places, GhostHand, Skip, the last card), Pause/GameOver overlays
    ├── online/                  OnlineScreen (create/join), LobbyScreen, OnlineViewModel
    ├── settings/                SettingsScreen + SettingsViewModel, ThemePicker
    ├── store/                   StoreScreen (a tab per category; cards that turn over; rarity frames)
    │                            + StoreViewModel
    ├── profile/                 ProfileScreen (one player card; name and account in small popups)
    │                            + ProfileViewModel
    └── instructions/            InstructionsScreen

core/src/test, server/src/test, app/src/test   JVM unit and integration tests
```

---

## 3. Game-state design

### Grid (`core/model/Grid.kt`)
The page is a circle 200 cells across. `owner: IntArray` (`index = y * size + x`) holds a player id,
`-1` for neutral ground, or `-2` for the corners beyond the circle, which nobody can own or enter.

`Grid` keeps per-player owned-cell counts up to date in `setOwner`, so territory percentages cost
O(1); 100% means every cell inside the circle. A `version` counter tells the renderer when land
changed hands.

### Player (`core/model/Player.kt`)
* Position: `x, y` in cells, with fractions, and `heading` in radians (0 = right, clockwise).
  Players never stand still. `prevX/prevY/prevHeading` are the values at the start of the tick,
  used for render interpolation.
* `trail: Trail`: the line drawn since leaving home, a point every cell. Points are stored in steps
  of 1/256 cell, the network's precision, so a phone's copy is exactly the server's.
* Match statistics: captured cells, peak cells, eliminations, eliminated by or at.

### World (`core/engine/World.kt`)
* `phase`: `COUNTDOWN → PLAYING → FINISHED`.
* `tick`, `remainingTicks`, `countdownTicksLeft`.
* An event queue (`GameEvent`) drained once per frame by the game loop for audio, haptics and game over.
* `result: MatchResult` once finished.

### UI state
* `HudState`: phase, countdown, seconds remaining, a per-player percentage, and whether they are still alive.
* `GameOverlay`: `None | Paused | GameOver(result, stats, reward)`.
* `GameSettings`, `PlayerStats` and `PlayerProfile` are persisted with DataStore and exposed as `StateFlow`.

---

## 4. Core algorithms

### 4.1 Tick pipeline (deterministic, players processed in id order)
```
step():
  1. Steering + movement: each living player asks its Steering for a heading, turns
     towards it (at most 9 rad/s) and moves `speed / 60` cells.
  2. Collisions, resolved simultaneously against the trails as they were BEFORE this tick:
       within 2 cells of an opponent's trail  → that opponent is eliminated
       crossed your own trail                 → capture attempt invalidated
                                                (or elimination, by rule)
       two players within 4 cells             → whoever is not standing in their
                                                own territory is eliminated
     All eliminations are applied together, so mutual trail cuts eliminate both players.
     An eliminated player's land goes to whoever eliminated them, if that player survives the
     tick; otherwise it becomes neutral.
     A step is always shorter than a cell, so nobody can jump over a trail.
  3. Trails + captures for survivors:
       in own territory with a trail → close the trail (CaptureEngine)
       outside own territory         → extend the trail
  4. Match end: human eliminated → defeat; both AIs eliminated → early victory;
     timer at zero → the highest territory wins (a tie is a draw).
```

### 4.2 Movement and turning
* The heading follows the joystick at a limited turn rate, so a turn is a tight curve (about 3 cells
  in radius at full speed) and turning around draws a small U instead of reversing on the spot.
* A flick that is released early is still finished: `HumanSteering` keeps it for 0.4 s.
* At the edge of the page a player who heads outwards glides along the rim.
* Only *crossing* your own trail counts, not running beside it, and the first steps from home are
  forgiven, so a loop may come back in over the spot where it went out.

### 4.3 Territory capture (`CaptureEngine.closeTrail`), O(cells)
```
1. Every cell within 1.6 cells of the line becomes the player's territory.
2. Flood-fill (BFS, 4-connected, pre-allocated IntArray queue) the regions that are left. The
   player's own land and the edge of the page separate them.
3. The largest region is the open page and stays as it is (ties: all kept). Every other region
   was enclosed: all of its cells are captured.
4. An opponent whose trail lies inside a captured region is eliminated ("enclosed"), and so is
   an opponent left with (almost) no territory. Either way all their land goes to the capturer.
```
"Largest region" is what makes this well-defined: a loop always splits the page into an outside
(big) and an inside (small) part, and the outside is never yours to take.

With `GameConfig.captureEnemyTerritory` (the default) rival land is taken like any other. Without it
rival land is left alone: the line claims neutral ground only, rival land separates regions too, and
only neutral pockets along the line are considered.

Visited flags use a *stamp* counter, so there is no clearing between runs and no allocation.

### 4.4 Rule-based AI (`AiController`)
Decisions are made ten times a second. The AI only returns a heading.

| State | Behaviour |
| --- | --- |
| **EXPLORE** | Inside its own territory. It wanders briefly (randomised, so the AI doesn't repeat itself), then plans a sortie. If every border is far, it walks towards the nearest one. |
| **CAPTURE** | Follows a planned rounded loop through four waypoints: out, over the top, and back beside the way out. Candidate loops in 12 directions × 2 sides are scored by the value of the land inside divided by the trail length, penalised near enemies, with a random factor. |
| **RETURN** | Follows the *home field*: BFS distances to its own territory on coarse 4-cell squares, never through its own trail. |
| **ESCAPE** | Triggered when `enemy distance to my trail (speed-scaled) ≤ my distance home + margin`. Goes straight home. |
| **ATTACK** | Chases a nearby exposed enemy trail (Medium is aggressive, Easy rarely attacks). |

Before it turns, the AI looks 9 cells ahead: if that would cross its own trail, it bears off by the
smallest angle that does not.

### 4.5 Rendering (`GameRenderer`)
* **Land** (`LandPainter`): `TerritoryOutline` softens the ownership grid with a small blur, traces the
  outline with marching squares, smooths it and hands it over as curves. This runs only when land
  changes hands, and only for the players involved. Shapes are drawn over a soft shadow and a darker
  copy slightly lower, which makes land look like thick paper. Each player's fill carries a soft
  pattern (`LandPattern`), painted once per match, so it costs nothing extra to draw.
* **Maps** (`MapPainter`, `MapScenes`): ground, decorations and a border line round the page. The classic
  page is the theme's own colour with paper grain and pencil doodles, tinted for light and dark themes.
  Decorations lie under land; paint, leaves and butterflies pass under every trail, so none is hidden.
* A change **spreads like ink**: inside a growing circle around the closing point the new shapes are
  drawn, outside it the old ones.
* **Camera** (`ArenaCamera`): glides after the local player and zooms out a little as their land grows.
  The renderer eases what it aims at too (looking ahead, zoom), so turns and big captures stay smooth.
  Before and after the match, and while watching, it shows the whole page.
* **Trails** are one smooth curve through the trail's points, ending at the *interpolated* head.
  Characters, names and a danger pulse on your trail (`Danger`: a heartbeat, also heard) are drawn on top, then the mini-map at the top
  centre of the screen.
* **Moods** (`Moods`, drawn by `HeadPainter`) are read off the world each frame: how fast someone turns
  (lean), a capture (smiling eyes), a rival near their line (wide eyes and sweat), the most land (crown).
  Faces need the `eyes` group; characters drawn from above hop and shiver instead. Only the picture
  is larger and moves: the engine's hit distances know nothing of it.
* **Knockouts** (`KnockoutPainter`) are noticed by watching the world, so solo and online look the same.
  The engine wipes a line the moment its owner is out, so `TrailMemory` keeps a copy to break into
  pieces. When you are out, effects run on a slower clock (`effectNow`) for a second and the camera
  moves in. The match itself never slows down, so online play stays in step.
* **Characters** are SVG files parsed once into paths. Three marker blues in a file are swapped for the
  player's own shades, and the groups `eyes` and `pupils` move towards the heading; characters drawn
  from above (`data-turns`) rotate instead. All `Paint` and `Path` objects are reused, so nothing is allocated per frame.
* **Menus** reuse all of this: `LiveBackdrop` draws a `DemoMatch` (the real engine with four bots) through
  `GameRenderer.renderScenery`. The match is prepared while the loading screen shows and only runs
  while a menu with the backdrop is visible.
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
| 7 | Round page, free steering, smooth territory, follow camera and mini-map (protocol version 2) | ✅ |
| 8 | Characters drawn as SVG files, sold in the store and shown to friends online | ✅ |
| 9 | Living home screen: a bot match as backdrop, your character as the star | ✅ |
| 10 | Home screen with a curved bottom bar; daily reward and daily missions | ✅ |
| 11 | Future: client-side prediction, more store items, more modes, localisation | ⏳ |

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
sends the heading of its joystick when it changes, at most 30 times a second (`Input`, one byte). `RemoteInput` latches a press, so a quick
flick that starts and ends between two ticks still turns the player. When a phone disconnects,
`SeatSteering` hands its player to a fresh bot until the phone rejoins with its token.

**Snapshots.** Every 2 ticks (30 Hz) the room encodes one delta that every in-sync member
receives byte for byte:
- the match clock and phase;
- every player's position, flags and stats, plus its trail as "keep the first *k* points, append
  these";
- the land whose owner changed, as runs of neighbouring cells (a big capture is a few runs per row);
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
