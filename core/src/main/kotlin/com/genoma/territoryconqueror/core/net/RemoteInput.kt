package com.genoma.territoryconqueror.core.net

import com.genoma.territoryconqueror.core.engine.Steering
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.input.HeadingInput
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Player

/**
 * Server side: the heading a remote player is holding, fed by [ClientMessage.Input].
 *
 * Over the network a quick flick (press + release) can arrive between two ticks, so the
 * simulation would never see it held. The last press is therefore latched until the next tick
 * reads it; [com.genoma.territoryconqueror.core.engine.HumanSteering] then buffers it like a local flick.
 *
 * Not thread-safe: the room processes messages and steps the world on one coroutine.
 */
class RemoteInput : HeadingInput {
    private var held = Heading.NONE
    private var tapped = Heading.NONE

    fun onInput(heading: Float) {
        held = heading
        if (!heading.isNaN()) tapped = heading
    }

    fun clear() {
        held = Heading.NONE
        tapped = Heading.NONE
    }

    override fun currentHeading(): Float {
        val tap = tapped
        tapped = Heading.NONE
        return if (held.isNaN()) tap else held
    }
}

/**
 * Steering for a human seat in an online match. While the player is disconnected a bot drives
 * for them, so the match stays fair for everyone else; they take over again on reconnect.
 */
class SeatSteering(
    private val human: Steering,
    private val botFactory: () -> Steering,
) : Steering {
    private var bot: Steering? = null

    val botActive: Boolean get() = bot != null

    /** Hand the seat to a fresh bot (fresh, so it plans from the current situation). */
    fun useBot() {
        if (bot == null) bot = botFactory()
    }

    fun useHuman() {
        bot = null
    }

    override fun desiredHeading(world: World, player: Player): Float =
        (bot ?: human).desiredHeading(world, player)
}
