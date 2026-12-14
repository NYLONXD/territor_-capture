package com.territoryconqueror.core.model

enum class Difficulty { EASY, MEDIUM }

/** What happens when a player runs into their own exposed trail. */
enum class SelfTrailRule {
    /** The trail is wiped (the capture attempt fails) but the player survives. Default. */
    INVALIDATE_CAPTURE,

    /** The player is eliminated (classic arcade rule). */
    ELIMINATE,
}

/** When a match ends early. Time running out always ends it. */
enum class MatchRules {
    /**
     * One human (player 0) against bots: ends when the human is eliminated, or with an early victory
     * once every bot is out (if [GameConfig.earlyVictory]).
     */
    SOLO,

    /** Online room: ends when at most one player is left, or when no human player is left. */
    ROOM,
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
    /** Solo rules: eliminating every AI opponent ends the match early with a victory. */
    val earlyVictory: Boolean = true,
    /** Seed for the AI's random choices: the same seed and inputs give the same match. */
    val seed: Long = 1L,
    /** Number of competitors, 2..[PlayerIds.MAX]. */
    val playerCount: Int = PlayerIds.COUNT,
    /** Players `0 until humanCount` are steered by people (human speed); the rest are bots. */
    val humanCount: Int = 1,
    val rules: MatchRules = MatchRules.SOLO,
    /**
     * When true, closing a loop also takes rival territory: every enclosed region is captured
     * except the single largest open area (see [com.territoryconqueror.core.engine.CaptureEngine]).
     * When false (classic), a region that contains rival territory is left alone.
     */
    val captureEnemyTerritory: Boolean = false,
) {
    init {
        require(boardWidth >= 8 && boardHeight >= 8) { "Board too small" }
        require(boardWidth <= 255 && boardHeight <= 255) { "Board too large for the network protocol" }
        require(ticksPerSecond > 0) { "ticksPerSecond must be positive" }
        require(matchDurationSeconds > 0) { "Match must last at least a second" }
        require(playerCount in 2..PlayerIds.MAX) { "playerCount must be 2..${PlayerIds.MAX}" }
        require(humanCount in 0..playerCount) { "humanCount must be 0..playerCount" }
        require(humanSpeed / ticksPerSecond < 1f && aiSpeed / ticksPerSecond < 1f) {
            "A player may move at most one cell per tick (swept collisions rely on it)"
        }
    }

    val matchTicks: Int get() = matchDurationSeconds * ticksPerSecond
    val totalCells: Int get() = boardWidth * boardHeight
}
