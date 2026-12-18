package com.territoryconqueror.game

import com.territoryconqueror.character.CharacterLibrary
import com.territoryconqueror.character.GameCharacters
import com.territoryconqueror.core.engine.MatchFactory
import com.territoryconqueror.core.model.GameConfig
import com.territoryconqueror.game.render.GameRenderer
import com.territoryconqueror.game.render.PlayerPalette
import com.territoryconqueror.online.NetworkMatch
import com.territoryconqueror.theme.GameTheme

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
