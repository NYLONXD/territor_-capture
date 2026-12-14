package com.territoryconqueror.core.model

enum class Difficulty { EASY, MEDIUM }

/** What happens when a player runs into their own exposed trail. */
enum class SelfTrailRule {
    /** The trail is wiped (the capture attempt fails) but the player survives. Default. */
    INVALIDATE_CAPTURE,

    /** The player is eliminated (classic arcade rule). */
    ELIMINATE,
}

/**
 * All tunable match parameters in one immutable object.
 * Speeds are in cells per second and must stay below one cell per tick.
 */
data class GameConfig(
    val boardWidth: Int = 60,
    val boardHeight: Int = 60,
    val ticksPerSecond: Int = 60,
    val matchDurationSeconds: Int = 180,
    val countdownSeconds: Int = 3,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val humanSpeed: Float = 7.5f,
    val aiSpeed: Float = if (difficulty == Difficulty.EASY) 5.5f else 7.0f,
    /** Starting territory: a (2r+1)² square with its four corners removed. */
    val startTerritoryRadius: Int = 3,
    /** How far past a cell centre (in cells) a turn is still accepted immediately. */
    val turnWindow: Float = 0.3f,
    val selfTrailRule: SelfTrailRule = SelfTrailRule.INVALIDATE_CAPTURE,
    /** When a player is eliminated their territory becomes neutral again. */
    val releaseTerritoryOnElimination: Boolean = true,
    /** Eliminating every AI opponent ends the match early with a victory. */
    val earlyVictory: Boolean = true,
    /** Seed for the AI's random choices: the same seed and inputs give the same match. */
    val seed: Long = 1L,
) {
    init {
        require(boardWidth >= 8 && boardHeight >= 8) { "Board too small" }
        require(ticksPerSecond > 0) { "ticksPerSecond must be positive" }
        require(matchDurationSeconds > 0) { "Match must last at least a second" }
        require(humanSpeed / ticksPerSecond < 1f && aiSpeed / ticksPerSecond < 1f) {
            "A player may move at most one cell per tick (swept collisions rely on it)"
        }
    }

    val matchTicks: Int get() = matchDurationSeconds * ticksPerSecond
    val totalCells: Int get() = boardWidth * boardHeight
}
