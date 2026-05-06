package com.smartclass.ai

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.smartclass.ai.util.LanguagePreferenceStore
import com.smartclass.ai.util.LocaleHelper

class SmartClassApp : Application() {

    companion object {
        const val CHANNEL_ID   = "smartclass_notifications"
        const val CHANNEL_NAME = "SmartClass Notifications"
    }

    override fun attachBaseContext(base: Context) {
        val langCode = LanguagePreferenceStore.getLanguageSync(base)
        super.attachBaseContext(LocaleHelper.applyLocale(base, langCode))
    }

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)

        // ── Notification channel ───────────────────────────────────────────────
        // MUST be created at app startup, not inside onMessageReceived.
        // When the app is background/closed, FCM auto-displays the notification
        // WITHOUT calling onMessageReceived — so the channel must already exist.
        createNotificationChannel()

        refreshFcmToken()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            // HIGH = heads-up popup on screen; DEFAULT only shows in shade.
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Lessons, assignments, and announcements from your classrooms"
            enableLights(true)
            enableVibration(true)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun refreshFcmToken() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            FirebaseFirestore.getInstance()
                .collection("users").document(uid)
                .update("fcmToken", token)
        }
    }
}
