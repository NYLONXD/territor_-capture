package com.genoma.territoryconqueror.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.genoma.territoryconqueror.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The signed-in player, as far as the app needs to know. */
data class Account(
    val uid: String,
    val name: String,
    val email: String?,
    /** When this Google account first signed in to the game (ms since 1970), if Firebase knows. */
    val joinedAt: Long? = null,
) {
    /** "Alex" from "Alex Kumar": short enough for a room seat. */
    val firstName: String get() = name.trim().substringBefore(' ').ifEmpty { name }
}

/**
 * Google sign-in through Firebase Authentication.
 *
 * The flow: Credential Manager shows Google's account picker and returns a Google ID token; that
 * token signs the player in to Firebase, which keeps them signed in across app restarts.
 *
 * Everything is optional: a build without `app/google-services.json` has no Firebase app, so
 * [isConfigured] is false, the account stays null and the UI hides sign-in.
 */
class AccountRepository(context: Context) {

    private val appContext = context.applicationContext

    /** Firebase is set up in this build (google-services.json was present at build time). */
    val isConfigured: Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    private val auth: FirebaseAuth? = if (isConfigured) FirebaseAuth.getInstance() else null
    private val credentialManager = CredentialManager.create(appContext)

    /**
     * The OAuth "web client" ID that Google ID tokens are issued for. The google-services plugin
     * generates it as a string resource, but only once Google sign-in is enabled in the Firebase
     * console (before that the downloaded file has no web client).
     */
    private val webClientId: String? = run {
        // Looked up by name because the resource only exists when Firebase is configured.
        // res/raw/keep.xml stops release builds from shrinking it away.
        @SuppressLint("DiscouragedApi")
        val id = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        if (id != 0) appContext.getString(id).takeIf { it.isNotBlank() } else null
    }

    private val _account = MutableStateFlow(auth?.currentUser?.toAccount())

    /** The signed-in player, or null. Survives app restarts (Firebase stores the session). */
    val account: StateFlow<Account?> = _account.asStateFlow()

    init {
        auth?.addAuthStateListener { _account.value = it.currentUser?.toAccount() }
    }

    sealed interface SignInResult {
        data object Success : SignInResult

        /** The player closed the account picker: not an error, show nothing. */
        data object Cancelled : SignInResult

        data class Failed(val message: String) : SignInResult
    }

    /** Shows Google's account picker over [activity] and signs in with the chosen account. */
    suspend fun signInWithGoogle(activity: Activity): SignInResult {
        val auth = auth ?: return SignInResult.Failed("Sign-in isn't set up in this version of the app.")
        val clientId = webClientId ?: return failed(
            "Google sign-in isn't fully set up yet.",
            IllegalStateException(
                "No default_web_client_id: enable Google in Firebase > Authentication > Sign-in method, " +
                    "then download google-services.json again",
            ),
        )

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()

        return try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return failed("Google returned an unexpected answer. Please try again.", IllegalStateException(credential.type))
            }
            val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            SignInResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            SignInResult.Cancelled
        } catch (e: NoCredentialException) {
            failed("No Google account on this phone. Add one in the phone's Settings, then try again.", e)
        } catch (e: GetCredentialProviderConfigurationException) {
            failed("Google sign-in isn't available on this phone (it needs Google Play services).", e)
        } catch (e: GetCredentialException) {
            failed("Couldn't sign in with Google. Please try again.", e)
        } catch (e: GoogleIdTokenParsingException) {
            failed("Google returned an unexpected answer. Please try again.", e)
        } catch (e: FirebaseNetworkException) {
            failed("No connection. Check your internet and try again.", e)
        } catch (e: FirebaseException) {
            failed("Couldn't sign in. Please try again.", e)
        }
    }

    /** Signs out of Firebase and forgets the chosen Google account, so the picker shows again. */
    suspend fun signOut() {
        auth?.signOut()
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not clear the credential state", e)
        }
    }

    /**
     * Debug builds add the technical reason, because setup mistakes (a missing SHA-1 fingerprint,
     * an old google-services.json) all look the same to the player.
     */
    private fun failed(message: String, cause: Throwable): SignInResult.Failed {
        Log.w(TAG, "Google sign-in failed", cause)
        val detail = if (BuildConfig.DEBUG) "\n(${cause::class.simpleName}: ${cause.message})" else ""
        return SignInResult.Failed(message + detail)
    }

    private fun FirebaseUser.toAccount() = Account(
        uid = uid,
        name = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@') ?: "Player",
        email = email,
        joinedAt = metadata?.creationTimestamp?.takeIf { it > 0 },
    )

    private companion object {
        const val TAG = "AccountRepository"
    }
}

/** Suspends until a Play services [Task] finishes (avoids pulling in another library for this). */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        val error = task.exception
        when {
            error != null -> continuation.resumeWithException(error)
            task.isCanceled -> continuation.cancel()
            else -> continuation.resume(task.result)
        }
    }
}
