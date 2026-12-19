package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.PlayerStanding
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerStatsTest {

    private fun result(
        outcome: MatchOutcome,
        captured: Int,
        eliminations: Int,
        peak: Float,
        finalPercent: Float = peak,
    ): MatchResult {
        val human = PlayerStanding(PlayerIds.HUMAN, cells = 100, percent = finalPercent, alive = true,
            capturedCells = captured, eliminations = eliminations, eliminatedBy = PlayerIds.NONE, peakPercent = peak)
        val ai = PlayerStanding(PlayerIds.AI_ONE, 50, 1.4f, true, 10, 0, PlayerIds.NONE, 1.4f)
        val ai2 = PlayerStanding(PlayerIds.AI_TWO, 50, 1.4f, true, 10, 0, PlayerIds.NONE, 1.4f)
        val winners = when (outcome) {
            MatchOutcome.VICTORY -> listOf(PlayerIds.HUMAN)
            MatchOutcome.DEFEAT -> listOf(PlayerIds.AI_ONE)
            MatchOutcome.DRAW -> listOf(PlayerIds.HUMAN, PlayerIds.AI_ONE)
        }
        return MatchResult(EndReason.TIME_UP, listOf(human, ai, ai2), winners, 3600, 180, Difficulty.MEDIUM)
    }

    @Test
    fun `a match accumulates totals`() {
        val after = PlayerStats()
            .withMatch(result(MatchOutcome.VICTORY, captured = 500, eliminations = 2, peak = 40f))
            .withMatch(result(MatchOutcome.DEFEAT, captured = 120, eliminations = 0, peak = 12f))
            .withMatch(result(MatchOutcome.DRAW, captured = 300, eliminations = 1, peak = 30f))
        assertEquals(3, after.gamesPlayed)
        assertEquals(1, after.victories)
        assertEquals(3, after.totalEliminations)
        assertEquals(920L, after.totalCapturedCells)
    }

    @Test
    fun `best percent keeps the peak, not the final share`() {
        // Peaked at 35% but ended at 20% (e.g. eliminated late): the record is the 35%.
        val after = PlayerStats(bestPercent = 30f)
            .withMatch(result(MatchOutcome.DEFEAT, 0, 0, peak = 35f, finalPercent = 20f))
        assertEquals(35f, after.bestPercent, 0f)

        val notBetter = after.withMatch(result(MatchOutcome.VICTORY, 0, 0, peak = 33f))
        assertEquals(35f, notBetter.bestPercent, 0f)
    }

    @Test
    fun `captured cells use a long so lifetime totals cannot overflow`() {
        val big = PlayerStats(totalCapturedCells = Int.MAX_VALUE.toLong())
            .withMatch(result(MatchOutcome.VICTORY, captured = 1000, eliminations = 0, peak = 10f))
        assertEquals(Int.MAX_VALUE.toLong() + 1000, big.totalCapturedCells)
    }
}
