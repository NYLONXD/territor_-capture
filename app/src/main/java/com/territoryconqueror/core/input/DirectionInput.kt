package com.territoryconqueror.core.input

import com.territoryconqueror.core.model.Direction

/** Source of the human player's currently requested direction (joystick, keyboard, gamepad). */
fun interface DirectionInput {
    /** The direction being held right now, or null when there is no input. */
    fun currentDirection(): Direction?
}
