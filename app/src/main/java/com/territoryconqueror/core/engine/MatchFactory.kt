package com.territoryconqueror.core.engine

import com.territoryconqueror.core.ai.AiController
import com.territoryconqueror.core.ai.AiProfile
import com.territoryconqueror.core.input.DirectionInput
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.core.model.PlayerIds

/** Wires a standard Classic Conquest match: the human on input, two AI opponents. */
object MatchFactory {
    fun create(config: GameConfig, humanInput: DirectionInput): World {
        val profile = AiProfile.forDifficulty(config.difficulty)
        val steerings = arrayOf<Steering>(
            HumanSteering(humanInput),
            AiController(PlayerIds.AI_ONE, profile, seed = config.seed * 31 + 1),
            AiController(PlayerIds.AI_TWO, profile, seed = config.seed * 31 + 2),
        )
        return World(config, steerings)
    }
}
