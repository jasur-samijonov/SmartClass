package com.smartclass.ai.ui.offering

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.Classroom
import com.smartclass.ai.data.model.Offering
import com.smartclass.ai.data.model.User
import com.smartclass.ai.data.repository.OfferingRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Loads the offering, its backing classroom (if any), and the User profiles
 * of every enrolled student. Lets the teacher remove students from the class.
 */
class OfferingStudentsViewModel : ViewModel() {

    private val offeringRepo = OfferingRepository()
    private val firestore = FirebaseFirestore.getInstance()

    data class State(
        val isLoading: Boolean = true,
        val offering: Offering? = null,
        val classroomId: String = "",
        val students: List<User> = emptyList(),
        val error: String? = null,
        val removingIds: Set<String> = emptySet()
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun load(offeringId: String) {
        viewModelScope.launch {
            _state.value = State(isLoading = true)
            try {
                val offering = offeringRepo.getOffering(offeringId).getOrThrow()
                val classroomId = offering.classroomId

                val students: List<User> = if (classroomId.isBlank()) {
                    emptyList()  // no classroom yet → no enrolled students
                } else {
                    val classroom = firestore.collection("classrooms").document(classroomId)
                        .get().await().toObject(Classroom::class.java)
                        ?: throw Exception("Classroom not found")
                    fetchUsers(classroom.studentIds.distinct())
                }

                _state.value = State(
                    isLoading   = false,
                    offering    = offering,
                    classroomId = classroomId,
                    students    = students
                )
            } catch (e: Exception) {
                _state.value = State(isLoading = false, error = e.message ?: "Couldn't load students")
            }
        }
    }

    /**
     * Removes a student from the offering's classroom and decrements the
     * offering.enrolledCount. Idempotent: if the student isn't in the list,
     * Firestore's arrayRemove is a no-op.
     */
    fun removeStudent(studentId: String) {
        val cur = _state.value
        val classroomId = cur.classroomId
        if (classroomId.isBlank() || studentId.isBlank()) return
        if (studentId in cur.removingIds) return

        viewModelScope.launch {
            _state.value = cur.copy(removingIds = cur.removingIds + studentId)
            try {
                firestore.collection("classrooms").document(classroomId)
                    .update("studentIds", FieldValue.arrayRemove(studentId))
                    .await()
                offeringRepo.incrementEnrolledCount(cur.offering?.id.orEmpty(), by = -1)
                _state.value = _state.value.copy(
                    students = _state.value.students.filterNot { it.uid == studentId },
                    removingIds = _state.value.removingIds - studentId
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    removingIds = _state.value.removingIds - studentId,
                    error = e.message ?: "Couldn't remove student"
                )
            }
        }
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }

    /**
     * Parallel single-doc lookups for each student. Faster than N+1 sequential
     * fetches and avoids needing a composite index.
     */
    private suspend fun fetchUsers(uids: List<String>): List<User> {
        if (uids.isEmpty()) return emptyList()
        return kotlinx.coroutines.coroutineScope {
            uids.map { uid ->
                async {
                    runCatching {
                        firestore.collection("users").document(uid).get().await()
                            .toObject(User::class.java)
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }
    }
}
