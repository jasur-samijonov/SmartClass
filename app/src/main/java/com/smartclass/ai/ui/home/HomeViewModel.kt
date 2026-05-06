package com.smartclass.ai.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.smartclass.ai.data.model.Classroom
import com.smartclass.ai.data.model.Offering
import com.smartclass.ai.data.model.User
import com.smartclass.ai.data.repository.AuthRepository
import com.smartclass.ai.data.repository.ClassroomRepository
import com.smartclass.ai.data.repository.OfferingRepository
import com.smartclass.ai.util.StreakManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val classrooms: List<Classroom> = emptyList(),
    val recommendedOfferings: List<Offering> = emptyList(),
    val user: User? = null,
    val error: String? = null,
    val unreadNotificationCount: Int = 0,
    val joinDialogVisible: Boolean = false,
    val joinCode: String = "",
    val joinLoading: Boolean = false,
    val joinError: String? = null,
    val createPickerVisible: Boolean = false   // teacher's "+ Create" sheet
)

class HomeViewModel : ViewModel() {
    private val authRepository = AuthRepository()
    private val classroomRepository = ClassroomRepository()
    private val offeringRepository = OfferingRepository()
    private val firestore = FirebaseFirestore.getInstance()

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    // Keep a handle so we can remove the listener when ViewModel is cleared
    private var unreadListenerReg: ListenerRegistration? = null

    init {
        loadUser()
        loadClassrooms()
        loadRecommendedOfferings()
        listenForUnreadNotifications()
        recordDailyActivity()
    }

    /**
     * Tells StreakManager the user is here. The first call of the day bumps
     * the streak; subsequent calls today just add a point of XP.
     */
    private fun recordDailyActivity() {
        val uid = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            StreakManager.recordActivity(uid, xp = 1)
            // Reload the user doc so the hero shows the freshly-bumped streak
            authRepository.getUserProfile(uid).onSuccess { user ->
                _uiState.value = _uiState.value.copy(user = user)
            }
        }
    }

    /**
     * Live snapshot of open offerings, capped at 6 for the "Recommended for you"
     * row on the student home. Sorted client-side by createdAt (newest first).
     */
    private fun loadRecommendedOfferings() {
        viewModelScope.launch {
            offeringRepository.observeOpenOfferings().collect { all ->
                _uiState.value = _uiState.value.copy(
                    recommendedOfferings = all.take(6)
                )
            }
        }
    }

    /**
     * Real-time listener on the current user's unread notifications.
     * Updates the badge counter instantly whenever Firestore changes.
     */
    private fun listenForUnreadNotifications() {
        val uid = authRepository.currentUser?.uid ?: return
        unreadListenerReg = firestore
            .collection("users").document(uid)
            .collection("notifications")
            .whereEqualTo("isRead", false)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener
                val count = snapshot?.size() ?: 0
                _uiState.value = _uiState.value.copy(unreadNotificationCount = count)
            }
    }

    override fun onCleared() {
        unreadListenerReg?.remove()
        super.onCleared()
    }

    private fun loadUser() {
        viewModelScope.launch {
            authRepository.currentUser?.uid?.let { uid ->
                authRepository.getUserProfile(uid).fold(
                    onSuccess = { user ->
                        _uiState.value = _uiState.value.copy(user = user)
                    },
                    onFailure = { /* ignore */ }
                )
            }
        }
    }

    private fun loadClassrooms() {
        viewModelScope.launch {
            classroomRepository.getClassrooms().collect { classrooms ->
                val deduplicatedClassrooms = classrooms.map { classroom ->
                    classroom.copy(studentIds = classroom.studentIds.distinct())
                }
                _uiState.value = _uiState.value.copy(
                    classrooms = deduplicatedClassrooms,
                    isLoading = false
                )
            }
        }
    }

    fun showJoinDialog() {
        _uiState.value = _uiState.value.copy(joinDialogVisible = true, joinCode = "", joinError = null)
    }

    fun hideJoinDialog() {
        _uiState.value = _uiState.value.copy(joinDialogVisible = false)
    }

    fun showCreatePicker() {
        _uiState.value = _uiState.value.copy(createPickerVisible = true)
    }

    fun hideCreatePicker() {
        _uiState.value = _uiState.value.copy(createPickerVisible = false)
    }

    fun updateJoinCode(code: String) {
        _uiState.value = _uiState.value.copy(joinCode = code)
    }

    fun joinClassroom() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(joinLoading = true, joinError = null)
            classroomRepository.joinClassroom(_uiState.value.joinCode).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(joinLoading = false, joinDialogVisible = false)
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(
                        joinLoading = false,
                        joinError = it.message ?: "Failed to join"
                    )
                }
            )
        }
    }

    fun signOut() {
        authRepository.signOut()
    }
}
