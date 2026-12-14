package com.territoryconqueror.core.model

enum class MatchPhase { COUNTDOWN, PLAYING, FINISHED }

enum class MatchOutcome { VICTORY, DEFEAT, DRAW }

enum class EndReason { TIME_UP, HUMAN_ELIMINATED, ALL_OPPONENTS_ELIMINATED }

/** Final numbers for one player. [cells] is the territory at the end, or at elimination. */
data class PlayerStanding(
    val playerId: Int,
    val cells: Int,
    val percent: Float,
    val alive: Boolean,
    val capturedCells: Int,
    val eliminations: Int,
    val eliminatedBy: Int,
)

data class MatchResult(
    val outcome: MatchOutcome,
    val reason: EndReason,
    /** One entry per player, ordered by player id. */
    val standings: List<PlayerStanding>,
    val totalCells: Int,
    val elapsedSeconds: Int,
    val difficulty: Difficulty,
    /** Highest territory share the human reached during the match. */
    val humanPeakPercent: Float,
) {
    val human: PlayerStanding get() = standings[PlayerIds.HUMAN]
}
