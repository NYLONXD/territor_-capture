package com.genoma.territoryconqueror.core.input

import com.genoma.territoryconqueror.core.model.Heading
import kotlin.math.hypot

/**
 * Converts a raw joystick drag vector into a heading, in any direction.
 *
 * Inside the dead zone (a fraction of the joystick's radius) there is no heading, so small
 * accidental movements around the centre are ignored.
 */
object JoystickMath {
    const val DEFAULT_DEAD_ZONE = 0.2f

    fun heading(dx: Float, dy: Float, radius: Float, deadZone: Float = DEFAULT_DEAD_ZONE): Float {
        if (radius <= 0f || hypot(dx, dy) < radius * deadZone) return Heading.NONE
        return Heading.of(dx, dy)
    }
}
