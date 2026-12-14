package com.territoryconqueror.core.ai

import com.territoryconqueror.core.model.Difficulty

/**
 * Personality and skill of an AI opponent. Movement speed lives in
 * [com.territoryconqueror.core.model.GameConfig] because the engine applies it.
 */
data class AiProfile(
    /** Sortie depth range: how far the loop reaches out from the territory. */
    val minDepth: Int,
    val maxDepth: Int,
    /** Sortie width range: how far the loop runs sideways. */
    val minWidth: Int,
    val maxWidth: Int,
    /** Plan a sortie only from exits this close to the AI (otherwise walk to the border first). */
    val maxExitDistance: Int,
    /** Hard cap on the trail length before heading home no matter what. */
    val maxTrailLength: Int,
    /** Extra cells of caution when comparing enemy distance with the way home. */
    val safetyMargin: Int,
    /** Probability (per decision) of noticing a threat. Lower = slower reactions. */
    val threatAwareness: Float,
    /** Chase enemy trails that are at most this many cells away (0 = never). */
    val attackRange: Int,
    /** Probability (per decision) of starting a chase when a target is in range. */
    val aggression: Float,
    /** Value of an enemy cell relative to a neutral cell when scoring a sortie. */
    val enemyCellValue: Float,
    /**
     * Value of an enemy cell when the capture-enemy-territory rule is on: stealing a cell is worth
     * more than a neutral one, because it also shrinks a rival.
     */
    val stealCellValue: Float,
    /** Cells spent wandering at home between sorties (random up to this). */
    val maxRestCells: Int,
) {
    companion object {
        val EASY = AiProfile(
            minDepth = 3, maxDepth = 5,
            minWidth = 3, maxWidth = 6,
            maxExitDistance = 10,
            maxTrailLength = 16,
            safetyMargin = 0,
            threatAwareness = 0.55f,
            attackRange = 4,
            aggression = 0.15f,
            enemyCellValue = 0.3f,
            stealCellValue = 0.9f,
            maxRestCells = 12,
        )

        val MEDIUM = AiProfile(
            minDepth = 4, maxDepth = 9,
            minWidth = 4, maxWidth = 11,
            maxExitDistance = 14,
            maxTrailLength = 34,
            safetyMargin = 2,
            threatAwareness = 0.95f,
            attackRange = 9,
            aggression = 0.5f,
            enemyCellValue = 0.6f,
            stealCellValue = 1.4f,
            maxRestCells = 3,
        )

        fun forDifficulty(difficulty: Difficulty): AiProfile = when (difficulty) {
            Difficulty.EASY -> EASY
            Difficulty.MEDIUM -> MEDIUM
        }
    }
}
