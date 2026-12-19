package com.genoma.territoryconqueror.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.audio.SoundEffect
import com.genoma.territoryconqueror.audio.SoundEngine
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.Mission
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.ProfileRepository
import com.genoma.territoryconqueror.data.SettingsRepository
import com.genoma.territoryconqueror.store.StoreCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class HomeViewModel(
    private val settingsRepository: SettingsRepository,
    private val profileRepository: ProfileRepository,
    private val sound: SoundEngine,
) : ViewModel() {

    val settings: StateFlow<GameSettings> = settingsRepository.settings

    /** Coins, level, daily gift and missions. */
    val profile: StateFlow<PlayerProfile> = profileRepository.profile

    private val _today = MutableStateFlow(currentDay())

    /** Today, as days since 1970: decides which gift and missions are shown. */
    val today: StateFlow<Long> = _today.asStateFlow()

    /** Call when the home screen appears: it may have become another day. */
    fun refreshDay() {
        _today.value = currentDay()
    }

    fun collectDaily() {
        sound.play(SoundEffect.CAPTURE, volume = 0.8f)
        viewModelScope.launch { profileRepository.claimDaily(today.value) }
    }

    fun collect(mission: Mission) {
        sound.play(SoundEffect.CAPTURE, volume = 0.8f)
        viewModelScope.launch { profileRepository.claimMission(mission, today.value) }
    }

    private fun currentDay(): Long = LocalDate.now().toEpochDay()

    /** Switches to the next ([step] = 1) or previous (-1) character the player owns. */
    fun stepCharacter(step: Int) {
        val owned = StoreCatalog.characters.filter { profile.value.owns(it) }.mapNotNull { it.characterId }
        if (owned.isEmpty()) return
        val next = owned[(owned.indexOf(settings.value.characterId) + step).mod(owned.size)]
        viewModelScope.launch { settingsRepository.setCharacterId(next) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(container.settingsRepository, container.profileRepository, container.soundEngine) }
        }
    }
}
