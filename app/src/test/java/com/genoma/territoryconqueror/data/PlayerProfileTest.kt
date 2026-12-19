package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.store.StoreCategory
import com.genoma.territoryconqueror.store.StoreItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerProfileTest {

    private val free = StoreItem("test.free", StoreCategory.THEMES, "Free", "", price = 0)
    private val cheap = StoreItem("test.cheap", StoreCategory.THEMES, "Cheap", "", price = 60)
    private val dear = StoreItem("test.dear", StoreCategory.THEMES, "Dear", "", price = 400)

    @Test
    fun `a new player has starter coins and owns only free items`() {
        val profile = PlayerProfile()
        assertEquals(PlayerProfile.STARTER_COINS, profile.coins)
        assertEquals(0, profile.lifetimeCoins)
        assertTrue(profile.owns(free))
        assertFalse(profile.owns(cheap))
    }

    @Test
    fun `buying spends coins and adds the item`() {
        val result = PlayerProfile(coins = 100).purchase(cheap)
        result as PurchaseResult.Purchased
        assertEquals(40, result.profile.coins)
        assertTrue(result.profile.owns(cheap))
        assertEquals("spending doesn't lower lifetime coins", 0, result.profile.lifetimeCoins)
    }

    @Test
    fun `can't buy without enough coins`() {
        val result = PlayerProfile(coins = 100).purchase(dear)
        assertEquals(PurchaseResult.NotEnoughCoins(missing = 300), result)
    }

    @Test
    fun `can't buy the same thing twice, or a free item`() {
        val owner = PlayerProfile(coins = 500, ownedItemIds = setOf(cheap.id))
        assertSame(PurchaseResult.AlreadyOwned, owner.purchase(cheap))
        assertSame(PurchaseResult.AlreadyOwned, owner.purchase(free))
    }

    @Test
    fun `rewards add to coins and lifetime coins`() {
        val after = PlayerProfile(coins = 10, lifetimeCoins = 50).withReward(35)
        assertEquals(45, after.coins)
        assertEquals(85, after.lifetimeCoins)
        val same = PlayerProfile(coins = 10)
        assertSame(same, same.withReward(0))
        assertSame(same, same.withReward(-5))
    }

    @Test
    fun `levels start at 100, 300, 600 and 1000 XP`() {
        assertEquals(LevelProgress(1, 0, 100), Levels.progress(0))
        assertEquals(LevelProgress(1, 99, 100), Levels.progress(99))
        assertEquals(LevelProgress(2, 0, 200), Levels.progress(100))
        assertEquals(LevelProgress(2, 199, 200), Levels.progress(299))
        assertEquals(3, Levels.progress(300).level)
        assertEquals(4, Levels.progress(600).level)
        assertEquals(5, Levels.progress(1000).level)
        assertEquals(1, Levels.progress(-20).level)
        assertEquals(0.5f, Levels.progress(200).fraction, 1e-6f) // level 2 runs from 100 to 300
    }
}
