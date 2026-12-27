package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.cloud.SaveGame
import com.genoma.territoryconqueror.cloud.SaveMerge
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.tutorial.TutorialConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialRecordTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** One phone. [start] is a start of the app, as AppContainer does it. */
    private inner class Phone {
        val settingsStore = MemoryDataStore()
        val profileStore = MemoryDataStore()
        val statsStore = MemoryDataStore()
        val settings = SettingsRepository(settingsStore, scope)
        val profiles = ProfileRepository(profileStore, scope)
        val stats = StatsRepository(statsStore)
        val record = TutorialRecord(settings, profiles, stats)

        suspend fun start() = apply {
            profiles.startUnlocks(playedBefore = settings.hasSavedAnything())
            settings.startTutorial()
        }

        suspend fun coins() = profiles.load().coins

        /** What signing out does to this phone (CloudSave.signOut). */
        suspend fun signOut() {
            profiles.change { PlayerProfile() }
            stats.change { PlayerStats() }
            settings.changeLook { PlayerLook() }
        }
    }

    private val starter = PlayerProfile.STARTER_COINS
    private val reward = TutorialConfig.REWARD_COINS

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `a new player needs it, also after closing the app midway`() = runBlocking {
        val phone = Phone().start()
        assertTrue(phone.record.isNeeded())
        phone.settings.setSignInPromptShown(true) // "Play as guest"
        phone.start() // closed in the middle of the tutorial, and opened again
        assertTrue(phone.record.isNeeded())
        assertTrue("a new player starts without the once free items", phone.profiles.load().ownedItemIds.isEmpty())
    }

    @Test
    fun `someone who used the app before this version never sees it by itself`() = runBlocking {
        val phone = Phone()
        phone.settings.setSignInPromptShown(true) // all an older version saved
        phone.start()
        assertFalse(phone.record.isNeeded())
        phone.start()
        assertFalse(phone.record.isNeeded())
    }

    @Test
    fun `someone who has finished a match doesn't need it, solo or online`() = runBlocking {
        val solo = Phone().start()
        solo.stats.recordMatch(testMatch())
        assertFalse(solo.record.isNeeded())

        val online = Phone().start()
        online.profiles.recordMatch(10, testMatch(), PlayerIds.HUMAN, today = 20_000L)
        assertFalse(online.record.isNeeded())
    }

    @Test
    fun `skipping finishes it without the coins, which a replay still earns`() = runBlocking {
        val phone = Phone().start()
        phone.record.skip()
        assertFalse(phone.record.isNeeded())
        assertEquals(starter, phone.coins())
        assertEquals(reward, phone.record.complete())
        assertEquals(starter + reward, phone.coins())
    }

    @Test
    fun `the coins are paid once, however often it is finished`() = runBlocking {
        val phone = Phone().start()
        val paid = List(5) { async(Dispatchers.Default) { phone.record.complete() } }.awaitAll()
        assertEquals(reward, paid.sum())
        assertEquals("a replay", 0, phone.record.complete())
        assertEquals("a skipped replay", starter + reward, phone.record.skip().let { phone.coins() })
        assertFalse(phone.record.isNeeded())
    }

    @Test
    fun `only the wallet changes, no match, mission or record`() = runBlocking {
        val phone = Phone().start()
        val before = phone.profiles.load()
        phone.record.complete()
        val after = phone.profiles.load()
        assertEquals(PlayerStats(), phone.stats.load())
        assertEquals(before.missions, after.missions)
        assertEquals(before.unlocks, after.unlocks)
    }

    @Test
    fun `signing out doesn't bring back the tutorial or its coins`() = runBlocking {
        val phone = Phone().start()
        phone.record.complete()
        val account = SaveGame(phone.profiles.load())
        phone.signOut()
        assertFalse(phone.record.isNeeded())
        assertEquals(0, phone.record.complete())
        assertEquals(starter, phone.coins())

        // Signing in again adds nothing and takes nothing.
        val merged = SaveMerge.merge(SaveGame.FRESH, SaveGame(phone.profiles.load()), account)
        assertEquals(starter + reward, merged.profile.coins)
    }

    @Test
    fun `on another phone, signing in brings the finished tutorial along`() = runBlocking {
        val account = SaveGame(PlayerProfile(coins = 400, lifetimeCoins = 350, tutorialDone = true, tutorialPaid = true))
        val phone = Phone().start()
        assertTrue("as a guest", phone.record.isNeeded())
        phone.profiles.change { SaveMerge.profile(PlayerProfile(), it, account.profile) }
        assertFalse(phone.record.isNeeded())
        assertEquals(0, phone.record.complete())
        assertEquals(400, phone.coins())
    }
}
