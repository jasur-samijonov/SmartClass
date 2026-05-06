package com.smartclass.ai.ui.speaking

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.smartclass.ai.data.model.SpeakingFeedback
import com.smartclass.ai.data.model.SpeakingScores
import com.smartclass.ai.data.model.SpeakingTask
import com.smartclass.ai.data.model.VocabItem
import com.smartclass.ai.data.service.ai.AIService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

data class SpeakingUiState(
    val currentTask: SpeakingTask? = null,
    val feedback: SpeakingFeedback? = null,
    val examType: String = "",
    val part: String = "",
    val isLoading: Boolean = false,
    val isEvaluating: Boolean = false,
    val isRecording: Boolean = false,
    val hasRecording: Boolean = false,
    val recordingDurationSec: Int = 0,
    val error: String? = null
)

class SpeakingViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(SpeakingUiState())
    val uiState: StateFlow<SpeakingUiState> = _uiState.asStateFlow()
    private val gson = Gson()

    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var recordingStartTime: Long = 0

    fun generateTask(examType: String, part: String) {
        _uiState.value = _uiState.value.copy(
            isLoading = true, error = null, examType = examType, part = part,
            currentTask = null, feedback = null, hasRecording = false, recordingDurationSec = 0
        )
        viewModelScope.launch {
            AIService.generateSpeakingTask(examType, part).fold(
                onSuccess = { response ->
                    try {
                        val clean = response.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                        val task = gson.fromJson(clean, SpeakingTask::class.java)
                        _uiState.value = _uiState.value.copy(isLoading = false, currentTask = task)
                    } catch (e: Exception) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            currentTask = SpeakingTask(
                                topic = "Describe a place you visited recently that impressed you.",
                                ideas = listOf("Where it was", "Why you went there", "What you saw", "How it made you feel"),
                                vocabulary = listOf(
                                    VocabItem("breathtaking", "extremely beautiful or amazing"),
                                    VocabItem("memorable", "worth remembering"),
                                    VocabItem("atmosphere", "the feeling of a place"),
                                    VocabItem("scenery", "the natural features of a landscape"),
                                    VocabItem("captivating", "attracting and holding attention")
                                ),
                                grammar = listOf("Past tense for narrating", "Adjective + noun collocations", "I was struck by..."),
                                timeLimit = 120
                            )
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.value = _uiState.value.copy(isLoading = false, error = error.message)
                }
            )
        }
    }

    fun startRecording(context: Context) {
        try {
            audioFile = File(context.cacheDir, "speaking_response_${System.currentTimeMillis()}.m4a")

            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setAudioChannels(1)
                setOutputFile(audioFile?.absolutePath)
                prepare()
                start()
            }

            recordingStartTime = System.currentTimeMillis()
            _uiState.value = _uiState.value.copy(isRecording = true, error = null, hasRecording = false)
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                error = "Failed to start recording: ${e.message}"
            )
        }
    }

    fun stopRecording() {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null

            val durationSec = ((System.currentTimeMillis() - recordingStartTime) / 1000).toInt()
            _uiState.value = _uiState.value.copy(
                isRecording = false,
                hasRecording = true,
                recordingDurationSec = durationSec
            )
        } catch (e: Exception) {
            mediaRecorder?.release()
            mediaRecorder = null
            _uiState.value = _uiState.value.copy(
                isRecording = false,
                error = "Recording failed: ${e.message}"
            )
        }
    }

    fun deleteRecording() {
        audioFile?.delete()
        audioFile = null
        _uiState.value = _uiState.value.copy(hasRecording = false, recordingDurationSec = 0)
    }

    fun submitRecording() {
        val task = _uiState.value.currentTask ?: return
        val file = audioFile ?: return
        if (!file.exists()) {
            _uiState.value = _uiState.value.copy(error = "Recording file not found")
            return
        }

        // Check minimum recording duration (at least 2 seconds)
        if (_uiState.value.recordingDurationSec < 2) {
            _uiState.value = _uiState.value.copy(error = "Recording too short. Please speak for at least 2 seconds.")
            return
        }

        // Check minimum file size (very small files likely contain only silence/static)
        val fileSizeKb = file.length() / 1024
        if (fileSizeKb < 5) {
            _uiState.value = _uiState.value.copy(error = "Recording appears to be empty. Please check your microphone permissions and try again.")
            return
        }

        _uiState.value = _uiState.value.copy(isEvaluating = true, error = null)
        viewModelScope.launch {
            try {
                // Convert audio file to base64
                val audioBytes = file.readBytes()
                val audioBase64 = Base64.encodeToString(audioBytes, Base64.NO_WRAP)

                // Use audio/aac MIME type — AAC in MPEG-4 container works best with this
                AIService.evaluateSpeakingAudio(
                    _uiState.value.examType,
                    task.topic,
                    audioBase64,
                    "audio/aac"
                ).fold(
                    onSuccess = { result ->
                        try {
                            val clean = result.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                            val feedback = gson.fromJson(clean, SpeakingFeedback::class.java)
                            _uiState.value = _uiState.value.copy(isEvaluating = false, feedback = feedback)
                            awardXp(8)   // speaking evaluation is more involved → 8 XP
                        } catch (e: Exception) {
                            _uiState.value = _uiState.value.copy(
                                isEvaluating = false,
                                feedback = SpeakingFeedback(
                                    scores = SpeakingScores(6, 6, 5, 6, 6),
                                    strengths = listOf("Good attempt at the speaking task"),
                                    improvements = listOf("Try to speak more clearly and at a natural pace"),
                                    pronunciationNotes = listOf("Focus on clear word endings"),
                                    modelAnswer = ""
                                )
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.value = _uiState.value.copy(isEvaluating = false, error = error.message)
                    }
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isEvaluating = false,
                    error = "Failed to process audio: ${e.message}"
                )
            }
        }
    }

    fun reset() {
        mediaRecorder?.release()
        mediaRecorder = null
        audioFile?.delete()
        audioFile = null
        _uiState.value = SpeakingUiState()
    }

    override fun onCleared() {
        super.onCleared()
        mediaRecorder?.release()
        audioFile?.delete()
    }

    private fun awardXp(xp: Int) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        viewModelScope.launch {
            com.smartclass.ai.util.StreakManager.recordActivity(uid, xp)
        }
    }
}
