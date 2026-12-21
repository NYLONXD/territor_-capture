package com.genoma.territoryconqueror.ui.components

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.genoma.territoryconqueror.character.CharacterLibrary
import com.genoma.territoryconqueror.game.DemoMatch
import com.genoma.territoryconqueror.map.GameMap
import com.genoma.territoryconqueror.ui.theme.LocalGameTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The match behind the menus, or null while it is being prepared. Provided at the app root. */
val LocalDemoMatch = compositionLocalOf<DemoMatch?> { null }

/**
 * Prepares the match for [LocalDemoMatch] in the background. Kept at the app root, so it is ready
 * by the time the loading screen ends and simply goes on when you come back to a menu.
 */
@Composable
fun rememberDemoMatch(characters: CharacterLibrary, map: GameMap): DemoMatch? {
    val theme = LocalGameTheme.current
    val density = LocalDensity.current.density
    var match by remember(theme, map) { mutableStateOf<DemoMatch?>(null) }
    LaunchedEffect(theme, map) {
        // Off the main thread: it plays a few seconds, and the map's art may need painting.
        match = withContext(Dispatchers.Default) { DemoMatch(characters, density, theme, map) }
    }
    return match
}

/**
 * A living menu background: bots playing a real match ([DemoMatch]) in the current theme and map. It only
 * runs while it is on screen. With animations switched off in the phone's settings it stands still.
 */
@Composable
fun LiveBackdrop(modifier: Modifier = Modifier) {
    val demo = LocalDemoMatch.current
    val resolver = LocalContext.current.contentResolver
    val still = remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    var frame by remember { mutableLongStateOf(0L) } // read by the canvas: a new value redraws it

    LaunchedEffect(demo) {
        val match = demo
        if (match == null || still) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                // 60 frames a second are plenty for scenery, also on faster screens.
                if (now - last < MIN_FRAME_NANOS) return@withFrameNanos
                match.advance(((now - last) / 1e9).coerceAtMost(0.1))
                last = now
                frame = now
            }
        }
    }

    val visible by animateFloatAsState(if (demo != null) 1f else 0f, tween(700), label = "backdrop")
    Canvas(
        modifier.graphicsLayer {
            alpha = visible
            clip = true
        },
    ) {
        frame
        val match = demo ?: return@Canvas
        drawIntoCanvas { match.draw(it.nativeCanvas, size.width.toInt(), size.height.toInt()) }
    }
}

private const val MIN_FRAME_NANOS = 15_000_000L
