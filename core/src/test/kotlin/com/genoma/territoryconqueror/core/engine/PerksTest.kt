package com.genoma.territoryconqueror.core.engine

import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.Perk
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_ONE
import com.genoma.territoryconqueror.core.model.PlayerIds.AI_TWO
import com.genoma.territoryconqueror.core.model.PlayerIds.HUMAN
import com.genoma.territoryconqueror.testutil.Scenario
import com.genoma.territoryconqueror.testutil.assertConsistent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2

/** Each perk, side by side with a character that has none. */
class PerksTest {

    private val none = Perk.NONE
    private fun perk(id: String) = CharacterPerks.of(id)

    @Test
    fun `the free characters have no perk, every other one has a small one`() {
        for (id in listOf("dot", "cat", "frog")) assertTrue(id, CharacterPerks.of(id).isNone)
        for (id in CharacterPerks.ids) {
            val p = CharacterPerks.of(id)
            assertTrue("$id has a name and a description", p.name.isNotBlank() && p.description.isNotBlank())
            assertTrue("$id: at most 15% faster", p.speed in 1f..1.15f && p.rimSpeed in 1f..1.15f)
            assertTrue("$id: at most 25% tighter turns", p.turnRate in 1f..1.25f)
            assertTrue("$id: at most 35% wider line", p.lineWidth in 1f..1.35f)
        }
    }

    /** The human runs right for [cells] cells from inside a big home. */
    private fun runRight(perk: Perk, cells: Int): Float {
        val s = Scenario(perks = listOf(perk))
        s.park(AI_ONE, 80, 80)
        s.park(AI_TWO, 80, 20)
        s.own(HUMAN, 10, 30, 90, 70)
        s.place(HUMAN, 15f, 50f, Heading.RIGHT)
        s.cells(cells)
        return s.player(HUMAN).x
    }

    @Test
    fun `Boost moves 8 percent faster`() {
        val plain = runRight(none, 40) - 15f
        val rocket = runRight(perk("rocket"), 40) - 15f
        assertEquals(1.08f, rocket / plain, 0.01f)
    }

    @Test
    fun `Quick turns turn tighter`() {
        fun headingAfterTurning(perk: Perk): Float {
            val s = Scenario(perks = listOf(perk))
            s.park(AI_ONE, 80, 80)
            s.park(AI_TWO, 80, 20)
            s.own(HUMAN, 10, 30, 90, 70)
            s.place(HUMAN, 30f, 50f, Heading.RIGHT)
            s.steer[HUMAN].next = Heading.DOWN
            s.steps(6)
            return s.player(HUMAN).heading
        }
        assertEquals(1.25f, headingAfterTurning(perk("ninja")) / headingAfterTurning(none), 0.01f)
    }

    @Test
    fun `Wide line claims a wider border with the same loop`() {
        fun cellsAfterLoop(perk: Perk): Int {
            val s = Scenario(perks = listOf(perk))
            s.park(AI_ONE, 80, 80)
            s.park(AI_TWO, 80, 20)
            s.own(HUMAN, 20, 40, 30, 60)
            // A slanted loop, as real ones are: on a line exactly along the grid a wider radius can
            // fall just short of the next row of cells.
            s.trail(HUMAN, 30f to 45f, 45f to 38f, 52f to 50f, 45f to 60f, 30f to 56f)
            s.steps(1)
            assertConsistent(s.world)
            return s.grid.ownedCount(HUMAN)
        }
        val plain = cellsAfterLoop(none)
        val beetle = cellsAfterLoop(perk("beetle"))
        assertTrue("beetle $beetle > plain $plain", beetle > plain + 15)
    }

    @Test
    fun `Big home starts with a bigger territory`() {
        val config = GameConfig()
        val idle = Array<Steering>(config.playerCount) { Steering { _, _ -> Heading.NONE } }
        val world = World(config, idle, perks = listOf(perk("bear")))
        val bear = world.grid.ownedCount(HUMAN)
        val plain = world.grid.ownedCount(AI_ONE)
        assertTrue("bear $bear vs $plain", bear > plain * 1.4f)
    }

    /**
     * The human runs right along y = 50 past the bottom of a U-shaped trail of AI_ONE's that hangs
     * down to [bottom]; AI_ONE's head is far away. Returns whether AI_ONE was cut.
     */
    private fun cutsTrailEndingAt(bottom: Float, perks: List<Perk>): Boolean {
        val s = Scenario(perks = perks)
        s.park(AI_TWO, 80, 80)
        s.park(AI_ONE, 80, 20)
        s.trail(AI_ONE, 45f to 25f, 45f to bottom, 49f to bottom, 49f to 25f, 60f to 25f)
        s.own(HUMAN, 20, 45, 30, 55)
        s.place(HUMAN, 30f, 50f, Heading.RIGHT)
        s.cells(30)
        return !s.player(AI_ONE).alive
    }

    @Test
    fun `Faint trail must be approached closer to be cut`() {
        // 1.8 cells away: close enough to cut a normal trail, not a ghost's.
        assertTrue(cutsTrailEndingAt(48.2f, listOf(none, none)))
        assertFalse(cutsTrailEndingAt(48.2f, listOf(none, perk("ghost"))))
    }

    @Test
    fun `Long arms cut from a little farther away`() {
        // 2.4 cells away: too far for a normal reach, close enough for an octopus.
        assertFalse(cutsTrailEndingAt(47.6f, listOf(none, none)))
        assertTrue(cutsTrailEndingAt(47.6f, listOf(perk("octopus"), none)))
    }

    @Test
    fun `Ice glide is faster along the edge of the page only`() {
        fun angleGlided(perk: Perk): Float {
            val s = Scenario(perks = listOf(perk))
            s.park(AI_ONE, 30, 30)
            s.park(AI_TWO, 30, 70)
            s.place(HUMAN, 50f + s.world.maxRadius, 50f, Heading.DOWN)
            s.steer[HUMAN].next = Heading.RIGHT // into the edge: glide along it
            s.steps(30)
            val p = s.player(HUMAN)
            return atan2(p.y - 50f, p.x - 50f)
        }
        assertEquals(1.15f, angleGlided(perk("penguin")) / angleGlided(none), 0.03f)
        assertEquals("no faster away from the edge", runRight(none, 30), runRight(perk("penguin"), 30), 1e-4f)
    }
}
