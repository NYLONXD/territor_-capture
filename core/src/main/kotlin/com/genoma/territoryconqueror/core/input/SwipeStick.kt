package com.genoma.territoryconqueror.core.input

import com.genoma.territoryconqueror.core.model.Heading
import kotlin.math.hypot

/**
 * "Swipe anywhere" steering: the whole screen is an invisible joystick. The heading is the
 * direction of the finger's latest stretch of movement, at least [step] long. So a swipe steers
 * the way it goes wherever on the screen it starts, a short swipe the other way turns straight
 * back, and a finger that rests (or wobbles by less than [step]) changes nothing.
 *
 * Distances are in screen pixels; one instance per gesture area, used on the UI thread.
 */
class SwipeStick(private val step: Float) {
    init {
        require(step > 0f) { "step must be positive" }
    }

    /** Where the finger was when the heading was last measured. */
    var anchorX: Float = 0f
        private set
    var anchorY: Float = 0f
        private set

    /** The finger went down at (x, y). */
    fun press(x: Float, y: Float) {
        anchorX = x
        anchorY = y
    }

    /**
     * The finger moved to (x, y). Returns the direction it went, or [Heading.NONE] while it has
     * moved less than [step] since the last heading.
     */
    fun drag(x: Float, y: Float): Float {
        val dx = x - anchorX
        val dy = y - anchorY
        if (hypot(dx, dy) < step) return Heading.NONE
        anchorX = x
        anchorY = y
        return Heading.of(dx, dy)
    }
}
