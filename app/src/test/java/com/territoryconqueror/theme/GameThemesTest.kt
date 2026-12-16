package com.territoryconqueror.theme

import com.territoryconqueror.core.model.PlayerIds
import com.territoryconqueror.game.render.ColorMath
import com.territoryconqueror.game.render.PlayerPalette
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class GameThemesTest {

    /**
     * A frozen copy of the colours the game used before themes existed (the old `PlayerPalette`
     * object and `TcColors` constants). Never update these numbers: they are the reference that
     * proves the Midnight theme still looks exactly the same.
     */
    private object Original {
        const val SCREEN = 0xFF070A12.toInt()
        const val BOARD_PLATE = 0xFF0B101B.toInt()
        const val BOARD_OUTLINE = 0xFF1C2538.toInt()
        const val NEUTRAL_TILE = 0xFF141B29.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
        val PLAYER = intArrayOf(0xFF2EC9F0.toInt(), 0xFFFF6A5C.toInt(), 0xFFFFC145.toInt(), 0xFFA98BFF.toInt())
        val TERRITORY = IntArray(4) { ColorMath.lerp(NEUTRAL_TILE, PLAYER[it], 0.52f) }
        val FLASH = IntArray(4) { ColorMath.lerp(PLAYER[it], WHITE, 0.55f) }
        val TRAIL_CORE = IntArray(4) { ColorMath.lerp(PLAYER[it], WHITE, 0.22f) }
        const val TRAIL_GLOW_ALPHA = 64

        // TcColors
        const val SURFACE = 0xFF0D121E.toInt()
        const val SURFACE_RAISED = 0xFF121827.toInt()
        const val STROKE = 0x14FFFFFF
        const val STROKE_STRONG = 0x26FFFFFF
        const val TEXT_PRIMARY = 0xFFEDF2FA.toInt()
        const val TEXT_SECONDARY = 0xFF9AA4B8.toInt()
        const val TEXT_MUTED = 0xFF5E6980.toInt()
        const val ON_ACCENT = 0xFF041318.toInt()
        const val SCRIM = 0xCC05070D.toInt()
    }

    @Test
    fun `Midnight board colours are exactly the original ones`() {
        val palette = PlayerPalette(GameThemes.Midnight)
        assertEquals(Original.SCREEN, palette.screen)
        assertEquals(Original.BOARD_PLATE, palette.boardPlate)
        assertEquals(Original.BOARD_OUTLINE, palette.boardOutline)
        assertEquals(Original.NEUTRAL_TILE, palette.neutralTile)
        assertArrayEquals(Original.PLAYER, palette.player)
        assertArrayEquals(Original.TERRITORY, palette.territory)
        assertArrayEquals(Original.FLASH, palette.flash)
        assertArrayEquals(Original.TRAIL_CORE, palette.trailCore)
        assertEquals(Original.TRAIL_GLOW_ALPHA, GameThemes.Midnight.board.trailGlowAlpha)
        for (id in 0 until PlayerIds.MAX) {
            assertEquals(Original.TERRITORY[id], palette.territoryColor(id))
        }
        assertEquals(Original.NEUTRAL_TILE, palette.territoryColor(PlayerIds.NEUTRAL))
    }

    @Test
    fun `Midnight UI colours are exactly the original ones`() {
        val ui = GameThemes.Midnight.ui
        assertEquals(Original.SCREEN, ui.background) // TcColors.Background was the board's screen colour
        assertEquals(Original.SURFACE, ui.surface)
        assertEquals(Original.SURFACE_RAISED, ui.surfaceRaised)
        assertEquals(Original.STROKE, ui.stroke)
        assertEquals(Original.STROKE_STRONG, ui.strokeStrong)
        assertEquals(Original.TEXT_PRIMARY, ui.textPrimary)
        assertEquals(Original.TEXT_SECONDARY, ui.textSecondary)
        assertEquals(Original.TEXT_MUTED, ui.textMuted)
        assertEquals(Original.ON_ACCENT, ui.onAccent)
        assertEquals(Original.SCRIM, ui.scrim)
        // The primary button and Material's primary colour were the human player's colour.
        assertEquals(Original.PLAYER[0], ui.accent)
        // The urgent timer and error messages used Ember.
        assertEquals(Original.PLAYER[1], ui.warning)
        assertEquals(false, GameThemes.Midnight.isLight)
    }

    @Test
    fun `every theme has one colour set per player and a unique id`() {
        for (theme in GameThemes.all) {
            assertEquals("${theme.id} players", PlayerIds.MAX, theme.players.size)
        }
        assertEquals(GameThemes.all.size, GameThemes.all.map { it.id }.toSet().size)
    }

    @Test
    fun `lookup by id falls back to the default theme`() {
        assertSame(GameThemes.Midnight, GameThemes.byId("midnight"))
        assertSame(GameThemes.Default, GameThemes.byId("no-such-theme"))
        assertNull(GameThemes.byIdOrNull("no-such-theme"))
        assertSame(GameThemes.Default, GameThemes.byId(GameThemes.DEFAULT_ID))
    }
}
