package com.territoryconqueror.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.territoryconqueror.core.layout.BoardLayout
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.game.GameSurfaceView
import com.territoryconqueror.ui.settings.SettingsViewModel

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    settingsViewModel: SettingsViewModel,
    onExitToMenu: () -> Unit,
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val overlay by viewModel.overlay.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

    // No session (e.g. the process was recreated): there is nothing to show here.
    LaunchedEffect(session) {
        if (session == null) onExitToMenu()
    }

    // Going to the background (call, home button, notification shade) pauses the match.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.pause() }

    BackHandler {
        when (overlay) {
            GameOverlay.None -> viewModel.pause()
            GameOverlay.Paused -> viewModel.resume()
            is GameOverlay.GameOver -> onExitToMenu()
        }
    }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current.density
        val layout = remember(constraints.maxWidth, constraints.maxHeight, density) {
            BoardLayout.compute(constraints.maxWidth, constraints.maxHeight, density, BOARD_COLUMNS, BOARD_ROWS)
        }

        AndroidView(
            factory = { context -> GameSurfaceView(context) },
            update = { surfaceView -> surfaceView.bind(session?.loop) },
            onRelease = { surfaceView -> surfaceView.bind(null) },
            modifier = Modifier.fillMaxSize(),
        )

        GameHud(layout, hud, onPause = viewModel::pause, onDirection = viewModel::onJoystick)
        CountdownOverlay(hud)

        // Full-size container: no size animation (it would clip the overlay into a corner). An empty
        // Box has no pointer input, so with no overlay the touches still reach the HUD beneath.
        AnimatedContent(
            targetState = overlay,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.96f)) togetherWith fadeOut(tween(160))
            },
            modifier = Modifier.fillMaxSize(),
            label = "overlay",
        ) { current ->
            when (current) {
                GameOverlay.None -> Box(Modifier) // nothing; touches pass through to the HUD
                GameOverlay.Paused -> PauseOverlay(
                    settings = settings,
                    onResume = viewModel::resume,
                    onRestart = viewModel::restart,
                    onMainMenu = onExitToMenu,
                    onSoundEnabled = settingsViewModel::setSoundEnabled,
                    onMusicPreview = settingsViewModel::previewMusicVolume,
                    onMusicCommit = settingsViewModel::commitMusicVolume,
                    onEffectsCommit = settingsViewModel::commitEffectsVolume,
                )

                is GameOverlay.GameOver -> GameOverOverlay(
                    state = current,
                    onPlayAgain = viewModel::restart,
                    onMainMenu = onExitToMenu,
                )
            }
        }
    }
}

private val BOARD_COLUMNS = GameConfig().boardWidth
private val BOARD_ROWS = GameConfig().boardHeight
