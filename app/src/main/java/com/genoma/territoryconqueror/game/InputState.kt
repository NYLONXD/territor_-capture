package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.input.HeadingInput
import com.genoma.territoryconqueror.core.model.Direction
import com.genoma.territoryconqueror.core.model.Heading

/**
 * Bridge between UI-thread input (joystick, keyboard, gamepad) and the game thread.
 * Only the UI thread writes; both fields are single volatile values, so no locking is needed.
 */
class InputState : HeadingInput {

    @Volatile
    private var stick = Heading.NONE

    /** Arrow keys held down right now, one bit per [Direction]. */
    @Volatile
    private var keys = 0

    fun setStick(heading: Float) {
        stick = heading
    }

    fun pressKey(direction: Direction) {
        keys = keys or (1 shl direction.ordinal)
    }

    fun releaseKey(direction: Direction) {
        keys = keys and (1 shl direction.ordinal).inv()
    }

    fun clear() {
        stick = Heading.NONE
        keys = 0
    }

    /** The joystick wins over the keyboard when both are active. Two keys together go diagonally. */
    override fun currentHeading(): Float {
        val fromStick = stick
        if (!fromStick.isNaN()) return fromStick
        val held = keys
        var dx = 0
        var dy = 0
        for (d in Direction.entries) {
            if (held and (1 shl d.ordinal) == 0) continue
            dx += d.dx
            dy += d.dy
        }
        return if (dx == 0 && dy == 0) Heading.NONE else Heading.of(dx.toFloat(), dy.toFloat())
    }
}
