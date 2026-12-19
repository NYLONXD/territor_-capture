package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.core.ai.AiController
import com.genoma.territoryconqueror.core.ai.AiProfile
import com.genoma.territoryconqueror.core.engine.World
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.model.GameEvent
import com.genoma.territoryconqueror.core.model.MatchRules
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.core.net.ServerMessage
import com.genoma.territoryconqueror.core.net.SnapshotEncoder
import com.genoma.territoryconqueror.online.NetworkMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkDriverTest {

    private val config = GameConfig(
        seed = 5, countdownSeconds = 1, matchDurationSeconds = 120,
        playerCount = 4, humanCount = 0, rules = MatchRules.ROOM,
    )

    /** A server world plus the pipe to one client: encode -> bytes -> decode -> match queue. */
    private class Server(config: GameConfig, val match: NetworkMatch) {
        val world = World(config, Array(4) { AiController(it, AiProfile.MEDIUM, 40L + it) })
        private val encoder = SnapshotEncoder(world)
        private val tickEvents = ArrayList<GameEvent>()

        init {
            send()
        }

        fun tick() {
            if (world.result != null) return
            world.step()
            world.drainEventsTo(tickEvents)
            encoder.addEvents(tickEvents)
            val finished = tickEvents.any { it is GameEvent.MatchFinished }
            tickEvents.clear()
            if (finished || world.tick % 2 == 0) send()
        }

        private fun send() {
            val message = Protocol.decodeServer(encoder.encodeDelta()) as ServerMessage.Snapshot
            match.frames.add(message.frame)
        }
    }

    @Test
    fun `follows the server a little behind and ends with its result`() {
        val match = NetworkMatch(config, List(4) { "P$it" }, List(4) { "dot" }, localPlayerId = 2)
        val server = Server(config, match)
        val driver = NetworkDriver(match)
        val events = ArrayList<GameEvent>()
        var finishedEvents = 0
        var frames = 0

        while (!driver.settled && frames < 200_000) {
            server.tick()
            driver.advance(1.0 / 60, events)
            finishedEvents += events.count { it is GameEvent.MatchFinished }
            events.clear()
            frames++

            assertTrue("alpha in range", driver.alpha in 0f..1f)
            if (server.world.result == null && frames > 120) {
                val behind = server.world.tick - driver.now
                assertTrue("frame $frames: $behind ticks behind", behind in 0f..16f)
            }
        }

        assertTrue("driver settles after the match", driver.settled)
        assertEquals(1, finishedEvents)
        assertEquals(server.world.result, driver.world.result)
        assertEquals(server.world.grid.owner.toList(), driver.world.grid.owner.toList())
    }

    @Test
    fun `after a long pause it jumps to the present without a burst of sounds`() {
        val match = NetworkMatch(config, List(4) { "P$it" }, List(4) { "dot" }, localPlayerId = 0)
        val server = Server(config, match)
        val driver = NetworkDriver(match)
        val events = ArrayList<GameEvent>()

        repeat(5 * 60) {
            server.tick()
            driver.advance(1.0 / 60, events)
        }
        events.clear()

        // The app was in the background for 20 seconds: no frames drawn, snapshots piled up.
        repeat(20 * 60) { server.tick() }
        server.tick()
        driver.advance(1.0 / 60, events)

        assertTrue("caught up", server.world.tick - driver.now < 20f)
        assertTrue("skipped events stay quiet: $events", events.all { it is GameEvent.MatchFinished })

        // Afterwards it simply keeps following, to the same end as the server.
        var frames = 0
        while (!driver.settled && frames++ < 200_000) {
            server.tick()
            driver.advance(1.0 / 60, events)
        }
        assertEquals(server.world.result, driver.world.result)
        assertEquals(server.world.grid.owner.toList(), driver.world.grid.owner.toList())
    }
}
