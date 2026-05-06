package com.smartclass.ai.util

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Streak + engagement tracker.
 *
 * Call [recordActivity] every time the user does a meaningful action — opening
 * the home screen, completing a grammar check, finishing a reading, accepting
 * an application, etc. The first call of the day:
 *   • bumps `currentStreak` by 1 if yesterday was active, or to 1 if not
 *   • updates `longestStreak` if we just hit a new high
 *   • saves today's date in `lastActivityDate`
 *   • adds [xp] points to `totalXp`
 * Subsequent calls on the same day just add XP — they don't double-count
 * toward the streak.
 *
 * Idempotent and self-healing: clock skews, missed days, and re-installs all
 * resolve to a sensible state on the next call.
 */
object StreakManager {

    private const val TAG = "StreakManager"
    private val DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE   // YYYY-MM-DD

    /**
     * Records a per-class action (grammar, speaking, etc.) — adds to both the
     * user's totalXp/streak AND a per-class counter on the user doc.
     */
    suspend fun recordClassActivity(uid: String, classroomId: String, toolKey: String, xp: Int) {
        if (uid.isBlank() || classroomId.isBlank()) {
            recordActivity(uid, xp)
            return
        }
        try {
            val firestore = FirebaseFirestore.getInstance()
            val userRef = firestore.collection("users").document(uid)
            // Per-class tool counter: classProgress.{classroomId}.{toolKey}
            val field = "classProgress.$classroomId.$toolKey"
            userRef.update(field, FieldValue.increment(1L)).await()
        } catch (_: Exception) {
            // Doc may not have a classProgress map yet — fall back to set with merge
            try {
                FirebaseFirestore.getInstance()
                    .collection("users").document(uid)
                    .set(
                        mapOf("classProgress" to mapOf(classroomId to mapOf(toolKey to 1L))),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "recordClassActivity fallback failed: ${e.message}")
            }
        }
        recordActivity(uid, xp)
    }

    /**
     * Records that [uid] was active today. Safe to call from any coroutine.
     *
     * @param xp how many XP this action is worth (default 1 — login)
     */
    suspend fun recordActivity(uid: String, xp: Int = 1) {
        if (uid.isBlank()) return
        try {
            val firestore = FirebaseFirestore.getInstance()
            val userRef = firestore.collection("users").document(uid)
            val snap = userRef.get().await()

            val today = LocalDate.now().format(DATE_FMT)
            val lastActivityDate = snap.getString("lastActivityDate").orEmpty()
            val currentStreak = (snap.getLong("currentStreak") ?: 0L).toInt()
            val longestStreak = (snap.getLong("longestStreak") ?: 0L).toInt()

            val isFirstActivityToday = lastActivityDate != today

            val newStreak: Int = if (!isFirstActivityToday) {
                currentStreak  // already counted today, no change
            } else {
                val yesterday = LocalDate.now().minusDays(1).format(DATE_FMT)
                when (lastActivityDate) {
                    yesterday -> currentStreak + 1   // continued the streak
                    "" -> 1                          // first ever activity
                    else -> 1                        // gap → restart
                }
            }
            val newLongest = maxOf(longestStreak, newStreak)

            // Build the partial update — XP always increments, streak fields
            // only change on the first call of the day.
            val updates = mutableMapOf<String, Any>(
                "totalXp" to FieldValue.increment(xp.toLong())
            )
            if (isFirstActivityToday) {
                updates["lastActivityDate"] = today
                updates["currentStreak"]    = newStreak
                updates["longestStreak"]    = newLongest
            }
            userRef.update(updates).await()

            if (isFirstActivityToday) {
                Log.d(TAG, "Streak: $uid → $newStreak day(s) (best: $newLongest)")
            }
        } catch (e: Exception) {
            Log.w(TAG, "recordActivity failed: ${e.message}")
        }
    }

    /**
     * Returns true when the user is at risk of breaking their streak — they
     * had activity yesterday but not yet today. Used by the hero subtitle to
     * remind them to do something today.
     */
    fun isStreakAtRiskToday(currentStreak: Int, lastActivityDate: String): Boolean {
        if (currentStreak == 0 || lastActivityDate.isBlank()) return false
        val today = LocalDate.now().format(DATE_FMT)
        return lastActivityDate != today
    }

    /**
     * Returns true if the streak should be considered already "broken" (last
     * activity was 2+ days ago). UI can de-emphasise it.
     */
    fun isStreakBroken(lastActivityDate: String): Boolean {
        if (lastActivityDate.isBlank()) return false
        return try {
            val last = LocalDate.parse(lastActivityDate, DATE_FMT)
            last.isBefore(LocalDate.now().minusDays(1))
        } catch (_: Exception) {
            false
        }
    }
}
