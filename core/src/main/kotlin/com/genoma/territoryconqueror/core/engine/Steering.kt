package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.Player

/**
 * Decides where a player wants to go. Implemented by the human input adapter and by the AI.
 *
 * Steering only *chooses*. The [World] turns the player that way (as fast as the turn rate allows)
 * and applies movement, collisions and captures the same way for everyone.
 */
fun interface Steering {
    /**
     * Called once per simulation tick for every living player.
     * @return the desired heading in radians, or [com.genoma.territoryconqueror.core.model.Heading.NONE]
     *   to keep going straight on.
     */
    fun desiredHeading(world: World, player: Player): Float
}
