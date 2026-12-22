package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.cloud.SaveCodec
import com.genoma.territoryconqueror.cloud.SaveGame
import com.genoma.territoryconqueror.cloud.SaveMerge
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChestTest {

    private val t0 = 1_790_000_000_000L
    private val day = ChestRewards.COOLDOWN_MS

    @Test
    fun `locked for exactly 24 hours after it is opened`() {
        val opened = PlayerProfile(coins = 0).openChest(t0, ChestReward.Coins(50))
        assertEquals(50, opened.coins)
        assertEquals(ChestStatus.Locked(day), ChestStatus.of(opened.chestOpenedAt, t0))
        assertEquals(ChestStatus.Locked(1), ChestStatus.of(opened.chestOpenedAt, t0 + day - 1))
        assertEquals(ChestStatus.Ready, ChestStatus.of(opened.chestOpenedAt, t0 + day))
        assertSame(opened, opened.openChest(t0 + day - 1, ChestReward.Coins(50)))
        assertEquals(100, opened.openChest(t0 + day, ChestReward.Coins(50)).coins)
    }

    @Test
    fun `without the real time it stays shut`() {
        assertEquals(ChestStatus.Checking, ChestStatus.of(ChestStatus.NEVER, null))
        assertEquals(ChestStatus.Checking, ChestStatus.of(t0, null))
    }

    @Test
    fun `the countdown reads hours, minutes and seconds`() {
        assertEquals("24:00:00", formatCountdown(day))
        assertEquals("23:59:59", formatCountdown(day - 1000))
        assertEquals("01:02:03", formatCountdown(3_723_000))
        assertEquals("00:00:01", formatCountdown(1))
    }

    @Test
    fun `the time runs on uptime, and is asked again after a restart of app or phone`() = runBlocking {
        var uptime = 5_000L
        var internet: Long? = t0
        val clock = TrustedClock({ uptime }, { internet })
        assertNull(clock.now())
        assertTrue(clock.sync())
        uptime += 90_000
        assertEquals(t0 + 90_000, clock.now()) // the phone's own clock is never looked at

        // The phone restarts: uptime starts over, offline at first.
        uptime = 100
        internet = null
        val after = TrustedClock({ uptime }, { internet })
        assertEquals(false, after.sync())
        assertNull(after.now())
        internet = t0 + 3_600_000
        after.sync()
        assertEquals(ChestStatus.Locked(day - 3_600_000), ChestStatus.of(t0, after.now()))
    }

    @Test
    fun `the later opening counts across phones and survives the cloud save`() {
        val here = SaveGame(PlayerProfile(chestOpenedAt = t0))
        val there = SaveGame(PlayerProfile(chestOpenedAt = t0 + 5))
        assertEquals(t0 + 5, SaveMerge.merge(SaveGame.FRESH, here, there).profile.chestOpenedAt)
        assertEquals(here, SaveCodec.fromMap(SaveCodec.toMap(here)))
    }

    @Test
    fun `owned items are never given again`() {
        val candy = ChestRewards.Entry(1000, ChestReward.Item("theme.candy"))
        val coins = ChestRewards.Entry(1, ChestReward.Coins(7))
        assertEquals(candy.reward, ChestRewards.pick(PlayerProfile(), Random(1), listOf(candy, coins)))
        val owner = PlayerProfile(ownedItemIds = setOf("theme.candy"))
        assertEquals(coins.reward, ChestRewards.pick(owner, Random(1), listOf(candy, coins)))
        assertEquals(ChestRewards.FALLBACK, ChestRewards.pick(owner, Random(1), listOf(candy)))
    }
}
