package com.genoma.territoryconqueror.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.audio.SoundEffect
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.Direction
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.data.CoinRewards
import com.genoma.territoryconqueror.data.CoinReward
import com.genoma.territoryconqueror.data.Mission
import com.genoma.territoryconqueror.data.PlayerStats
import com.genoma.territoryconqueror.effects.EffectsConfig.Results
import com.genoma.territoryconqueror.game.FeedbackDispatcher
import com.genoma.territoryconqueror.game.GameLoop
import com.genoma.territoryconqueror.game.GameSession
import com.genoma.territoryconqueror.game.HudState
import com.genoma.territoryconqueror.game.InputState
import com.genoma.territoryconqueror.game.KnockoutNotice
import com.genoma.territoryconqueror.game.LastSeconds
import com.genoma.territoryconqueror.game.NetworkDriver
import com.genoma.territoryconqueror.game.WorldDriver
import com.genoma.territoryconqueror.online.NetworkMatch
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.theme.GameTheme
import com.genoma.territoryconqueror.theme.GameThemes
import com.genoma.territoryconqueror.tutorial.TutorialMatch
import com.genoma.territoryconqueror.tutorial.TutorialState
import com.genoma.territoryconqueror.tutorial.TutorialStep
import android.os.SystemClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface GameOverlay {
    data object None : GameOverlay

    /** Solo: time stops. Online: a menu over the match, which keeps running for everyone. */
    data object Paused : GameOverlay

    data class GameOver(
        val result: MatchResult,
        /** Display names by player id. */
        val names: List<String>,
        /** Character ids by player id. */
        val characters: List<String>,
        val localPlayerId: Int,
        val online: Boolean,
        /** Lifetime stats after this match (solo only; online matches are not recorded). */
        val stats: PlayerStats?,
        val isNewBest: Boolean,
        /** Coins this match earned (already added to the profile). */
        val reward: CoinReward,
        /** The wallet before [reward] was added: the game-over card counts up from here. */
        val coinsBefore: Int,
        /** Daily missions this match completed; their rewards wait on the home screen. */
        val completedMissions: List<Mission>,
    ) : GameOverlay
}

/**
 * Screen-level state for a match, solo or online: owns the [GameSession] (game thread + renderer),
 * exposes the HUD and overlay state as [StateFlow]s, routes input (to the game thread, and to the
 * server when online) and records solo statistics.
 *
 * The simulation itself never runs here or in Compose: solo matches run on the session's game
 * thread, online matches on the server.
 */
class GameViewModel(private val container: AppContainer) : ViewModel(), GameLoop.Listener {

    private val input = InputState()
    private val feedback = FeedbackDispatcher(container.soundEngine, container.haptics)
    private val lastSeconds = LastSeconds() // game thread only
    private val online = container.online

    private val _session = MutableStateFlow<GameSession?>(null)
    val session: StateFlow<GameSession?> = _session.asStateFlow()

    private val _hud = MutableStateFlow(HudState())
    val hud: StateFlow<HudState> = _hud.asStateFlow()

    private val _knockout = MutableStateFlow<KnockoutNotice?>(null)

    /** The latest "You got ...!" or "You're out!" of this match. The screen decides how long it shows. */
    val knockout: StateFlow<KnockoutNotice?> = _knockout.asStateFlow()

    private val _tutorial = MutableStateFlow<TutorialState?>(null)

    /** What the tutorial shows, if that is what's being played instead of a match. */
    val tutorial: StateFlow<TutorialState?> = _tutorial.asStateFlow()

    private val _tutorialSpots = MutableStateFlow(TutorialSpots())
    val tutorialSpots: StateFlow<TutorialSpots> = _tutorialSpots.asStateFlow()

    private val _tutorialReward = MutableStateFlow<Int?>(null)

    /** The coins finishing the tutorial has just paid, 0 if they were paid before; null until it is finished. */
    val tutorialReward: StateFlow<Int?> = _tutorialReward.asStateFlow()

    /** The tutorial whose end was already celebrated and saved. Game thread only. */
    private var finishedTutorial: TutorialMatch? = null

    /** The match on screen is played against easy bots, whatever the settings say. */
    private var easyBots = false

    private val _overlay = MutableStateFlow<GameOverlay>(GameOverlay.None)
    val overlay: StateFlow<GameOverlay> = _overlay.asStateFlow()

    private val _isOnline = MutableStateFlow(false)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    /** The online match on screen, if any. */
    var currentOnlineMatch: NetworkMatch? = null
        private set

    private var density = 1f
    private var lastSentStep = Protocol.headingStep(Heading.NONE)
    private var lastSentAt = 0L
    private var pendingSend: Job? = null

    /**
     * The theme the current match is drawn in, read from the settings when it starts. Volatile
     * because the game thread reads it to colour the HUD.
     */
    @Volatile
    private var matchTheme: GameTheme = GameThemes.Default

    /** The map the current match is played on, read from the settings when it starts. */
    private var matchMap: GameMap = GameMaps.Default

    /** Incremented per match so a late "game over" from a previous match is ignored. */
    @Volatile
    private var matchToken = 0

    /** Starts a solo match against the AI with the player's settings, or against [easyBots] just this once. */
    fun startMatch(density: Float, easyBots: Boolean = false) {
        val settings = container.settingsRepository.current
        val config = GameConfig(
            boardSize = settings.mapSize.cells,
            playerCount = settings.soloBots + 1,
            difficulty = if (easyBots) Difficulty.EASY else settings.difficulty,
            matchDurationSeconds = settings.matchDurationSeconds,
            captureEnemyTerritory = settings.captureEnemyTerritory,
            seed = System.nanoTime(),
        )
        val session = prepare(density, online = false)
        this.easyBots = easyBots
        currentOnlineMatch = null
        session.startMatch(config, matchTheme, matchMap, settings.characterId, settings.reducedMotion)
    }

    /** Starts the tutorial from its first step. Nothing is saved before it is finished or skipped. */
    fun startTutorial(density: Float) {
        val settings = container.settingsRepository.current
        val session = prepare(density, online = false)
        currentOnlineMatch = null
        _tutorial.value = TutorialState()
        session.startTutorial(matchTheme, matchMap, settings.characterId, settings.reducedMotion)
    }

    /** The tutorial's last button: a first real match, on the same surface. */
    fun startAfterTutorial() = startMatch(density, easyBots = true)

    /** Skipped: it counts as finished, without the coins. */
    fun skipTutorial() {
        container.appScope.launch { container.tutorialRecord.skip() } // outlives this screen
    }

    /** Shows an online match streamed from the server. */
    fun startOnline(density: Float, match: NetworkMatch) {
        val session = prepare(density, online = true)
        currentOnlineMatch = match
        lastSentStep = Protocol.headingStep(Heading.NONE)
        session.startOnline(match, matchTheme, matchMap, container.settingsRepository.current.reducedMotion, onDesync = online::resync)
    }

    private fun prepare(density: Float, online: Boolean): GameSession {
        this.density = density
        val session = _session.value ?: GameSession(input, density, container.characters, this).also { _session.value = it }
        matchToken++
        matchTheme = GameThemes.byId(container.settingsRepository.current.themeId)
        matchMap = GameMaps.byId(container.settingsRepository.current.mapId)
        input.clear()
        _isOnline.value = online
        _overlay.value = GameOverlay.None
        _hud.value = HudState()
        _knockout.value = null
        easyBots = false
        _tutorial.value = null
        _tutorialSpots.value = TutorialSpots()
        _tutorialReward.value = null
        return session
    }

    /** Solo only: a new match with the same settings, or the tutorial from the start. */
    fun restart() {
        when {
            _isOnline.value -> Unit
            _tutorial.value != null -> startTutorial(density)
            // Restarted from the menu it is still the same match; after a result, a new one.
            else -> startMatch(density, easyBots && _overlay.value == GameOverlay.Paused)
        }
    }

    fun pause() {
        val session = _session.value ?: return
        if (_overlay.value != GameOverlay.None) return
        val practice = _tutorial.value
        // The tutorial goes on after a knockout, until its last card.
        if (if (practice != null) practice.step == TutorialStep.FINISH else _hud.value.phase == MatchPhase.FINISHED) return
        input.clear()
        sendInput()
        session.setPaused(true) // ignored online: the room keeps playing
        _overlay.value = GameOverlay.Paused
    }

    fun resume() {
        if (_overlay.value != GameOverlay.Paused) return
        _overlay.value = GameOverlay.None
        _session.value?.setPaused(false)
    }

    fun togglePause() {
        if (_overlay.value == GameOverlay.Paused) resume() else pause()
    }

    /** Leaving the game screen: stop the game thread and free the renderer. */
    fun endSession() {
        matchToken++
        input.clear()
        sendInput()
        pendingSend?.cancel()
        currentOnlineMatch = null
        _session.value?.release()
        _session.value = null
        _overlay.value = GameOverlay.None
    }

    /** The joystick points at [heading] now ([Heading.NONE] when let go). */
    fun onJoystick(heading: Float) {
        input.setStick(heading)
        sendInputSoon()
    }

    fun onKey(direction: Direction, pressed: Boolean) {
        if (pressed) input.pressKey(direction) else input.releaseKey(direction)
        sendInputSoon()
    }

    /**
     * Online, the server steers us, so it must know where the joystick points. A thumb moves it
     * all the time: send at most every [SEND_INTERVAL_MS], always ending with the latest heading.
     */
    private fun sendInputSoon() {
        if (!_isOnline.value || pendingSend?.isActive == true) return
        val wait = lastSentAt + SEND_INTERVAL_MS - SystemClock.uptimeMillis()
        if (wait <= 0) {
            sendInput()
        } else {
            pendingSend = viewModelScope.launch {
                delay(wait)
                sendInput()
            }
        }
    }

    private fun sendInput() {
        if (!_isOnline.value) return
        val heading = input.currentHeading()
        val step = Protocol.headingStep(heading)
        if (step == lastSentStep) return
        lastSentStep = step
        lastSentAt = SystemClock.uptimeMillis()
        online.sendInput(heading)
    }

    // --- GameLoop.Listener (game thread) -----------------------------------------------------

    override fun onHudUpdate(driver: WorldDriver) {
        val hud = HudState.from(driver, matchTheme)
        _hud.value = hud
        val second = lastSeconds.next(hud.phase, hud.secondsRemaining)
        if (second > 0) feedback.tick(second)
        val practice = driver as? TutorialMatch
        _tutorial.value = practice?.state
        if (practice != null) {
            _tutorialSpots.value = TutorialSpots.of(practice)
            if (practice.state.step == TutorialStep.FINISH && practice !== finishedTutorial) {
                finishedTutorial = practice
                onTutorialFinished()
            }
        }
    }

    /** All six steps done: saved at once, so closing the app on the last card loses nothing. */
    private fun onTutorialFinished() {
        val token = matchToken
        feedback.tutorialFinished()
        container.appScope.launch {
            val paid = container.tutorialRecord.complete()
            if (token == matchToken) _tutorialReward.value = paid
        }
    }

    override fun onDangerBeat(strength: Float) = feedback.danger(strength)

    override fun onGameEvents(events: List<GameEvent>, driver: WorldDriver) {
        for (event in events) {
            feedback.handle(event, driver.localPlayerId, driver.world.grid)
            if (event is GameEvent.MatchFinished) onMatchFinished(event.result, driver)
        }
        KnockoutNotice.from(events, driver.localPlayerId, driver.names, driver.characters, driver.world.tick)?.let { _knockout.value = it }
    }

    private fun onMatchFinished(result: MatchResult, driver: WorldDriver) {
        val token = matchToken
        val isOnline = driver is NetworkDriver
        val names = driver.names
        val characters = driver.characters
        val localId = driver.localPlayerId
        // Taken out just now, or a while ago and watching since?
        val world = driver.world
        val justOut = world.players.getOrNull(localId)?.let { !it.alive && world.tick - it.eliminatedAtTick < world.config.ticksPerSecond } == true
        viewModelScope.launch {
            val update = if (isOnline) null else container.statsRepository.recordMatch(result)
            // Coins for solo and online matches alike; saved now, shown on the game-over card.
            val perk = CharacterPerks.of(characters.getOrNull(localId))
            val reward = CoinRewards.forMatch(result, localId, isNewBest = update?.isNewBest == true, perk = perk)
            val coinsBefore = container.profileRepository.load().coins
            val missions = container.profileRepository.recordMatch(reward.total, result, localId, LocalDate.now().toEpochDay())
            // Let the camera pull back and the last capture or knockout play out.
            delay(if (justOut) Results.DELAY_AFTER_KNOCKOUT_MS else Results.DELAY_MS)
            if (token == matchToken && _session.value != null) {
                _overlay.value = GameOverlay.GameOver(result, names, characters, localId, isOnline, update?.stats, update?.isNewBest == true, reward, coinsBefore, missions)
            }
        }
    }

    /**
     * One of the game-over card's coins has landed in the wallet: a clink, higher for each coin of
     * the run ([index] of [count]), and the lightest tick.
     */
    fun onCoinLanded(index: Int, count: Int) {
        val climb = if (count > 1) index.toFloat() / (count - 1) else 0f
        container.soundEngine.play(SoundEffect.COIN, volume = 0.5f, rate = 1f + 0.35f * climb)
        container.haptics.tick()
    }

    override fun onCleared() {
        _session.value?.release()
        _session.value = null
    }

    companion object {
        private const val SEND_INTERVAL_MS = 33L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { GameViewModel(container) }
        }
    }
}
