package com.genoma.territoryconqueror.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.auth.Account
import com.genoma.territoryconqueror.cloud.CloudSave
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.PlayerStats
import com.genoma.territoryconqueror.data.ProfileRepository
import com.genoma.territoryconqueror.data.SettingsRepository
import com.genoma.territoryconqueror.data.StatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The profile screen: the player card (character, ID, name, record, level) and the cloud save. */
class ProfileViewModel(
    statsRepository: StatsRepository,
    profileRepository: ProfileRepository,
    private val settingsRepository: SettingsRepository,
    cloudSave: CloudSave?,
) : ViewModel() {

    val stats: StateFlow<PlayerStats> = statsRepository.stats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerStats())
    val profile: StateFlow<PlayerProfile> = profileRepository.profile
    val settings: StateFlow<GameSettings> = settingsRepository.settings

    /** Whether the progress is saved to the Google account (always OFF in builds without Firebase). */
    val cloudStatus: StateFlow<CloudSave.Status> = cloudSave?.status ?: MutableStateFlow(CloudSave.Status.OFF)

    /**
     * Saves a new name (the same one used in online rooms). Returns false, saving nothing, if no
     * usable name is left after trimming.
     */
    fun setName(input: String): Boolean {
        val name = Protocol.cleanName(input) ?: return false
        viewModelScope.launch { settingsRepository.setPlayerName(name) }
        return true
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ProfileViewModel(container.statsRepository, container.profileRepository, container.settingsRepository, container.cloudSave)
            }
        }
    }
}

/** The name to show for the player: the one they picked, else their Google first name, else "Player". */
fun displayName(settings: GameSettings, account: Account?): String =
    settings.playerName.ifBlank { account?.firstName?.take(Protocol.MAX_NAME_LENGTH).orEmpty() }.ifBlank { "Player" }
