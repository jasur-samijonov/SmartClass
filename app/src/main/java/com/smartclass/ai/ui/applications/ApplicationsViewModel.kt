package com.smartclass.ai.ui.applications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.Classroom
import com.smartclass.ai.data.model.EnrollmentRequest
import com.smartclass.ai.data.repository.ClassroomRepository
import com.smartclass.ai.data.repository.EnrollmentRepository
import com.smartclass.ai.data.repository.NotificationRepository
import com.smartclass.ai.data.repository.OfferingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Teacher's Applications inbox: lists all enrollment requests for the current
 * teacher and provides Accept / Reject actions.
 *
 * Accept flow:
 *   1. Lazily creates the backing Classroom for the Offering on first accept
 *      (writes Offering.classroomId).
 *   2. Adds studentId to Classroom.studentIds (FieldValue.arrayUnion — idempotent).
 *   3. Increments Offering.enrolledCount.
 *   4. Sets EnrollmentRequest.status to "accepted".
 *
 * Reject flow:
 *   1. Sets EnrollmentRequest.status to "rejected".
 */
class ApplicationsViewModel : ViewModel() {

    private val enrollmentRepo   = EnrollmentRepository()
    private val offeringRepo     = OfferingRepository()
    private val classroomRepo    = ClassroomRepository()
    private val notificationRepo = NotificationRepository()
    private val firestore        = FirebaseFirestore.getInstance()

    private val _requests = MutableStateFlow<List<EnrollmentRequest>>(emptyList())
    val requests: StateFlow<List<EnrollmentRequest>> = _requests.asStateFlow()

    /** ids of requests currently being processed (so we can show per-row spinners) */
    private val _busyIds = MutableStateFlow<Set<String>>(emptySet())
    val busyIds: StateFlow<Set<String>> = _busyIds.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var observingTeacherId: String? = null

    fun observe(teacherId: String) {
        if (observingTeacherId == teacherId) return
        observingTeacherId = teacherId
        viewModelScope.launch {
            enrollmentRepo.observeAllForTeacher(teacherId).collect {
                _requests.value = it
            }
        }
    }

    fun accept(request: EnrollmentRequest) {
        if (request.status != "pending") return
        markBusy(request.id, true)
        viewModelScope.launch {
            try {
                val offering = offeringRepo.getOffering(request.offeringId).getOrThrow()

                // 1. Resolve (or create) the classroom backing this offering
                val classroomId = if (offering.classroomId.isNotBlank()) {
                    offering.classroomId
                } else {
                    val newClassroom = Classroom(
                        name          = offering.title,
                        section       = "",
                        subject       = offering.title,
                        description   = offering.description,
                        teacherId     = offering.teacherId,
                        teacherName   = offering.teacherName,
                        enabledTools  = offering.enabledTools
                    )
                    val createdId = classroomRepo.createClassroom(newClassroom).getOrThrow()
                    offeringRepo.setClassroomId(offering.id, createdId)
                    createdId
                }

                // 2. Add student to classroom (idempotent)
                firestore.collection("classrooms").document(classroomId)
                    .update("studentIds", FieldValue.arrayUnion(request.studentId))
                    .await()

                // 3. Bump enrolled count
                offeringRepo.incrementEnrolledCount(offering.id)

                // 4. Mark request accepted
                enrollmentRepo.setStatus(request.id, "accepted")

                // 5. Notify the student so the unread bell badge lights up
                notificationRepo.notifyStudents(
                    studentIds  = listOf(request.studentId),
                    classroomId = classroomId,
                    title       = "Welcome to ${request.offeringTitle}!",
                    message     = "Your application has been accepted. The classroom is now in your list.",
                    type        = "enrollment_accepted"
                )
            } catch (e: Exception) {
                _error.value = e.message ?: "Couldn't accept application"
            } finally {
                markBusy(request.id, false)
            }
        }
    }

    fun reject(request: EnrollmentRequest) {
        if (request.status != "pending") return
        markBusy(request.id, true)
        viewModelScope.launch {
            enrollmentRepo.setStatus(request.id, "rejected").fold(
                onSuccess = {
                    // Best-effort notify; don't surface failure as an error.
                    notificationRepo.notifyStudents(
                        studentIds  = listOf(request.studentId),
                        classroomId = "",
                        title       = "Application update",
                        message     = "Your application to \"${request.offeringTitle}\" was not accepted this time.",
                        type        = "enrollment_rejected"
                    )
                },
                onFailure = { _error.value = it.message ?: "Couldn't reject application" }
            )
            markBusy(request.id, false)
        }
    }

    fun clearError() { _error.value = null }

    private fun markBusy(id: String, busy: Boolean) {
        _busyIds.value = if (busy) _busyIds.value + id else _busyIds.value - id
    }
}
