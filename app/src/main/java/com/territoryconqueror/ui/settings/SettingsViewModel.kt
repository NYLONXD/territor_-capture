package com.territoryconqueror.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.territoryconqueror.AppContainer
import com.territoryconqueror.audio.SoundEffect
import com.territoryconqueror.audio.SoundEngine
import com.territoryconqueror.core.model.Difficulty
import com.territoryconqueror.data.GameSettings
import com.territoryconqueror.data.SettingsRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Used by the Settings screen and the pause menu's sound controls. */
class SettingsViewModel(
    private val repository: SettingsRepository,
    private val sound: SoundEngine,
) : ViewModel() {

    val settings: StateFlow<GameSettings> = repository.settings

    fun setSoundEnabled(enabled: Boolean) = save { repository.setSoundEnabled(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = save { repository.setHapticsEnabled(enabled) }
    fun setDifficulty(difficulty: Difficulty) = save { repository.setDifficulty(difficulty) }
    fun setMatchDuration(seconds: Int) = save { repository.setMatchDuration(seconds) }
    fun setCaptureEnemyTerritory(enabled: Boolean) = save { repository.setCaptureEnemyTerritory(enabled) }

    /** Menus switch to the new theme straight away; the board uses it from the next match. */
    fun setTheme(id: String) = save { repository.setThemeId(id) }

    /** Live preview while a slider is dragged. Persisted on [commitMusicVolume]. */
    fun previewMusicVolume(volume: Float) = sound.applySettings(settings.value.copy(musicVolume = volume))
    fun commitMusicVolume(volume: Float) = save { repository.setMusicVolume(volume) }

    fun previewEffectsVolume(volume: Float) = Unit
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
            initializer { SettingsViewModel(container.settingsRepository, container.soundEngine) }
        }
    }
}
