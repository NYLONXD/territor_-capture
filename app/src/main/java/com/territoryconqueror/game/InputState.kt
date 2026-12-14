package com.territoryconqueror.game

import com.territoryconqueror.core.input.DirectionInput
import com.territoryconqueror.core.model.Direction

/**
 * Bridge between UI-thread input (joystick, keyboard, gamepad) and the game thread.
 * Writes and reads are single volatile references, so no locking is needed.
 */
class InputState : DirectionInput {

    @Volatile
    private var stick: Direction? = null

    @Volatile
    private var key: Direction? = null

    fun setStick(direction: Direction?) {
        stick = direction
    }

    fun pressKey(direction: Direction) {
        key = direction
    }

    fun releaseKey(direction: Direction) {
        if (key == direction) key = null
    }

    fun clear() {
        stick = null
        key = null
    }

    /** The joystick wins over the keyboard when both are active. */
    override fun currentDirection(): Direction? = stick ?: key
}
