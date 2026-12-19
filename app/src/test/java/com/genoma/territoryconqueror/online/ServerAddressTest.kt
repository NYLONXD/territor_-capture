package com.genoma.territoryconqueror.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerAddressTest {

    @Test
    fun `host names default to a secure socket with the ws path`() {
        assertEquals("wss://game.example.com/ws", ServerAddress.normalize("game.example.com"))
        assertEquals("wss://game.example.com/ws", ServerAddress.normalize("  game.example.com/  "))
        assertEquals("wss://game.example.com:8443/ws", ServerAddress.normalize("game.example.com:8443"))
    }

    @Test
    fun `ip addresses and localhost default to plain ws`() {
        assertEquals("ws://192.168.1.20:8080/ws", ServerAddress.normalize("192.168.1.20:8080"))
        assertEquals("ws://localhost:8080/ws", ServerAddress.normalize("localhost:8080"))
    }

    @Test
    fun `web schemes map to socket schemes and explicit paths are kept`() {
        assertEquals("wss://tc.fly.dev/ws", ServerAddress.normalize("https://tc.fly.dev"))
        assertEquals("ws://10.0.2.2:8080/ws", ServerAddress.normalize("http://10.0.2.2:8080"))
        assertEquals("ws://10.0.2.2:8080/ws", ServerAddress.normalize("ws://10.0.2.2:8080/ws"))
        assertEquals("wss://example.com/game/ws", ServerAddress.normalize("WSS://example.com/game/ws"))
    }

    @Test
    fun `nonsense is rejected`() {
        assertNull(ServerAddress.normalize(""))
        assertNull(ServerAddress.normalize("   "))
        assertNull(ServerAddress.normalize("ftp://example.com"))
        assertNull(ServerAddress.normalize("my server"))
        assertNull(ServerAddress.normalize("example.com:99999"))
        assertNull(ServerAddress.normalize("example.com:port"))
        assertNull(ServerAddress.normalize("://example.com"))
        assertNull(ServerAddress.normalize("exa_mple.com"))
    }
}
