# Scribblands

A territory-capture game for Android, written in Kotlin. Leave your territory, draw a
trail, close the loop, and everything you enclosed becomes yours. Watch out: while you are
outside, your trail is your weak spot.

- **Solo:** steer freely over a round page against two rule-based AI rivals for 2, 3 (default)
  or 5 minutes.
- **Needs the internet, not an account:** play as a guest or sign in with Google to keep your
  progress in your account. While the phone is offline, the game asks for a connection and carries
  on by itself once it is back (a match already running is left to finish).
- **Online rooms:** up to four players on one board. One player creates a room and shares its
  5-character code; friends join with the code. The host can fill empty seats with bots.
- **Capture enemy territory** (on by default, solo and online): your loops take rival land too. Switch
  it off and everyone's land is safe.
- **Characters:** twelve of them, from a cat to a UFO, drawn as plain SVG files in
  `app/src/main/assets/characters`. Yours takes on your colour, looks where you steer, and is what
  friends see online. Three are free; the others cost coins and each has a small perk (see below).
- **Learn by playing:** the first tap on Start opens a short tutorial: move, draw, capture, knock out a
  rival, get home safely. You can't lose it, Skip is always there, and it can be played again from
  How to Play. Finishing it pays 50 coins, once.
- **A living menu:** behind the home screen bots play a real match, with your character up front.
- **Reasons to come back:** a daily gift that grows over seven days in a row, and three daily
  missions (solo and online matches count). Both pay coins.
- **Themes, store and profile:** five looks (Paper, the default, plus Midnight, Candy, Neon and
  Forest). Every match earns coins, which buy characters and themes in the store. The profile is
  one player card: your character, player ID (when signed in), name, wins, best, and level with its
  XP. Coins are in-game only (no real money), saved on the phone and, once you sign in with Google,
  in your account.
- **Stack:** Kotlin, Jetpack Compose (UI), a custom `SurfaceView` renderer on its own game thread,
  MVVM with `StateFlow`, Preferences DataStore, OkHttp WebSockets, a Ktor server, Firebase
  (Google sign-in and Cloud Firestore, both optional), and JUnit.
- **No game engines:** no Unity, Godot, Flutter or WebView. Every sound is synthesised in code.

See [`ARCHITECTURE.md`](ARCHITECTURE.md) for the design, the algorithms and the online protocol.

---

## Build and run

Requirements:

- **JDK 17.** The Gradle wrapper needs JDK 17–21. If `java -version` shows something newer, point
  `JAVA_HOME` at a JDK 17.
- **Android SDK** with platform 37 installed. `local.properties` points at it.

Run these from the project root in PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"

.\gradlew.bat assembleDebug                      # -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat installDebug                       # install on a connected device or running emulator
.\gradlew.bat :core:test :server:test :app:testDebugUnitTest   # all unit tests (300)
.\gradlew.bat :server:run                        # run the online server locally on port 8080
```

You can also open the folder in Android Studio and press **Run**. The game needs Android 8.0
(API 26) or newer and runs in landscape.

## Google sign-in and Firestore (Firebase)

Signing in with Google and the player's document in Cloud Firestore both need a Firebase project.
They are optional: without `app/google-services.json` the app builds and plays the same, with
sign-in hidden.

To set them up for your own Firebase project, in the [Firebase console](https://console.firebase.google.com):

1. Add an Android app with the package name `com.genoma.territoryconqueror` and the SHA-1
   fingerprint of every key that signs the app. For builds from Google Play, that is the app signing
   key shown in the Play Console.
2. **Authentication > Sign-in method:** enable **Google**.
3. **Firestore Database > Create database:** pick a location near your players (it can't be changed
   later) and start in **production mode**.
4. **Firestore Database > Rules:** paste [`firestore.rules`](firestore.rules) and press **Publish**.
   Do this again whenever that file changes.
5. **Project settings > Your apps:** download `google-services.json` into `app/`. It stays out of
   git.

While a player is signed in, the app keeps one document for them in Firestore, `users/{uid}`
(their Firebase user id). The rules let each player read and write only their own document.

- **Who they are:** name, email, when they joined and when they last opened the game.
- **Cloud save** (`save`): coins, coins earned (the level), bought characters and themes, the daily
  gift streak, today's missions, the solo record, and the chosen character, theme and name. Sound,
  volume and difficulty stay with each phone.

The phone keeps playing from its own copy. A sync merges it with the account's copy in a Firestore
transaction, at sign-in, at app start and a moment after anything changes (a match, a purchase).
The merge loses nothing either side did: coins and counts add up what each side earned or spent,
bests take the higher value, items bought anywhere are kept (`app/.../cloud/SaveGame.kt`). Signing
in as a guest with progress adds that progress to the account. Signing out saves one last time,
then the phone becomes a fresh guest; the progress comes back at the next sign-in.

## Playing online

1. Someone runs the server (see below). Debug builds of the app connect to
   `ws://10.0.2.2:8080/ws` by default, which is your computer as seen from the Android emulator.
2. In the app: **Play online with friends** → enter a name → **Create room**.
3. Tap **Invite** to share the code (or read it out). Friends open **Play online**, type the code
   and tap **Join room**.
4. The host chooses the settings: bots on or off (and how strong), match length, and whether
   loops capture enemy territory. Then the host taps **Start match**.
5. After the match everyone returns to the room, and the host can start the next one.

If a phone loses its connection mid-match, a bot steers for that player while the app reconnects
by itself. The seat is kept for 90 seconds, and a host keeps the host role for 15 seconds, so a
short network drop does not hand the room to someone else.

### Pointing the app at your server

Players can type any server address under **Play online → Server → Change**. To build the app with
your server as the default, add this line to `local.properties` (or `gradle.properties`):

```properties
tc.serverUrl=wss://your-server.example.com/ws
```

The address the player types is cleaned up: `game.example.com` becomes `wss://game.example.com/ws`,
and `192.168.1.20:8080` becomes `ws://192.168.1.20:8080/ws`.

**Release builds only connect over TLS (`wss://`).** Debug builds also allow plain `ws://`.
To allow a plain server in release builds (a home server by IP address, for example), edit
`app/src/main/res/xml/network_security_config.xml`.

## Hosting the server

The server is a small Kotlin program (`server/`). It runs the same game engine as the app,
authoritatively, and talks to phones over WebSockets. It needs about 100 MB of memory and very
little CPU: a room steps 60 times a second and sends about 30 small snapshots a second to each
player.

| Setting | Meaning |
|---|---|
| `PORT` environment variable | Port to listen on (default 8080). Most hosting platforms set it for you. |
| `MAX_ROOMS` environment variable | Rooms allowed at once (default 500). |
| `GET /health` | Returns `ok`, for uptime checks. |
| `/ws` | The game WebSocket. |

**With Docker** (from the project root; the Android module is skipped, so no Android SDK is needed):

```bash
docker build -f server/Dockerfile -t territory-server .
docker run -p 8080:8080 territory-server
```

Any host that runs a Docker image works, for example Fly.io, Render, Railway or a VPS. Put it
behind HTTPS (most platforms do this for you) and give the app the `wss://…/ws` address.

**Without Docker:**

```bash
./gradlew -PserverOnly=true :server:installDist
PORT=8080 server/build/install/server/bin/server
```

## Controls

| Input | Action |
|---|---|
| **Joystick** (default): drag anywhere in the **left half**, or the right half with "Right thumb" in Settings or the pause menu | A joystick appears under your thumb, for any direction. You keep going straight when you let go. |
| **Swipe anywhere**: drag anywhere on the screen | The direction you swipe is where you go; a short swipe the other way turns straight back. Choose it in Settings or the pause menu. |
| Arrow keys / WASD / D-pad | Steer (hardware keyboards, gamepads, emulator) |
| Pause button, **Back**, Esc, P, gamepad Start | Solo: pause / resume. Online: open the menu (the match keeps running). |

## Rules

- Each player starts with a small home territory, somewhere else in every match but always equally far from
  the middle and from the nearest rival. Outside your territory you leave a trail.
- **Capture:** come back to your own territory and the line you drew, with everything it circled,
  becomes yours. The edge of the page counts as a wall; the largest open area is never captured.
  - *Capture enemy territory on* (default): rival land under your line and inside your loop is
    taken too. A rival left with no land is eliminated.
  - *Off:* rival land is safe. You only claim open ground.
- **Trail cut:** touching a rival's trail eliminates that rival.
- **Head-on:** two players running into each other. Whoever is standing on their own territory
  survives; otherwise both are out.
- **Own trail:** crossing your own trail wipes it with no capture and no elimination (the first steps
  from home are forgiven). This is configurable through `SelfTrailRule`.
- **Enclosure:** a rival whose trail or head you enclose is eliminated.
- **Takeover:** whoever eliminates a rival (trail cut, head-on, enclosure or taking their last land)
  gets all of that rival's territory, and it counts as captured. With nobody to take it (their own
  trail, or a head-on that takes out both) it returns to neutral.
- **End of a solo match:** the highest share when time runs out wins. Eliminating both rivals is an
  early victory; being eliminated is a defeat.
- **End of a room match:** the last player standing wins; otherwise the largest territory when time
  runs out wins. If every human is out, the bots win and the match ends.

### Character perks

Small on purpose: skill decides a match, a perk only tips it. Bots play with their characters' perks
too, and online the server applies them (`core/.../model/Perk.kt`).

| Character | Rarity, coins | Perk | What it does |
|---|---|---|---|
| Dot, Cat, Frog | Common, free | none | The free all-rounders |
| Bear | Rare, 400 | Big home | Starts with a bigger territory (radius 15 instead of 12) |
| Penguin | Rare, 500 | Ice glide | 15% faster while gliding along the edge of the page |
| Ghost | Rare, 600 | Faint trail | Rivals must come within 1.5 cells, not 2, to cut its trail |
| Robot | Epic, 1,000 | Coin calculator | 15% more coins from every match |
| Octopus | Epic, 1,200 | Long arms | Cuts rival trails from 2.6 cells instead of 2 |
| Beetle | Epic, 1,400 | Wide line | Its line leaves land 35% wider, so every loop claims a wider border |
| Ninja | Legendary, 2,200 | Quick turns | Turns 25% tighter |
| Rocket | Legendary, 2,600 | Boost | Moves 8% faster |
| UFO | Legendary, 3,000 | Mothership | 4% faster, 10% tighter turns and a 15% wider line |

Themes: Paper and Midnight free, Candy and Forest Rare (800), Neon Epic (1,500). A typical day of
play (matches, daily gift, missions) earns 400 to 500 coins.

## Project layout

```
core/      pure Kotlin/JVM module, shared by the app and the server, fully unit-tested
  model/     Grid, Player, Trail, Heading, GameConfig, GameEvent, MatchResult, PlayerIds,
             Perk + CharacterPerks (what each character does better)
  engine/    World (tick pipeline, collisions, match rules), CaptureEngine (flood fill),
             HumanSteering, MatchFactory, Reveal
  ai/        AiController (EXPLORE/CAPTURE/RETURN/ESCAPE/ATTACK), AiProfile, HomeField
  input/     JoystickMath, SwipeStick (swipe anywhere), HeadingInput
  geometry/  TerritoryOutline (smooth shapes around owned land)
  layout/    ArenaCamera (follows the player)
  net/       Protocol (binary messages), Wire (byte codec), Snapshot (encoder/applier),
             RemoteInput, SeatSteering
server/    Ktor server: RoomManager, Room (one actor coroutine per room), ClientConnection
app/       the Android game
  game/      GameLoop + WorldDriver (LocalDriver for solo, NetworkDriver for online),
             GameSurfaceView, GameSession, InputState, HudState, KnockoutNotice, LastSeconds,
             FeedbackDispatcher
    render/    GameRenderer, LandPainter, LandPattern, MapPainter + MapArt + MapScenes (the maps'
               ground, decorations and border), HeadPainter + Moods (characters trotting, leaning, smiling,
               scared, crowned), KnockoutPainter (paint splashes, breaking trails), Impact
               (screen shake, slow motion), Danger (the heartbeat when a rival nears your line), Particles (reused confetti, drops and pieces),
               PlayerPalette, ColorMath
  effects/   EffectsConfig (sizes and timings of the match effects)
  tutorial/  TutorialMatch (the six steps), PracticeArena, RivalPlanner, GuidePlanner (what the arrows
             point at), TutorialConfig
  online/    OnlineRepository (WebSocket client, reconnects), NetworkMatch, ServerAddress,
             InternetMonitor (is the phone online?)
  audio/     SoundSynth (procedural sounds and music), SoundEngine (SoundPool),
             MusicPlayer (AudioTrack), WavWriter
  feedback/  Haptics
  auth/      AccountRepository (Google sign-in through Firebase Auth), PlayerId (the short public ID)
  cloud/     CloudSave (the signed-in player's Firestore document, users/{uid})
  data/      SettingsRepository, StatsRepository, ProfileRepository (DataStore), GameSettings,
             PlayerStats, PlayerProfile (coins, owned items, levels), CoinRewards, TutorialRecord
  store/     StoreCatalog (what the store sells: prices and rarity)
  theme/     GameTheme (every colour the game uses), GameThemes (the themes and lookup by id)
  ui/        Compose: theme, components, home, game (HUD, joystick, overlays), online
             (Play online + lobby), settings (with the theme picker), store, profile,
             instructions, AppRoot
```

## Tuning knobs

| What | Where |
|---|---|
| Page size, speeds, turn rate, match length, countdown, self-trail rule, early victory | `core/.../model/GameConfig.kt` |
| AI behaviour per difficulty: loop sizes, caution, aggression, appetite for rival land | `core/.../ai/AiProfile.kt` |
| Colours (board, players and UI, per theme) | `app/.../theme/GameThemes.kt` (the board and the UI both follow) |
| Add or redraw a character | an SVG in `app/src/main/assets/characters` (the rules are in `app/.../character/CharacterArt.kt`), its name in `GameCharacters.kt`, its price in `StoreCatalog.kt` |
| Solo rival names | `app/.../game/render/PlayerPalette.kt` |
| Store items, prices and rarity | `app/.../store/StoreCatalog.kt` (card colours per rarity: `ui/store/StoreScreen.kt`) |
| Coins per match (played, territory, takedowns, win, new best) | `app/.../data/CoinRewards.kt` |
| Character perks (speed, turning, line width, reach, coin bonus...) | `core/.../model/Perk.kt` (`CharacterPerks`) |
| Daily gifts, and the pool of daily missions with their rewards | `app/.../data/DailyReward.kt`, `app/.../data/Missions.kt` |
| Starter coins and how fast levels come | `app/.../data/PlayerProfile.kt` (`STARTER_COINS`, `Levels`) |
| Bot names in rooms, name and code rules | `core/.../net/Protocol.kt` |
| Snapshot rate, rejoin grace period, room limits | constants in `server/.../Room.kt` and `ClientConnection.kt` |
| Online smoothing delay | constants in `app/.../game/NetworkDriver.kt` |
| Match effects: capture fill and glow, confetti, "+x%", score bounce, pop, vibration, paint splashes, breaking trails, screen shake, slow motion, "You got ...!", when the results show, how large the characters are and how they move, smile and get scared, the leader's crown | `app/.../effects/EffectsConfig.kt` (every size and timing, with what it does) |
| Look of the page: paper grain, doodles, border, land pattern, line and thickness | `Arena` in `EffectsConfig.kt` |
| Page thickness, mini-map | constants in `app/.../game/render/MapPainter.kt` and `GameRenderer.kt` |
| Scoreboard slides, 3-2-1-GO, the red ticking clock, the danger heartbeat (how near, how quick), joystick fade | `Ranking`, `Countdown`, `LastSeconds`, `Danger` and `Joystick` in `EffectsConfig.kt` |
| Buttons squashing, popups and screens appearing, the home character's reactions | `Buttons`, `Popup` and `HomeCharacter` in `EffectsConfig.kt` |
| Camera: how gently it follows and looks ahead | `Camera` in `EffectsConfig.kt` |
| Tutorial: step timings, when a hint repeats, the practice page, the rival's speed, the coins, how its arrows and ghost hand look | `app/.../tutorial/TutorialConfig.kt` |
| Tutorial: its words, and translations of them | `app/src/main/res/values/strings_tutorial.xml` (copy it to `values-hi` and so on) |
| Camera zoom | `core/.../layout/ArenaCamera.kt` |
| Sounds and music | `app/.../audio/SoundSynth.kt` (bump `CACHE_DIR` in `SoundEngine` after changing one; list new ones in `SOUNDS.md`) |
| Joystick dead zone, how far a swipe must go to steer | `core/.../input/JoystickMath.kt`, `app/.../ui/game/SwipeArea.kt` (`STEP`) |

## Is it smooth?

Debug builds log how the match runs every five seconds:

```
adb logcat -s ScribblandsFrames
60 fps, 0 slow of 300, work 3.1 ms (worst 7.9), land rebuild worst 2.4 ms
```

"Slow" frames came too late for 60 FPS. "Work" is the game thread's time per frame: keep the worst
under 16.6 ms. (The numbers above only show the format.)

## Testing

- **core (103 tests):** captures (loops, pockets, the rim, rival land on and off), free movement and
  turning, gliding along the rim, trails, every collision case, solo and room end conditions, 2- and
  4-player spawns, random but fair starting places, input (joystick and swipe steering), every character perk, the camera, smooth outlines (a disc of
  cells comes out round) and AI
  behaviour. This includes full simulated
  AI-only matches that check invariants, and 4-bot matches with enemy capture. The protocol tests
  fuzz the decoder with 20,000 malformed messages and mirror complete matches through encoded
  snapshots, including a player who joins late.
- **server (6 tests):** real WebSocket clients against the server: bad joins, full rooms, host-only
  actions, a complete two-player match played at high speed, rejoining a running match, and the
  host keeping the room through a short connection drop.
- **app (196 tests):** the whole tutorial on the real engine (every step, misses, being cut, its arrows,
  60 random players), its words (six at most, never over the player or the joystick on six screen sizes), who sees it and that its coins are paid once (skip, replay, signing out, two phones),
  every character's SVG file, daily gifts (streaks, missed days, wrong clocks) and
  missions, the themes (Midnight keeps the original colours exactly; in every theme the
  text passes WCAG contrast and, Midnight aside, players differ in both hue and brightness), coin
  rewards, purchases and levels (including two purchases, or five taps on Collect, at the same moment),
  the store catalogue, the online display driver (smoothing, catching up after the app was in the
  background), server address parsing, statistics, sound synthesis and the WAV cache, and the cloud
  save: how two copies merge (a guest signing in, coins spent or earned on two phones, missions,
  daily gifts, the look) and how a save reads back from Firestore, and player IDs (format, stable,
  distinct).
- **Manual checklist on a device:** play a solo match on each difficulty; pause and resume via the
  button, Back and the home button; turn on Capture enemy territory; create a room on one phone and
  join it from another; play with and without bots; leave and rejoin; switch the network off and on
  during a match and on the menus (the "No internet" card comes and goes); finish a match and check the coins; buy a theme and switch themes in Settings.

## Known limitations

These are reported honestly:

- **Online latency is visible.** The server decides everything and the phone shows it about
  0.1 s behind, so your own turns appear roughly one round trip plus 0.1 s after you steer. This is
  fine on good connections and noticeable above about 150 ms ping. Local prediction would hide it
  but is not built.
- **No accounts, matchmaking or room list.** You play with people who have your room code. Names
  are not unique or verified.
- **Online matches don't count towards your record.** Only solo matches update the stats on the
  home screen (online matches do earn coins).
- **Coins are counted by the phone, not checked by a server.** The cloud save keeps them safe for
  signed-in players, but a modified app could write any amount into its own account. Guests'
  progress stays on the phone until they sign in. Nothing is sold for real money: that would need
  Google Play Billing and a server to check purchases.
- **A cloud sync cut off at the wrong moment can count some progress twice** (if the app stops
  just after the account saved it). This errs towards the player and never loses progress.
- **No audio focus handling.** Music pauses when the app is in the background but does not duck
  for other apps, such as a navigation prompt, while the game is open.
- **UI strings are literals in Compose** rather than `strings.xml`, so the app is not localised yet.
- **Release signing is not configured.** `assembleRelease` produces an unsigned, minified APK.
- **No instrumented (on-device) UI tests.** Only the JVM unit tests are automated.
- **Process death mid-match** returns you to the home screen rather than restoring the match.
- On API 26–28, the cross-fade between screens can briefly show the `SurfaceView` hole at its edges.
