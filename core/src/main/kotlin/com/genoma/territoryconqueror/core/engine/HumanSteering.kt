package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.input.HeadingInput
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Player
import kotlin.math.abs

/**
 * Adapts live input to [Steering].
 *
 * While a heading is held it is passed straight through. After a quick flick that is released
 * before the player has come around, the turn is still finished (for at most [bufferTicks] ticks),
 * so a flick always does what it looked like it would do.
 */
class HumanSteering(
    private val input: HeadingInput,
    private val bufferTicks: Int = 24,
) : Steering {

    private var pending = Heading.NONE
    private var heldAtTick = 0

    override fun desiredHeading(world: World, player: Player): Float {
        val live = input.currentHeading()
        if (!live.isNaN()) {
            pending = live
            heldAtTick = world.tick
            return live
        }
        if (pending.isNaN()) return Heading.NONE
        if (abs(Heading.delta(player.heading, pending)) < 0.01f || world.tick - heldAtTick > bufferTicks) {
            pending = Heading.NONE
        }
        return pending
    }
}
