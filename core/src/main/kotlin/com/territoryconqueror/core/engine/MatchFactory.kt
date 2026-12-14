package com.territoryconqueror.core.engine

import com.territoryconqueror.core.ai.AiController
import com.territoryconqueror.core.ai.AiProfile
import com.territoryconqueror.core.input.DirectionInput
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.PlayerIds

/** Wires a solo match: the local human (player 0) on input, AI opponents in every other seat. */
object MatchFactory {
    fun create(config: GameConfig, humanInput: DirectionInput): World {
        require(config.humanCount == 1) { "A solo match has exactly one human" }
        val steerings = Array(config.playerCount) { id ->
            if (id == PlayerIds.HUMAN) HumanSteering(humanInput) else bot(config, id)
        }
        return World(config, steerings)
    }

    /** The AI used for a bot seat (also for online seats whose player has disconnected). */
    fun bot(config: GameConfig, playerId: Int): Steering =
        AiController(playerId, AiProfile.forDifficulty(config.difficulty), seed = config.seed * 31 + playerId)
}
