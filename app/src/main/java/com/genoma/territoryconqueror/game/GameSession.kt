package com.genoma.territoryconqueror.game

import com.genoma.territoryconqueror.character.CharacterLibrary
import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.engine.MatchFactory
import com.genoma.territoryconqueror.core.model.CharacterPerks
import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.game.render.GameRenderer
import com.genoma.territoryconqueror.game.render.PlayerPalette
import com.genoma.territoryconqueror.online.NetworkMatch
import com.genoma.territoryconqueror.theme.GameTheme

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
        // Rivals play with their characters' perks too.
        val world = MatchFactory.create(config, input, perks = lineup.map(CharacterPerks::of))
        loop.setDriver(LocalDriver(world, PlayerPalette.SOLO_NAMES, lineup), theme)
    }

    fun startOnline(match: NetworkMatch, theme: GameTheme, onDesync: () -> Unit) {
        input.clear()
        loop.setPaused(false)
        loop.setDriver(NetworkDriver(match).also { it.onDesync = onDesync }, theme)
    }

    fun setPaused(paused: Boolean) = loop.setPaused(paused)

    fun release() = loop.release()
}
