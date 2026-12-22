package com.genoma.territoryconqueror.server

import com.genoma.territoryconqueror.core.model.Heading
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.core.model.MatchResult
import com.genoma.territoryconqueror.core.net.ClientMessage
import com.genoma.territoryconqueror.core.net.ErrorCode
import com.genoma.territoryconqueror.core.net.Member
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.core.net.RoomInfo
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.core.net.RoomState
import com.genoma.territoryconqueror.core.net.ServerMessage
import com.genoma.territoryconqueror.core.net.SnapshotApplier
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicLong
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 0.5 ms per tick: a 2-minute match plays in about 4 seconds. */
    private val rooms = RoomManager(scope = scope, tickNanos = 500_000L)

    @After
    fun tearDown() = scope.cancel()

    private fun ApplicationTestBuilder.setUp(manager: RoomManager = rooms): HttpClient {
        application { territoryServer(manager) }
        return createClient { install(WebSockets) }
    }

    private suspend fun DefaultClientWebSocketSession.send(message: ClientMessage) =
        send(Frame.Binary(true, Protocol.encode(message)))

    private suspend fun DefaultClientWebSocketSession.next(): ServerMessage {
        while (true) {
            val frame = incoming.receive()
            if (frame is Frame.Binary) return Protocol.decodeServer(frame.data)
        }
    }

    private suspend inline fun <reified T : ServerMessage> DefaultClientWebSocketSession.expect(): T {
        while (true) {
            val message = next()
            if (message is T) return message
            if (message is ServerMessage.Error && T::class != ServerMessage.Error::class) throw AssertionError("Server error: $message")
        }
    }

    @Test
    fun `health endpoint answers`() = testApplication {
        val client = setUp()
        assertEquals("ok", client.get("/health").bodyAsText())
    }

    @Test
    fun `bad joins get clear errors`() = testApplication {
        val client = setUp()
        val s = client.webSocketSession("/ws")
        s.send(ClientMessage.JoinRoom(Protocol.VERSION, "Sam", "cat", "ZZZZZ"))
        assertEquals(ErrorCode.ROOM_NOT_FOUND, s.expect<ServerMessage.Error>().code)
        s.send(ClientMessage.CreateRoom(Protocol.VERSION + 1, "Sam", "cat", RoomSettings()))
        assertEquals(ErrorCode.VERSION_MISMATCH, s.expect<ServerMessage.Error>().code)
        s.send(ClientMessage.CreateRoom(Protocol.VERSION, "   ", "cat", RoomSettings()))
        assertEquals(ErrorCode.BAD_NAME, s.expect<ServerMessage.Error>().code)
        s.send(ClientMessage.StartMatch)
        assertEquals(ErrorCode.BAD_REQUEST, s.expect<ServerMessage.Error>().code)
        s.close()
    }

    @Test
    fun `a fifth player is turned away and a lone host needs bots`() = testApplication {
        val client = setUp()
        val host = client.webSocketSession("/ws")
        host.send(ClientMessage.CreateRoom(Protocol.VERSION, "Host", "cat", RoomSettings(bots = 0)))
        val code = host.expect<ServerMessage.RoomUpdate>().room.code

        host.send(ClientMessage.StartMatch)
        assertEquals(ErrorCode.NOT_ENOUGH_PLAYERS, host.expect<ServerMessage.Error>().code)

        val guests = List(3) { n ->
            client.webSocketSession("/ws").also {
                it.send(ClientMessage.JoinRoom(Protocol.VERSION, "Guest", "cat", code))
                it.expect<ServerMessage.RoomUpdate>()
            }
        }
        val extra = client.webSocketSession("/ws")
        extra.send(ClientMessage.JoinRoom(Protocol.VERSION, "Late", "cat", code))
        assertEquals(ErrorCode.ROOM_FULL, extra.expect<ServerMessage.Error>().code)

        // Duplicate names are made unique.
        var update = host.expect<ServerMessage.RoomUpdate>()
        while (update.room.members.size < 4) update = host.expect()
        assertEquals(listOf("Host", "Guest", "Guest 2", "Guest 3"), update.room.members.map { it.name })

        // Only the host may start.
        guests[0].send(ClientMessage.StartMatch)
        assertEquals(ErrorCode.NOT_HOST, guests[0].expect<ServerMessage.Error>().code)
        (guests + host + extra).forEach { it.close() }
    }

    @Test
    fun `two friends play a whole match and return to the lobby`() = testApplication {
        val client = setUp()
        val host = client.webSocketSession("/ws")
        host.send(ClientMessage.CreateRoom(Protocol.VERSION, "Ana", "cat", RoomSettings(bots = 3, matchDurationSeconds = 120, captureEnemyTerritory = true)))
        val created = host.expect<ServerMessage.RoomUpdate>()
        assertEquals(0, created.yourSeat)
        assertEquals(5, created.room.code.length)

        val guest = client.webSocketSession("/ws")
        guest.send(ClientMessage.JoinRoom(Protocol.VERSION, "Bo", "cat", created.room.code.lowercase()))
        val joined = guest.expect<ServerMessage.RoomUpdate>()
        assertEquals(1, joined.yourSeat)
        assertEquals(2, joined.room.members.size)

        host.send(ClientMessage.StartMatch)

        // Both clients mirror the match from snapshots, steering as they go.
        val results = listOf(host, guest).mapIndexed { n, session ->
            scope.async { playToTheEnd(session, turns = if (n == 0) listOf(Heading.UP, 0.7f, Heading.DOWN, -2.4f) else listOf(Heading.DOWN, Heading.LEFT, 1f)) }
        }.map { withTimeout(60_000) { it.await() } }

        val (hostView, guestView) = results
        assertEquals(4, hostView.names.size)
        assertEquals(listOf("Ana", "Bo"), hostView.names.take(2))
        assertNotEquals(hostView.playerId, guestView.playerId)
        assertEquals(hostView.result, guestView.result)
        assertTrue("snapshots streamed", hostView.snapshots > 100)

        // Back in the lobby; the host can start again.
        var lobby = host.expect<ServerMessage.RoomUpdate>()
        while (lobby.room.state != RoomState.LOBBY) lobby = host.expect()
        host.close()
        guest.close()
    }

    @Test
    fun `a dropped player rejoins the running match with their token`() = testApplication {
        val client = setUp()
        val host = client.webSocketSession("/ws")
        host.send(ClientMessage.CreateRoom(Protocol.VERSION, "Ana", "cat", RoomSettings(bots = 0)))
        val code = host.expect<ServerMessage.RoomUpdate>().room.code
        val guest = client.webSocketSession("/ws")
        guest.send(ClientMessage.JoinRoom(Protocol.VERSION, "Bo", "cat", code))
        val token = guest.expect<ServerMessage.RoomUpdate>().rejoinToken

        host.send(ClientMessage.StartMatch)
        val start = guest.expect<ServerMessage.MatchStart>()
        guest.expect<ServerMessage.Snapshot>()
        guest.close()

        val back = client.webSocketSession("/ws")
        back.send(ClientMessage.JoinRoom(Protocol.VERSION, "Bo", "cat", code, rejoinToken = token))
        val again = back.expect<ServerMessage.MatchStart>()
        assertEquals(start.yourPlayerId, again.yourPlayerId)
        assertEquals(start.config, again.config)
        val first = back.expect<ServerMessage.Snapshot>()
        assertTrue("rejoiner gets a full snapshot", first.frame.full)
        val mirror = SnapshotApplier(again.config)
        mirror.apply(first.frame, ArrayList())
        assertTrue(mirror.world.grid.ownedCount(again.yourPlayerId) > 0)
        host.close()
        back.close()
    }

    @Test
    fun `the host keeps the room through a short drop and hands it on after a long one`() = testApplication {
        val skew = AtomicLong(0)
        val manager = RoomManager(scope = scope, tickNanos = 500_000L, clock = { System.nanoTime() + skew.get() })
        val client = setUp(manager)
        val host = client.webSocketSession("/ws")
        host.send(ClientMessage.CreateRoom(Protocol.VERSION, "Ana", "cat", RoomSettings(bots = 0)))
        val created = host.expect<ServerMessage.RoomUpdate>()
        val code = created.room.code
        val guest = client.webSocketSession("/ws")
        guest.send(ClientMessage.JoinRoom(Protocol.VERSION, "Bo", "cat", code))
        guest.expect<ServerMessage.RoomUpdate>()

        suspend fun guestSeesHostDropped(): ServerMessage.RoomUpdate {
            var update = guest.expect<ServerMessage.RoomUpdate>()
            while (update.room.members.first { it.seat == 0 }.connected) update = guest.expect()
            return update
        }

        // A short drop: the seat waits for them and so does the host role.
        host.close()
        assertEquals(0, guestSeesHostDropped().room.hostSeat)
        val back = client.webSocketSession("/ws")
        back.send(ClientMessage.JoinRoom(Protocol.VERSION, "Ana", "cat", code, rejoinToken = created.rejoinToken))
        assertEquals(0, back.expect<ServerMessage.RoomUpdate>().room.hostSeat)

        // A long one: once the grace period is over (housekeeping runs every second), Bo is host.
        back.close()
        var update = guestSeesHostDropped()
        assertEquals(0, update.room.hostSeat)
        skew.addAndGet(Room.HOST_GRACE_NANOS + 1_000_000_000L)
        withTimeout(5_000) {
            while (update.room.hostSeat != 1) update = guest.expect()
        }
        // Host-only actions now work for Bo: alone in the room, they need bots to start.
        guest.send(ClientMessage.UpdateSettings(RoomSettings(bots = 3)))
        while (update.room.settings.bots == 0) update = guest.expect()
        guest.send(ClientMessage.StartMatch)
        guest.expect<ServerMessage.MatchStart>()
        guest.close()
    }

    @Test
    fun `the chosen page size and number of bots are played`() = testApplication {
        val client = setUp()
        val host = client.webSocketSession("/ws")
        host.send(ClientMessage.CreateRoom(Protocol.VERSION, "Ana", "cat", RoomSettings(bots = 1, mapSize = MapSize.LARGE)))
        assertEquals(MapSize.LARGE, host.expect<ServerMessage.RoomUpdate>().room.settings.mapSize)
        host.send(ClientMessage.StartMatch)
        val config = host.expect<ServerMessage.MatchStart>().config
        assertEquals(240, config.boardSize)
        assertEquals(2, config.playerCount)
        SnapshotApplier(config).apply(host.expect<ServerMessage.Snapshot>().frame, ArrayList()) // fits the larger page
        host.close()
    }

    @Test
    fun `an app from before page sizes can still create and join rooms`() = testApplication {
        val client = setUp()
        val old = client.webSocketSession("/ws")
        old.send(Frame.Binary(true, Protocol.encode(ClientMessage.CreateRoom(2, "Old", "cat", RoomSettings(bots = 3)), version = 2)))
        // What it gets back is laid out the old way, byte for byte: seat token last.
        val frame = old.incoming.receive() as Frame.Binary
        val room = RoomInfo("", RoomState.LOBBY, 0, RoomSettings(bots = 3), listOf(Member(0, "Old", true, "cat")))
        val code = String(frame.data, 2, 5, Charsets.US_ASCII)
        val token = String(frame.data, frame.data.size - 32, 32, Charsets.US_ASCII)
        assertArrayEquals(Protocol.encode(ServerMessage.RoomUpdate(room.copy(code = code), 0, token), version = 2), frame.data)

        // A new app joins it, and the match starts for both.
        val new = client.webSocketSession("/ws")
        new.send(ClientMessage.JoinRoom(Protocol.VERSION, "New", "cat", code))
        assertEquals(RoomSettings(bots = 3), new.expect<ServerMessage.RoomUpdate>().room.settings)
        old.send(Frame.Binary(true, Protocol.encode(ClientMessage.UpdateSettings(RoomSettings(bots = 0)), version = 2)))
        old.send(ClientMessage.StartMatch)
        assertEquals(2, new.expect<ServerMessage.MatchStart>().config.playerCount)
        old.close()
        new.close()
    }

    private class View(val names: List<String>, val playerId: Int, val result: MatchResult, val snapshots: Int)

    private suspend fun playToTheEnd(session: DefaultClientWebSocketSession, turns: List<Float>): View {
        val start = session.expect<ServerMessage.MatchStart>()
        val mirror = SnapshotApplier(start.config)
        val events = ArrayList<GameEvent>()
        var snapshots = 0
        var turn = 0
        while (true) {
            val snapshot = session.expect<ServerMessage.Snapshot>()
            mirror.apply(snapshot.frame, events)
            snapshots++
            if (snapshots % 40 == 0) session.send(ClientMessage.Input(turns[turn++ % turns.size]))
            val result = mirror.world.result
            if (result != null) {
                assertNotNull(events.lastOrNull { it is GameEvent.MatchFinished } ?: snapshot.frame.result)
                return View(start.names, start.yourPlayerId, result, snapshots)
            }
        }
    }
}
