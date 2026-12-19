package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.EndReason
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.PlayerStanding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A finished match on a page of 10,000 cells, seen from player 0. */
internal fun testMatch(won: Boolean = false, takedowns: Int = 0, captured: Int = 0, peak: Float = 5f, alive: Boolean = true) = MatchResult(
    reason = EndReason.TIME_UP,
    standings = listOf(
        PlayerStanding(0, cells = 500, percent = 5f, alive = alive, capturedCells = captured, eliminations = takedowns, eliminatedBy = PlayerIds.NONE, peakPercent = peak),
        PlayerStanding(1, cells = 900, percent = 9f, alive = true, capturedCells = 900, eliminations = 0, eliminatedBy = PlayerIds.NONE, peakPercent = 9f),
    ),
    winners = listOf(if (won) 0 else 1),
    totalCells = 10_000,
    elapsedSeconds = 180,
    difficulty = Difficulty.MEDIUM,
)

class DailyFeaturesTest {

    private val monday = 20_000L

    // --- Daily reward -----------------------------------------------------------------------------

    @Test
    fun `a whole week of gifts, then it starts over`() {
        var profile = PlayerProfile(coins = 0)
        for (day in 0 until 9) {
            val status = profile.daily(monday + day)
            assertTrue(status.claimable)
            assertEquals(day % 7 + 1, status.day)
            assertEquals(DailyReward.COINS[day % 7], status.coins)
            profile = profile.claimDaily(monday + day)
            assertFalse("one a day", profile.daily(monday + day).claimable)
        }
        assertEquals(9, profile.dailyStreak)
        assertEquals(DailyReward.COINS.sum() + DailyReward.COINS[0] + DailyReward.COINS[1], profile.coins)
    }

    @Test
    fun `after collecting, it shows today's gift and what tomorrow brings`() {
        val status = PlayerProfile().claimDaily(monday).claimDaily(monday + 1).daily(monday + 1)
        assertFalse(status.claimable)
        assertEquals(2, status.day)
        assertEquals(DailyReward.COINS[2], status.coinsTomorrow)
        assertEquals("day 1 follows day 7", DailyReward.COINS[0], DailyStatus(false, streak = 7).coinsTomorrow)
    }

    @Test
    fun `missing a day starts the week over`() {
        val profile = PlayerProfile().claimDaily(monday).claimDaily(monday + 1)
        assertEquals(1, profile.daily(monday + 3).day)
        assertEquals(1, profile.claimDaily(monday + 3).dailyStreak)
    }

    @Test
    fun `flying west or a wrong clock neither pays twice nor locks you out`() {
        val profile = PlayerProfile().claimDaily(monday)
        assertFalse("yesterday again, after flying west", profile.daily(monday - 1).claimable)
        assertTrue("the clock had been months ahead", profile.daily(monday - 100).claimable)
        val collected = profile.claimDaily(monday)
        assertSame(profile, collected)
    }

    // --- Missions ---------------------------------------------------------------------------------

    @Test
    fun `three different missions a day, the same for everyone`() {
        for (day in monday until monday + 400) {
            val missions = Missions.forDay(day)
            assertEquals(Missions.PER_DAY, missions.size)
            assertEquals("about different things", missions.size, missions.map { it.goal }.toSet().size)
            assertEquals(missions, Missions.forDay(day))
        }
        val seen = (monday until monday + 400).flatMap(Missions::forDay).toSet()
        assertEquals("every mission comes up sometimes", Missions.pool.toSet(), seen)
        assertEquals("ids are unique", Missions.pool.size, Missions.pool.map { it.id }.toSet().size)
    }

    private fun mission(id: String) = Missions.pool.first { it.id == id }

    @Test
    fun `matches add up over the day`() {
        val tally = MissionTally().on(monday)
            .plus(testMatch(won = true, takedowns = 1, captured = 2500, peak = 18f), playerId = 0)
            .plus(testMatch(takedowns = 1, captured = 1650, peak = 12f, alive = false), playerId = 0)
        assertEquals(2, tally.progress(mission("play3")))
        assertFalse(tally.isDone(mission("play3")))
        assertTrue(tally.isDone(mission("win1")))
        assertTrue(tally.isDone(mission("takedown2")))
        assertEquals("25% + 16.5%, up to the target", 40, tally.progress(mission("capture40")))
        assertEquals("the best match counts, not the sum", 18, tally.progress(mission("hold30")))
        assertEquals(1, tally.progress(mission("survive3")))
    }

    @Test
    fun `a new day starts at zero`() {
        val played = MissionTally().on(monday).plus(testMatch(won = true), 0).copy(collected = setOf("win1"))
        assertSame(played, played.on(monday))
        assertEquals(MissionTally(day = monday + 1), played.on(monday + 1))
    }

    @Test
    fun `only today's finished missions pay`() {
        val day = (monday..monday + 500).first { d -> Missions.forDay(d).any { it.id == "win1" } }
        val win = mission("win1")
        val fresh = PlayerProfile()
        assertSame("not done yet", fresh, fresh.claimMission(win, day))

        val played = fresh.withMatch(coins = 0, testMatch(won = true), playerId = 0, today = day)
        val other = Missions.pool.first { it !in Missions.forDay(day) && it.target == 1 || it.id == "play3" && it !in Missions.forDay(day) }
        assertSame("not one of today's", played, played.claimMission(other, day))
        assertEquals(played.coins + win.reward, played.claimMission(win, day).coins)
        assertSame("yesterday's reward is gone", played, played.claimMission(win, day + 1))
    }

    @Test
    fun `titles read well`() {
        assertEquals("Win a match", mission("win1").title)
        assertEquals("Win 2 matches", mission("win2").title)
        assertEquals("Survive a match to the end", mission("survive1").title)
        assertTrue(Missions.pool.all { it.title.isNotBlank() && it.reward > 0 })
    }
}
