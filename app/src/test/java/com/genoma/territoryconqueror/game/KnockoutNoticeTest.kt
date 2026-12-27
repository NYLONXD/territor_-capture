package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.model.EliminationReason
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.PlayerIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KnockoutNoticeTest {

    private val names = listOf("You", "Ember", "Saffron", "Iris")
    private val characters = listOf("cat", "fox", "bee", "frog")

    private fun out(id: Int, by: Int) = GameEvent.PlayerEliminated(id, by, EliminationReason.TRAIL_CUT)
    private fun notice(vararg events: GameEvent, me: Int = 0, tick: Int = 100) =
        KnockoutNotice.from(events.toList(), me, names, characters, tick)

    private fun rivals(notice: KnockoutNotice?) = (notice as KnockoutNotice.YouGot).rivals

    @Test
    fun `names the rival you got`() {
        assertEquals(listOf(KnockoutNotice.Rival(1, "Ember", "fox")), rivals(notice(GameEvent.MatchStarted, out(1, by = 0))))
        assertEquals(listOf("Ember", "Iris"), rivals(notice(out(1, by = 0), out(3, by = 0))).map { it.name })
    }

    @Test
    fun `online, you can be any player`() {
        assertEquals("You", rivals(notice(out(0, by = 2), me = 2)).single().name)
    }

    @Test
    fun `says who got you`() {
        assertEquals(KnockoutNotice.YouAreOut("Ember got you", 100), notice(out(0, by = 1)))
        assertEquals(KnockoutNotice.YouAreOut("You ran into your own line", 100), notice(out(0, by = 0)))
        assertEquals(KnockoutNotice.YouAreOut(null, 100), notice(out(0, by = PlayerIds.NONE)))
    }

    @Test
    fun `going down together, being out is the news`() {
        assertEquals("Ember got you", (notice(out(1, by = 0), out(0, by = 1)) as KnockoutNotice.YouAreOut).how)
    }

    @Test
    fun `other players' knockouts are not about you`() {
        assertNull(notice(out(1, by = 2)))
        assertNull(notice(GameEvent.MatchStarted))
    }

    @Test
    fun `the same news twice is shown twice`() {
        assertNotEquals(notice(out(1, by = 0), tick = 100), notice(out(1, by = 0), tick = 160))
    }
}
