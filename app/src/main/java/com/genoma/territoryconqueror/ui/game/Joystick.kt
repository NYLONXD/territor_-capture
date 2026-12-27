package com.genoma.territoryconqueror.ui.game

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.core.input.JoystickMath
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.effects.EffectsConfig.Joystick
import com.genoma.territoryconqueror.ui.theme.TcColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating virtual joystick that steers in any direction.
 *
 * There is nothing to see until you touch: then it appears right under the thumb, anywhere in its area,
 * and fades out again when you let go. The drag vector goes through
 * [JoystickMath] (dead zone), and [onHeadingChange] gets the heading, or [Heading.NONE] when let go.
 * Drawing happens in the draw phase only, so dragging never triggers recomposition.
 *
 * @param onTouch where the joystick is while it is held (in this area's pixels), null when let go.
 */
@Composable
fun JoystickArea(modifier: Modifier = Modifier, onTouch: (Offset?) -> Unit = {}, onHeadingChange: (Float) -> Unit) {
    val onChange by rememberUpdatedState(onHeadingChange)
    val touched by rememberUpdatedState(onTouch)
    val density = LocalDensity.current
    val baseRadius = with(density) { 58.dp.toPx() }
    val knobRadius = with(density) { 24.dp.toPx() }
    val margin = with(density) { 30.dp.toPx() }
    // Read here: theme colours cannot be read inside the draw block.
    val accent = TcColors.Human
    val tint = TcColors.Tint // white on dark themes, dark ink on light ones
    val plate = TcColors.Surface

    var base by remember { mutableStateOf(Offset.Zero) } // where it is, or last was while it fades
    var held by remember { mutableStateOf(false) }
    val shown = animateFloatAsState(if (held) 1f else 0f, tween(if (held) Joystick.APPEAR_MS else Joystick.FADE_MS), label = "joystick")
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var heading by remember { mutableFloatStateOf(Heading.NONE) }

    Box(
        modifier
            .semantics { contentDescription = "Joystick. Drag to steer." }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val limit = baseRadius + margin * 0.4f
                    val center = Offset(
                        down.position.x.coerceIn(limit, maxOf(limit, size.width - limit)),
                        down.position.y.coerceIn(limit, maxOf(limit, size.height - limit)),
                    )
                    base = center
                    held = true
                    touched(center)
                    var current = Heading.NONE

                    fun track(position: Offset) {
                        val raw = position - center
                        val distance = raw.getDistance()
                        knobOffset = if (distance > baseRadius) raw * (baseRadius / distance) else raw
                        val pointed = JoystickMath.heading(raw.x, raw.y, baseRadius)
                        // Back in the middle: keep the last heading until the thumb lifts.
                        if (!pointed.isNaN() && pointed != current) {
                            current = pointed
                            heading = pointed
                            onChange(pointed)
                        }
                    }

                    track(down.position)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        track(change.position)
                        change.consume()
                    }

                    held = false
                    touched(null)
                    knobOffset = Offset.Zero
                    heading = Heading.NONE
                    if (!current.isNaN()) onChange(Heading.NONE)
                }
            }
            .drawBehind {
                val opacity = shown.value
                if (opacity == 0f) return@drawBehind
                scale(Joystick.START_SCALE + (1f - Joystick.START_SCALE) * opacity, pivot = base) {
                    drawJoystick(base, knobOffset, heading, opacity, baseRadius, knobRadius, accent, plate, tint)
                }
            },
    )
}

private fun DrawScope.drawJoystick(
    center: Offset,
    knobOffset: Offset,
    heading: Float,
    opacity: Float,
    baseRadius: Float,
    knobRadius: Float,
    accent: Color,
    plate: Color,
    tint: Color,
) {
    // The base floats over the page, so it brings its own background.
    drawCircle(plate.copy(alpha = 0.72f * opacity), baseRadius, center)
    drawCircle(tint.copy(alpha = 0.28f * opacity), baseRadius, center, style = Stroke(1.5.dp.toPx()))

    // A pointer on the rim shows exactly where you are steering.
    if (!heading.isNaN()) {
        val direction = Offset(cos(heading), sin(heading))
        val side = Offset(-direction.y, direction.x)
        val tip = center + direction * (baseRadius + 9.dp.toPx())
        val back = center + direction * (baseRadius - 3.dp.toPx())
        val half = side * 9.dp.toPx()
        pointer.rewind()
        pointer.moveTo(tip.x, tip.y)
        pointer.lineTo(back.x + half.x, back.y + half.y)
        pointer.lineTo(back.x - half.x, back.y - half.y)
        pointer.close()
        drawPath(pointer, accent.copy(alpha = opacity))
    }

    val knob = center + knobOffset
    drawCircle(accent.copy(alpha = 0.28f * opacity), knobRadius * 1.4f, knob)
    drawCircle(accent.copy(alpha = opacity), knobRadius, knob)
    drawCircle(Color.White.copy(alpha = 0.35f * opacity), knobRadius * 0.5f, knob - Offset(knobRadius * 0.2f, knobRadius * 0.25f))
}

/** Reused between frames; only touched on the UI thread. */
private val pointer = Path()
