package com.smartclass.ai.ui.offering

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.storage.FirebaseStorage
import com.smartclass.ai.data.model.Offering
import com.smartclass.ai.data.repository.OfferingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Drives MyOfferingsScreen (list) and CreateOfferingScreen (form).
 *
 * The list (myOfferings) is a Firestore live snapshot — calling
 * observeMyOfferings(teacherId) installs a listener that auto-updates as
 * offerings are added/edited/deleted.
 *
 * The form (formState) is single-screen state — call startCreate() to wipe
 * the form for a new offering, or startEdit(id) to load an existing one.
 * On save, isSaved flips to true so the screen can navigate away.
 */
class OfferingViewModel : ViewModel() {

    private val repo = OfferingRepository()

    // ── List state ─────────────────────────────────────────────────────
    private val _myOfferings = MutableStateFlow<List<Offering>>(emptyList())
    val myOfferings: StateFlow<List<Offering>> = _myOfferings.asStateFlow()

    private var observingTeacherId: String? = null

    fun observeMyOfferings(teacherId: String) {
        if (observingTeacherId == teacherId) return
        observingTeacherId = teacherId
        viewModelScope.launch {
            repo.observeOfferingsByTeacher(teacherId).collect {
                _myOfferings.value = it
            }
        }
    }

    // ── Form state ─────────────────────────────────────────────────────
    data class FormState(
        val id: String = "",
        val title: String = "",
        val description: String = "",
        val language: String = "en",
        val level: String = "",
        val capacity: Int = 12,
        val schedule: String = "",
        val colorTheme: String = "ocean",
        val emoji: String = "book",
        val coverImageUrl: String = "",
        val pickedImageUri: Uri? = null,
        val enabledTools: Set<String> = setOf("grammar", "speaking", "writing", "reading"),
        val isLoading: Boolean = false,
        val isUploadingImage: Boolean = false,
        val error: String? = null,
        val isSaved: Boolean = false
    )

    private val _formState = MutableStateFlow(FormState())
    val formState: StateFlow<FormState> = _formState.asStateFlow()

    fun startCreate() {
        _formState.value = FormState()
    }

    fun startEdit(offeringId: String) {
        viewModelScope.launch {
            _formState.value = _formState.value.copy(isLoading = true, error = null)
            repo.getOffering(offeringId).fold(
                onSuccess = { o ->
                    _formState.value = FormState(
                        id            = o.id,
                        title         = o.title,
                        description   = o.description,
                        language      = o.language,
                        level         = o.level,
                        capacity      = o.capacity,
                        schedule      = o.schedule,
                        colorTheme    = o.colorTheme,
                        emoji         = o.emoji,
                        coverImageUrl = o.coverImageUrl,
                        enabledTools  = o.enabledTools.toSet().ifEmpty {
                            setOf("grammar", "speaking", "writing", "reading")
                        }
                    )
                },
                onFailure = {
                    _formState.value = _formState.value.copy(
                        isLoading = false,
                        error = "Couldn't load offering: ${it.message}"
                    )
                }
            )
        }
    }

    fun setPickedImage(uri: Uri?) {
        _formState.value = _formState.value.copy(pickedImageUri = uri)
    }

    fun removeCoverImage() {
        _formState.value = _formState.value.copy(
            pickedImageUri = null,
            coverImageUrl = ""
        )
    }

    fun toggleTool(key: String) {
        val cur = _formState.value.enabledTools
        _formState.value = _formState.value.copy(
            enabledTools = if (cur.contains(key)) cur - key else cur + key
        )
    }

    fun updateTitle(v: String)       { _formState.value = _formState.value.copy(title = v, error = null) }
    fun updateDescription(v: String) { _formState.value = _formState.value.copy(description = v) }
    fun updateLanguage(v: String)    { _formState.value = _formState.value.copy(language = v) }
    fun updateLevel(v: String)       { _formState.value = _formState.value.copy(level = v) }
    fun updateCapacity(v: Int)       { _formState.value = _formState.value.copy(capacity = v.coerceIn(1, 200)) }
    fun updateSchedule(v: String)    { _formState.value = _formState.value.copy(schedule = v) }
    fun updateColorTheme(v: String)  { _formState.value = _formState.value.copy(colorTheme = v) }
    fun updateEmoji(v: String)       { _formState.value = _formState.value.copy(emoji = v) }

    fun save(teacherId: String, teacherName: String) {
        val current = _formState.value
        if (current.title.isBlank()) {
            _formState.value = current.copy(error = "Title is required")
            return
        }
        if (current.description.isBlank()) {
            _formState.value = current.copy(error = "Description is required")
            return
        }
        viewModelScope.launch {
            _formState.value = current.copy(isLoading = true, error = null)
            try {
                // 1. Save the offering document (create or update). For a new
                //    offering, we save once with whatever coverImageUrl we already
                //    have (might be empty), then upload the picked image and patch
                //    the URL afterwards.
                val offering = Offering(
                    id            = current.id,
                    title         = current.title.trim(),
                    description   = current.description.trim(),
                    language      = current.language,
                    level         = current.level,
                    teacherId     = teacherId,
                    teacherName   = teacherName,
                    capacity      = current.capacity,
                    schedule      = current.schedule.trim(),
                    colorTheme    = current.colorTheme,
                    emoji         = current.emoji,
                    coverImageUrl = current.coverImageUrl,
                    enabledTools  = current.enabledTools.toList(),
                    status        = "open"
                )

                val savedId = if (current.id.isBlank()) {
                    repo.createOffering(offering).getOrThrow()
                } else {
                    repo.updateOffering(offering).getOrThrow()
                    current.id
                }

                // 2. If a new image was picked, upload to Firebase Storage and
                //    patch coverImageUrl on the offering.
                current.pickedImageUri?.let { uri ->
                    _formState.value = _formState.value.copy(isUploadingImage = true)
                    val downloadUrl = uploadCoverImage(savedId, uri).getOrThrow()
                    repo.setCoverImageUrl(savedId, downloadUrl)
                    _formState.value = _formState.value.copy(
                        coverImageUrl  = downloadUrl,
                        pickedImageUri = null,
                        isUploadingImage = false
                    )
                }

                _formState.value = _formState.value.copy(isLoading = false, isSaved = true)
            } catch (e: Exception) {
                Log.e("OfferingVM", "save failed", e)
                _formState.value = _formState.value.copy(
                    isLoading = false,
                    isUploadingImage = false,
                    error = e.message ?: "Save failed"
                )
            }
        }
    }

    /**
     * Uploads an image URI to Firebase Storage at offerings/{offeringId}/cover.jpg
     * and returns the public download URL on success.
     */
    private suspend fun uploadCoverImage(offeringId: String, uri: Uri): Result<String> = try {
        val ref = FirebaseStorage.getInstance().reference
            .child("offerings/$offeringId/cover.jpg")
        ref.putFile(uri).await()
        val url = ref.downloadUrl.await().toString()
        Result.success(url)
    } catch (e: Exception) {
        Log.e("OfferingVM", "uploadCoverImage failed", e)
        Result.failure(e)
    }

    fun toggleStatus(offering: Offering) {
        val newStatus = if (offering.status == "open") "closed" else "open"
        viewModelScope.launch { repo.setStatus(offering.id, newStatus) }
    }

    fun deleteOffering(offeringId: String) {
        viewModelScope.launch { repo.deleteOffering(offeringId) }
    }

    fun clearError() {
        _formState.value = _formState.value.copy(error = null)
    }
}
