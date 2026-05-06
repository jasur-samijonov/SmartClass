package com.smartclass.ai.ui.notification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.smartclass.ai.data.model.AppNotification
import com.smartclass.ai.data.repository.NotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NotificationUiState(
    val notifications: List<AppNotification> = emptyList(),
    val isLoading: Boolean = true
)

class NotificationViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(NotificationUiState())
    val uiState: StateFlow<NotificationUiState> = _uiState.asStateFlow()

    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val repository = NotificationRepository()

    // Keep a handle so we can detach the listener when the ViewModel is cleared
    private var listenerRegistration: ListenerRegistration? = null

    init {
        attachRealtimeListener()
    }

    /**
     * Opens a real-time snapshot listener on `users/{uid}/notifications`.
     * Any new notification written by the teacher (live lesson, assignment, etc.)
     * will immediately surface here without the student having to refresh.
     */
    private fun attachRealtimeListener() {
        val uid = auth.currentUser?.uid ?: run {
            _uiState.value = NotificationUiState(isLoading = false)
            return
        }

        listenerRegistration = firestore
            .collection("users").document(uid)
            .collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    return@addSnapshotListener
                }
                val notifications = snapshot?.documents?.mapNotNull {
                    it.toObject(AppNotification::class.java)
                } ?: emptyList()

                _uiState.value = NotificationUiState(
                    notifications = notifications,
                    isLoading = false
                )
            }
    }

    /** Marks a notification as read; the listener will pick up the updated `isRead` flag. */
    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            repository.markAsRead(notificationId)
        }
    }

    override fun onCleared() {
        listenerRegistration?.remove()
        super.onCleared()
    }
}
