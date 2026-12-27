package com.genoma.territoryconqueror.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.effects.EffectsConfig.Popup
import kotlinx.coroutines.delay
import com.genoma.territoryconqueror.game.GameSurfaceView
import com.genoma.territoryconqueror.game.render.PlayerPalette
import com.genoma.territoryconqueror.tutorial.TutorialStep
import com.genoma.territoryconqueror.ui.settings.SettingsViewModel

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    settingsViewModel: SettingsViewModel,
    onExitToMenu: () -> Unit,
    /** Online: back to the lobby of the current room. */
    onBackToRoom: () -> Unit = {},
    /** Online: leave the room altogether. */
    onLeaveRoom: () -> Unit = {},
    /** Online: the room is back in its lobby (the match is over on the server). */
    roomInLobby: Boolean = false,
    /** Skip in the tutorial: on to where it was opened from, or was in the way of. */
    onSkipTutorial: () -> Unit = {},
    /** Runs what comes after the match result, now or once the unlock popups were seen. */
    afterResult: (proceed: () -> Unit) -> Unit = { it() },
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val knockout by viewModel.knockout.collectAsStateWithLifecycle()
    val tutorial by viewModel.tutorial.collectAsStateWithLifecycle()
    val overlay by viewModel.overlay.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    // No session when this screen opens (the process was recreated): there is nothing to show.
    // Checked once on purpose: leaving the game ends the session *before* the screen changes,
    // and this screen stays composed during the exit animation, so reacting to later changes
    // would send "Back to room" to the home screen instead.
    LaunchedEffect(Unit) {
        if (viewModel.session.value == null) onExitToMenu()
    }

    // Online: if the match ended while we were reconnecting, no result will come. The room is
    // back in its lobby, so after a moment (normally the final snapshot arrives first) go there.
    // Only counted while we are on screen: in the background the snapshots wait in a queue and
    // the result shows as soon as we are back.
    val resumed by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val hasResult = overlay is GameOverlay.GameOver || hud.phase == MatchPhase.FINISHED
    val onScreen = resumed.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(isOnline, roomInLobby, hasResult, onScreen) {
        if (isOnline && roomInLobby && !hasResult && onScreen) {
            delay(STALE_MATCH_TIMEOUT_MS)
            onBackToRoom()
        }
    }

    // Going to the background (call, home button, notification shade) pauses a solo match and
    // opens the menu online.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.pause() }

    BackHandler {
        when (overlay) {
            // The tutorial's last card has nothing left to pause.
            GameOverlay.None -> if (tutorial?.step == TutorialStep.FINISH) onExitToMenu() else viewModel.pause()
            GameOverlay.Paused -> viewModel.resume()
            is GameOverlay.GameOver -> afterResult(if (isOnline) onBackToRoom else onExitToMenu)
        }
    }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context -> GameSurfaceView(context) },
            update = { surfaceView -> surfaceView.bind(session?.loop) },
            onRelease = { surfaceView -> surfaceView.bind(null) },
            modifier = Modifier.fillMaxSize(),
        )

        val practice = tutorial
        if (practice != null) {
            TutorialLayer(
                state = practice,
                spots = viewModel.tutorialSpots.collectAsStateWithLifecycle(),
                reward = viewModel.tutorialReward.collectAsStateWithLifecycle().value,
                characterId = settings.characterId,
                rivalName = PlayerPalette.SOLO_NAMES[PlayerIds.AI_ONE],
                controlStyle = settings.controlStyle,
                thumbSide = settings.thumbSide,
                paused = overlay != GameOverlay.None,
                onHeading = viewModel::onJoystick,
                onSkip = onSkipTutorial,
                onPlay = viewModel::startAfterTutorial,
                onMenu = onExitToMenu,
            )
        } else {
            GameHud(hud, settings.controlStyle, settings.thumbSide, onPause = viewModel::pause, onHeading = viewModel::onJoystick)
            CountdownOverlay(hud, settings.controlStyle, settings.thumbSide)
            KnockoutBanner(knockout)
        }

        // Full-size container: no size animation (it would clip the overlay into a corner). An empty
        // Box has no pointer input, so with no overlay the touches still reach the HUD beneath.
        AnimatedContent(
            targetState = overlay,
            transitionSpec = { fadeIn(tween(Popup.IN_MS / 2)) togetherWith fadeOut(tween(Popup.OUT_MS)) }, // the cards pop up by themselves
            modifier = Modifier.fillMaxSize(),
            label = "overlay",
        ) { current ->
            when (current) {
                GameOverlay.None -> Box(Modifier) // nothing; touches pass through to the HUD
                GameOverlay.Paused -> PauseOverlay(
                    settings = settings,
                    online = isOnline,
                    onResume = viewModel::resume,
                    onRestart = viewModel::restart,
                    onMainMenu = if (isOnline) onLeaveRoom else onExitToMenu,
                    onControlStyle = settingsViewModel::setControlStyle,
                    onThumbSide = settingsViewModel::setThumbSide,
                    onMusicEnabled = settingsViewModel::setMusicEnabled,
                    onMusicPreview = settingsViewModel::previewMusicVolume,
                    onMusicCommit = settingsViewModel::commitMusicVolume,
                    onEffectsEnabled = settingsViewModel::setEffectsEnabled,
                    onEffectsCommit = settingsViewModel::commitEffectsVolume,
                )

                is GameOverlay.GameOver -> GameOverOverlay(
                    state = current,
                    onPrimary = { afterResult(if (current.online) onBackToRoom else viewModel::restart) },
                    onSecondary = { afterResult(if (current.online) onLeaveRoom else onExitToMenu) },
                    onCoinLanded = viewModel::onCoinLanded,
                )
            }
        }
    }
}

private const val STALE_MATCH_TIMEOUT_MS = 4000L
