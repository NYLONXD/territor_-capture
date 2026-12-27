package com.genoma.territoryconqueror.tutorial

import com.genoma.territoryconqueror.core.ai.AiController
import com.genoma.territoryconqueror.core.ai.AiProfile
import com.genoma.territoryconqueror.core.input.HeadingInput
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.model.Player
import com.genoma.territoryconqueror.core.model.Trail
import com.genoma.territoryconqueror.game.render.Guides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** The whole tutorial on the real engine, with scripted thumbs on the joystick. */
class TutorialMatchTest {

    /** Where the thumb points right now. */
    private var thumb: () -> Float = { Heading.NONE }
    private val match = TutorialMatch(HeadingInput { thumb() }, listOf("You", "Ember"), listOf("dot", "cat"))
    private val events = ArrayList<GameEvent>()

    /** Every state shown, in order. */
    private val shown = ArrayList<TutorialState>()

    private val me: Player get() = match.world.players[PlayerIds.HUMAN]
    private val rival: Player get() = match.world.players[PlayerIds.AI_ONE]
    private val center: Float get() = match.world.grid.center

    private fun towards(x: Float, y: Float) = Heading.of(x - me.x, y - me.y)
    private fun fromHome() = hypot(me.x - center, me.y - center)
    private fun outwards() = if (fromHome() < 1f) Heading.RIGHT else towards(center + (me.x - center) * 9f, center + (me.y - center) * 9f)
    private fun homewards() = towards(center, center)
    private fun circling() = me.heading + 1f

    private fun frame() {
        match.advance(1.0 / 60, events)
        if (shown.lastOrNull() != match.state) shown += match.state
    }

    private fun play(seconds: Float, until: () -> Boolean = { false }): Boolean {
        repeat((seconds * 60).toInt()) {
            if (until()) return true
            frame()
        }
        return until()
    }

    private fun playTo(step: TutorialStep, seconds: Float = 20f) =
        assertTrue("$step, still ${match.state}", play(seconds) { match.state.step == step && match.state.cheer == null })

    /** Does what the tutorial asks, like a player who gets it right away. */
    private fun goodPlayer(): Float = when (match.state.cue) {
        TutorialCue.DRAG, TutorialCue.LEAVE -> outwards()
        TutorialCue.RETURN, TutorialCue.PROTECT -> if (me.trail.size < 30) outwards() + 0.8f else homewards()
        TutorialCue.CUT -> if (rival.hasTrail) (rival.trail.size / 2).let { towards(rival.trail.x(it), rival.trail.y(it)) } else circling()
        null -> if (fromHome() > 15f) homewards() else circling()
    }

    private fun reach(step: TutorialStep) {
        thumb = ::goodPlayer
        playTo(step, seconds = 90f)
    }

    // --- The way through -------------------------------------------------------------------------

    @Test
    fun `a player who does as asked goes through all six steps, one at a time`() {
        reach(TutorialStep.FINISH)
        assertEquals(TutorialStep.entries, shown.map { it.step }.distinct())
        assertEquals(listOf(TutorialCheer.CAPTURED, TutorialCheer.KNOCKED_OUT, TutorialCheer.SAFE), shown.mapNotNull { it.cheer }.distinct())
        assertTrue("asked for something or celebrated, never both", shown.none { it.cue != null && it.cheer != null })
        play(3f)
        assertEquals("the end stays", TutorialStep.FINISH, match.state.step)
        assertEquals("and you stand still behind the card", 0f, me.speed)
    }

    @Test
    fun `practice never reports a finished match, so nothing gets recorded`() {
        reach(TutorialStep.DANGER)
        thumb = { if (fromHome() < 40f) outwards() else circling() } // waits outside for the rival
        assertTrue("knocked out", play(60f) { !me.alive })
        play(3f)
        assertTrue(events.any { it is GameEvent.PlayerEliminated && it.playerId == PlayerIds.HUMAN })
        assertTrue(events.none { it is GameEvent.MatchFinished })
    }

    // --- 1. Move ---------------------------------------------------------------------------------

    @Test
    fun `you stand still until you touch the controls, and the hint keeps coming back`() {
        val x = me.x
        play(4.9f)
        assertEquals(TutorialState(), match.state)
        play(0.2f)
        assertEquals("after 5 seconds", 1, match.state.hint)
        play(5f)
        assertEquals("after 10", 2, match.state.hint)
        assertEquals(TutorialStep.MOVE, match.state.step)
        assertEquals(x, me.x)
    }

    @Test
    fun `about a second of walking is enough`() {
        play(2f)
        thumb = { Heading.UP }
        play(0.9f)
        assertEquals(TutorialStep.MOVE, match.state.step)
        play(0.2f)
        assertEquals(TutorialStep.DRAW, match.state.step)
        assertEquals(TutorialCue.LEAVE, match.state.cue)
    }

    // --- 2. Draw ---------------------------------------------------------------------------------

    @Test
    fun `walking around at home, it keeps asking to leave`() {
        thumb = ::circling
        play(12f)
        assertEquals(TutorialStep.DRAW, match.state.step)
        assertEquals(TutorialCue.LEAVE, match.state.cue)
        assertTrue(match.state.hint >= 2)
        thumb = ::outwards
        playTo(TutorialStep.CAPTURE, seconds = 3f)
        assertEquals(TutorialCue.RETURN, match.state.cue)
        assertEquals("a new step starts with a calm hint", 0, match.state.hint)
    }

    // --- 3. Capture ------------------------------------------------------------------------------

    @Test
    fun `any loop counts, and the percentage is what was really gained`() {
        reach(TutorialStep.CAPTURE)
        // Nothing like the usual loop: along the edge of the page and back from the other side.
        val from = match.world.grid.ownedPercent(PlayerIds.HUMAN)
        play(1.5f)
        thumb = { outwards() + 1.4f }
        play(4f)
        thumb = ::homewards
        assertTrue(play(6f) { match.state.cheer == TutorialCheer.CAPTURED })
        val gained = match.world.grid.ownedPercent(PlayerIds.HUMAN) - from
        assertTrue("a big one: $gained", gained > 5f)
        assertEquals(gained, match.state.gainedPercent, 0.01f)
    }

    @Test
    fun `crossing your own line breaks it, and the step goes on`() {
        reach(TutorialStep.CAPTURE)
        play(0.5f)
        thumb = ::circling // in small circles outside, over the own line
        play(3f)
        assertTrue(events.any { it == GameEvent.TrailBroken(PlayerIds.HUMAN) })
        assertTrue(me.alive)
        assertEquals(TutorialStep.CAPTURE, match.state.step)
        thumb = ::goodPlayer
        playTo(TutorialStep.KNOCK_OUT)
    }

    @Test
    fun `no rival is around before one is needed`() {
        thumb = ::goodPlayer
        while (match.state.step < TutorialStep.KNOCK_OUT) {
            assertFalse(rival.alive)
            assertEquals(0, match.world.grid.ownedCount(rival.id))
            frame()
        }
    }

    // --- 4. Knock out ----------------------------------------------------------------------------

    @Test
    fun `the rival walks slowly, and again and again until its line is cut`() {
        reach(TutorialStep.KNOCK_OUT)
        thumb = { if (fromHome() > 12f) homewards() else circling() }
        events.clear()
        play(50f)
        val rounds = events.count { it == GameEvent.TrailStarted(PlayerIds.AI_ONE) }
        assertTrue("$rounds rounds", rounds >= 3)
        assertTrue(rival.speed <= TutorialConfig.Target.SPEED)
        assertTrue("its land doesn't grow", match.world.grid.ownedPercent(rival.id) < 8f)
        assertEquals(TutorialStep.KNOCK_OUT, match.state.step)
        assertEquals(TutorialCue.CUT, match.state.cue)
        thumb = ::goodPlayer
        assertTrue(play(30f) { match.state.cheer == TutorialCheer.KNOCKED_OUT })
        assertFalse(rival.alive)
        playTo(TutorialStep.DANGER)
    }

    @Test
    fun `even with nearly the whole page captured there is a rival to knock out`() {
        reach(TutorialStep.KNOCK_OUT)
        val grid = match.world.grid
        for (cell in 0 until grid.cellCount) if (grid.xOf(cell) < grid.size - 12) grid.setOwner(cell, PlayerIds.HUMAN)
        assertTrue(grid.ownedPercent(PlayerIds.HUMAN) > 90f)
        reach(TutorialStep.DANGER)
    }

    // --- 5. Danger -------------------------------------------------------------------------------

    @Test
    fun `the rival only comes once you have a line, and you have time to get home`() {
        reach(TutorialStep.DANGER)
        assertEquals(TutorialCue.LEAVE, match.state.cue)
        assertFalse(rival.alive)
        thumb = ::outwards
        assertTrue(play(8f) { match.state.cue == TutorialCue.PROTECT })
        assertTrue(rival.alive)
        assertTrue("not right on top of you", hypot(rival.x - me.x, rival.y - me.y) > 30f)
        play(1.5f) // a slow reader
        thumb = ::homewards
        assertTrue(play(8f) { match.state.cheer == TutorialCheer.SAFE })
        assertTrue(me.alive)
        assertFalse("and the rival leaves", rival.alive)
        playTo(TutorialStep.FINISH)
    }

    @Test
    fun `cut, you are back at home at once with your land, for the same step`() {
        reach(TutorialStep.DANGER)
        thumb = { if (fromHome() < 45f) outwards() else circling() }
        assertTrue(play(20f) { match.state.cue == TutorialCue.PROTECT })
        val land = match.world.grid.ownedCount(PlayerIds.HUMAN)
        assertTrue("cut", play(60f) { !me.alive })
        play(0.1f)
        assertEquals("nothing to read while you are out", null, match.state.cue)
        thumb = { Heading.NONE }
        assertTrue("quickly", play(TutorialConfig.RESPAWN_SECONDS + 0.1f) { me.alive })
        assertEquals(land, match.world.grid.ownedCount(PlayerIds.HUMAN))
        assertEquals(0f, fromHome(), 0.01f)
        assertEquals(TutorialStep.DANGER, match.state.step)
        assertEquals(TutorialCue.LEAVE, match.state.cue)
        assertEquals("you wait for the first touch again", 0f, me.speed)
        thumb = ::outwards
        assertTrue(play(20f) { match.state.cue == TutorialCue.PROTECT })
        assertTrue("and the rival takes it easier", rival.speed < TutorialConfig.Hunter.SPEED)
        reach(TutorialStep.FINISH)
    }

    // --- Arrows ----------------------------------------------------------------------------------

    @Test
    fun `an arrow shows the way out of your land, and stays put while you walk`() {
        thumb = ::circling
        playTo(TutorialStep.DRAW)
        val guides = match.guides
        assertEquals(Guides.Arrow.OUT, guides.arrow)
        val grid = match.world.grid
        val c = cos(guides.arrowAngle)
        val s = sin(guides.arrowAngle)
        assertEquals("starts at home", PlayerIds.HUMAN, grid.ownerAt(guides.arrowX - 2 * c, guides.arrowY - 2 * s))
        assertEquals("leads onto free page", PlayerIds.NEUTRAL, grid.ownerAt(guides.arrowX + 10 * c, guides.arrowY + 10 * s))
        val x = guides.arrowX
        play(3f)
        assertEquals(x, guides.arrowX)
        assertFalse(guides.strong)
        play(3f)
        assertTrue("and gets stronger", guides.strong)
        thumb = ::outwards
        assertTrue(play(5f) { me.hasTrail })
        play(0.05f)
        assertEquals("you are out", Guides.Arrow.NONE, guides.arrow)
    }

    @Test
    fun `the dotted way leads from you onto your own land`() {
        reach(TutorialStep.CAPTURE)
        thumb = { outwards() + 0.8f }
        play(0.8f)
        val guides = match.guides
        assertTrue(guides.showPath)
        assertEquals(me.x, guides.path[0], 1f)
        assertEquals(me.y, guides.path[1], 1f)
        assertEquals(PlayerIds.HUMAN, match.world.grid.ownerAt(guides.path[6], guides.path[7]))
        assertEquals(Guides.Arrow.NONE, guides.arrow)
    }

    @Test
    fun `the rival's line gets the arrow, and your own line the pulse`() {
        reach(TutorialStep.KNOCK_OUT)
        thumb = { if (fromHome() > 12f) homewards() else circling() }
        play(5f)
        val guides = match.guides
        assertEquals(Guides.Arrow.AT, guides.arrow)
        val nearest = (0 until rival.trail.size).minOf { hypot(rival.trail.x(it) - guides.arrowX, rival.trail.y(it) - guides.arrowY) }
        assertTrue("on the line: $nearest", nearest < 5f)
        assertFalse(guides.alarm)
        reach(TutorialStep.DANGER)
        thumb = ::outwards
        assertTrue(play(8f) { match.state.cue == TutorialCue.PROTECT })
        play(0.6f)
        assertTrue(guides.alarm)
        assertTrue("and shows the way home", guides.showPath)
    }

    @Test
    fun `nothing points anywhere while there is something to celebrate`() {
        thumb = ::goodPlayer
        while (match.state.step != TutorialStep.FINISH) {
            frame()
            if (match.state.cue != null) continue
            assertEquals(Guides.Arrow.NONE, match.guides.arrow)
            assertFalse(match.guides.showPath || match.guides.alarm)
        }
    }

    // --- Any player ------------------------------------------------------------------------------

    @Test
    fun `whatever the player does, they get through`() {
        for (seed in 1..60L) {
            lateinit var wild: TutorialMatch
            val brain = AiController(PlayerIds.HUMAN, AiProfile.forDifficulty(Difficulty.EASY), seed)
            val random = Random(seed)
            var wander = 0f
            var whim = 0
            wild = TutorialMatch(
                HeadingInput {
                    // A bot that knows the game but not the tutorial, with stretches of aimless running.
                    if (whim-- <= -240) {
                        whim = random.nextInt(180)
                        wander = random.nextFloat() * 6.28f
                    }
                    val player = wild.world.players[PlayerIds.HUMAN]
                    if (whim > 0) wander else brain.desiredHeading(wild.world, player)
                },
                listOf("You", "Ember"), listOf("rocket", "bear"),
            )
            val out = ArrayList<GameEvent>()
            var seconds = 0
            while (wild.state.step != TutorialStep.FINISH && seconds++ < 600) repeat(60) { wild.advance(1.0 / 60, out) }
            assertEquals("seed $seed", TutorialStep.FINISH, wild.state.step)
            assertTrue(out.none { it is GameEvent.MatchFinished })
        }
    }

    // --- Finding places --------------------------------------------------------------------------

    @Test
    fun `the hunter never turns up right next to a long line`() {
        val grid = match.world.grid
        val center = grid.center
        // Along the rim and on across the page, as someone does who doesn't go home after the knockout.
        for (turns in listOf(0.2f, 0.35f, 0.5f, 0.65f)) for (start in 0 until 12) {
            val line = Trail()
            val from = start * 2 * PI.toFloat() / 12
            val steps = (turns * 2 * PI.toFloat() * (grid.radius - 6f)).toInt()
            for (i in 0..steps) {
                val angle = from + i / (grid.radius - 6f)
                line.add(center + cos(angle) * (grid.radius - 6f), center + sin(angle) * (grid.radius - 6f))
            }
            val x = line.x(line.size - 1)
            val y = line.y(line.size - 1)
            val heading = Heading.normalize(from + steps / (grid.radius - 6f) + PI.toFloat() / 2)
            val (hx, hy) = RivalPlanner.ambush(grid, x, y, heading, line, center, center)
            val gap = RivalPlanner.distanceToLine(hx, hy, line)
            assertTrue("$turns from $start: $gap cells, ${gap / TutorialConfig.Hunter.SPEED} s", gap >= 3f * TutorialConfig.Hunter.SPEED)
        }
    }

    @Test
    fun `wherever the player is, the rival's round and ambush fit the page and come close enough to see`() {
        val grid = match.world.grid
        val reach = (grid.radius - 2f).toInt()
        for (dy in -reach..reach step 6) for (dx in -reach..reach step 6) {
            val x = center + dx
            val y = center + dy
            if (hypot(dx.toFloat(), dy.toFloat()) > reach) continue
            val round = RivalPlanner.round(grid, x, y)
            assertTrue("a real round at $dx, $dy", round.size > 2)
            for (i in 0 until round.size) assertTrue(hypot(round.xs[i] - center, round.ys[i] - center) < grid.radius - 3f)
            assertTrue("off you", hypot(round.homeX - x, round.homeY - y) > 35f)
            assertTrue("its line comes close", (0 until round.size).any { hypot(round.xs[it] - x, round.ys[it] - y) < 45f })

            val (hx, hy) = RivalPlanner.ambush(grid, x, y, Heading.RIGHT, Trail(), center, center)
            val wayBack = RivalPlanner.distanceToSegment(hx, hy, x, y, center, center)
            assertTrue("clear of the way home: $wayBack at $dx, $dy", wayBack > 18f)
            assertTrue(hypot(hx - center, hy - center) < grid.radius - 3f)
            assertTrue(hypot(hx - x, hy - y) in 30f..50f)
        }
    }

    @Test
    fun `from the middle, the rival comes from the side, where a wide screen shows it`() {
        val round = RivalPlanner.round(match.world.grid, center, center)
        assertTrue(abs(round.homeX - center) > abs(round.homeY - center))
        assertNotNull(RivalPlanner.roundFrom(match.world.grid, round.homeX, round.homeY, center, center))
    }
}
