package com.genoma.territoryconqueror

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.genoma.territoryconqueror.core.model.Direction
import com.genoma.territoryconqueror.ui.AppRoot
import com.genoma.territoryconqueror.ui.game.GameOverlay
import com.genoma.territoryconqueror.ui.game.GameViewModel

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as TerritoryApplication).container

    private val gameViewModel: GameViewModel by viewModels { GameViewModel.factory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Logo on white while Android starts the app; LoadingScreen takes over with the same logo.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        hideSystemBars()
        setContent { AppRoot(container, gameViewModel) }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        container.soundEngine.setForeground(true)
    }

    override fun onStop() {
        container.soundEngine.setForeground(false)
        super.onStop()
    }

    /**
     * Hardware keyboards and gamepads: D-pad / arrows / WASD steer; Esc, P or Start toggle pause.
     * While the pause or game-over menu is open the arrows move between its buttons instead.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val direction = directionFor(event.keyCode)
        if (direction != null && gameViewModel.session.value != null) {
            // Always let go, menu or not: the key may have been held down when the menu opened.
            if (event.action == KeyEvent.ACTION_UP) gameViewModel.onKey(direction, pressed = false)
            if (gameViewModel.overlay.value == GameOverlay.None) {
                if (event.action == KeyEvent.ACTION_DOWN) gameViewModel.onKey(direction, pressed = true)
                return true
            }
        }
        if (isPauseKey(event.keyCode) && gameViewModel.session.value != null) {
            if (event.action == KeyEvent.ACTION_UP) gameViewModel.togglePause()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun directionFor(keyCode: Int): Direction? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> Direction.UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> Direction.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> Direction.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> Direction.RIGHT
        else -> null
    }

    private fun isPauseKey(keyCode: Int) =
        keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_P || keyCode == KeyEvent.KEYCODE_BUTTON_START
}
