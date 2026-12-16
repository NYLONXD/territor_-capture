package com.territoryconqueror.ui.store

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.territoryconqueror.AppContainer
import com.territoryconqueror.data.GameSettings
import com.territoryconqueror.data.PlayerProfile
import com.territoryconqueror.data.ProfileRepository
import com.territoryconqueror.data.PurchaseResult
import com.territoryconqueror.data.SettingsRepository
import com.territoryconqueror.store.StoreItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The store: buying items with coins, and putting owned themes to use. */
class StoreViewModel(
    private val profiles: ProfileRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val profile: StateFlow<PlayerProfile> = profiles.profile
    val settings: StateFlow<GameSettings> = settingsRepository.settings

    private val _message = MutableStateFlow<String?>(null)

    /** A short confirmation or problem to show (and announce to screen readers), or null. */
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Buys [item] and, for a theme, switches to it straight away. */
    fun buyAndUse(item: StoreItem) {
        viewModelScope.launch {
            when (val result = profiles.purchase(item)) {
                is PurchaseResult.Purchased -> {
                    item.themeId?.let { settingsRepository.setThemeId(it) }
                    _message.value = "${item.name} unlocked" + if (item.themeId != null) " and in use." else "."
                }

                PurchaseResult.AlreadyOwned -> item.themeId?.let { settingsRepository.setThemeId(it) }
                is PurchaseResult.NotEnoughCoins -> _message.value = "You need ${result.missing} more coins for ${item.name}."
            }
        }
    }

    /** Switches to an owned theme. */
    fun use(item: StoreItem) {
        val themeId = item.themeId ?: return
        if (!profile.value.owns(item)) return
        viewModelScope.launch {
            settingsRepository.setThemeId(themeId)
            _message.value = "${item.name} is now in use."
        }
    }

    fun dismissMessage() {
        _message.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { StoreViewModel(container.profileRepository, container.settingsRepository) }
        }
    }
}
