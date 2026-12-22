package com.genoma.territoryconqueror.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.core.model.MapSize
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.data.MatchMode
import com.genoma.territoryconqueror.data.SettingsRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The match setup page. Every choice is saved as it is made, so the page opens as it was left. */
class MatchSetupViewModel(private val repository: SettingsRepository) : ViewModel() {

    val settings: StateFlow<GameSettings> = repository.settings

    fun setMode(mode: MatchMode) = save { repository.setMatchMode(mode) }
    fun setMapSize(size: MapSize) = save { repository.setMapSize(size) }
    fun setMatchDuration(seconds: Int) = save { repository.setMatchDuration(seconds) }

    /** Solo matches and rooms each remember their own number of bots. */
    fun setBots(count: Int) = save {
        if (settings.value.matchMode == MatchMode.SOLO) repository.setSoloBots(count) else repository.setRoomBots(count)
    }

    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { MatchSetupViewModel(container.settingsRepository) }
        }
    }
}
