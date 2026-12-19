package com.genoma.territoryconqueror.online

/**
 * Turns what a player types as the server address into a WebSocket URL.
 *
 *   "game.example.com"           -> "wss://game.example.com/ws"
 *   "https://game.example.com"   -> "wss://game.example.com/ws"
 *   "192.168.1.20:8080"          -> "ws://192.168.1.20:8080/ws"
 *   "ws://10.0.2.2:8080/ws"      -> unchanged
 *
 * Without a scheme, IP addresses and localhost get plain `ws://` (home and LAN servers rarely have
 * TLS) and names get `wss://`. Returns null if the text cannot be a server address.
 */
object ServerAddress {
    fun normalize(raw: String): String? {
        var text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null

        val schemeEnd = text.indexOf("://")
        val scheme: String
        if (schemeEnd >= 0) {
            scheme = when (text.substring(0, schemeEnd).lowercase()) {
                "ws", "http" -> "ws"
                "wss", "https" -> "wss"
                else -> return null
            }
            text = text.substring(schemeEnd + 3)
        } else {
            scheme = if (isLocalHost(text.substringBefore('/').substringBeforeLast(':'))) "ws" else "wss"
        }

        val slash = text.indexOf('/')
        val authority = if (slash >= 0) text.substring(0, slash) else text
        val path = if (slash >= 0) text.substring(slash) else ""
        if (!isValidAuthority(authority)) return null

        val finalPath = if (path.isEmpty() || path == "/") "/ws" else path
        return "$scheme://$authority$finalPath"
    }

    private fun isLocalHost(host: String): Boolean {
        if (host.equals("localhost", ignoreCase = true)) return true
        val parts = host.split('.')
        return parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
    }

    private fun isValidAuthority(authority: String): Boolean {
        if (authority.isEmpty()) return false
        val host = authority.substringBeforeLast(':', authority)
        val port = if (authority.contains(':')) authority.substringAfterLast(':') else null
        if (port != null && port.toIntOrNull()?.let { it in 1..65535 } != true) return false
        if (host.isEmpty() || host.startsWith('.') || host.endsWith('.')) return false
        return host.all { it.isLetterOrDigit() || it == '.' || it == '-' }
    }
}
