package com.genoma.territoryconqueror.data

import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.core.model.PlayerIds
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.theme.GameThemes

/** How the player steers in a match. */
enum class ControlStyle {
    /** A thumb stick on one half of the screen ([ThumbSide]). It appears where the thumb goes down. */
    JOYSTICK,

    /** The whole screen is an invisible joystick: swipe anywhere to steer. */
    SWIPE,
}

/** The half of the screen the joystick is on. */
enum class ThumbSide { LEFT, RIGHT }

/** Who the next match is played with. */
enum class MatchMode {
    SOLO,

    /** An online room. */
    FRIENDS,
}

/** User preferences, persisted with DataStore by [SettingsRepository]. */
data class GameSettings(
    val musicEnabled: Boolean = true,
    val effectsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    /** Calmer pictures: no confetti, bounces or moving backgrounds. */
    val reducedMotion: Boolean = false,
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
    /** The first match's lesson was finished or skipped, or this player already knew the game. */
    val lessonDone: Boolean = false,
    /** The tutorial was finished or skipped on this phone, or the app was used here before there was one. */
    val tutorialDone: Boolean = false,
    /** The tutorial's coins were paid on this phone (see [TutorialRecord]). */
    val tutorialPaid: Boolean = false,
    /** Id of the chosen look (see GameThemes). Applied to menus at once, to the board from the next match. */
    val themeId: String = GameThemes.DEFAULT_ID,
    /** Id of the character you play as (see GameCharacters). */
    val characterId: String = GameCharacters.DEFAULT_ID,
    /** Id of the map matches are played on (see GameMaps). Used from the next match. */
    val mapId: String = GameMaps.DEFAULT_ID,
    /** Joystick or swipe anywhere. A phone setting: not part of the cloud save. */
    val controlStyle: ControlStyle = ControlStyle.JOYSTICK,
    /** Left or right thumb, for the joystick. A phone setting too. */
    val thumbSide: ThumbSide = ThumbSide.LEFT,
    /** The last choices on the match setup page (with [matchDurationSeconds]). */
    val matchMode: MatchMode = MatchMode.SOLO,
    val mapSize: MapSize = MapSize.MEDIUM,
    /** Rivals in a solo match, [SOLO_BOTS]. */
    val soloBots: Int = 2,
    /** Bots for the free seats of a room you create, [ROOM_BOTS]. */
    val roomBots: Int = RoomSettings.MAX_BOTS,
) {
    /** The settings of a room this player creates. */
    val roomSettings: RoomSettings
        get() = RoomSettings(
            bots = roomBots,
            difficulty = difficulty,
            matchDurationSeconds = matchDurationSeconds,
            captureEnemyTerritory = captureEnemyTerritory,
            mapSize = mapSize,
        )

    /** The part of the settings that belongs to the player rather than the phone (cloud-saved). */
    val look: PlayerLook get() = PlayerLook(themeId = themeId, characterId = characterId, playerName = playerName, mapId = mapId)

    companion object {
        val MATCH_DURATIONS = RoomSettings.MATCH_DURATIONS

        /** A match holds [PlayerIds.MAX] players, you included. */
        val SOLO_BOTS = 1..PlayerIds.MAX - 1
        val ROOM_BOTS = 0..RoomSettings.MAX_BOTS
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
