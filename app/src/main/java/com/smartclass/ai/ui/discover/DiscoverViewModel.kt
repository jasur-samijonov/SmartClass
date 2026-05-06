package com.smartclass.ai.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartclass.ai.data.model.EnrollmentRequest
import com.smartclass.ai.data.model.Offering
import com.smartclass.ai.data.repository.BookmarkRepository
import com.smartclass.ai.data.repository.EnrollmentRepository
import com.smartclass.ai.data.repository.OfferingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives DiscoverScreen, OfferingDetailScreen, and MyApplicationsScreen for students.
 *
 *  • offerings        — open offerings, optionally filtered by language
 *  • detail           — currently-viewed offering + the student's own request status (if any)
 *  • myApplications   — every request this student has submitted (pending/accepted/rejected)
 */
class DiscoverViewModel : ViewModel() {

    private val offeringRepo   = OfferingRepository()
    private val enrollmentRepo = EnrollmentRepository()
    private val bookmarkRepo   = BookmarkRepository()

    // ── Discover list ─────────────────────────────────────────────────
    private val _offerings = MutableStateFlow<List<Offering>>(emptyList())
    val offerings: StateFlow<List<Offering>> = _offerings.asStateFlow()

    private val _languageFilter = MutableStateFlow("all")   // "all" | "en" | "ru" | …
    val languageFilter: StateFlow<String> = _languageFilter.asStateFlow()

    private val _levelFilter = MutableStateFlow("all")      // "all" | "" | "A1" | "A2" | …
    val levelFilter: StateFlow<String> = _levelFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private var observingFilter: String? = null

    init {
        observeWithFilter("all")
    }

    fun selectLanguageFilter(lang: String) {
        if (_languageFilter.value == lang) return
        _languageFilter.value = lang
        observeWithFilter(lang)
    }

    fun selectLevelFilter(level: String) {
        _levelFilter.value = level
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    private fun observeWithFilter(lang: String) {
        if (observingFilter == lang) return
        observingFilter = lang
        viewModelScope.launch {
            val flow = if (lang == "all") offeringRepo.observeOpenOfferings()
                       else                offeringRepo.observeOpenOfferingsByLanguage(lang)
            flow.collect { _offerings.value = it }
        }
    }

    // ── Detail screen state ───────────────────────────────────────────
    data class DetailState(
        val offering: Offering? = null,
        val existingRequest: EnrollmentRequest? = null,
        val applyMessage: String = "",
        val applyLoading: Boolean = false,
        val applyError: String? = null,
        val justApplied: Boolean = false,
        val isLoading: Boolean = true,
        val moreFromTeacher: List<Offering> = emptyList()
    )

    private val _detail = MutableStateFlow(DetailState())
    val detail: StateFlow<DetailState> = _detail.asStateFlow()

    fun loadDetail(offeringId: String, studentId: String) {
        viewModelScope.launch {
            _detail.value = DetailState(isLoading = true)
            val off = offeringRepo.getOffering(offeringId).getOrNull()
            val req = enrollmentRepo.getStudentRequestForOffering(studentId, offeringId).getOrNull()
            _detail.value = DetailState(
                offering        = off,
                existingRequest = req,
                isLoading       = false
            )
            // Fire-and-forget: load teacher's other open offerings
            off?.teacherId?.takeIf { it.isNotBlank() }?.let { teacherId ->
                offeringRepo.observeOfferingsByTeacher(teacherId)
                    .collect { all ->
                        _detail.value = _detail.value.copy(
                            moreFromTeacher = all
                                .filter { it.id != offeringId && it.status == "open" }
                                .take(5)
                        )
                    }
            }
        }
    }

    fun updateApplyMessage(msg: String) {
        _detail.value = _detail.value.copy(applyMessage = msg)
    }

    fun apply(studentId: String, studentName: String, studentEmail: String) {
        val state = _detail.value
        val offering = state.offering ?: return
        if (state.applyLoading) return
        viewModelScope.launch {
            _detail.value = state.copy(applyLoading = true, applyError = null)
            val req = EnrollmentRequest(
                offeringId    = offering.id,
                offeringTitle = offering.title,
                studentId     = studentId,
                studentName   = studentName,
                studentEmail  = studentEmail,
                teacherId     = offering.teacherId,
                message       = state.applyMessage.trim(),
                status        = "pending"
            )
            enrollmentRepo.createRequest(req).fold(
                onSuccess = { newId ->
                    _detail.value = _detail.value.copy(
                        applyLoading    = false,
                        justApplied     = true,
                        existingRequest = req.copy(id = newId)
                    )
                },
                onFailure = {
                    _detail.value = _detail.value.copy(
                        applyLoading = false,
                        applyError   = it.message ?: "Couldn't submit application"
                    )
                }
            )
        }
    }

    /**
     * Cancel a pending application. Hard-deletes the EnrollmentRequest doc so
     * the student can re-apply later if they change their mind. Only allowed
     * while the request is still pending — once accepted/rejected the teacher
     * has already acted on it.
     */
    fun withdraw(requestId: String) {
        if (requestId.isBlank()) return
        viewModelScope.launch {
            enrollmentRepo.deleteRequest(requestId).onSuccess {
                // Clear the detail-screen reference if it was pointing at this request
                val cur = _detail.value
                if (cur.existingRequest?.id == requestId) {
                    _detail.value = cur.copy(existingRequest = null, justApplied = false, applyMessage = "")
                }
            }
        }
    }

    // ── My Applications (student's own list) ──────────────────────────
    private val _myApplications = MutableStateFlow<List<EnrollmentRequest>>(emptyList())
    val myApplications: StateFlow<List<EnrollmentRequest>> = _myApplications.asStateFlow()

    private var observingStudentId: String? = null

    fun observeMyApplications(studentId: String) {
        if (observingStudentId == studentId) return
        observingStudentId = studentId
        viewModelScope.launch {
            enrollmentRepo.observeForStudent(studentId).collect {
                _myApplications.value = it
            }
        }
    }

    // ── Bookmarks ─────────────────────────────────────────────────────
    private val _bookmarkedIds = MutableStateFlow<Set<String>>(emptySet())
    val bookmarkedIds: StateFlow<Set<String>> = _bookmarkedIds.asStateFlow()

    private val _savedOfferings = MutableStateFlow<List<Offering>>(emptyList())
    val savedOfferings: StateFlow<List<Offering>> = _savedOfferings.asStateFlow()

    private var observingBookmarksUid: String? = null

    /** Begin a live observation of the user's bookmarks. Idempotent. */
    fun observeBookmarks(uid: String) {
        if (observingBookmarksUid == uid) return
        observingBookmarksUid = uid
        viewModelScope.launch {
            bookmarkRepo.observeBookmarkIds(uid).collect { ids ->
                _bookmarkedIds.value = ids
                // Refresh saved offerings list whenever bookmark set changes
                _savedOfferings.value = bookmarkRepo.fetchOfferings(ids)
            }
        }
    }

    fun toggleBookmark(uid: String, offeringId: String) {
        if (uid.isBlank() || offeringId.isBlank()) return
        viewModelScope.launch {
            if (_bookmarkedIds.value.contains(offeringId)) {
                bookmarkRepo.remove(uid, offeringId)
            } else {
                bookmarkRepo.add(uid, offeringId)
            }
        }
    }
}
