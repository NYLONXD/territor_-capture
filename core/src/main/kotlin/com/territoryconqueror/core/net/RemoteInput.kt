package com.territoryconqueror.core.net

import com.territoryconqueror.core.engine.Steering
import com.territoryconqueror.core.engine.World
import com.territoryconqueror.core.input.DirectionInput
import com.territoryconqueror.core.model.Direction
import com.territoryconqueror.core.model.Player

/**
 * Server side: the direction a remote player is holding, fed by [ClientMessage.Input].
 *
 * Over the network a quick flick (press + release) can arrive between two ticks, so the
 * simulation would never see it held. The last press is therefore latched until the next tick
 * reads it; [com.territoryconqueror.core.engine.HumanSteering] then buffers it like a local flick.
 *
 * Not thread-safe: the room processes messages and steps the world on one coroutine.
 */
class RemoteInput : DirectionInput {
    private var held: Direction? = null
    private var tapped: Direction? = null

    fun onInput(direction: Direction?) {
        held = direction
        if (direction != null) tapped = direction
    }

    fun clear() {
        held = null
        tapped = null
    }

    override fun currentDirection(): Direction? {
        val tap = tapped
        tapped = null
        return held ?: tap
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

    override fun desiredDirection(world: World, player: Player): Direction? =
        (bot ?: human).desiredDirection(world, player)
}
