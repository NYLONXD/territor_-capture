package com.genoma.territoryconqueror.ui.signin

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.genoma.territoryconqueror.AppContainer
import com.genoma.territoryconqueror.auth.Account
import com.genoma.territoryconqueror.auth.AccountRepository
import com.genoma.territoryconqueror.auth.AccountRepository.SignInResult
import com.genoma.territoryconqueror.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Signing in and out with Google. Used by the sign-in page and the account line on Home. */
class SignInViewModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    data class UiState(val busy: Boolean = false, val error: String? = null)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    val account: StateFlow<Account?> = accounts.account

    /** False in builds without Firebase: sign-in is hidden. */
    val isAvailable: Boolean = accounts.isConfigured

    /** Opens Google's account picker over [activity]. */
    fun signIn(activity: Activity) {
        if (_state.value.busy) return
        _state.value = UiState(busy = true)
        viewModelScope.launch {
            _state.value = when (val result = accounts.signInWithGoogle(activity)) {
                SignInResult.Success -> {
                    settings.setSignInPromptShown(true)
                    UiState()
                }
                SignInResult.Cancelled -> UiState()
                is SignInResult.Failed -> UiState(error = result.message)
            }
        }
    }

    fun signOut() {
        viewModelScope.launch { accounts.signOut() }
    }

    /** "Play offline": the page is not offered at start again (Home keeps a way to sign in). */
    fun dismissPrompt() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch { settings.setSignInPromptShown(true) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SignInViewModel(container.accounts, container.settingsRepository) }
        }
    }
}
