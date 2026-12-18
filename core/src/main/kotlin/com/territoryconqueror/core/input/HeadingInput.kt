package com.territoryconqueror.core.input

/** Source of the human player's currently requested heading (joystick, keyboard, gamepad). */
fun interface HeadingInput {
    /** The heading being held right now, or [com.territoryconqueror.core.model.Heading.NONE]. */
    fun currentHeading(): Float
}
