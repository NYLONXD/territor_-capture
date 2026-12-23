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
import com.genoma.territoryconqueror.cloud.CloudSave
import com.genoma.territoryconqueror.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Signing in and out with Google, and the cloud save that comes with it. Used by the sign-in page
 * and the profile.
 */
class SignInViewModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val cloud: CloudSave?,
) : ViewModel() {

    /**
     * [busy] while signing in or out, including the cloud save's sync; [busyLabel] says which,
     * for screen readers. [loadingSave] is the part of signing in where the account is known but
     * its coins and items are still on their way: screens show skeletons for them.
     */
    data class UiState(
        val busy: Boolean = false,
        val error: String? = null,
        val busyLabel: String = "",
        val loadingSave: Boolean = false,
    ) {
        companion object {
            val SIGNING_IN = UiState(busy = true, busyLabel = "Signing in")
            val LOADING_SAVE = UiState(busy = true, loadingSave = true)
            val SIGNING_OUT = UiState(busy = true, busyLabel = "Saving your progress and signing out")
        }
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    val account: StateFlow<Account?> = accounts.account

    /** False in builds without Firebase: sign-in is hidden. */
    val isAvailable: Boolean = accounts.isConfigured

    /** Opens Google's account picker over [activity], then brings the account's progress here. */
    fun signIn(activity: Activity) {
        if (_state.value.busy) return
        _state.value = UiState.SIGNING_IN
        viewModelScope.launch {
            _state.value = when (val result = accounts.signInWithGoogle(activity)) {
                SignInResult.Success -> {
                    settings.setSignInPromptShown(true)
                    // Stays busy until the account's coins and items are on this phone, but not
                    // forever: on a very slow connection the sync goes on in the background. If it
                    // fails, the next one (after a match, or at the next start) catches up.
                    _state.value = UiState.LOADING_SAVE
                    val sync = launch { cloud?.sync() }
                    withTimeoutOrNull(MAX_SAVE_WAIT_MS) { sync.join() }
                    UiState()
                }
                SignInResult.Cancelled -> UiState()
                is SignInResult.Failed -> UiState(error = result.message)
            }
        }
    }

    /** Saves to the account one last time, signs out, and leaves a fresh guest on this phone. */
    fun signOut() {
        if (_state.value.busy) return
        _state.value = UiState.SIGNING_OUT
        viewModelScope.launch {
            val signedOut = cloud?.signOut { accounts.signOut() } ?: run {
                accounts.signOut()
                true
            }
            _state.value = if (signedOut) {
                UiState()
            } else {
                UiState(error = "Couldn't save your progress to your Google account, so you're still signed in. Check your internet and try again.")
            }
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    /** "Play as guest": the page is not offered at start again (the profile keeps a way to sign in). */
    fun dismissPrompt() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch { settings.setSignInPromptShown(true) }
    }

    companion object {
        private const val MAX_SAVE_WAIT_MS = 15_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SignInViewModel(container.accounts, container.settingsRepository, container.cloudSave) }
        }
    }
}
