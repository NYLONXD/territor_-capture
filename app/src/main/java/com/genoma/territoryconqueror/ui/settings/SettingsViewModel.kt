package com.genoma.territoryconqueror.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.audio.SoundEffect
import com.genoma.territoryconqueror.audio.SoundEngine
import com.genoma.territoryconqueror.core.model.Difficulty
import com.genoma.territoryconqueror.data.ControlStyle
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.ProfileRepository
import com.genoma.territoryconqueror.data.SettingsRepository
import com.genoma.territoryconqueror.data.ThumbSide
import com.genoma.territoryconqueror.store.StoreCatalog
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Used by the Settings screen and the pause menu's sound controls. */
class SettingsViewModel(
    private val repository: SettingsRepository,
    private val sound: SoundEngine,
    profiles: ProfileRepository,
) : ViewModel() {

    val settings: StateFlow<GameSettings> = repository.settings

    /** Which themes the player owns (the picker shows the others locked). */
    val profile: StateFlow<PlayerProfile> = profiles.profile

    fun setMusicEnabled(enabled: Boolean) = save { repository.setMusicEnabled(enabled) }
    fun setEffectsEnabled(enabled: Boolean) = save { repository.setEffectsEnabled(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = save { repository.setHapticsEnabled(enabled) }
    fun setReducedMotion(enabled: Boolean) = save { repository.setReducedMotion(enabled) }
    fun setDifficulty(difficulty: Difficulty) = save { repository.setDifficulty(difficulty) }
    fun setMatchDuration(seconds: Int) = save { repository.setMatchDuration(seconds) }
    fun setCaptureEnemyTerritory(enabled: Boolean) = save { repository.setCaptureEnemyTerritory(enabled) }
    fun setControlStyle(style: ControlStyle) = save { repository.setControlStyle(style) }
    fun setThumbSide(side: ThumbSide) = save { repository.setThumbSide(side) }

    /**
     * Uses theme [id] if the player owns it (locked themes are bought in the store first). Menus
     * switch straight away; the board uses it from the next match.
     */
    fun setTheme(id: String) {
        val item = StoreCatalog.forTheme(id) ?: return
        if (profile.value.owns(item)) save { repository.setThemeId(id) }
    }

    /** Plays on map [id] from the next match, if the player owns it. */
    fun setMap(id: String) {
        val item = StoreCatalog.forMap(id) ?: return
        if (profile.value.owns(item)) save { repository.setMapId(id) }
    }

    /** Live preview while a slider is dragged. Persisted on [commitMusicVolume]. */
    fun previewMusicVolume(volume: Float) = sound.applySettings(settings.value.copy(musicVolume = volume))
    fun commitMusicVolume(volume: Float) = save { repository.setMusicVolume(volume) }

    fun commitEffectsVolume(volume: Float) {
        // Apply immediately so the sample below is heard at the new level.
        sound.applySettings(settings.value.copy(effectsVolume = volume))
        sound.play(SoundEffect.TRAIL_COMPLETE)
        save { repository.setEffectsVolume(volume) }
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container.settingsRepository, container.soundEngine, container.profileRepository) }
        }
    }
}
