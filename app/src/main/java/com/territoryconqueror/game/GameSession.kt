package com.territoryconqueror.game

import com.territoryconqueror.core.engine.MatchFactory
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.game.render.GameRenderer
import com.territoryconqueror.game.render.PlayerPalette
import com.territoryconqueror.online.NetworkMatch

/**
 * One game-screen session: the loop thread and renderer, reused across "Play again" restarts and
 * across online matches. Owned by the GameViewModel, so it survives configuration changes.
 */
class GameSession(
    private val input: InputState,
    density: Float,
    listener: GameLoop.Listener,
) {
    val loop = GameLoop(GameRenderer(density), listener)

    fun startMatch(config: GameConfig) {
        input.clear()
        loop.setPaused(false)
        loop.setDriver(LocalDriver(MatchFactory.create(config, input), PlayerPalette.SOLO_NAMES))
    }

    fun startOnline(match: NetworkMatch, onDesync: () -> Unit) {
        input.clear()
        loop.setPaused(false)
        loop.setDriver(NetworkDriver(match).also { it.onDesync = onDesync })
    }

    fun setPaused(paused: Boolean) = loop.setPaused(paused)

    fun release() = loop.release()
}
