package com.genoma.territoryconqueror.core.model

enum class MatchPhase { COUNTDOWN, PLAYING, FINISHED }

enum class MatchOutcome { VICTORY, DEFEAT, DRAW }

enum class EndReason {
    TIME_UP,

    /** Solo: the human was eliminated. */
    HUMAN_ELIMINATED,

    /** Solo: every bot was eliminated (early victory). */
    ALL_OPPONENTS_ELIMINATED,

    /** Room: at most one player is left on the board. */
    LAST_STANDING,

    /** Room: every human player is out (only bots remain). */
    ALL_HUMANS_ELIMINATED,
}

/** Final numbers for one player. [cells] is the territory at the end, or at elimination. */
data class PlayerStanding(
    val playerId: Int,
    val cells: Int,
    val percent: Float,
    val alive: Boolean,
    val capturedCells: Int,
    val eliminations: Int,
    val eliminatedBy: Int,
    /** Highest territory share this player reached during the match. */
    val peakPercent: Float,
)

data class MatchResult(
    val reason: EndReason,
    /** One entry per player, ordered by player id. */
    val standings: List<PlayerStanding>,
    /**
     * Players who finished on top: the surviving player(s) with the most territory. More than one
     * means a draw between them.
     */
    val winners: List<Int>,
    val totalCells: Int,
    val elapsedSeconds: Int,
    val difficulty: Difficulty,
) {
    fun outcomeFor(playerId: Int): MatchOutcome = when {
        playerId !in winners -> MatchOutcome.DEFEAT
        winners.size > 1 -> MatchOutcome.DRAW
        else -> MatchOutcome.VICTORY
    }

    fun standing(playerId: Int): PlayerStanding = standings[playerId]

    /** Best first: winners, then survivors, then by territory. */
    fun ranked(): List<PlayerStanding> = standings.sortedWith(
        compareByDescending<PlayerStanding> { it.playerId in winners }
            .thenByDescending { it.alive }
            .thenByDescending { it.cells },
    )

    /** Solo matches: the local human's outcome. */
    val outcome: MatchOutcome get() = outcomeFor(PlayerIds.HUMAN)

    /** Solo matches: the local human's standing. */
    val human: PlayerStanding get() = standings[PlayerIds.HUMAN]
}
