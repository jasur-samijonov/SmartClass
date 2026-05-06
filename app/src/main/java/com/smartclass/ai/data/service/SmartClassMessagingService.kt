package com.smartclass.ai.data.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.smartclass.ai.MainActivity
import com.smartclass.ai.SmartClassApp

/**
 * Handles FCM events for SmartClass.
 *
 * Notification delivery model:
 * ┌──────────────────────┬──────────────────────────────────────────────────────┐
 * │ App state            │ Who shows the notification?                          │
 * ├──────────────────────┼──────────────────────────────────────────────────────┤
 * │ Foreground           │ onMessageReceived() → showLocalNotification()        │
 * │ Background / Closed  │ FCM system tray (auto) using default channel from    │
 * │                      │ AndroidManifest meta-data + channel created in App   │
 * └──────────────────────┴──────────────────────────────────────────────────────┘
 *
 * Key: the notification channel MUST be created in SmartClassApp.onCreate() so
 * it exists before FCM's auto-display fires in background/closed state.
 */
class SmartClassMessagingService : FirebaseMessagingService() {

    /**
     * Called when FCM rotates the device's registration token.
     * Persists the new token in Firestore so push messages keep reaching this device.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .update("fcmToken", token)
    }

    /**
     * Called when a message arrives while the app is in the FOREGROUND.
     * For data-only messages this is called in all app states.
     * For notification+data messages it is NOT called in background/closed state
     * (FCM handles those automatically using the default channel).
     */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.notification?.title
            ?: message.data["title"]
            ?: return   // nothing to show

        val body = message.notification?.body
            ?: message.data["body"]
            ?: ""

        showLocalNotification(title, body)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Local notification helper
    // ─────────────────────────────────────────────────────────────────────────

    private fun showLocalNotification(title: String, body: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Tap → open app (clears the task stack so Home is the landing screen)
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, SmartClassApp.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)   // heads-up popup
            .setDefaults(NotificationCompat.DEFAULT_ALL)      // sound + vibration
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        // Each notification gets a unique ID so they stack in the tray independently
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }
}
