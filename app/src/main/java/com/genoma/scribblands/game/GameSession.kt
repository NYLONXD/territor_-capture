package com.genoma.scribblands.game

import com.genoma.scribblands.character.CharacterLibrary
import com.genoma.scribblands.character.GameCharacters
import com.genoma.scribblands.core.engine.MatchFactory
import com.genoma.scribblands.core.model.GameConfig
import com.genoma.scribblands.game.render.GameRenderer
import com.genoma.scribblands.game.render.PlayerPalette
import com.genoma.scribblands.online.NetworkMatch
import com.genoma.scribblands.theme.GameTheme

/**
 * One game-screen session: the loop thread and renderer, reused across "Play again" restarts and
 * across online matches. Owned by the GameViewModel, so it survives configuration changes.
 *
 * Each match is drawn in the [GameTheme] it was started with.
 */
class GameSession(
    private val input: InputState,
    density: Float,
    private val characters: CharacterLibrary,
    listener: GameLoop.Listener,
) {
    val loop = GameLoop(GameRenderer(density, characters), listener)

    /** @param character id of the player's own character; every rival gets a different one. */
    fun startMatch(config: GameConfig, theme: GameTheme, character: String) {
        input.clear()
        loop.setPaused(false)
        val lineup = GameCharacters.lineup(character, config.playerCount, config.seed)
        loop.setDriver(LocalDriver(MatchFactory.create(config, input), PlayerPalette.SOLO_NAMES, lineup), theme)
    }

    fun startOnline(match: NetworkMatch, theme: GameTheme, onDesync: () -> Unit) {
        input.clear()
        loop.setPaused(false)
        loop.setDriver(NetworkDriver(match).also { it.onDesync = onDesync }, theme)
    }

    fun setPaused(paused: Boolean) = loop.setPaused(paused)

    fun release() = loop.release()
}
