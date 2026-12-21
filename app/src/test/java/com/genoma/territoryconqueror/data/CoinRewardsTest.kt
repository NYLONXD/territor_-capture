package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.MatchOutcome
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.PlayerStanding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoinRewardsTest {

    private fun result(outcome: MatchOutcome, percent: Float, eliminations: Int): MatchResult {
        val human = PlayerStanding(PlayerIds.HUMAN, cells = 100, percent = percent, alive = true,
            capturedCells = 100, eliminations = eliminations, eliminatedBy = PlayerIds.NONE, peakPercent = percent)
        val ai = PlayerStanding(PlayerIds.AI_ONE, 50, 5f, true, 50, 0, PlayerIds.NONE, 5f)
        val winners = when (outcome) {
            MatchOutcome.VICTORY -> listOf(PlayerIds.HUMAN)
            MatchOutcome.DEFEAT -> listOf(PlayerIds.AI_ONE)
            MatchOutcome.DRAW -> listOf(PlayerIds.HUMAN, PlayerIds.AI_ONE)
        }
        return MatchResult(EndReason.TIME_UP, listOf(human, ai), winners, 3600, 180, Difficulty.MEDIUM)
    }

    @Test
    fun `every match pays something`() {
        val reward = CoinRewards.forMatch(result(MatchOutcome.DEFEAT, percent = 0.4f, eliminations = 0), PlayerIds.HUMAN, isNewBest = false)
        assertEquals(CoinRewards.PLAYED, reward.total)
        assertEquals(listOf(CoinReward.Line("Played", 5)), reward.lines)
    }

    @Test
    fun `a strong win adds territory, takedowns, victory and a new best`() {
        val reward = CoinRewards.forMatch(result(MatchOutcome.VICTORY, percent = 23.7f, eliminations = 2), PlayerIds.HUMAN, isNewBest = true)
        // 5 played + 23 for 23% + 2 × 10 takedowns + 25 victory + 15 new best
        assertEquals(88, reward.total)
        assertEquals(
            listOf("Played", "Territory 23%", "2 takedowns", "Victory", "New best"),
            reward.lines.map { it.label },
        )
    }

    @Test
    fun `a draw pays less than a win`() {
        val draw = CoinRewards.forMatch(result(MatchOutcome.DRAW, percent = 10f, eliminations = 1), PlayerIds.HUMAN, isNewBest = false)
        assertEquals(5 + 10 + 10 + CoinRewards.DRAW, draw.total)
        assertTrue(draw.lines.any { it.label == "1 takedown" })
    }

    @Test
    fun `the robot's perk adds 15 percent on a line of its own`() {
        val reward = CoinRewards.forMatch(
            result(MatchOutcome.VICTORY, percent = 23.7f, eliminations = 2),
            PlayerIds.HUMAN,
            isNewBest = true,
            perk = CharacterPerks.of("robot"),
        )
        // 88 as above, plus 15% of it (13.2, rounded).
        assertEquals(101, reward.total)
        assertEquals(CoinReward.Line("Coin calculator +15%", 13), reward.lines.last())
    }

    @Test
    fun `other perks pay no extra coins`() {
        val plain = CoinRewards.forMatch(result(MatchOutcome.DRAW, 10f, 1), PlayerIds.HUMAN, isNewBest = false)
        val rocket = CoinRewards.forMatch(result(MatchOutcome.DRAW, 10f, 1), PlayerIds.HUMAN, isNewBest = false, perk = CharacterPerks.of("rocket"))
        assertEquals(plain, rocket)
    }

    @Test
    fun `an unknown player earns nothing`() {
        val reward = CoinRewards.forMatch(result(MatchOutcome.VICTORY, 10f, 0), playerId = 3, isNewBest = false)
        assertEquals(0, reward.total)
    }
}
