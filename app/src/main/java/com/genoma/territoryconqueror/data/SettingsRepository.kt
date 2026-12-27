package com.genoma.territoryconqueror.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.genoma.territoryconqueror.character.GameCharacters
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.map.GameMaps
import com.genoma.territoryconqueror.store.StoreItem
import com.genoma.territoryconqueror.theme.GameThemes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

/** Reads and writes [GameSettings]. Exposed as a hot [StateFlow] so the UI and audio react instantly. */
class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    scope: CoroutineScope,
) {
    val settings: StateFlow<GameSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toSettings() }
        .stateIn(scope, SharingStarted.Eagerly, GameSettings())

    /** Latest known settings (defaults until the file has been read once, which takes milliseconds). */
    val current: GameSettings get() = settings.value

    suspend fun setMusicEnabled(enabled: Boolean) = dataStore.edit { it[MUSIC] = enabled }
    suspend fun setEffectsEnabled(enabled: Boolean) = dataStore.edit { it[EFFECTS] = enabled }
    suspend fun setHapticsEnabled(enabled: Boolean) = dataStore.edit { it[HAPTICS] = enabled }
    suspend fun setReducedMotion(enabled: Boolean) = dataStore.edit { it[REDUCED_MOTION] = enabled }
    suspend fun setDifficulty(difficulty: Difficulty) = dataStore.edit { it[DIFFICULTY] = difficulty.name }
    suspend fun setMusicVolume(volume: Float) = dataStore.edit { it[MUSIC_VOLUME] = volume.coerceIn(0f, 1f) }
    suspend fun setEffectsVolume(volume: Float) = dataStore.edit { it[EFFECTS_VOLUME] = volume.coerceIn(0f, 1f) }
    suspend fun setMatchDuration(seconds: Int) = dataStore.edit { it[MATCH_SECONDS] = seconds }
    suspend fun setCaptureEnemyTerritory(enabled: Boolean) = dataStore.edit { it[CAPTURE_ENEMY] = enabled }
    suspend fun setPlayerName(name: String) = dataStore.edit { it[PLAYER_NAME] = name }
    suspend fun setServerUrl(url: String) = dataStore.edit { it[SERVER_URL] = url }
    suspend fun setSignInPromptShown(shown: Boolean) = dataStore.edit { it[SIGN_IN_PROMPT_SHOWN] = shown }
    suspend fun setLessonDone(done: Boolean) = dataStore.edit { it[LESSON_DONE] = done }
    suspend fun setTutorialDone() = dataStore.edit { it[TUTORIAL_DONE] = true }

    /** Finished, and paid for. */
    suspend fun setTutorialPaid() = dataStore.edit {
        it[TUTORIAL_DONE] = true
        it[TUTORIAL_PAID] = true
    }

    /**
     * Call at every app start, before anything else is saved here. The first time, it notes whether
     * this phone knew the game before it had a tutorial: then it never opens by itself.
     */
    suspend fun startTutorial() = dataStore.edit {
        if (it[TUTORIAL_DONE] == null) it[TUTORIAL_DONE] = it.asMap().isNotEmpty()
    }

    suspend fun setThemeId(id: String) = dataStore.edit { it[THEME_ID] = id }
    suspend fun setCharacterId(id: String) = dataStore.edit { it[CHARACTER_ID] = id }
    suspend fun setMapId(id: String) = dataStore.edit { it[MAP_ID] = id }
    suspend fun setControlStyle(style: ControlStyle) = dataStore.edit { it[CONTROL_STYLE] = style.name }
    suspend fun setThumbSide(side: ThumbSide) = dataStore.edit { it[THUMB_SIDE] = side.name }

    /** Equips a store item: play as this character, in this theme, on this map (from the next match). */
    suspend fun use(item: StoreItem) {
        item.themeId?.let { setThemeId(it) }
        item.characterId?.let { setCharacterId(it) }
        item.mapId?.let { setMapId(it) }
    }

    /** True if anything was ever saved here: the app has been used on this phone. */
    suspend fun hasSavedAnything(): Boolean = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .first().asMap().isNotEmpty()

    suspend fun setMatchMode(mode: MatchMode) = dataStore.edit { it[MATCH_MODE] = mode.name }
    suspend fun setMapSize(size: MapSize) = dataStore.edit { it[MAP_SIZE] = size.name }
    suspend fun setSoloBots(count: Int) = dataStore.edit { it[SOLO_BOTS] = count }
    suspend fun setRoomBots(count: Int) = dataStore.edit { it[ROOM_BOTS] = count }

    /** Replaces the theme, character, name and map with [transform] of them, in one step (for the cloud save). */
    suspend fun changeLook(transform: (PlayerLook) -> PlayerLook) = dataStore.edit { prefs ->
        val look = transform(prefs.toSettings().look)
        prefs[THEME_ID] = look.themeId
        prefs[CHARACTER_ID] = look.characterId
        prefs[PLAYER_NAME] = look.playerName
        prefs[MAP_ID] = look.mapId
    }

    /** The stored settings, waiting for the first read from disk (unlike [current]). */
    suspend fun load(): GameSettings = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .first()
        .toSettings()

    private fun Preferences.toSettings(): GameSettings {
        val defaults = GameSettings()
        return GameSettings(
            // Until it is changed here, each follows the one Sound switch there used to be.
            musicEnabled = this[MUSIC] ?: this[OLD_SOUND] ?: defaults.musicEnabled,
            effectsEnabled = this[EFFECTS] ?: this[OLD_SOUND] ?: defaults.effectsEnabled,
            hapticsEnabled = this[HAPTICS] ?: defaults.hapticsEnabled,
            reducedMotion = this[REDUCED_MOTION] ?: defaults.reducedMotion,
            difficulty = this[DIFFICULTY]?.let { name -> Difficulty.entries.firstOrNull { it.name == name } }
                ?: defaults.difficulty,
            musicVolume = this[MUSIC_VOLUME] ?: defaults.musicVolume,
            effectsVolume = this[EFFECTS_VOLUME] ?: defaults.effectsVolume,
            matchDurationSeconds = this[MATCH_SECONDS]?.takeIf { it in GameSettings.MATCH_DURATIONS }
                ?: defaults.matchDurationSeconds,
            captureEnemyTerritory = this[CAPTURE_ENEMY] ?: defaults.captureEnemyTerritory,
            playerName = this[PLAYER_NAME] ?: defaults.playerName,
            serverUrl = this[SERVER_URL] ?: defaults.serverUrl,
            signInPromptShown = this[SIGN_IN_PROMPT_SHOWN] ?: defaults.signInPromptShown,
            lessonDone = this[LESSON_DONE] ?: defaults.lessonDone,
            tutorialDone = this[TUTORIAL_DONE] ?: defaults.tutorialDone,
            tutorialPaid = this[TUTORIAL_PAID] ?: defaults.tutorialPaid,
            // An id this version does not know (say, a theme removed in an update) falls back to the default.
            themeId = this[THEME_ID]?.takeIf { GameThemes.byIdOrNull(it) != null } ?: defaults.themeId,
            characterId = this[CHARACTER_ID]?.takeIf { GameCharacters.byIdOrNull(it) != null } ?: defaults.characterId,
            mapId = this[MAP_ID]?.takeIf { GameMaps.byIdOrNull(it) != null } ?: defaults.mapId,
            controlStyle = this[CONTROL_STYLE]?.let { name -> ControlStyle.entries.firstOrNull { it.name == name } }
                ?: defaults.controlStyle,
            thumbSide = this[THUMB_SIDE]?.let { name -> ThumbSide.entries.firstOrNull { it.name == name } } ?: defaults.thumbSide,
            matchMode = this[MATCH_MODE]?.let { name -> MatchMode.entries.firstOrNull { it.name == name } } ?: defaults.matchMode,
            mapSize = this[MAP_SIZE]?.let { name -> MapSize.entries.firstOrNull { it.name == name } } ?: defaults.mapSize,
            soloBots = this[SOLO_BOTS]?.takeIf { it in GameSettings.SOLO_BOTS } ?: defaults.soloBots,
            roomBots = this[ROOM_BOTS]?.takeIf { it in GameSettings.ROOM_BOTS } ?: defaults.roomBots,
        )
    }

    private companion object {
        /** Music and effects together, before they had a switch each. Only read. */
        val OLD_SOUND = booleanPreferencesKey("sound_enabled")
        val MUSIC = booleanPreferencesKey("music_enabled")
        val EFFECTS = booleanPreferencesKey("effects_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val DIFFICULTY = stringPreferencesKey("difficulty")
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val EFFECTS_VOLUME = floatPreferencesKey("effects_volume")
        val MATCH_SECONDS = intPreferencesKey("match_seconds")
        val CAPTURE_ENEMY = booleanPreferencesKey("capture_enemy_territory")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val SERVER_URL = stringPreferencesKey("server_url")
        val SIGN_IN_PROMPT_SHOWN = booleanPreferencesKey("sign_in_prompt_shown")
        val LESSON_DONE = booleanPreferencesKey("lesson_done")
        val TUTORIAL_DONE = booleanPreferencesKey("tutorial_done")
        val TUTORIAL_PAID = booleanPreferencesKey("tutorial_paid")
        val THEME_ID = stringPreferencesKey("theme_id")
        val CHARACTER_ID = stringPreferencesKey("character_id")
        val MAP_ID = stringPreferencesKey("map_id")
        val CONTROL_STYLE = stringPreferencesKey("control_style")
        val THUMB_SIDE = stringPreferencesKey("thumb_side")
        val MATCH_MODE = stringPreferencesKey("match_mode")
        val MAP_SIZE = stringPreferencesKey("map_size")
        val SOLO_BOTS = intPreferencesKey("solo_bots")
        val ROOM_BOTS = intPreferencesKey("room_bots")
    }
}
