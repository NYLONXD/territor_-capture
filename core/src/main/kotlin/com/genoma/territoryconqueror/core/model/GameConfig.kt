package com.genoma.territoryconqueror.core.model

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
 * All tunable match parameters in one immutable object. Lengths are in cells of the fine grid
 * under the page (see [Grid]); speeds are in cells per second and must stay below one cell per tick.
 */
data class GameConfig(
    /** Diameter of the round page. */
    val boardSize: Int = 200,
    val ticksPerSecond: Int = 60,
    val matchDurationSeconds: Int = 180,
    val countdownSeconds: Int = 3,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val humanSpeed: Float = 25f,
    val aiSpeed: Float = if (difficulty == Difficulty.EASY) 18.5f else 23.5f,
    /** How fast a player can turn, in radians per second. At 25 cells/s, 9 gives a tight 3-cell curve. */
    val turnRate: Float = 9f,
    /** Every player starts with a disc of this radius. */
    val startTerritoryRadius: Int = 12,
    val selfTrailRule: SelfTrailRule = SelfTrailRule.INVALIDATE_CAPTURE,
    /**
     * When a player is eliminated their territory leaves them: all of it goes to the player who
     * took them out, or becomes neutral if nobody did (their own trail, or both out in one crash).
     * When false, it stays on the page in their colour.
     */
    val releaseTerritoryOnElimination: Boolean = true,
    /** Solo rules: eliminating every AI opponent ends the match early with a victory. */
    val earlyVictory: Boolean = true,
    /**
     * Seed for everything random in a match, the starting positions and the AI's choices: the same
     * seed and inputs give the same match.
     */
    val seed: Long = 1L,
    /** Number of competitors, 2..[PlayerIds.MAX]. */
    val playerCount: Int = PlayerIds.COUNT,
    /** Players `0 until humanCount` are steered by people (human speed); the rest are bots. */
    val humanCount: Int = 1,
    val rules: MatchRules = MatchRules.SOLO,
    /**
     * When true, closing a loop also takes the rival territory under the line and inside it.
     * When false, rival land stays theirs and only neutral ground is captured
     * (see [com.genoma.territoryconqueror.core.engine.CaptureEngine]).
     */
    val captureEnemyTerritory: Boolean = true,
) {
    init {
        require(boardSize >= 24) { "Page too small" }
        require(boardSize <= 255) { "Page too large for the network protocol" }
        require(ticksPerSecond > 0) { "ticksPerSecond must be positive" }
        require(matchDurationSeconds > 0) { "Match must last at least a second" }
        require(startTerritoryRadius in 1..boardSize / 4) { "Starting territory does not fit the page" }
        require(turnRate > 0f) { "Players must be able to turn" }
        require(playerCount in 2..PlayerIds.MAX) { "playerCount must be 2..${PlayerIds.MAX}" }
        require(humanCount in 0..playerCount) { "humanCount must be 0..playerCount" }
        require(humanSpeed in 0f..<ticksPerSecond.toFloat() && aiSpeed in 0f..<ticksPerSecond.toFloat()) {
            "A player may move at most one cell per tick (collisions rely on it)"
        }
    }

    val matchTicks: Int get() = matchDurationSeconds * ticksPerSecond
}
