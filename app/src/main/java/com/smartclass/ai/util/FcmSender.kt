package com.smartclass.ai.util

import com.smartclass.ai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Sends Firebase Cloud Messaging push notifications to a classroom topic so that
 * enrolled students receive a system notification even when the app is closed.
 *
 * Every student subscribes to  "classroom_{classroomId}"  when they open a classroom.
 * The teacher's device calls this sender when they take an action (post announcement,
 * start live lesson, post assignment).
 *
 * ⚠️  SECURITY NOTE FOR MVP:
 * The FCM server key lives in local.properties and is baked into BuildConfig at compile
 * time.  This is acceptable for a small internal deployment (~20 users) but should be
 * replaced with Firebase Cloud Functions before public release.
 */
object FcmSender {

    private const val FCM_ENDPOINT = "https://fcm.googleapis.com/fcm/send"
    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

    private val httpClient by lazy { OkHttpClient() }

    /**
     * Sends a notification to every device subscribed to  "classroom_{classroomId}".
     * Returns true on success (HTTP 200), false otherwise.
     *
     * ⚠️  The legacy FCM HTTP API (https://fcm.googleapis.com/fcm/send) was retired
     * by Google on June 20, 2024 — calls now return 404 regardless of the server key.
     * This function is kept for source-compatibility but will return false for every
     * call until you migrate to FCM HTTP v1 via a Firebase Cloud Function (see
     * SmartClass_Fix_Plan.md → Phase 1.4).
     */
    suspend fun sendToClassroom(
        classroomId: String,
        title: String,
        body: String,
        data: Map<String, String> = emptyMap()
    ): Boolean = withContext(Dispatchers.IO) {
        val serverKey = BuildConfig.FCM_SERVER_KEY
        if (serverKey.isBlank()) return@withContext false   // key not configured

        android.util.Log.w(
            "FcmSender",
            "Legacy FCM endpoint was retired in June 2024 — push to classroom_$classroomId " +
            "will fail. Migrate to HTTP v1 via Cloud Functions."
        )

        val topic = "/topics/classroom_$classroomId"

        val dataJson = JSONObject().apply {
            data.forEach { (k, v) -> put(k, v) }
            // Always include type & classroomId so the app can route on tap
            put("classroomId", classroomId)
        }

        val payload = JSONObject().apply {
            put("to", topic)
            put("notification", JSONObject().apply {
                put("title", title)
                put("body", body)
                put("sound", "default")
            })
            put("data", dataJson)
            put("priority", "high")
        }

        return@withContext try {
            val request = Request.Builder()
                .url(FCM_ENDPOINT)
                .addHeader("Authorization", "key=$serverKey")
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(JSON_TYPE))
                .build()

            val response = httpClient.newCall(request).execute()
            response.isSuccessful
        } catch (_: Exception) {
            false
        }
    }
}
