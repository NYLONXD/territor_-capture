package com.genoma.territoryconqueror.ui.store

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.ProfileRepository
import com.genoma.territoryconqueror.data.PurchaseResult
import com.genoma.territoryconqueror.data.SettingsRepository
import com.genoma.territoryconqueror.store.StoreItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The store: buying items with coins, and putting owned themes, maps and characters to use. */
class StoreViewModel(
    private val profiles: ProfileRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val profile: StateFlow<PlayerProfile> = profiles.profile
    val settings: StateFlow<GameSettings> = settingsRepository.settings

    private val _message = MutableStateFlow<String?>(null)

    /** A short confirmation or problem to show (and announce to screen readers), or null. */
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Buys [item] and switches to it straight away. */
    fun buyAndUse(item: StoreItem) {
        viewModelScope.launch {
            when (val result = profiles.purchase(item)) {
                is PurchaseResult.Purchased -> {
                    putToUse(item)
                    _message.value = "${item.name} unlocked and in use."
                }

                PurchaseResult.AlreadyOwned -> putToUse(item)
                is PurchaseResult.NotEnoughCoins -> _message.value = "You need ${result.missing} more coins for ${item.name}."
            }
        }
    }

    /** Switches to an owned item. */
    fun use(item: StoreItem) {
        if (!profile.value.owns(item)) return
        viewModelScope.launch {
            putToUse(item)
            _message.value = "${item.name} is now in use."
        }
    }

    private suspend fun putToUse(item: StoreItem) {
        item.themeId?.let { settingsRepository.setThemeId(it) }
        item.characterId?.let { settingsRepository.setCharacterId(it) }
        item.mapId?.let { settingsRepository.setMapId(it) }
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
