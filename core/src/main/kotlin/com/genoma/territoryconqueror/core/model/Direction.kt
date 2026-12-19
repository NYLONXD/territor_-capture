package com.genoma.territoryconqueror.core.model

/**
 * The four arrow keys (or WASD, or a D-pad), in screen coordinates: x grows to the right, y grows
 * downwards. Players move in any direction; keys held together combine into diagonals.
 */
enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    RIGHT(1, 0),
    DOWN(0, 1),
    LEFT(-1, 0),
}
