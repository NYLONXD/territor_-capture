package com.territoryconqueror.game

import com.territoryconqueror.core.engine.MatchFactory
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.game.render.GameRenderer

/**
 * One game-screen session: the loop thread and renderer, reused across "Play again" restarts.
 * Owned by the GameViewModel, so it survives configuration changes.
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
        loop.setWorld(MatchFactory.create(config, input))
    }

    fun setPaused(paused: Boolean) = loop.setPaused(paused)

    fun release() = loop.release()
}
