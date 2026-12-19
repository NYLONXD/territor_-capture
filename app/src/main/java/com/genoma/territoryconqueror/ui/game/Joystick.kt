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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.genoma.territoryconqueror.core.input.JoystickMath
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.ui.theme.TcColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating virtual joystick that steers in any direction.
 *
 * It rests at the bottom-left of its area. Touching anywhere in the area re-centres the base under
 * the thumb, which is more comfortable than hunting for a fixed stick. The drag vector goes through
 * [JoystickMath] (dead zone), and [onHeadingChange] gets the heading, or [Heading.NONE] when let go.
 * Drawing happens in the draw phase only, so dragging never triggers recomposition.
 */
@Composable
fun JoystickArea(modifier: Modifier = Modifier, onHeadingChange: (Float) -> Unit) {
    val onChange by rememberUpdatedState(onHeadingChange)
    val density = LocalDensity.current
    val baseRadius = with(density) { 58.dp.toPx() }
    val knobRadius = with(density) { 24.dp.toPx() }
    val margin = with(density) { 30.dp.toPx() }
    // Read here: theme colours cannot be read inside the draw block.
    val accent = TcColors.Human
    val tint = TcColors.Tint // white on dark themes, dark ink on light ones
    val plate = TcColors.Surface

    var activeCenter by remember { mutableStateOf<Offset?>(null) }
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
                    activeCenter = center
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

                    activeCenter = null
                    knobOffset = Offset.Zero
                    heading = Heading.NONE
                    if (!current.isNaN()) onChange(Heading.NONE)
                }
            }
            .drawBehind {
                val rest = Offset(margin + baseRadius, size.height - margin - baseRadius)
                val active = activeCenter != null
                val center = activeCenter ?: rest
                drawJoystick(center, knobOffset, heading, active, baseRadius, knobRadius, accent, plate, tint)
            },
    )
}

private fun DrawScope.drawJoystick(
    center: Offset,
    knobOffset: Offset,
    heading: Float,
    active: Boolean,
    baseRadius: Float,
    knobRadius: Float,
    accent: Color,
    plate: Color,
    tint: Color,
) {
    // The base floats over the page, so it brings its own background.
    drawCircle(plate.copy(alpha = if (active) 0.72f else 0.55f), baseRadius, center)
    drawCircle(tint.copy(alpha = if (active) 0.28f else 0.16f), baseRadius, center, style = Stroke(1.5.dp.toPx()))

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
        drawPath(pointer, accent)
    }

    val knob = center + knobOffset
    drawCircle(accent.copy(alpha = if (active) 0.28f else 0.14f), knobRadius * 1.4f, knob)
    drawCircle(if (active) accent else accent.copy(alpha = 0.75f), knobRadius, knob)
    drawCircle(Color.White.copy(alpha = 0.35f), knobRadius * 0.5f, knob - Offset(knobRadius * 0.2f, knobRadius * 0.25f))
}

/** Reused between frames; only touched on the UI thread. */
private val pointer = Path()
