package com.genoma.territoryconqueror.cloud

import android.util.Log
import com.genoma.territoryconqueror.auth.Account
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.util.Date

/**
 * The signed-in player's document in Cloud Firestore: `users/{uid}`, where uid is their Firebase
 * user id.
 *
 * For now it says who the player is: their name, email, when they joined and when they last opened
 * the game. It is written at every sign-in, and at every app start while signed in.
 *
 * Firestore keeps its own copy on the phone: a write lands there at once and goes to the server
 * whenever there is a connection, even after the app restarts. So nothing here waits for the
 * network, and the game plays the same offline.
 *
 * Who may read and write what is decided by the security rules in `firestore.rules` (project root):
 * each player their own document, nobody else's. Builds without Firebase have no CloudSave.
 */
class CloudSave(
    private val firestore: FirebaseFirestore,
    account: StateFlow<Account?>,
    scope: CoroutineScope,
) {
    init {
        scope.launch {
            // Keyed by uid: every sign-in saves (also back to the same account after signing out),
            // a mere change of the Account object does not.
            account.distinctUntilChangedBy { it?.uid }.filterNotNull().collect(::saveAccount)
        }
    }

    private fun saveAccount(account: Account) {
        // Merged: only these fields change, anything else in the document stays.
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

        private const val TAG = "CloudSave"

        /** The account part of a player's document. */
        private fun accountFields(account: Account): Map<String, Any> = buildMap {
            put("name", account.name)
            account.email?.let { put("email", it) }
            account.joinedAt?.let { put("joinedAt", Timestamp(Date(it))) }
            // The server's clock, not the phone's.
            put("lastSeenAt", FieldValue.serverTimestamp())
        }
    }
}
