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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    statsRepository: StatsRepository,
    settingsRepository: SettingsRepository,
    profileRepository: ProfileRepository,
) : ViewModel() {

    val stats: StateFlow<PlayerStats> = statsRepository.stats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerStats())

    val settings: StateFlow<GameSettings> = settingsRepository.settings

    /** Coins and level, for the profile chip and the store button. */
    val profile: StateFlow<PlayerProfile> = profileRepository.profile

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(container.statsRepository, container.settingsRepository, container.profileRepository) }
        }
    }
}
