package com.territoryconqueror.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.territoryconqueror.AppContainer
import com.territoryconqueror.data.GameSettings
import com.territoryconqueror.data.PlayerProfile
import com.territoryconqueror.data.PlayerStats
import com.territoryconqueror.data.ProfileRepository
import com.territoryconqueror.data.SettingsRepository
import com.territoryconqueror.data.StatsRepository
import com.territoryconqueror.store.StoreCatalog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    statsRepository: StatsRepository,
    private val settingsRepository: SettingsRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {

    val stats: StateFlow<PlayerStats> = statsRepository.stats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerStats())

    val settings: StateFlow<GameSettings> = settingsRepository.settings

    /** Coins and level, for the profile chip and the store button. */
    val profile: StateFlow<PlayerProfile> = profileRepository.profile

    /** Switches to the next ([step] = 1) or previous (-1) character the player owns. */
    fun stepCharacter(step: Int) {
        val owned = StoreCatalog.characters.filter { profile.value.owns(it) }.mapNotNull { it.characterId }
        if (owned.isEmpty()) return
        val next = owned[(owned.indexOf(settings.value.characterId) + step).mod(owned.size)]
        viewModelScope.launch { settingsRepository.setCharacterId(next) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(container.statsRepository, container.settingsRepository, container.profileRepository) }
        }
    }
}
