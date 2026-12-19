package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchResult
import kotlin.math.max

/** Lifetime statistics of the local player. */
data class PlayerStats(
    val gamesPlayed: Int = 0,
    val victories: Int = 0,
    val totalEliminations: Int = 0,
    val totalCapturedCells: Long = 0,
    /** Best territory share (percent) ever reached in a match. */
    val bestPercent: Float = 0f,
) {
    /** Pure function: the stats after one more finished solo match. */
    fun withMatch(result: MatchResult): PlayerStats = copy(
        gamesPlayed = gamesPlayed + 1,
        victories = victories + if (result.outcome == MatchOutcome.VICTORY) 1 else 0,
        totalEliminations = totalEliminations + result.human.eliminations,
        totalCapturedCells = totalCapturedCells + result.human.capturedCells,
        bestPercent = max(bestPercent, result.human.peakPercent),
    )
}

/** Outcome of recording a match: the new totals and whether a personal best was set. */
data class StatsUpdate(val stats: PlayerStats, val isNewBest: Boolean)
