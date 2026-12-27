package com.genoma.territoryconqueror.ui.game

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.core.input.SwipeStick
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.ui.theme.TcColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * "Swipe anywhere" steering: the whole area is an invisible joystick ([SwipeStick]). Touch anywhere
 * and drag: the direction you swipe is where you go, and a short swipe the other way turns straight
 * back. [onHeadingChange] gets the heading, or [Heading.NONE] when the finger lifts (the player
 * then goes straight on).
 *
 * While a finger is down, a faint ring follows it with a dot on the side you are steering to, so
 * you can see what the game reads. Drawn in the draw phase only: dragging never recomposes.
 *
 * @param onTouch where the finger went down (in this area's pixels), null when it lifts.
 */
@Composable
fun SwipeArea(modifier: Modifier = Modifier, onTouch: (Offset?) -> Unit = {}, onHeadingChange: (Float) -> Unit) {
    val onChange by rememberUpdatedState(onHeadingChange)
    val touched by rememberUpdatedState(onTouch)
    val density = LocalDensity.current
    val stick = remember(density) { SwipeStick(with(density) { STEP.toPx() }) }
    // Read here: theme colours cannot be read inside the draw block.
    val accent = TcColors.Human
    val tint = TcColors.Tint

    var finger by remember { mutableStateOf<Offset?>(null) }
    var heading by remember { mutableFloatStateOf(Heading.NONE) }

    Box(
        modifier
            .semantics { contentDescription = "Game area. Swipe anywhere to steer." }
            .pointerInput(stick) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    stick.press(down.position.x, down.position.y)
                    finger = down.position
                    touched(down.position)
                    down.consume()
                    var current = Heading.NONE
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        finger = change.position
                        val pointed = stick.drag(change.position.x, change.position.y)
                        // A resting finger keeps the last heading until it lifts.
                        if (!pointed.isNaN() && pointed != current) {
                            current = pointed
                            heading = pointed
                            onChange(pointed)
                        }
                        change.consume()
                    }
                    finger = null
                    touched(null)
                    heading = Heading.NONE
                    if (!current.isNaN()) onChange(Heading.NONE)
                }
            }
            .drawBehind {
                val center = finger ?: return@drawBehind
                val ring = RING.toPx()
                drawCircle(tint.copy(alpha = 0.22f), ring, center, style = Stroke(1.5.dp.toPx()))
                if (!heading.isNaN()) {
                    val dot = center + Offset(cos(heading), sin(heading)) * ring
                    drawCircle(accent.copy(alpha = 0.25f), 13.dp.toPx(), dot)
                    drawCircle(accent.copy(alpha = 0.8f), 7.dp.toPx(), dot)
                }
            },
    )
}

/** How far the finger has to go before its direction counts: small wobbles are ignored. */
private val STEP = 14.dp

/** The ring drawn around the finger. */
private val RING = 30.dp
