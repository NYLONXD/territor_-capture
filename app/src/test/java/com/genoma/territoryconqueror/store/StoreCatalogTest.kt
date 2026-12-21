package com.genoma.territoryconqueror.store

import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.theme.GameThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreCatalogTest {

    @Test
    fun `every theme can be found in the store`() {
        for (theme in GameThemes.all) {
            val item = StoreCatalog.forTheme(theme.id)
            assertNotNull("${theme.id} has no store listing", item)
            assertEquals(theme.id, item!!.themeId)
            assertEquals(StoreCategory.THEMES, item.category)
        }
        assertEquals(GameThemes.all.size, StoreCatalog.themes.size)
    }

    @Test
    fun `every map can be found in the store, the classic page and one more are free`() {
        for (map in GameMaps.all) {
            val item = StoreCatalog.forMap(map.id)
            assertNotNull("${map.id} has no store listing", item)
            assertEquals(map.id, item!!.mapId)
            assertEquals(StoreCategory.MAPS, item.category)
        }
        assertEquals(GameMaps.all.size, StoreCatalog.maps.size)
        assertTrue(StoreCatalog.forMap(GameMaps.DEFAULT_ID)!!.isFree)
        assertTrue(StoreCatalog.maps.count { it.isFree } >= 2)
        assertTrue(StoreCatalog.maps.any { it.rarity == Rarity.LEGENDARY })
    }

    @Test
    fun `item ids are unique and prices are never negative`() {
        assertEquals(StoreCatalog.all.size, StoreCatalog.all.map { it.id }.toSet().size)
        for (item in StoreCatalog.all) assertTrue("${item.id} has a negative price", item.price >= 0)
    }

    @Test
    fun `the default theme and Midnight are free`() {
        // Everyone starts on the default; Midnight was the only look before themes, so players
        // who were using it keep it.
        assertTrue(StoreCatalog.forTheme(GameThemes.DEFAULT_ID)!!.isFree)
        assertTrue(StoreCatalog.forTheme(GameThemes.Midnight.id)!!.isFree)
    }

    @Test
    fun `every character can be found in the store, and a few are free`() {
        for (character in GameCharacters.all) {
            val item = StoreCatalog.forCharacter(character.id)
            assertNotNull("${character.id} has no store listing", item)
            assertEquals(character.id, item!!.characterId)
        }
        assertTrue(StoreCatalog.forCharacter(GameCharacters.DEFAULT_ID)!!.isFree)
        assertTrue(StoreCatalog.characters.count { it.isFree } >= 3)
        assertTrue(StoreCatalog.characters.any { !it.isFree })
    }

    @Test
    fun `at least one theme is for sale`() {
        assertTrue(StoreCatalog.themes.any { !it.isFree })
    }

    @Test
    fun `free items are common, and a higher rarity always costs more`() {
        for (item in StoreCatalog.all) {
            assertEquals("${item.id}: free if and only if common", item.isFree, item.rarity == Rarity.COMMON)
        }
        for (items in listOf(StoreCatalog.characters, StoreCatalog.maps, StoreCatalog.themes)) {
            for (a in items) for (b in items) {
                if (a.rarity < b.rarity) assertTrue("${a.id} (${a.rarity}) costs less than ${b.id} (${b.rarity})", a.price < b.price)
            }
        }
        assertTrue(StoreCatalog.characters.any { it.rarity == Rarity.LEGENDARY })
    }

    @Test
    fun `paid characters have a perk and free ones none`() {
        for (item in StoreCatalog.characters) {
            assertEquals("${item.id}: a perk if and only if it costs coins", !item.isFree, !item.perk.isNone)
        }
        for (id in CharacterPerks.ids) assertNotNull("perk for unknown character $id", GameCharacters.byIdOrNull(id))
    }

    @Test
    fun `the store lists cheapest first`() {
        for (items in listOf(StoreCatalog.characters, StoreCatalog.maps, StoreCatalog.themes)) {
            assertEquals(items.sortedBy { it.price }, items)
        }
    }
}
