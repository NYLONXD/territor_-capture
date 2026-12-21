package com.genoma.territoryconqueror.map

import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.game.render.ColorMath
import com.genoma.territoryconqueror.game.render.PlayerPalette
import com.genoma.territoryconqueror.theme.GameThemes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GameMapsTest {

    private val maps = GameMaps.all.filter { !it.isClassic }

    @Test
    fun `ids are unique and the default is the classic page`() {
        assertEquals(GameMaps.all.size, GameMaps.all.map { it.id }.toSet().size)
        assertSame(GameMaps.Classic, GameMaps.byId(GameMaps.DEFAULT_ID))
        assertTrue(GameMaps.Classic.isClassic)
        assertTrue(maps.size >= 5)
    }

    @Test
    fun `unknown ids fall back to the classic page`() {
        assertNull(GameMaps.byIdOrNull("moon"))
        assertSame(GameMaps.Default, GameMaps.byId("moon"))
    }

    @Test
    fun `on the classic page every theme looks exactly as it did before maps`() {
        for (theme in GameThemes.all) {
            val before = PlayerPalette(theme)
            val now = PlayerPalette(theme, GameMaps.Classic)
            assertEquals(theme.board.screen, now.screen)
            assertEquals(theme.board.outline, now.boardOutline)
            assertEquals(theme.board.neutralTile, now.neutralTile)
            assertEquals(theme.board.marker, now.marker)
            assertArrayEquals(IntArray(PlayerIds.MAX) { theme.players[it].land }, now.territory)
            assertArrayEquals(before.flash, now.flash)
            assertEquals(0, now.inkLine)
            assertTrue(!now.trailOutlined)
        }
    }

    @Test
    fun `everyone's land stands out from the ground on every map, in every theme`() {
        for (map in maps) for (theme in GameThemes.all) {
            val palette = PlayerPalette(theme, map)
            for (id in 0 until PlayerIds.MAX) {
                val difference = ColorMath.deltaE(palette.territory[id], palette.neutralTile)
                assertTrue(
                    "${map.id} in ${theme.id}: player $id's land is too close to the ground (ΔE %.1f)".format(difference),
                    difference >= MIN_LAND_DIFFERENCE,
                )
            }
        }
    }

    @Test
    fun `players' lands stay apart on every map, in every theme`() {
        for (map in maps) for (theme in GameThemes.all) {
            val land = PlayerPalette(theme, map).territory
            for (a in 0 until PlayerIds.MAX) for (b in a + 1 until PlayerIds.MAX) {
                val difference = ColorMath.deltaE(land[a], land[b])
                assertTrue(
                    "${map.id} in ${theme.id}: players $a and $b look alike (ΔE %.1f)".format(difference),
                    difference >= MIN_PLAYER_DIFFERENCE,
                )
            }
        }
    }

    @Test
    fun `the ring around your head shows on every map`() {
        for (map in maps) {
            val board = map.board!!
            val contrast = ColorMath.contrast(board.marker, board.neutralTile)
            assertTrue("${map.id}: marker contrast %.2f".format(contrast), contrast >= 3.0)
        }
    }

    @Test
    fun `land is mostly the player's colour`() {
        for (map in maps) assertTrue("${map.id}: landMix ${map.landMix}", map.landMix in 0.75f..0.95f)
    }

    @Test
    fun `colour difference is zero for one colour and large for black and white`() {
        assertEquals(0.0, ColorMath.deltaE(0xFF36A9F7.toInt(), 0xFF36A9F7.toInt()), 1e-9)
        assertEquals(100.0, ColorMath.deltaE(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.5)
    }

    private companion object {
        const val MIN_LAND_DIFFERENCE = 25.0
        const val MIN_PLAYER_DIFFERENCE = 15.0
    }
}
