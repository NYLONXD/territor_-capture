package com.genoma.territoryconqueror.server

import com.genoma.territoryconqueror.core.net.Protocol
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import org.slf4j.LoggerFactory
import kotlin.time.Duration.Companion.seconds

/**
 * Territory Conqueror online server.
 *
 * Environment:
 *   PORT       port to listen on (default 8080; most hosts set this)
 *   MAX_ROOMS  rooms allowed at once (default 500)
 *
 * Endpoints:
 *   /ws        the game WebSocket (see core.net.Protocol)
 *   /health    "ok" for load balancers and uptime checks
 */
fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val maxRooms = System.getenv("MAX_ROOMS")?.toIntOrNull() ?: RoomManager.DEFAULT_MAX_ROOMS
    val rooms = RoomManager(maxRooms = maxRooms)
    LoggerFactory.getLogger("TerritoryServer").info("Listening on port {} (protocol v{})", port, Protocol.VERSION)
    embeddedServer(Netty, port = port, host = "0.0.0.0") { territoryServer(rooms) }.start(wait = true)
}

fun Application.territoryServer(rooms: RoomManager) {
    install(WebSockets) {
        pingPeriod = 15.seconds
        timeout = 30.seconds
        maxFrameSize = Protocol.MAX_CLIENT_FRAME.toLong()
        masking = false
    }
    routing {
        get("/") { call.respondText("Territory Conqueror server - protocol v${Protocol.VERSION}, ${rooms.roomCount} rooms\n") }
        get("/health") { call.respondText("ok") }
        webSocket("/ws") { ClientConnection(this, rooms).run() }
    }
}
