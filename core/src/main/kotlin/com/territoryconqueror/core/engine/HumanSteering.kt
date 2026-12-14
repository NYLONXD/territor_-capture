package com.territoryconqueror.core.engine

import com.territoryconqueror.core.input.DirectionInput
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.Player

/**
 * Adapts live input to [Steering].
 *
 * While a direction is held it is passed straight through. A quick flick that is released before
 * the player reaches the next cell centre is remembered for [bufferTicks] ticks, so the turn
 * still happens. This is the main reason the controls feel responsive.
 */
class HumanSteering(
    private val input: DirectionInput,
    private val bufferTicks: Int = 18,
) : Steering {

    private var buffered: Direction? = null
    private var bufferedAtTick = 0

    override fun desiredDirection(world: World, player: Player): Direction? {
        val live = input.currentDirection()
        if (live != null) {
            if (live != buffered) {
                buffered = live
                bufferedAtTick = world.tick
            }
            return live
        }
        val pending = buffered ?: return null
        if (player.direction == pending || world.tick - bufferedAtTick > bufferTicks) {
            buffered = null
            return null
        }
        return pending
    }
}
