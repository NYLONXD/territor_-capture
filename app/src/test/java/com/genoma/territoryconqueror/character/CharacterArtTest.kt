package com.genoma.territoryconqueror.character

import com.genoma.territoryconqueror.core.net.Protocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** Reads the real SVG files from the app's assets. */
class CharacterArtTest {

    private val folder = File("src/main/assets/characters")

    private fun art(id: String) = File(folder, "$id.svg").inputStream().use(CharacterArt::parse)
    private fun parse(svg: String) = CharacterArt.parse(svg.byteInputStream())

    @Test
    fun `every character has a picture that takes on the player's colour`() {
        for (character in GameCharacters.all) {
            val art = art(character.id)
            assertTrue("${character.id} has no player colour", art.layers.any { it.fill == CharacterArt.BASE })
            assertTrue(
                "${character.id} must look around or turn",
                art.turns || art.layers.any { it.part != CharacterArt.Part.BODY },
            )
            assertEquals("the server accepts the id", character.id, Protocol.cleanCharacter(character.id))
        }
    }

    @Test
    fun `every picture belongs to a character, and ids are unique`() {
        val files = folder.listFiles()!!.map { it.nameWithoutExtension }.sorted()
        assertEquals(GameCharacters.all.map { it.id }.sorted(), files)
        assertEquals(files.size, files.toSet().size)
    }

    @Test
    fun `bots in rooms play as characters this app knows`() {
        for (id in Protocol.BOT_CHARACTERS) assertNotNull(id, GameCharacters.byIdOrNull(id))
    }

    @Test
    fun `in a solo match everyone looks different and you are yourself`() {
        for (seed in 1L..20L) {
            val lineup = GameCharacters.lineup("ninja", players = 4, seed = seed)
            assertEquals("ninja", lineup[0])
            assertEquals(4, lineup.toSet().size)
        }
        assertEquals("an unknown character becomes the default", GameCharacters.DEFAULT_ID, GameCharacters.lineup("?", 3, 1)[0])
    }

    @Test
    fun `shapes, groups and colours are read`() {
        val art = parse(
            """<svg data-turns="true"><rect x="1" y="2" width="30" height="10" rx="3" fill="none" stroke="#112233" stroke-width="4"/>
               <g id="eyes"><circle cx="5" cy="5" r="2" fill="#FFFFFF" opacity="0.5"/><g id="pupils"><path d="M0 0 L1 1"/></g></g></svg>""",
        )
        assertTrue(art.turns)
        val (rect, eye, pupil) = art.layers
        assertNull(rect.fill)
        assertEquals(0xFF112233.toInt(), rect.stroke)
        assertEquals(4f, rect.strokeWidth, 0f)
        assertEquals(CharacterArt.Part.EYES, eye.part)
        assertEquals(0.5f, eye.opacity, 0f)
        assertEquals("M3.0,5.0 A2.0,2.0 0 1,1 7.0,5.0 A2.0,2.0 0 1,1 3.0,5.0 Z", eye.path)
        assertEquals(CharacterArt.Part.PUPILS, pupil.part)
        assertEquals("SVG's default fill", 0xFF000000.toInt(), pupil.fill)
    }

    @Test
    fun `a drawing it cannot show is refused with a reason`() {
        for (bad in listOf("<svg/>", "<svg><text>hi</text></svg>", "<svg><path d='M0 0' fill='red'/></svg>", "<svg><circle cx='1' cy='1'/></svg>", "<svg><path d='M0 0' transform='scale(2)'/></svg>")) {
            try {
                parse(bad)
                fail("accepted $bad")
            } catch (e: IllegalArgumentException) {
                assertTrue(!e.message.isNullOrBlank())
            }
        }
    }
}
