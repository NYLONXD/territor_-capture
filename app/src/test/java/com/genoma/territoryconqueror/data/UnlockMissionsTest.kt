package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.cloud.SaveCodec
import com.genoma.territoryconqueror.cloud.SaveGame
import com.genoma.territoryconqueror.cloud.SaveMerge
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.store.StoreCatalog
import com.genoma.territoryconqueror.theme.GameThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlockMissionsTest {

    private val cat = StoreCatalog.forCharacter("cat")!!
    private val frog = StoreCatalog.forCharacter("frog")!!
    private val meadow = StoreCatalog.forMap("meadow")!!

    private fun PlayerProfile.play(times: Int, won: Boolean = false) =
        (1..times).fold(this) { p, _ -> p.withMatch(0, testMatch(won = won), PlayerIds.HUMAN, today = 100) }

    @Test
    fun `the list is sound, and a new player starts with one of everything`() {
        assertEquals(UnlockMissions.all.size, UnlockMissions.all.map { it.id }.toSet().size)
        for (mission in UnlockMissions.all) {
            assertTrue(mission.target > 0)
            val item = StoreCatalog.byId(mission.itemId ?: continue)
            assertNotNull("${mission.id} unlocks nothing", item)
            assertEquals("${item!!.id} is for sale and locked", 0, item.price)
        }
        val fresh = PlayerProfile()
        assertTrue(fresh.owns(StoreCatalog.forCharacter(GameCharacters.DEFAULT_ID)!!))
        assertTrue(fresh.owns(StoreCatalog.forTheme(GameThemes.DEFAULT_ID)!!))
        assertTrue(fresh.owns(StoreCatalog.forMap(GameMaps.DEFAULT_ID)!!))
        assertFalse(fresh.owns(cat))
        assertFalse(fresh.owns(meadow))
    }

    @Test
    fun `winning a match unlocks Whisker, once`() {
        val lost = PlayerProfile().play(1)
        assertFalse(lost.owns(cat))
        val won = lost.play(1, won = true)
        assertTrue(won.owns(cat))
        assertTrue(UnlockMissions.forItem(cat.id) in won.unlocksToShow)
        val seen = won.withUnlockSeen("unlock-cat").play(1, won = true)
        assertTrue(seen.unlocksToShow.none { it.id == "unlock-cat" })
        assertTrue(seen.owns(cat))
    }

    @Test
    fun `progress is kept from day to day and one match can unlock several things`() {
        val nine = PlayerProfile().play(9)
        assertEquals(9, nine.progress(UnlockMissions.forItem(meadow.id)!!))
        val ten = nine.withMatch(0, testMatch(won = true), PlayerIds.HUMAN, today = 101)
        assertTrue(ten.owns(meadow) && ten.owns(cat))
        assertTrue(ten.unlocksToShow.map { it.id }.containsAll(listOf("unlock-cat", "unlock-meadow")))
        assertFalse(ten.owns(frog))
    }

    @Test
    fun `a locked item can't be bought`() {
        val rich = PlayerProfile(coins = 9_999)
        assertTrue(rich.purchase(cat) is PurchaseResult.NeedsMission)
    }

    @Test
    fun `an account from before keeps the once free items, without popups`() {
        val old = SaveCodec.toMap(SaveGame(PlayerProfile(coins = 700, ownedItemIds = setOf("theme.candy")))) - "unlocks"
        val account = SaveCodec.fromMap(old)
        val merged = SaveMerge.merge(SaveGame.FRESH, SaveGame.FRESH, account).profile.settleUnlocks()
        for (id in UnlockMissions.ONCE_FREE) assertTrue(id, merged.owns(StoreCatalog.byId(id)!!))
        assertTrue("theme.candy" in merged.ownedItemIds)
        assertTrue(merged.play(20, won = true).unlocksToShow.isEmpty())
    }

    @Test
    fun `matches on two phones add up`() {
        val base = SaveGame(PlayerProfile().play(4))
        val here = SaveGame(base.profile.play(3))
        val there = SaveGame(base.profile.play(3))
        val merged = SaveMerge.merge(base, here, there).profile
        assertEquals(10, merged.unlocks.career.matches)
        assertTrue(merged.settleUnlocks().owns(meadow))
    }

    @Test
    fun `unlock progress survives the cloud save`() {
        val save = SaveGame(PlayerProfile().play(3, won = true).withUnlockSeen("unlock-cat"))
        assertEquals(save, SaveCodec.fromMap(SaveCodec.toMap(save)))
    }
}
