package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.theme.GameThemes

/** How the player steers in a match. */
enum class ControlStyle {
    /** A thumb stick on the left half of the screen (it moves to where the thumb goes down). */
    JOYSTICK,

    /** The whole screen is an invisible joystick: swipe anywhere to steer. */
    SWIPE,
}

/** User preferences, persisted with DataStore by [SettingsRepository]. */
data class GameSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val musicVolume: Float = 0.45f,
    val effectsVolume: Float = 0.8f,
    val matchDurationSeconds: Int = 180,
    /** Solo rule: closing a loop also takes rival territory. */
    val captureEnemyTerritory: Boolean = true,
    /** Name shown to others in online rooms (empty until the player picks one). */
    val playerName: String = "",
    /** Online server address as typed by the player (empty = the build's default server). */
    val serverUrl: String = "",
    /** The sign-in page has been offered once (signed in or chose to play as a guest). */
    val signInPromptShown: Boolean = false,
    /** Id of the chosen look (see GameThemes). Applied to menus at once, to the board from the next match. */
    val themeId: String = GameThemes.DEFAULT_ID,
    /** Id of the character you play as (see GameCharacters). */
    val characterId: String = GameCharacters.DEFAULT_ID,
    /** Id of the map matches are played on (see GameMaps). Used from the next match. */
    val mapId: String = GameMaps.DEFAULT_ID,
    /** Joystick or swipe anywhere. A phone setting: not part of the cloud save. */
    val controlStyle: ControlStyle = ControlStyle.JOYSTICK,
) {
    /** The part of the settings that belongs to the player rather than the phone (cloud-saved). */
    val look: PlayerLook get() = PlayerLook(themeId = themeId, characterId = characterId, playerName = playerName, mapId = mapId)

    companion object {
        val MATCH_DURATIONS = listOf(120, 180, 300)
    }
}

/**
 * Who the player is in the game: their theme, character, name and map. Unlike sound or difficulty,
 * these follow the player's Google account to every phone they sign in on.
 */
data class PlayerLook(
    val themeId: String = GameThemes.DEFAULT_ID,
    val characterId: String = GameCharacters.DEFAULT_ID,
    /** Empty until the player picks one. */
    val playerName: String = "",
    val mapId: String = GameMaps.DEFAULT_ID,
)
