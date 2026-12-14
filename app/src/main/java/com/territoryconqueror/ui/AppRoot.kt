package com.territoryconqueror.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.territoryconqueror.AppContainer
import com.territoryconqueror.audio.SoundEffect
import com.territoryconqueror.ui.components.LocalClickSound
import com.territoryconqueror.ui.game.GameScreen
import com.territoryconqueror.ui.game.GameViewModel
import com.territoryconqueror.ui.home.HomeScreen
import com.territoryconqueror.ui.home.HomeViewModel
import com.territoryconqueror.ui.instructions.InstructionsScreen
import com.territoryconqueror.ui.settings.SettingsScreen
import com.territoryconqueror.ui.settings.SettingsViewModel
import com.territoryconqueror.ui.theme.TcColors
import com.territoryconqueror.ui.theme.TerritoryTheme

enum class Screen { HOME, GAME, SETTINGS, INSTRUCTIONS }

/**
 * Top-level navigation. With four screens and no deep links a saveable enum is simpler than a
 * navigation library, and it survives configuration changes and process death.
 */
@Composable
fun AppRoot(container: AppContainer, gameViewModel: GameViewModel) {
    TerritoryTheme {
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory(container))
        val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
        val density = LocalDensity.current.density
        val clickSound = remember(container) { { container.soundEngine.play(SoundEffect.CLICK, volume = 0.7f) } }

        fun startGame() {
            gameViewModel.startMatch(density)
            screen = Screen.GAME
        }

        fun exitGame() {
            gameViewModel.endSession()
            screen = Screen.HOME
        }

        CompositionLocalProvider(LocalClickSound provides clickSound) {
            Box(Modifier.fillMaxSize().background(TcColors.Background)) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        (fadeIn(tween(280)) + scaleIn(tween(320), initialScale = 0.98f)) togetherWith fadeOut(tween(180))
                    },
                    label = "screen",
                ) { target ->
                    when (target) {
                        Screen.HOME -> HomeScreen(
                            viewModel = homeViewModel,
                            onPlay = ::startGame,
                            onSettings = { screen = Screen.SETTINGS },
                            onInstructions = { screen = Screen.INSTRUCTIONS },
                        )

                        Screen.GAME -> GameScreen(
                            viewModel = gameViewModel,
                            settingsViewModel = settingsViewModel,
                            onExitToMenu = ::exitGame,
                        )

                        Screen.SETTINGS -> SettingsScreen(settingsViewModel, onBack = { screen = Screen.HOME })
                        Screen.INSTRUCTIONS -> InstructionsScreen(onBack = { screen = Screen.HOME }, onPlay = ::startGame)
                    }
                }
            }
        }
    }
}
