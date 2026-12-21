package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.ai.AiController
import com.genoma.territoryconqueror.core.ai.AiProfile
import com.genoma.territoryconqueror.core.input.HeadingInput
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.Perk
import com.genoma.territoryconqueror.core.model.PlayerIds

/** Wires a solo match: the local human (player 0) on input, AI opponents in every other seat. */
object MatchFactory {
    /** @param perks every player's character perk, by player id (see CharacterPerks). */
    fun create(config: GameConfig, humanInput: HeadingInput, perks: List<Perk> = emptyList()): World {
        require(config.humanCount == 1) { "A solo match has exactly one human" }
        val steerings = Array(config.playerCount) { id ->
            if (id == PlayerIds.HUMAN) HumanSteering(humanInput) else bot(config, id)
        }
        return World(config, steerings, perks = perks)
    }

    /** The AI used for a bot seat (also for online seats whose player has disconnected). */
    fun bot(config: GameConfig, playerId: Int): Steering =
        AiController(playerId, AiProfile.forDifficulty(config.difficulty), seed = config.seed * 31 + playerId)
}
