package com.smartclass.ai.util

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Process-wide cache for the current user's role so we don't re-fetch
 * `users/{uid}.role` on every navigation event.
 *
 * The previous NavGraph fetched the role from Firestore every time the user
 * navigated to GrammarChecker / Speaking / Writing / LiveLesson. With this
 * cache we fetch once per signed-in session.
 *
 * Cleared on sign-out — see AuthRepository.signOut().
 */
object UserSession {

    @Volatile private var cachedUid:  String? = null
    @Volatile private var cachedRole: String? = null

    /**
     * Returns the current user's role ("student" / "teacher") or null if
     * not signed in or the document is unreadable.
     */
    suspend fun role(): String? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        if (uid != cachedUid) {
            cachedRole = runCatching {
                FirebaseFirestore.getInstance()
                    .collection("users").document(uid).get().await()
                    .getString("role")
            }.getOrNull()
            cachedUid = uid
        }
        return cachedRole
    }

    /** Call from AuthRepository.signOut() so the next user starts fresh. */
    fun clear() {
        cachedUid  = null
        cachedRole = null
    }
}
