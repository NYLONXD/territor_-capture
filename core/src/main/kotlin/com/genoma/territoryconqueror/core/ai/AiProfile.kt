package com.genoma.territoryconqueror.core.ai

import com.genoma.territoryconqueror.core.model.Difficulty

/**
 * Personality and skill of an AI opponent. Lengths are in cells of the fine grid. Movement speed
 * lives in [com.genoma.territoryconqueror.core.model.GameConfig] because the engine applies it.
 */
data class AiProfile(
    /** Sortie depth range: how far the loop reaches out from the territory. */
    val minDepth: Float,
    val maxDepth: Float,
    /** Sortie width range: how far the loop runs sideways. */
    val minWidth: Float,
    val maxWidth: Float,
    /** Plan a sortie only from exits this close to the AI (otherwise walk to the border first). */
    val maxExitDistance: Float,
    /** Hard cap on the trail length before heading home no matter what. */
    val maxTrailLength: Float,
    /** Extra caution when comparing the enemy's distance with the way home. */
    val safetyMargin: Float,
    /** Probability (per decision) of noticing a threat. Lower = slower reactions. */
    val threatAwareness: Float,
    /** Chase enemy trails that are at most this far away (0 = never). */
    val attackRange: Float,
    /** Probability (per decision) of starting a chase when a target is in range. */
    val aggression: Float,
    /**
     * Value of rival land relative to neutral land when planning a sortie. Stealing can be worth
     * more, because it also shrinks a rival. Ignored when rival land cannot be captured.
     */
    val stealLandValue: Float,
    /** Decisions spent wandering at home between sorties (random up to this). */
    val maxRestDecisions: Int,
) {
    companion object {
        val EASY = AiProfile(
            minDepth = 10f, maxDepth = 18f,
            minWidth = 10f, maxWidth = 22f,
            maxExitDistance = 34f,
            maxTrailLength = 58f,
            safetyMargin = 0f,
            threatAwareness = 0.4f,
            attackRange = 13f,
            aggression = 0.08f,
            stealLandValue = 0.9f,
            maxRestDecisions = 18,
        )

        val MEDIUM = AiProfile(
            minDepth = 14f, maxDepth = 32f,
            minWidth = 14f, maxWidth = 40f,
            maxExitDistance = 48f,
            maxTrailLength = 120f,
            safetyMargin = 8f,
            threatAwareness = 0.85f,
            attackRange = 30f,
            aggression = 0.3f,
            stealLandValue = 1.4f,
            maxRestDecisions = 4,
        )

        fun forDifficulty(difficulty: Difficulty): AiProfile = when (difficulty) {
            Difficulty.EASY -> EASY
            Difficulty.MEDIUM -> MEDIUM
        }
    }
}
