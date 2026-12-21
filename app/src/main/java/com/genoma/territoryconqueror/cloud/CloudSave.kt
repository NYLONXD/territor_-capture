package com.genoma.territoryconqueror.cloud

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.genoma.territoryconqueror.auth.Account
import com.genoma.territoryconqueror.data.PlayerLook
import com.genoma.territoryconqueror.data.PlayerProfile
import com.genoma.territoryconqueror.data.PlayerStats
import com.genoma.territoryconqueror.data.ProfileRepository
import com.genoma.territoryconqueror.data.SettingsRepository
import com.genoma.territoryconqueror.data.StatsRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Date

/**
 * The signed-in player's document in Cloud Firestore: `users/{uid}`, where uid is their Firebase
 * user id. It holds who they are (name, email, when they joined, when they last opened the game)
 * and, under `save`, their progress: a [SaveGame].
 *
 * This phone's DataStore stays the copy the game plays with. A sync merges it with the account's
 * copy inside a Firestore transaction ([SaveMerge], against the copy both had at the last sync,
 * the "base"), writes the result to both, and remembers it as the new base. Syncs run at sign-in,
 * at app start while signed in, and a moment after the save changes on this phone (a finished
 * match, a purchase). Signing out saves one last time, then turns the phone back into a fresh
 * guest; the progress waits in the account for the next sign-in.
 *
 * Who may read and write what is decided by the security rules in `firestore.rules` (project root):
 * each player their own document, nobody else's. Builds without Firebase have no CloudSave.
 */
class CloudSave(
    private val firestore: FirebaseFirestore,
    private val account: StateFlow<Account?>,
    private val profiles: ProfileRepository,
    private val stats: StatsRepository,
    private val settings: SettingsRepository,
    /** Where the base is kept, with the uid it belongs to. */
    private val syncStore: DataStore<Preferences>,
    scope: CoroutineScope,
) {
    enum class Status {
        /** Not signed in: nothing to save. */
        OFF,
        SYNCING,

        /** In step with the account. */
        SAVED,

        /** The last sync failed (no connection, say). The next change or app start tries again. */
        FAILED,
    }

    private val _status = MutableStateFlow(Status.OFF)
    val status: StateFlow<Status> = _status.asStateFlow()

    /** One sync at a time, and none while signing out. */
    private val mutex = Mutex()

    init {
        scope.launch {
            // Keyed by uid: every sign-in saves the account and syncs (also back to the same account
            // after signing out), a mere change of the Account object does not.
            account.distinctUntilChangedBy { it?.uid }.collect { signedIn ->
                if (signedIn == null) {
                    _status.value = Status.OFF
                } else {
                    saveAccount(signedIn)
                    sync()
                }
            }
        }
        scope.launch {
            // This phone's changes, a moment after they settle: a finished match changes the profile
            // and the record one after the other.
            @OptIn(FlowPreview::class)
            combine(profiles.profile, stats.stats, settings.settings) { profile, record, s -> SaveGame(profile, record, s.look) }
                .distinctUntilChanged()
                .debounce(CHANGE_DELAY_MS)
                .collect { if (account.value != null) sync(onlyIfChanged = true) }
        }
    }

    /**
     * Merges this phone's save with the account's and writes the result to both.
     *
     * @param onlyIfChanged skip it if nothing changed on this phone since the last sync.
     * @return false if the account could not be reached (no connection, say). Nothing is lost:
     * the next sync merges again.
     */
    suspend fun sync(onlyIfChanged: Boolean = false): Boolean =
        mutex.withLock { syncLocked(onlyIfChanged) } == SyncResult.SAVED

    /**
     * Saves one last time, runs [signOut], then turns this phone back into a fresh guest. The
     * progress stays in the account and comes back at the next sign-in.
     *
     * @return false, and still signed in, if the last save could not reach the account: signing out
     * then would lose what this phone has not saved yet. (A sync refused for good, say because the
     * Firestore database or its rules are missing, does not hold the player hostage: they can sign
     * out, as nothing could have been saved anyway.)
     */
    suspend fun signOut(signOut: suspend () -> Unit): Boolean {
        mutex.withLock {
            if (account.value != null && syncLocked(onlyIfChanged = false) == SyncResult.NO_CONNECTION) return false
            // In this order, a crash halfway can only leave too much progress on the phone, never
            // too little: a phone without a base adds all its progress to the account at sign-in.
            signOut()
            syncStore.edit { it.clear() }
            profiles.change { PlayerProfile() }
            stats.change { PlayerStats() }
            settings.changeLook { PlayerLook() }
        }
        return true
    }

    private enum class SyncResult { SAVED, NO_CONNECTION, REFUSED }

    private suspend fun syncLocked(onlyIfChanged: Boolean): SyncResult {
        val uid = account.value?.uid ?: return SyncResult.SAVED
        val local = loadLocal()
        val base = loadBase(uid)
        if (onlyIfChanged && local == base) return SyncResult.SAVED

        _status.value = Status.SYNCING
        var failure = SyncResult.NO_CONNECTION // what a timeout means
        val merged = try {
            val doc = userDocument(uid)
            withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                // Firestore runs this again if the document changed meanwhile, so it only computes.
                firestore.runTransaction { tx ->
                    val cloud = (tx.get(doc).get(SAVE) as? Map<*, *>)?.let(SaveCodec::fromMap)
                    val merged = if (cloud == null) local else SaveMerge.merge(base, local, cloud)
                    if (merged != cloud) {
                        val fields = mapOf(SAVE to SaveCodec.toMap(merged), SAVED_AT to FieldValue.serverTimestamp())
                        tx.set(doc, fields, SetOptions.mergeFields(SAVE, SAVED_AT))
                    }
                    merged
                }.await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Sync with users/$uid failed", e)
            val code = (e as? FirebaseFirestoreException)?.code
            if (code != FirebaseFirestoreException.Code.UNAVAILABLE && code != FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                failure = SyncResult.REFUSED // no database, rules not published, ...: retrying won't help
            }
            null
        }
        if (merged == null) {
            Log.w(TAG, "Sync with users/$uid did not finish: $failure")
            _status.value = Status.FAILED
            return failure
        }

        // The account now holds this phone's changes: remember that first. (If the app stopped
        // right here, the next sync would add them once more: generous, never a loss.)
        saveBase(uid, merged)
        // Fold the account's changes in, keeping anything that changed on the phone meanwhile.
        profiles.change { current -> SaveMerge.profile(local.profile, current, merged.profile) }
        stats.change { current -> SaveMerge.stats(local.stats, current, merged.stats) }
        val profile = profiles.load()
        settings.changeLook { current -> SaveMerge.look(local.look, current, merged.look, profile) }
        _status.value = Status.SAVED
        return SyncResult.SAVED
    }

    private suspend fun loadLocal() = SaveGame(profiles.load(), stats.load(), settings.load().look)

    /** The copy of the last sync with [uid]'s account. None yet (a guest signing in): a fresh save. */
    private suspend fun loadBase(uid: String): SaveGame {
        val prefs = syncStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }.first()
        if (prefs[BASE_UID] != uid) return SaveGame.FRESH
        val json = prefs[BASE_SAVE] ?: return SaveGame.FRESH
        return try {
            SaveCodec.fromMap(JSONObject(json).toMap())
        } catch (e: Exception) {
            Log.w(TAG, "Unreadable base, starting from a fresh one", e)
            SaveGame.FRESH
        }
    }

    private suspend fun saveBase(uid: String, save: SaveGame) {
        syncStore.edit {
            it[BASE_UID] = uid
            it[BASE_SAVE] = JSONObject(SaveCodec.toMap(save)).toString()
        }
    }

    private fun saveAccount(account: Account) {
        // Merged: only these fields change, the save and anything else in the document stay.
        userDocument(account.uid)
            .set(accountFields(account), SetOptions.merge())
            // Both run once the server has answered, which waits for a connection.
            .addOnSuccessListener { Log.i(TAG, "Saved users/${account.uid}") }
            .addOnFailureListener { e -> Log.w(TAG, "Could not save users/${account.uid}", e) }
    }

    private fun userDocument(uid: String): DocumentReference = firestore.collection(USERS).document(uid)

    companion object {
        /** The collection of player documents, one per Firebase user id. */
        const val USERS = "users"

        /** The progress, a [SaveGame] as [SaveCodec] writes it. */
        private const val SAVE = "save"
        private const val SAVED_AT = "savedAt"

        private const val TAG = "CloudSave"
        private const val CHANGE_DELAY_MS = 1_500L
        private const val SYNC_TIMEOUT_MS = 20_000L

        private val BASE_UID = stringPreferencesKey("base_uid")
        private val BASE_SAVE = stringPreferencesKey("base_save")

        /** The account part of a player's document. */
        private fun accountFields(account: Account): Map<String, Any> = buildMap {
            put("name", account.name)
            // The short public ID (see PlayerId), for finding players by it later.
            put("playerId", account.playerId)
            account.email?.let { put("email", it) }
            account.joinedAt?.let { put("joinedAt", Timestamp(Date(it))) }
            // The server's clock, not the phone's.
            put("lastSeenAt", FieldValue.serverTimestamp())
        }
    }
}

/** Back from the JSON the base is kept as: maps and lists, as [SaveCodec.fromMap] reads them. */
private fun JSONObject.toMap(): Map<String, Any?> = keys().asSequence().associateWith { get(it).unwrapJson() }

private fun Any?.unwrapJson(): Any? = when (this) {
    is JSONObject -> toMap()
    is JSONArray -> (0 until length()).map { get(it).unwrapJson() }
    JSONObject.NULL -> null
    else -> this
}
