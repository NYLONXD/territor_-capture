package com.territoryconqueror.core.input

import com.territoryconqueror.core.model.Direction
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Converts a raw joystick drag vector into one of four directions.
 *
 * - The vector is normalised by the joystick radius.
 * - Inside the dead zone there is no direction (null), so small accidental movements are ignored.
 * - Diagonals are not allowed: the dominant axis wins.
 * - Hysteresis: the current axis is kept until the other axis clearly dominates, so the
 *   direction does not flicker when the thumb rests near a diagonal.
 */
object JoystickMath {
    const val DEFAULT_DEAD_ZONE = 0.22f
    const val DEFAULT_HYSTERESIS = 1.25f

    fun resolve(
        dx: Float,
        dy: Float,
        radius: Float,
        current: Direction?,
        deadZone: Float = DEFAULT_DEAD_ZONE,
        hysteresis: Float = DEFAULT_HYSTERESIS,
    ): Direction? {
        if (radius <= 0f) return null
        val nx = dx / radius
        val ny = dy / radius
        if (sqrt(nx * nx + ny * ny) < deadZone) return null

        val ax = abs(nx)
        val ay = abs(ny)
        if (current != null) {
            if (current.isHorizontal && ax * hysteresis >= ay) return horizontal(nx)
            if (!current.isHorizontal && ay * hysteresis >= ax) return vertical(ny)
        }
        return if (ax >= ay) horizontal(nx) else vertical(ny)
    }

    private fun horizontal(nx: Float) = if (nx >= 0f) Direction.RIGHT else Direction.LEFT
    private fun vertical(ny: Float) = if (ny >= 0f) Direction.DOWN else Direction.UP
}
