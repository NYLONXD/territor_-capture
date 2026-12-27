package com.genoma.territoryconqueror.game.render

import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.theme.GameThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The page's border and the pattern on land, on every map in every theme. */
class ArenaLookTest {

    private fun everywhere(check: (name: String, palette: PlayerPalette) -> Unit) {
        for (map in GameMaps.all) for (theme in GameThemes.all) check("${map.id} in ${theme.id}", PlayerPalette(theme, map))
    }

    @Test
    fun `the border is easy to see against the page`() = everywhere { name, palette ->
        val difference = ColorMath.deltaE(palette.border, palette.neutralTile)
        assertTrue("$name: ΔE %.1f".format(difference), difference >= 20.0)
    }

    @Test
    fun `the pattern on land is there, but soft`() = everywhere { name, palette ->
        for (id in 0 until PlayerIds.MAX) {
            val difference = ColorMath.deltaE(palette.landMark[id], palette.territory[id])
            assertTrue("$name, player $id: ΔE %.1f".format(difference), difference in 3.0..10.0)
        }
    }

    @Test
    fun `the pattern keeps everyone's land apart`() = everywhere { name, palette ->
        for (a in 0 until PlayerIds.MAX) for (b in 0 until PlayerIds.MAX) {
            if (a == b) continue
            val difference = ColorMath.deltaE(palette.landMark[a], palette.territory[b])
            assertTrue("$name, players $a and $b: ΔE %.1f".format(difference), difference >= 12.0)
        }
    }

    @Test
    fun `the camera eases the same at any frame rate and never overshoots`() {
        fun after(fps: Int): Float {
            var at = 0f
            repeat(fps) { at = eased(at, 10f, 1f / fps, 1.6f) }
            return at
        }
        assertEquals(after(60), after(30), 0.01f)
        assertEquals(after(60), after(120), 0.01f)
        assertTrue(after(60) in 7f..9f)
        assertEquals("a long wait lands on it", 10f, eased(0f, 10f, 100f, 1.6f), 0.001f)
        assertEquals("no time, no move", 3f, eased(3f, 10f, 0f, 1.6f), 0f)
    }
}
