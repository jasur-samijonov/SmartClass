package com.smartclass.ai.ui.grammar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.smartclass.ai.data.model.GrammarMistake
import com.smartclass.ai.data.model.GrammarReport
import com.smartclass.ai.data.model.GrammarSummary
import com.google.firebase.auth.FirebaseAuth
import com.smartclass.ai.data.service.ai.AIService
import com.smartclass.ai.util.StreakManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

data class GrammarUiState(
    val inputText: String = "",
    val isLoading: Boolean = false,
    val report: GrammarReport? = null,
    val error: String? = null,
    val inputMode: InputMode = InputMode.TEXT,
    val selectedImageUri: Uri? = null,
    val extractedText: String? = null
)

enum class InputMode { TEXT, PHOTO }

class GrammarViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(GrammarUiState())
    val uiState: StateFlow<GrammarUiState> = _uiState.asStateFlow()
    private val gson = Gson()

    fun updateInputText(text: String) {
        _uiState.value = _uiState.value.copy(inputText = text, report = null)
    }

    fun setInputMode(mode: InputMode) {
        _uiState.value = _uiState.value.copy(inputMode = mode)
    }

    fun setSelectedImage(uri: Uri) {
        _uiState.value = _uiState.value.copy(selectedImageUri = uri, report = null, extractedText = null)
    }

    fun clearImage() {
        _uiState.value = _uiState.value.copy(selectedImageUri = null, extractedText = null)
    }

    fun checkGrammar() {
        val text = _uiState.value.inputText.trim()
        if (text.isBlank()) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            AIService.checkGrammar(text).fold(
                onSuccess = { response ->
                    parseGrammarResponse(response)
                    awardXp(5)   // grammar check = 5 XP
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = error.message ?: "Failed to check grammar"
                    )
                }
            )
        }
    }

    /** Records the activity for streak/XP. Fire-and-forget. */
    private fun awardXp(xp: Int) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        viewModelScope.launch { StreakManager.recordActivity(uid, xp) }
    }

    /**
     * Check grammar from a photo of a copybook.
     * Converts the image to base64 and sends to Gemini for OCR + grammar check.
     */
    fun checkGrammarFromImage(context: Context) {
        val uri = _uiState.value.selectedImageUri ?: return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            try {
                // Convert image URI to base64
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()

                if (bitmap == null) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "Could not read the image. Please try again."
                    )
                    return@launch
                }

                // Resize if too large (Gemini has limits)
                val resized = resizeBitmap(bitmap, maxWidth = 1024, maxHeight = 1024)
                val base64 = bitmapToBase64(resized)

                // Determine MIME type
                val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"

                // Send to Gemini
                AIService.checkGrammarFromImage(base64, mimeType).fold(
                    onSuccess = { response -> parseImageGrammarResponse(response) },
                    onFailure = { error ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = error.message ?: "Failed to analyze image"
                        )
                    }
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Error processing image: ${e.message}"
                )
            }
        }
    }

    private fun parseGrammarResponse(response: String) {
        try {
            val cleanJson = response
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val report = gson.fromJson(cleanJson, GrammarReport::class.java)
            _uiState.value = _uiState.value.copy(isLoading = false, report = report)
        } catch (e: Exception) {
            val simpleReport = GrammarReport(
                mistakes = emptyList(),
                summary = GrammarSummary(
                    totalMistakes = 0,
                    teacherNote = response
                )
            )
            _uiState.value = _uiState.value.copy(isLoading = false, report = simpleReport)
        }
    }

    private fun parseImageGrammarResponse(response: String) {
        try {
            val cleanJson = response
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            // Parse the extended response that includes extractedText
            val jsonObj = gson.fromJson(cleanJson, Map::class.java)
            val extractedText = jsonObj["extractedText"] as? String ?: ""

            val report = gson.fromJson(cleanJson, GrammarReport::class.java)
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                report = report,
                extractedText = extractedText
            )
        } catch (e: Exception) {
            val simpleReport = GrammarReport(
                mistakes = emptyList(),
                summary = GrammarSummary(
                    totalMistakes = 0,
                    teacherNote = response
                )
            )
            _uiState.value = _uiState.value.copy(isLoading = false, report = simpleReport)
        }
    }

    private fun resizeBitmap(bitmap: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxWidth && height <= maxHeight) return bitmap

        val ratio = minOf(maxWidth.toFloat() / width, maxHeight.toFloat() / height)
        val newWidth = (width * ratio).toInt()
        val newHeight = (height * ratio).toInt()
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
        val bytes = stream.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun clearReport() {
        _uiState.value = GrammarUiState()
    }
}
