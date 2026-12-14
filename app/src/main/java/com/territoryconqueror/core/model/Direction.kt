package com.territoryconqueror.core.model

/**
 * Four-way movement direction in grid (screen) coordinates: x grows to the right, y grows downwards.
 * Declared clockwise so that turning is easy to reason about.
 */
enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    RIGHT(1, 0),
    DOWN(0, 1),
    LEFT(-1, 0);

    val opposite: Direction
        get() = when (this) {
            UP -> DOWN
            RIGHT -> LEFT
            DOWN -> UP
            LEFT -> RIGHT
        }

    val isHorizontal: Boolean get() = dx != 0

    /** 90 degrees counter-clockwise as seen on screen. */
    fun turnLeft(): Direction = when (this) {
        UP -> LEFT
        LEFT -> DOWN
        DOWN -> RIGHT
        RIGHT -> UP
    }

    /** 90 degrees clockwise as seen on screen. */
    fun turnRight(): Direction = when (this) {
        UP -> RIGHT
        RIGHT -> DOWN
        DOWN -> LEFT
        LEFT -> UP
    }
}
