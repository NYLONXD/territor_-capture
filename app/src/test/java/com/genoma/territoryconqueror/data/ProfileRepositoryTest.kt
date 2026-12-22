package com.genoma.territoryconqueror.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.store.StoreCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps preferences in memory and, like the real DataStore, runs one update at a time. (The real one
 * cannot save twice to the same file in a unit test on Windows: it can't replace the old file there.)
 */
private class MemoryDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    private val lock = Mutex()
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        lock.withLock { transform(state.value).also { state.value = it } }
}

class ProfileRepositoryTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store = MemoryDataStore()
    private val repository = ProfileRepository(store, scope)

    // Two items at the same price (whatever the store asks for them).
    private val candy = StoreCatalog.forTheme("candy")!!
    private val forest = StoreCatalog.forTheme("forest")!!
    private val today = 20_000L

    @After
    fun tearDown() = scope.cancel()

    private suspend fun earn(coins: Int) = repository.recordMatch(coins, testMatch(), PlayerIds.HUMAN, today)

    /** What a fresh start of the app would read from the store. */
    private suspend fun saved(): PlayerProfile {
        val fresh = ProfileRepository(store, scope)
        val expected = store.data.first() // the flow below starts with defaults until this has been read
        return fresh.profile.first { it != PlayerProfile() || expected == emptyPreferences() }
    }

    @Test
    fun `match coins are added to the starter coins and saved`() = runBlocking {
        earn(50)
        val after = saved()
        assertEquals(PlayerProfile.STARTER_COINS + 50, after.coins)
        assertEquals(50, after.lifetimeCoins)
        assertEquals(1, after.missions.matches)
        assertEquals(today, after.missions.day)
    }

    @Test
    fun `a purchase is saved and can't be repeated`() = runBlocking {
        earn(candy.price) // the starter coins are left over
        val first = repository.purchase(candy)
        first as PurchaseResult.Purchased
        assertEquals(PlayerProfile.STARTER_COINS, first.profile.coins)
        assertSame(PurchaseResult.AlreadyOwned, repository.purchase(candy))
        assertTrue(saved().owns(candy))
    }

    @Test
    fun `two purchases at the same moment can't spend the same coins twice`() = runBlocking {
        assertEquals(candy.price, forest.price)
        earn(candy.price - PlayerProfile.STARTER_COINS) // enough for one of the two themes, not both
        val results = listOf(
            async { repository.purchase(candy) },
            async { repository.purchase(forest) },
        ).awaitAll()
        assertEquals(1, results.count { it is PurchaseResult.Purchased })
        assertTrue(results.any { it is PurchaseResult.NotEnoughCoins })
        assertEquals(0, saved().coins)
    }

    @Test
    fun `a phone from before unlock missions keeps the once free items`() = runBlocking {
        val old = MemoryDataStore()
        old.edit { it[intPreferencesKey("coins")] = 640 } // all an old version saved
        val upgraded = ProfileRepository(old, scope)
        upgraded.startUnlocks(playedBefore = true)
        val profile = upgraded.load()
        assertEquals(640, profile.coins)
        assertTrue(profile.ownedItemIds.containsAll(UnlockMissions.ONCE_FREE))
        assertTrue(profile.unlocksToShow.isEmpty())

        // Used before, but without a finished match: nothing in the profile, only settings.
        val unplayed = ProfileRepository(MemoryDataStore(), scope)
        unplayed.startUnlocks(playedBefore = true)
        assertTrue(unplayed.load().ownedItemIds.containsAll(UnlockMissions.ONCE_FREE))
    }

    @Test
    fun `a new phone starts locked, stays so after restarts, and shows a popup until it is closed`() = runBlocking {
        repository.startUnlocks(playedBefore = false)
        ProfileRepository(store, scope).startUnlocks(playedBefore = true) // next start: settings exist by now
        assertTrue(repository.load().ownedItemIds.isEmpty())

        repository.recordMatch(10, testMatch(won = true), PlayerIds.HUMAN, today)
        assertTrue(ProfileRepository(store, scope).load().unlocksToShow.any { it.id == "unlock-cat" })
        repository.markUnlockSeen("unlock-cat")
        assertTrue(ProfileRepository(store, scope).load().unlocksToShow.none { it.id == "unlock-cat" })
    }

    @Test
    fun `the chest opens once however often it is tapped, and stays shut after a restart`() = runBlocking {
        val now = 1_790_000_000_000L
        val found = List(5) { async(Dispatchers.Default) { repository.openChest(now) } }.awaitAll()
        assertEquals(1, found.count { it != null })
        val restarted = ProfileRepository(store, scope)
        assertEquals(now, restarted.load().chestOpenedAt)
        assertEquals(null, restarted.openChest(now + ChestRewards.COOLDOWN_MS - 1))
        assertTrue(restarted.openChest(now + ChestRewards.COOLDOWN_MS) != null)
    }

    @Test
    fun `tapping Collect twice pays once`() = runBlocking {
        List(5) { async(Dispatchers.Default) { repository.claimDaily(today) } }.awaitAll()
        val after = saved()
        assertEquals(PlayerProfile.STARTER_COINS + DailyReward.COINS[0], after.coins)
        assertEquals(1, after.dailyStreak)
        assertEquals(today, after.lastDailyClaim)
    }

    @Test
    fun `a match reports a mission once, and its reward is paid once`() = runBlocking {
        // Find a day that asks for one victory.
        val day = (today..today + 500).first { d -> Missions.forDay(d).any { it.id == "win1" } }
        val win = Missions.forDay(day).first { it.id == "win1" }
        val done = repository.recordMatch(10, testMatch(won = true), PlayerIds.HUMAN, day)
        assertTrue(win in done)
        assertTrue("already done", win !in repository.recordMatch(10, testMatch(won = true), PlayerIds.HUMAN, day))

        val before = saved().coins
        repository.claimMission(win, day)
        repository.claimMission(win, day)
        val after = saved()
        assertEquals(before + win.reward, after.coins)
        assertEquals(setOf("win1"), after.missions.collected)
        assertEquals(2, after.missions.wins)
    }
}
