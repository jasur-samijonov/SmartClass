package com.smartclass.ai.data.model

import com.google.firebase.firestore.PropertyName

data class Lesson(
    val id: String = "",
    val classroomId: String = "",
    val title: String = "",
    val description: String = "",
    val type: String = "live",          // "live" or "recorded"
    val jitsiRoomId: String = "",       // Jitsi room name for live lessons
    val recordingUrl: String = "",      // Firebase Storage URL for recorded lessons

    // FIX: Kotlin Boolean properties prefixed with "is" confuse Firestore's Java reflection.
    // Java's JavaBeans convention strips the "is" from getter/setter names, so Firestore
    // looks for a setter called setLive() but Kotlin generates setIsLive(). Result: the
    // field is never populated and always reads as false (default).
    //
    // Solution: @PropertyName forces the Firestore key to exactly "isLive" for both
    // serialization and deserialization. Must be `var` so Firestore can write it.
    @get:PropertyName("isLive")
    @set:PropertyName("isLive")
    var isLive: Boolean = false,

    val teacherId: String = "",
    val teacherName: String = "",
    val duration: Int = 0,             // duration in minutes for recorded lessons
    val createdAt: Long = System.currentTimeMillis()
)
