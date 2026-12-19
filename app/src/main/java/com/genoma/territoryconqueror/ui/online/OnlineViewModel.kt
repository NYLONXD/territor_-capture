package com.genoma.territoryconqueror.ui.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.BuildConfig
import com.genoma.territoryconqueror.core.net.Protocol
import com.genoma.territoryconqueror.core.net.RoomSettings
import com.genoma.territoryconqueror.data.GameSettings
import com.genoma.territoryconqueror.online.OnlineRepository
import com.genoma.territoryconqueror.online.ServerAddress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** State and actions for the "Play online" and room lobby screens. */
class OnlineViewModel(private val container: AppContainer) : ViewModel() {

    private val online = container.online

    val state: StateFlow<OnlineRepository.State> = online.state
    val settings: StateFlow<GameSettings> = container.settingsRepository.settings

    /** The server this build talks to when the player has not entered one. May be empty. */
    val defaultServer: String = BuildConfig.DEFAULT_SERVER_URL

    /** A first name for players who have not picked one: their Google name, if signed in. */
    val suggestedName: String
        get() = container.accounts.account.value?.firstName?.take(Protocol.MAX_NAME_LENGTH).orEmpty()

    private val _formError = MutableStateFlow<String?>(null)

    /** A problem with what the player typed (checked before connecting). */
    val formError: StateFlow<String?> = _formError.asStateFlow()

    fun createRoom(nameInput: String, serverInput: String) {
        val name = validName(nameInput) ?: return
        val url = validServer(serverInput) ?: return
        remember(name, serverInput)
        val s = container.settingsRepository.current
        online.createRoom(
            url,
            name,
            s.characterId,
            RoomSettings(
                fillWithBots = true,
                difficulty = s.difficulty,
                matchDurationSeconds = s.matchDurationSeconds.takeIf { it in RoomSettings.MATCH_DURATIONS } ?: 180,
                captureEnemyTerritory = s.captureEnemyTerritory,
            ),
        )
    }

    fun joinRoom(nameInput: String, serverInput: String, codeInput: String) {
        val name = validName(nameInput) ?: return
        val code = Protocol.cleanRoomCode(codeInput)
        if (code == null) {
            _formError.value = "Room codes are ${Protocol.ROOM_CODE_LENGTH} letters and digits"
            return
        }
        val url = validServer(serverInput) ?: return
        remember(name, serverInput)
        online.joinRoom(url, name, container.settingsRepository.current.characterId, code)
    }

    /** The address actually used for [serverInput] (for display). */
    fun resolvedServer(serverInput: String): String? =
        ServerAddress.normalize(serverInput.trim().ifEmpty { defaultServer })

    fun cancelConnecting() = online.leaveRoom()
    fun leaveRoom() = online.leaveRoom()
    fun updateRoomSettings(settings: RoomSettings) = online.updateSettings(settings)
    fun startMatch() = online.startMatch()
    fun dismissNotice() = online.clearNotice()

    fun dismissErrors() {
        _formError.value = null
        online.clearError()
    }

    private fun validName(input: String): String? {
        val name = Protocol.cleanName(input)
        if (name == null) _formError.value = "Pick a name first (up to ${Protocol.MAX_NAME_LENGTH} characters)"
        return name
    }

    private fun validServer(input: String): String? {
        val raw = input.trim().ifEmpty { defaultServer }
        if (raw.isEmpty()) {
            _formError.value = "Enter the address of your game server"
            return null
        }
        val url = ServerAddress.normalize(raw)
        if (url == null) _formError.value = "That server address doesn't look right"
        else _formError.value = null
        return url
    }

    private fun remember(name: String, serverInput: String) {
        viewModelScope.launch {
            container.settingsRepository.setPlayerName(name)
            container.settingsRepository.setServerUrl(serverInput.trim())
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { OnlineViewModel(container) }
        }
    }
}
