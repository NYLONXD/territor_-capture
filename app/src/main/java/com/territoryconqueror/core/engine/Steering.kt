package com.territoryconqueror.core.engine

import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.Player

/**
 * Decides where a player wants to go. Implemented by the human input adapter and by the AI.
 *
 * Steering only *chooses*. The [World] decides whether a turn is legal and applies movement,
 * collisions and captures the same way for everyone.
 */
fun interface Steering {
    /**
     * Called once per simulation tick for every living player.
     * @return the desired direction, or null to keep the current heading.
     */
    fun desiredDirection(world: World, player: Player): Direction?
}
