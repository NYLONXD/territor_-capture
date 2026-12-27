package com.genoma.territoryconqueror.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.audio.SoundEffect
import com.genoma.territoryconqueror.character.LocalCharacters
import com.genoma.territoryconqueror.core.net.RoomState
import com.genoma.territoryconqueror.effects.EffectsConfig.Popup
import com.genoma.territoryconqueror.online.OnlineRepository
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.store.StoreCategory
import com.genoma.territoryconqueror.theme.GameThemes
import com.genoma.territoryconqueror.ui.components.BusyOverlay
import com.genoma.territoryconqueror.ui.components.LocalClickSound
import com.genoma.territoryconqueror.ui.components.LocalDemoMatch
import com.genoma.territoryconqueror.ui.components.NoInternetPopup
import com.genoma.territoryconqueror.ui.components.SkeletonOverlay
import com.genoma.territoryconqueror.ui.components.rememberDemoMatch
import com.genoma.territoryconqueror.ui.game.GameScreen
import com.genoma.territoryconqueror.ui.game.GameOverlay
import com.genoma.territoryconqueror.ui.game.GameViewModel
import com.genoma.territoryconqueror.ui.home.HomeScreen
import com.genoma.territoryconqueror.ui.home.HomeViewModel
import com.genoma.territoryconqueror.ui.instructions.InstructionsScreen
import com.genoma.territoryconqueror.ui.loading.LoadingScreen
import com.genoma.territoryconqueror.ui.online.LobbyScreen
import com.genoma.territoryconqueror.ui.online.OnlineScreen
import com.genoma.territoryconqueror.ui.online.OnlineViewModel
import com.genoma.territoryconqueror.ui.profile.ProfileScreen
import com.genoma.territoryconqueror.ui.profile.ProfileViewModel
import com.genoma.territoryconqueror.ui.settings.SettingsScreen
import com.genoma.territoryconqueror.ui.settings.SettingsViewModel
import com.genoma.territoryconqueror.ui.signin.SignInScreen
import com.genoma.territoryconqueror.ui.signin.SignInViewModel
import com.genoma.territoryconqueror.ui.store.StoreScreen
import com.genoma.territoryconqueror.ui.store.StoreViewModel
import com.genoma.territoryconqueror.ui.setup.MatchSetupScreen
import com.genoma.territoryconqueror.ui.setup.MatchSetupViewModel
import com.genoma.territoryconqueror.ui.theme.LocalReducedMotion
import com.genoma.territoryconqueror.ui.theme.TcColors
import com.genoma.territoryconqueror.ui.theme.TerritoryTheme
import com.genoma.territoryconqueror.ui.theme.phoneAnimationsOff
import com.genoma.territoryconqueror.ui.unlock.UnlockPopups
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** [START] is the loading screen (the logo) shown at launch, before [SIGN_IN] or [HOME]. */
enum class Screen { START, SIGN_IN, HOME, GAME, SETTINGS, INSTRUCTIONS, ONLINE, LOBBY, STORE, PROFILE, SETUP }

/**
 * Top-level navigation. With a handful of screens and no deep links a saveable enum is simpler than a
 * navigation library, and it survives configuration changes and process death.
 *
 * Online, the server drives part of the navigation: joining a room opens its lobby, a match
 * starting opens the game, and losing the room goes back to "Play online".
 */
@Composable
fun AppRoot(container: AppContainer, gameViewModel: GameViewModel) {
    // The look chosen in Settings. Menus switch the moment it changes; a match keeps the theme it
    // started with, because GameViewModel hands that one to the renderer.
    val settings = container.settingsRepository.settings.collectAsStateWithLifecycle()
    // derivedStateOf: only a change of theme (not of the volume, say) recomposes from here.
    val theme by remember { derivedStateOf { GameThemes.byId(settings.value.themeId) } }
    val map by remember { derivedStateOf { GameMaps.byId(settings.value.mapId) } }
    val calm by remember { derivedStateOf { settings.value.reducedMotion } }

    TerritoryTheme(theme) {
        var screen by rememberSaveable { mutableStateOf(Screen.START) }
        // Where Back goes from screens that can be opened from more than one place.
        var storeBack by rememberSaveable { mutableStateOf(Screen.HOME) }
        var storeTab by rememberSaveable { mutableStateOf(StoreCategory.CHARACTERS) }
        var onlineBack by rememberSaveable { mutableStateOf(Screen.HOME) }
        var tutorialBack by rememberSaveable { mutableStateOf(Screen.SETUP) }
        val scope = rememberCoroutineScope()
        val setupViewModel: MatchSetupViewModel = viewModel(factory = MatchSetupViewModel.factory(container))
        val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory(container))
        val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
        val onlineViewModel: OnlineViewModel = viewModel(factory = OnlineViewModel.factory(container))
        val signInViewModel: SignInViewModel = viewModel(factory = SignInViewModel.factory(container))
        val storeViewModel: StoreViewModel = viewModel(factory = StoreViewModel.factory(container))
        val profileViewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.factory(container))
        val density = LocalDensity.current.density
        val clickSound = remember(container) { { container.soundEngine.play(SoundEffect.CLICK, volume = 0.7f) } }

        val online by container.online.state.collectAsStateWithLifecycle()
        val onlineMatch by container.online.match.collectAsStateWithLifecycle()
        val onlineGame by gameViewModel.isOnline.collectAsStateWithLifecycle()
        val inOnlineGame = screen == Screen.GAME && onlineGame
        val account by signInViewModel.account.collectAsStateWithLifecycle()
        val signInState by signInViewModel.state.collectAsStateWithLifecycle()
        val activity = LocalActivity.current

        // Offline for more than a moment (switching from Wi-Fi to mobile data is not "offline").
        val internetOnline by container.internet.online.collectAsStateWithLifecycle()
        var showOffline by remember { mutableStateOf(false) }
        LaunchedEffect(internetOnline) {
            if (internetOnline) {
                showOffline = false
            } else {
                delay(OFFLINE_GRACE_MS)
                showOffline = true
            }
        }

        // Launch: the loading screen shows the logo while the sounds are built and the first screen
        // is picked: Google sign-in once (first run), then always Home. Builds without Firebase
        // never offer sign-in.
        var firstScreen by remember { mutableStateOf<Screen?>(null) }
        val soundsReady by container.soundEngine.ready.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            if (screen != Screen.START) return@LaunchedEffect
            val offer = signInViewModel.isAvailable && account == null &&
                !container.settingsRepository.load().signInPromptShown
            firstScreen = if (offer) Screen.SIGN_IN else Screen.HOME
        }

        fun openStore(from: Screen, tab: StoreCategory = StoreCategory.CHARACTERS) {
            storeTab = tab
            storeBack = from
            screen = Screen.STORE
        }

        fun openOnline(from: Screen) {
            onlineBack = from
            onlineViewModel.dismissErrors()
            screen = if (online.room != null) Screen.LOBBY else Screen.ONLINE
        }

        fun startGame() {
            gameViewModel.startMatch(density)
            screen = Screen.GAME
        }

        fun startTutorial(from: Screen) {
            tutorialBack = from
            gameViewModel.startTutorial(density)
            screen = Screen.GAME
        }

        // "Start": a new player learns the game first, everyone else sets up their match.
        fun start() {
            scope.launch {
                if (container.tutorialRecord.isNeeded()) startTutorial(from = Screen.SETUP) else screen = Screen.SETUP
            }
        }

        fun skipTutorial() {
            gameViewModel.skipTutorial()
            gameViewModel.endSession()
            screen = tutorialBack
        }

        fun exitGame() {
            gameViewModel.endSession()
            screen = Screen.HOME
        }

        fun backToRoom() {
            gameViewModel.endSession()
            screen = if (container.online.state.value.room != null) Screen.LOBBY else Screen.ONLINE
        }

        fun leaveRoom() {
            gameViewModel.endSession()
            screen = Screen.HOME
            container.online.leaveRoom()
        }

        // Finished unlock missions celebrate after the match result was closed (on it, before what
        // comes next), or on any menu: never during a match.
        val profile by container.profileRepository.profile.collectAsStateWithLifecycle()
        val overlay by gameViewModel.overlay.collectAsStateWithLifecycle()
        var afterUnlocks by remember { mutableStateOf<(() -> Unit)?>(null) }
        val showingResult = screen == Screen.GAME && overlay is GameOverlay.GameOver
        LaunchedEffect(showingResult) { if (!showingResult) afterUnlocks = null }

        // In a room now: show its lobby.
        LaunchedEffect(online.status) {
            if (online.status == OnlineRepository.Status.IN_ROOM && screen == Screen.ONLINE) screen = Screen.LOBBY
        }

        // Out of the room (left, closed, or the connection could not be restored).
        val inRoomScreens = screen == Screen.LOBBY || inOnlineGame
        LaunchedEffect(online.status, inRoomScreens) {
            if (online.status == OnlineRepository.Status.IDLE && inRoomScreens) {
                gameViewModel.endSession()
                screen = Screen.ONLINE
            }
        }

        // A match is running in the room that we are not showing yet (it just started, we came
        // back to the lobby while it runs, or we reconnected): play it.
        val roomPlaying = online.room?.state == RoomState.PLAYING
        LaunchedEffect(onlineMatch, screen, roomPlaying) {
            val match = onlineMatch ?: return@LaunchedEffect
            val watching = screen == Screen.LOBBY || (screen == Screen.GAME && gameViewModel.isOnline.value)
            if (watching && roomPlaying && match !== gameViewModel.currentOnlineMatch) {
                gameViewModel.startOnline(density, match)
                screen = Screen.GAME
            }
        }

        CompositionLocalProvider(
            LocalClickSound provides clickSound,
            LocalCharacters provides container.characters,
            LocalDemoMatch provides rememberDemoMatch(container.characters, map),
            LocalReducedMotion provides (calm || phoneAnimationsOff()),
        ) {
            val still = LocalReducedMotion.current
            Box(Modifier.fillMaxSize().background(TcColors.Background)) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        if (initialState == Screen.START) {
                            // Out of the white loading screen: a slower cross-fade into the dark app.
                            fadeIn(tween(420, delayMillis = 120)) togetherWith fadeOut(tween(360))
                        } else {
                            // The match is drawn on a surface of its own, which can't be scaled along.
                            val flat = still || initialState == Screen.GAME || targetState == Screen.GAME
                            val enter = fadeIn(tween(Popup.SCREEN_IN_MS))
                            val grow = scaleIn(tween(Popup.SCREEN_IN_MS), initialScale = Popup.SCREEN_START_SCALE)
                            (if (flat) enter else enter + grow) togetherWith fadeOut(tween(Popup.SCREEN_OUT_MS))
                        }
                    },
                    label = "screen",
                ) { target ->
                    when (target) {
                        Screen.START -> LoadingScreen(
                            ready = firstScreen != null && soundsReady,
                            onFinished = { screen = firstScreen ?: Screen.HOME },
                        )

                        Screen.SIGN_IN -> SignInScreen(signInViewModel, onFinished = { screen = Screen.HOME })

                        Screen.HOME -> HomeScreen(
                            viewModel = homeViewModel,
                            onStart = ::start,
                            onSettings = { screen = Screen.SETTINGS },
                            onInstructions = { screen = Screen.INSTRUCTIONS },
                            onPlayOnline = { openOnline(Screen.HOME) },
                            onProfile = { screen = Screen.PROFILE },
                            onStore = { openStore(Screen.HOME) },
                            account = account,
                            loading = signInState.loadingSave,
                        )

                        Screen.SETUP -> MatchSetupScreen(
                            setupViewModel,
                            onBack = { screen = Screen.HOME },
                            onPlaySolo = ::startGame,
                            onPlayWithFriends = { openOnline(Screen.SETUP) },
                        )

                        Screen.GAME -> GameScreen(
                            viewModel = gameViewModel,
                            settingsViewModel = settingsViewModel,
                            onExitToMenu = ::exitGame,
                            onBackToRoom = ::backToRoom,
                            onLeaveRoom = ::leaveRoom,
                            onSkipTutorial = ::skipTutorial,
                            roomInLobby = online.room?.state == RoomState.LOBBY,
                            afterResult = { proceed ->
                                if (container.profileRepository.profile.value.unlocksToShow.isEmpty()) proceed() else afterUnlocks = proceed
                            },
                        )

                        Screen.SETTINGS -> SettingsScreen(
                            settingsViewModel,
                            onBack = { screen = Screen.HOME },
                            onOpenStore = { tab -> openStore(Screen.SETTINGS, tab) },
                        )
                        Screen.STORE -> StoreScreen(storeViewModel, onBack = { screen = storeBack }, startOn = storeTab)
                        Screen.PROFILE -> ProfileScreen(
                            viewModel = profileViewModel,
                            onBack = { screen = Screen.HOME },
                            onChangeCharacter = { openStore(Screen.PROFILE) },
                            account = account,
                            loading = signInState.loadingSave,
                            signInAvailable = signInViewModel.isAvailable,
                            // Google's account picker, right over the profile.
                            onSignIn = { activity?.let(signInViewModel::signIn) },
                            onSignOut = signInViewModel::signOut,
                            accountError = signInState.error,
                            onDismissAccountError = signInViewModel::dismissError,
                        )
                        Screen.INSTRUCTIONS -> InstructionsScreen(
                            onBack = { screen = Screen.HOME },
                            onPlay = ::start,
                            onReplayTutorial = { startTutorial(from = Screen.INSTRUCTIONS) },
                        )
                        Screen.ONLINE -> OnlineScreen(onlineViewModel, onBack = { screen = onlineBack })
                        Screen.LOBBY -> LobbyScreen(onlineViewModel, onLeave = {
                            onlineViewModel.leaveRoom()
                            screen = Screen.ONLINE
                        })
                    }
                }

                // The small loading badge, over whichever screen is waiting. Signing in or out holds
                // the screen still; reconnecting to a room leaves its Leave button usable. Where content
                // is on its way (the account's save, a room), skeletons show instead of the badge.
                val signingInOrOut = signInState.busy && !signInState.loadingSave
                val reconnecting = screen == Screen.LOBBY && online.status == OnlineRepository.Status.RECONNECTING
                BusyOverlay(
                    visible = signingInOrOut || reconnecting,
                    label = if (signingInOrOut) signInState.busyLabel else "Connecting",
                    blockTouches = signingInOrOut,
                )
                SkeletonOverlay(visible = signInState.loadingSave, text = "Loading your progress…")

                UnlockPopups(
                    pending = profile.unlocksToShow,
                    visible = when (screen) {
                        Screen.START, Screen.SIGN_IN -> false
                        Screen.GAME -> showingResult && afterUnlocks != null
                        else -> true
                    },
                    onShown = { container.soundEngine.play(SoundEffect.VICTORY, volume = 0.8f) },
                    onApply = { item -> scope.launch { container.settingsRepository.use(item) } },
                    onSeen = { mission -> scope.launch { container.profileRepository.markUnlockSeen(mission.id) } },
                    onAllSeen = {
                        val proceed = afterUnlocks
                        afterUnlocks = null
                        proceed?.invoke()
                    },
                )

                // No internet: ask for it over every menu until it's back. A match already running
                // is left to finish; the question comes when it ends.
                AnimatedVisibility(
                    visible = showOffline && screen != Screen.START && screen != Screen.GAME,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(220)),
                ) {
                    NoInternetPopup(onTryAgain = container.internet::recheck)
                }
            }
        }
    }
}

/** How long the phone must be offline before the game asks for a connection. */
private const val OFFLINE_GRACE_MS = 1_500L
