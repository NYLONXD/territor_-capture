package com.territoryconqueror.ui.game

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.territoryconqueror.core.input.JoystickMath
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.ui.theme.TcColors

/**
 * Floating four-way virtual joystick.
 *
 * It rests at the bottom-left of its area. Touching anywhere in the area re-centres the base under
 * the thumb, which is more comfortable than hunting for a fixed stick. The drag vector goes through
 * [JoystickMath] (normalised, dead zone, no diagonals, hysteresis), and [onDirectionChange] is called
 * only when the resolved direction changes. Drawing happens in the draw phase only, so dragging never
 * triggers recomposition.
 */
@Composable
fun JoystickArea(modifier: Modifier = Modifier, onDirectionChange: (Direction?) -> Unit) {
    val onChange by rememberUpdatedState(onDirectionChange)
    val density = LocalDensity.current
    val baseRadius = with(density) { 58.dp.toPx() }
    val knobRadius = with(density) { 24.dp.toPx() }
    val margin = with(density) { 30.dp.toPx() }
    // Read here: theme colours cannot be read inside the draw block.
    val accent = TcColors.Human
    val tint = TcColors.Tint // white on dark themes, dark ink on light ones

    var activeCenter by remember { mutableStateOf<Offset?>(null) }
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var direction by remember { mutableStateOf<Direction?>(null) }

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
                    var current: Direction? = null

                    fun track(position: Offset) {
                        val raw = position - center
                        val distance = raw.getDistance()
                        knobOffset = if (distance > baseRadius) raw * (baseRadius / distance) else raw
                        val resolved = JoystickMath.resolve(raw.x, raw.y, baseRadius, current)
                        if (resolved != current) {
                            current = resolved
                            direction = resolved
                            onChange(resolved)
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
                    direction = null
                    if (current != null) onChange(null)
                }
            }
            .drawBehind {
                val rest = Offset(margin + baseRadius, size.height - margin - baseRadius)
                val active = activeCenter != null
                val center = activeCenter ?: rest
                drawJoystick(center, knobOffset, direction, active, baseRadius, knobRadius, accent, tint)
            },
    )
}

private fun DrawScope.drawJoystick(
    center: Offset,
    knobOffset: Offset,
    direction: Direction?,
    active: Boolean,
    baseRadius: Float,
    knobRadius: Float,
    human: Color,
    tint: Color,
) {
    drawCircle(tint.copy(alpha = if (active) 0.07f else 0.035f), baseRadius, center)
    drawCircle(tint.copy(alpha = if (active) 0.18f else 0.09f), baseRadius, center, style = Stroke(1.dp.toPx()))

    // Direction chevrons; the active one lights up.
    val chevron = 6.dp.toPx()
    for (d in Direction.entries) {
        val lit = d == direction
        val color = if (lit) human else tint.copy(alpha = if (active) 0.3f else 0.16f)
        val tip = center + Offset(d.dx * baseRadius * 0.8f, d.dy * baseRadius * 0.8f)
        val back = Offset(-d.dx * chevron, -d.dy * chevron)
        val side = Offset(-d.dy * chevron * 0.9f, d.dx * chevron * 0.9f)
        val stroke = 2.dp.toPx()
        drawLine(color, tip, tip + back + side, strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, tip, tip + back - side, strokeWidth = stroke, cap = StrokeCap.Round)
    }

    val knob = center + knobOffset
    drawCircle(human.copy(alpha = if (active) 0.26f else 0.1f), knobRadius * 1.55f, knob)
    drawCircle(if (active) human else human.copy(alpha = 0.5f), knobRadius, knob)
    drawCircle(Color.White.copy(alpha = 0.85f), knobRadius * 0.3f, knob)
}
