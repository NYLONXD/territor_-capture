package com.genoma.territoryconqueror.core.net

import com.genoma.territoryconqueror.core.ai.AiController
import com.genoma.territoryconqueror.core.ai.AiProfile
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.MatchPhase
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.testutil.points
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

class ProtocolTest {

    private fun roundTrip(message: ClientMessage) = assertEquals(message, Protocol.decodeClient(Protocol.encode(message)))
    private fun roundTrip(message: ServerMessage) = assertEquals(message, Protocol.decodeServer(Protocol.encode(message)))

    @Test
    fun `client messages survive a round trip`() {
        val settings = RoomSettings(bots = 2, mapSize = com.genoma.territoryconqueror.core.model.MapSize.SMALL, difficulty = Difficulty.EASY, matchDurationSeconds = 300, captureEnemyTerritory = true)
        roundTrip(ClientMessage.CreateRoom(Protocol.VERSION, "Ünïcødé ✓", "cat", settings))
        roundTrip(ClientMessage.JoinRoom(Protocol.VERSION, "Sam", "ufo", "AB2CD", rejoinToken = "f00dcafe"))
        roundTrip(ClientMessage.JoinRoom(Protocol.VERSION, "Sam", "", "AB2CD", rejoinToken = null))
        roundTrip(ClientMessage.LeaveRoom)
        roundTrip(ClientMessage.UpdateSettings(settings))
        roundTrip(ClientMessage.StartMatch)
        for (step in 0 until 240) roundTrip(ClientMessage.Input(Protocol.headingOf(step)))
        roundTrip(ClientMessage.Input(Heading.NONE))
        roundTrip(ClientMessage.Ping(-123456789))
    }

    @Test
    fun `server messages survive a round trip`() {
        roundTrip(ServerMessage.Error(ErrorCode.ROOM_FULL, "That room is full"))
        roundTrip(ServerMessage.Pong(42))
        val room = RoomInfo(
            code = "QX7PZ",
            state = RoomState.PLAYING,
            hostSeat = 2,
            settings = RoomSettings(captureEnemyTerritory = true),
            members = listOf(Member(0, "Ana", true, "cat"), Member(2, "Bo", false, "")),
        )
        roundTrip(ServerMessage.RoomUpdate(room, yourSeat = 2, rejoinToken = "0123456789abcdef"))
        val config = GameConfig(
            seed = -987654321012345L, playerCount = 4, humanCount = 2,
            rules = MatchRules.ROOM, captureEnemyTerritory = true, difficulty = Difficulty.EASY,
        )
        roundTrip(ServerMessage.MatchStart(config, listOf("Ana", "Bo", "Ember", "Saffron"), listOf("cat", "", "robot", "ghost"), yourPlayerId = 1))
    }

    @Test
    fun `headings keep their direction within a degree`() {
        var h = -3.14f
        while (h < 3.14f) {
            val back = (Protocol.decodeClient(Protocol.encode(ClientMessage.Input(h))) as ClientMessage.Input).heading
            assertEquals(0f, Heading.delta(h, back), 0.0175f)
            h += 0.013f
        }
    }

    @Test
    fun `names and codes are cleaned`() {
        assertEquals("Big Al", Protocol.cleanName("  Big\t\n  Al "))
        assertNull(Protocol.cleanName(" \u0000 "))
        assertEquals(Protocol.MAX_NAME_LENGTH, Protocol.cleanName("x".repeat(40))!!.length)
        assertEquals("cat", Protocol.cleanCharacter("cat"))
        assertEquals("", Protocol.cleanCharacter("../../etc/passwd"))
        assertEquals("", Protocol.cleanCharacter("x".repeat(17)))
        assertEquals("ABCD3", Protocol.cleanRoomCode(" ab-cd3 "))
        assertNull(Protocol.cleanRoomCode("ABCD0"))  // 0 is not in the alphabet
        assertNull(Protocol.cleanRoomCode("ABC"))
    }

    @Test
    fun `garbage never escapes as anything but a ProtocolException`() {
        val random = Random(7)
        val valid = Protocol.encode(ClientMessage.CreateRoom(Protocol.VERSION, "Sam", "dot", RoomSettings()))
        repeat(20_000) { n ->
            val bytes = if (n % 2 == 0) {
                ByteArray(random.nextInt(0, 40)) { random.nextInt().toByte() }
            } else {
                valid.copyOf(random.nextInt(0, valid.size + 3)).also { b ->
                    if (b.isNotEmpty()) b[random.nextInt(b.size)] = random.nextInt().toByte()
                }
            }
            try {
                Protocol.decodeClient(bytes)
            } catch (_: ProtocolException) {
            } catch (e: Exception) {
                fail("Unexpected ${e::class.simpleName} for ${bytes.toList()}: ${e.message}")
            }
            try {
                Protocol.decodeServer(bytes)
            } catch (_: ProtocolException) {
            } catch (e: Exception) {
                fail("Unexpected ${e::class.simpleName} (server) for ${bytes.toList()}: ${e.message}")
            }
        }
    }

    @Test
    fun `oversized client frames are rejected`() {
        try {
            Protocol.decodeClient(ByteArray(Protocol.MAX_CLIENT_FRAME + 1))
            fail("expected ProtocolException")
        } catch (_: ProtocolException) {
        }
    }

    @Test
    fun `remote input latches a flick that ends between ticks`() {
        val input = RemoteInput()
        input.onInput(Heading.UP)
        input.onInput(Heading.NONE)
        assertEquals(Heading.UP, input.currentHeading(), 0f)
        assertTrue(input.currentHeading().isNaN())

        input.onInput(1f)
        assertEquals(1f, input.currentHeading(), 0f)
        assertEquals(1f, input.currentHeading(), 0f) // still held
    }

    /** Runs a full 4-bot match on a "server" world and mirrors it through encoded snapshots. */
    @Test
    fun `mirrors stay identical to the server for a whole match, late joiner included`() {
        for (capture in listOf(false, true)) {
            val config = GameConfig(
                seed = 11, countdownSeconds = 1, matchDurationSeconds = 60,
                playerCount = 4, humanCount = 0, rules = MatchRules.ROOM, captureEnemyTerritory = capture,
            )
            val server = World(config, Array(4) { AiController(it, AiProfile.MEDIUM, 100L + it) })
            val encoder = SnapshotEncoder(server)
            val early = SnapshotApplier(config)
            var late: SnapshotApplier? = null
            val earlyEvents = ArrayList<GameEvent>()
            val serverEvents = ArrayList<GameEvent>()
            var bytesSent = 0L
            var frames = 0

            fun deliver(bytes: ByteArray, to: SnapshotApplier, out: MutableList<GameEvent>) {
                val message = Protocol.decodeServer(bytes) as ServerMessage.Snapshot
                to.apply(message.frame, out)
            }

            // Tick 0 (before any step): the initial delta carries the starting territories.
            deliver(encoder.encodeDelta(), early, earlyEvents)

            while (server.phase != MatchPhase.FINISHED || server.tick - server.finishedAtTick < 4) {
                server.step()
                val tickEvents = ArrayList<GameEvent>()
                server.drainEventsTo(tickEvents)
                serverEvents += tickEvents
                encoder.addEvents(tickEvents)
                if (server.tick % 2 == 0 || tickEvents.any { it is GameEvent.MatchFinished }) {
                    val delta = encoder.encodeDelta()
                    bytesSent += delta.size
                    frames++
                    deliver(delta, early, earlyEvents)
                    late?.let { deliver(delta, it, ArrayList()) }
                    if (late == null && server.tick >= 20 * 60) {
                        late = SnapshotApplier(config).also { deliver(encoder.encodeFull(), it, ArrayList()) }
                    }
                    assertMirrors(server, early.world)
                    late?.let { assertMirrors(server, it.world) }
                }
            }

            assertNotNull(late)
            assertEquals(server.result, early.world.result)
            assertEquals(server.result, late!!.world.result)
            assertEquals("every event reaches the client", serverEvents, earlyEvents)
            val average = bytesSent / frames
            assertTrue("average delta $average bytes", average < 600)
        }
    }

    @Test
    fun `a full snapshot after the match carries the result`() {
        val config = GameConfig(seed = 3, countdownSeconds = 0, matchDurationSeconds = 5, playerCount = 2, humanCount = 0, rules = MatchRules.ROOM)
        val server = World(config, Array(2) { AiController(it, AiProfile.EASY, it.toLong()) })
        val encoder = SnapshotEncoder(server)
        while (server.result == null) {
            server.step()
            encoder.addEvents(ArrayList<GameEvent>().also { server.drainEventsTo(it) })
        }
        encoder.encodeDelta()
        val mirror = SnapshotApplier(config)
        mirror.apply((Protocol.decodeServer(encoder.encodeFull()) as ServerMessage.Snapshot).frame, ArrayList())
        assertEquals(server.result, mirror.world.result)
        assertMirrors(server, mirror.world)
    }

    private fun assertMirrors(server: World, mirror: World) {
        val t = "tick ${server.tick}"
        assertEquals(t, server.tick, mirror.tick)
        assertEquals(t, server.phase, mirror.phase)
        assertEquals(t, server.remainingTicks, mirror.remainingTicks)
        assertArrayEquals("$t owners", server.grid.owner, mirror.grid.owner)
        for (id in server.players.indices) {
            assertEquals("$t owned $id", server.grid.ownedCount(id), mirror.grid.ownedCount(id))
            val s = server.players[id]
            val m = mirror.players[id]
            assertEquals("$t x $id", s.x, m.x, 0.01f)
            assertEquals("$t y $id", s.y, m.y, 0.01f)
            assertEquals("$t heading $id", 0f, Heading.delta(s.heading, m.heading), 0.001f)
            assertEquals("$t alive $id", s.alive, m.alive)
            assertEquals("$t trail $id", s.trail.points(), m.trail.points())
            assertEquals("$t eliminated $id", s.eliminatedAtTick, m.eliminatedAtTick)
        }
    }
}
