package com.genoma.territoryconqueror.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.genoma.territoryconqueror.core.layout.ArenaCamera
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.data.ThumbSide
import com.genoma.territoryconqueror.tutorial.TutorialCue
import com.genoma.territoryconqueror.tutorial.TutorialState
import com.genoma.territoryconqueror.tutorial.TutorialStep
import com.genoma.territoryconqueror.ui.game.THUMB_REACH
import com.genoma.territoryconqueror.ui.game.TextSpot
import com.genoma.territoryconqueror.ui.game.TutorialSpots
import com.genoma.territoryconqueror.ui.game.actionBox
import com.genoma.territoryconqueror.ui.game.clampTo
import com.genoma.territoryconqueror.ui.game.ghostHandSpot
import com.genoma.territoryconqueror.ui.game.instructionSize
import com.genoma.territoryconqueror.ui.game.playerBox
import com.genoma.territoryconqueror.ui.game.thumbBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.min
import kotlin.random.Random

/** The tutorial's words: short, and never over the player or the joystick on any screen. In dp. */
class TutorialLayoutTest {

    private val screens = mapOf(
        "small phone" to Size(568f, 320f),
        "common phone" to Size(640f, 360f),
        "long phone" to Size(915f, 412f),
        "large phone" to Size(960f, 432f),
        "foldable" to Size(841f, 673f),
        "tablet" to Size(1280f, 800f),
    )

    private val strings: Map<String, String> by lazy {
        val file = File("src/main/res/values/strings_tutorial.xml")
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        (0 until nodes.length).associate { i -> (nodes.item(i) as Element).let { it.getAttribute("name") to it.textContent } }
    }

    @Test
    fun `nothing to read is longer than six words`() {
        assertTrue(strings.size > 10)
        for ((name, text) in strings) assertTrue("$name: $text", text.trim().split(Regex("\\s+")).size <= 6)
    }

    /** The longest instruction with its padding, a little on the wide side: letters are about half as wide as high. */
    private fun longestOn(screen: Size): Size {
        val letters = instructionSize(screen.height.toInt())
        val line = strings.filterKeys { it != "tutorial_replay" }.values.maxOf { it.length } * 0.52f * letters + 36f
        val room = screen.width * 3 / 4
        return if (line <= room) Size(line, letters + 20f) else Size(room, 2 * letters + 24f)
    }

    @Test
    fun `the words never cover the player, the joystick or Skip, on any screen`() {
        val random = Random(4)
        for ((name, screen) in screens) for (side in ThumbSide.entries) {
            val area = Rect(12f, 12f, screen.width - 12f, screen.height - 12f)
            val text = longestOn(screen)
            assertTrue("$name: one line", text.height < 50f)
            val scale = min(screen.width, screen.height) / ArenaCamera.FOLLOW_CELLS
            val skip = if (side == ThumbSide.RIGHT) Rect(20f, 14f, 100f, 62f) else Rect(screen.width - 100f, 14f, screen.width - 20f, 62f)
            repeat(400) {
                // The camera looks a little ahead of the player, so they are never far from the middle.
                val me = Offset(screen.width / 2 + (random.nextFloat() - 0.5f) * 24f * scale, screen.height / 2 + (random.nextFloat() - 0.5f) * 24f * scale)
                val action = Offset(random.nextFloat() * screen.width, random.nextFloat() * screen.height)
                val half = screen.width / 2
                val thumb = Offset(random.nextFloat() * half + if (side == ThumbSide.RIGHT) half else 0f, screen.height * (0.4f + 0.6f * random.nextFloat()))
                val spots = TutorialSpots(me.x, me.y, action.x, action.y, scale)
                val avoid = listOf(playerBox(spots), thumbBox(thumb, THUMB_REACH.value), skip)
                val at = TextSpot().at(text, area, clampTo(area, action), avoid)
                assertTrue("$name, thumb at $thumb, player at $me: words at $at", TextSpot.isFree(Rect(at, text), area, avoid))
            }
        }
    }

    @Test
    fun `the ghost hand presses inside the joystick's half, clear of the player`() {
        for ((name, screen) in screens) for (style in ControlStyle.entries) for (side in ThumbSide.entries) {
            val at = ghostHandSpot(screen, style, side)
            if (style == ControlStyle.JOYSTICK) assertEquals("$name $side", side == ThumbSide.LEFT, at.x < screen.width / 2)
            val scale = min(screen.width, screen.height) / ArenaCamera.FOLLOW_CELLS
            val player = playerBox(TutorialSpots(screen.width / 2, screen.height / 2, scale = scale))
            assertFalse("$name $style $side", player.overlaps(thumbBox(at, 62f)))
            assertTrue("$name: on the screen", at.y + 58f < screen.height + 1f && at.x > 58f && at.x < screen.width - 58f)
        }
    }

    @Test
    fun `the words stay where they are until something comes under them`() {
        val screen = screens.getValue("long phone")
        val area = Rect(12f, 12f, screen.width - 12f, screen.height - 12f)
        val text = Size(300f, 48f)
        val keeper = TextSpot()
        val player = Rect(Offset(457f, 206f), 40f)
        val first = keeper.at(text, area, Offset(700f, 206f), listOf(player))
        assertEquals("the arrow moves a little, they don't", first, keeper.at(text, area, Offset(640f, 150f), listOf(player)))
        assertEquals(0, keeper.moves)
        val onTop = Rect(first + Offset(150f, 24f), 30f)
        val moved = keeper.at(text, area, Offset(700f, 206f), listOf(player, onTop))
        assertTrue(moved != first && !Rect(moved, text).overlaps(onTop))
        assertEquals(1, keeper.moves)
        val across = keeper.at(text, area, Offset(60f, 380f), listOf(player))
        assertTrue("the action is on the other side now: so are they", across.x < 200f && keeper.moves == 2)
    }

    @Test
    fun `an arrow has its own place, a celebration none`() {
        val spots = TutorialSpots(400f, 200f, 600f, 200f, 5f)
        assertTrue(actionBox(spots, TutorialState(TutorialStep.DRAW, TutorialCue.LEAVE)).contains(Offset(600f, 200f)))
        assertEquals(Rect.Zero, actionBox(spots, TutorialState(TutorialStep.CAPTURE, cue = null)))
    }
}
