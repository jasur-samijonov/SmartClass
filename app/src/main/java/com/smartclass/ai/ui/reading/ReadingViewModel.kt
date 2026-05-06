package com.smartclass.ai.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.smartclass.ai.data.model.*
import com.smartclass.ai.data.repository.ReadingRepository
import com.smartclass.ai.data.service.ai.AIService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// ============================================================
// UI STATE
// ============================================================

data class ReadingUiState(
    // Loading / init
    val isLoading: Boolean = true,
    val isTeacher: Boolean = false,

    // Classroom selection
    val classrooms: List<Classroom> = emptyList(),
    val selectedClassroom: Classroom? = null,
    val showClassroomPicker: Boolean = false,

    // Tab navigation
    // Teacher: 0=Readings, 1=Heatmap, 2=Challenges, 3=Leaderboard
    // Student: 0=Readings, 1=Challenges, 2=Leaderboard
    val selectedTab: Int = 0,

    // Reading Trace flow
    val availableTexts: List<ReadingText> = emptyList(),
    val currentText: ReadingText? = null,
    val currentBlockIndex: Int = 0,
    val currentTrace: ReadingTrace? = null,
    val blockTraces: MutableList<BlockTrace> = mutableListOf(),

    // Block interaction state
    val showMicroReaction: Boolean = false,
    val microReactionAnswered: Boolean = false,
    val selectedMicroReaction: String = "",
    val highlightedSentence: String = "",
    val highlightReason: String = "",
    val showHighlightPrompt: Boolean = false,
    val highlightValidating: Boolean = false,
    val highlightValid: Boolean? = null,
    val highlightFeedback: String = "",
    val meaningResponse: String = "",
    val showMeaningPrompt: Boolean = false,
    val meaningChecking: Boolean = false,
    val meaningFeedback: String = "",
    val meaningUnderstood: Boolean? = null,

    // Exit sentence
    val showExitPrompt: Boolean = false,
    val exitSentence: String = "",
    val exitValidating: Boolean = false,
    val exitValid: Boolean? = null,
    val exitFeedback: String = "",

    // Peer highlights
    val peerHighlights: List<PeerHighlight> = emptyList(),
    val showPeerHighlights: Boolean = false,

    // Teacher heatmap
    val heatmapEntries: List<ReadingHeatmapEntry> = emptyList(),

    // Reading leaderboard
    val leaderboardEntries: List<LeaderboardEntry> = emptyList(),

    // Reading challenges
    val challenges: List<ReadingChallenge> = emptyList(),
    val selectedChallenge: ReadingChallenge? = null,
    val challengeProgress: List<ReadingProgress> = emptyList(),
    val myProgress: ReadingProgress? = null,
    val showCreateChallengeDialog: Boolean = false,
    val showLogReadingDialog: Boolean = false,

    // Create reading dialog (teacher)
    val showCreateReadingDialog: Boolean = false,

    // General
    val blockStartTime: Long = 0L,
    val error: String? = null
)

// ============================================================
// VIEW MODEL
// ============================================================

class ReadingViewModel : ViewModel() {
    private val readingRepository = ReadingRepository()
    private val _uiState = MutableStateFlow(ReadingUiState())
    val uiState: StateFlow<ReadingUiState> = _uiState.asStateFlow()

    init {
        loadInitialData()
    }

    // ============================================================
    // INITIALIZATION — load classrooms and determine role
    // ============================================================

    private fun loadInitialData() {
        viewModelScope.launch {
            try {
                val role = readingRepository.getUserRole().getOrDefault("student")
                val isTeacher = role == "teacher"
                val classrooms = readingRepository.getUserClassrooms().getOrDefault(emptyList())

                when {
                    classrooms.isEmpty() -> {
                        // No classrooms — show empty state
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isTeacher = isTeacher,
                            classrooms = emptyList()
                        )
                    }
                    classrooms.size == 1 -> {
                        // Single classroom — auto-select
                        _uiState.value = _uiState.value.copy(
                            isTeacher = isTeacher,
                            classrooms = classrooms,
                            selectedClassroom = classrooms.first()
                        )
                        loadClassroomData(classrooms.first())
                    }
                    else -> {
                        // Multiple classrooms — show picker
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isTeacher = isTeacher,
                            classrooms = classrooms,
                            showClassroomPicker = true
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message
                )
            }
        }
    }

    fun selectClassroom(classroom: Classroom) {
        _uiState.value = _uiState.value.copy(
            selectedClassroom = classroom,
            showClassroomPicker = false,
            isLoading = true
        )
        loadClassroomData(classroom)
    }

    fun changeClassroom() {
        _uiState.value = _uiState.value.copy(
            showClassroomPicker = true,
            selectedClassroom = null,
            availableTexts = emptyList(),
            heatmapEntries = emptyList(),
            leaderboardEntries = emptyList(),
            challenges = emptyList(),
            selectedChallenge = null,
            challengeProgress = emptyList(),
            myProgress = null
        )
    }

    private fun loadClassroomData(classroom: Classroom) {
        // Load reading texts for this classroom
        viewModelScope.launch {
            try {
                readingRepository.getReadingTexts(classroom.id).collect { texts ->
                    _uiState.value = _uiState.value.copy(
                        availableTexts = texts,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Failed to load readings: ${e.message}"
                )
            }
        }

        // Load heatmap data (teacher), leaderboard, and challenges
        if (_uiState.value.isTeacher) {
            loadHeatmapData(classroom)
        }
        loadLeaderboard(classroom)
        loadChallenges(classroom)
    }

    // ============================================================
    // TEACHER: CREATE READING TEXT
    // ============================================================

    fun showCreateReadingDialog() {
        _uiState.value = _uiState.value.copy(showCreateReadingDialog = true)
    }

    fun hideCreateReadingDialog() {
        _uiState.value = _uiState.value.copy(showCreateReadingDialog = false)
    }

    /**
     * Teacher provides raw block texts. AI auto-generates micro-reaction questions for each block.
     */
    fun createReadingText(title: String, cefrLevel: String, rawBlockTexts: List<String>) {
        val classroom = _uiState.value.selectedClassroom ?: return
        _uiState.value = _uiState.value.copy(isLoading = true)

        viewModelScope.launch {
            try {
                val gson = Gson()
                val blocks = rawBlockTexts.mapIndexed { index, text ->
                    // AI generates micro-reaction for each block
                    val microReaction = try {
                        AIService.generateMicroReaction(text).fold(
                            onSuccess = { json ->
                                val cleaned = json.trim()
                                    .removePrefix("```json").removePrefix("```")
                                    .removeSuffix("```").trim()
                                val parsed = gson.fromJson(cleaned, MicroReactionJson::class.java)
                                MicroReaction(
                                    question = parsed.question,
                                    options = parsed.options,
                                    type = parsed.type ?: "surprise"
                                )
                            },
                            onFailure = { null }
                        )
                    } catch (e: Exception) { null }

                    ReadingBlock(
                        index = index,
                        text = text.trim(),
                        wordCount = text.trim().split("\\s+".toRegex()).size,
                        microReaction = microReaction
                    )
                }

                val readingText = ReadingText(
                    title = title,
                    blocks = blocks,
                    classroomId = classroom.id,
                    cefrLevel = cefrLevel
                )
                readingRepository.createReadingText(readingText).fold(
                    onSuccess = {
                        _uiState.value = _uiState.value.copy(
                            showCreateReadingDialog = false,
                            isLoading = false
                        )
                    },
                    onFailure = {
                        _uiState.value = _uiState.value.copy(
                            error = it.message,
                            isLoading = false
                        )
                    }
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = e.message,
                    isLoading = false
                )
            }
        }
    }

    // Helper class for parsing AI-generated micro-reaction JSON
    private data class MicroReactionJson(
        val question: String = "",
        val options: List<String> = emptyList(),
        val type: String? = "surprise"
    )

    // ============================================================
    // HEATMAP — real data from reading traces
    // ============================================================

    private fun loadHeatmapData(classroom: Classroom) {
        viewModelScope.launch {
            try {
                val traces = readingRepository.getAllTracesForClassroom(classroom.id).getOrDefault(emptyList())
                val studentIds = classroom.studentIds.distinct()
                val studentNames = readingRepository.getStudentProfiles(studentIds).getOrDefault(emptyMap())

                // Build heatmap entries per student
                val entries = studentIds.map { studentId ->
                    val studentTraces = traces.filter { it.userId == studentId }
                    val name = studentNames[studentId] ?: "Unknown"

                    if (studentTraces.isEmpty()) {
                        ReadingHeatmapEntry(
                            studentId = studentId,
                            studentName = name,
                            totalBlocks = 0,
                            blocksCompleted = 0,
                            stoppedAtBlock = 0,
                            highlightQuality = "",
                            averageTimePerBlock = 0,
                            fastBlocks = emptyList(),
                            status = "not started"
                        )
                    } else {
                        // Aggregate across all their reading traces
                        val totalBlocksDone = studentTraces.sumOf { it.blockTraces.size }
                        val totalTime = studentTraces.sumOf { trace ->
                            trace.blockTraces.sumOf { it.timeSpentSeconds }
                        }
                        val avgTime = if (totalBlocksDone > 0) totalTime / totalBlocksDone else 0
                        val completedCount = studentTraces.count { it.status == "completed" }
                        val totalAssigned = _uiState.value.availableTexts.size

                        // Detect fast blocks (< 30 seconds per block = likely skimming)
                        val fastBlocks = studentTraces.flatMap { trace ->
                            trace.blockTraces.filter { it.timeSpentSeconds < 30 }.map { it.blockIndex }
                        }

                        // Check highlight quality: if most highlights are valid, "genuine"
                        val allHighlights = studentTraces.flatMap { it.blockTraces }
                        val validCount = allHighlights.count { it.highlightValid }
                        val highlightQuality = when {
                            allHighlights.isEmpty() -> ""
                            validCount.toFloat() / allHighlights.size >= 0.7f -> "genuine"
                            else -> "random"
                        }

                        val status = when {
                            completedCount == totalAssigned && totalAssigned > 0 -> "read carefully"
                            fastBlocks.size > totalBlocksDone / 2 -> "skimmed"
                            completedCount > 0 -> "incomplete"
                            else -> "not started"
                        }

                        ReadingHeatmapEntry(
                            studentId = studentId,
                            studentName = name,
                            totalBlocks = totalBlocksDone,
                            blocksCompleted = completedCount,
                            stoppedAtBlock = if (status == "incomplete") {
                                studentTraces.lastOrNull()?.blockTraces?.lastOrNull()?.blockIndex ?: 0
                            } else -1,
                            highlightQuality = highlightQuality,
                            averageTimePerBlock = avgTime,
                            fastBlocks = fastBlocks,
                            status = status
                        )
                    }
                }

                _uiState.value = _uiState.value.copy(heatmapEntries = entries)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = e.message)
            }
        }
    }

    // ============================================================
    // LEADERBOARD
    // ============================================================

    private fun loadLeaderboard(classroom: Classroom) {
        viewModelScope.launch {
            readingRepository.buildReadingLeaderboard(classroom.id).fold(
                onSuccess = { entries ->
                    _uiState.value = _uiState.value.copy(leaderboardEntries = entries)
                },
                onFailure = { }
            )
        }
    }

    // ============================================================
    // READING CHALLENGES
    // ============================================================

    private fun loadChallenges(classroom: Classroom) {
        viewModelScope.launch {
            try {
                readingRepository.getChallenges(classroom.id).collect { challenges ->
                    _uiState.value = _uiState.value.copy(challenges = challenges)
                }
            } catch (e: Exception) {
                // Firestore may require a composite index for this query
                // (classroomId + createdAt). Fail gracefully instead of crashing.
                _uiState.value = _uiState.value.copy(
                    error = "Failed to load challenges: ${e.message}"
                )
            }
        }
    }

    fun showCreateChallengeDialog() {
        _uiState.value = _uiState.value.copy(showCreateChallengeDialog = true)
    }

    fun hideCreateChallengeDialog() {
        _uiState.value = _uiState.value.copy(showCreateChallengeDialog = false)
    }

    fun createChallenge(title: String, description: String, durationDays: Int, minutesPerDay: Int) {
        val classroom = _uiState.value.selectedClassroom ?: return
        viewModelScope.launch {
            val challenge = ReadingChallenge(
                classroomId = classroom.id,
                title = title,
                description = description,
                durationDays = durationDays,
                minutesPerDay = minutesPerDay
            )
            readingRepository.createChallenge(challenge).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(showCreateChallengeDialog = false)
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(error = it.message)
                }
            )
        }
    }

    fun joinChallenge(challengeId: String) {
        viewModelScope.launch {
            readingRepository.joinChallenge(challengeId).fold(
                onSuccess = {
                    awardXp(5)
                    // Reload progress for the selected challenge
                    _uiState.value.selectedChallenge?.let { loadChallengeProgress(it.id) }
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(error = it.message)
                }
            )
        }
    }

    fun selectChallenge(challenge: ReadingChallenge) {
        _uiState.value = _uiState.value.copy(selectedChallenge = challenge)
        loadChallengeProgress(challenge.id)
    }

    fun deselectChallenge() {
        _uiState.value = _uiState.value.copy(
            selectedChallenge = null,
            challengeProgress = emptyList(),
            myProgress = null
        )
    }

    private fun loadChallengeProgress(challengeId: String) {
        viewModelScope.launch {
            readingRepository.getChallengeProgress(challengeId).fold(
                onSuccess = { progress ->
                    _uiState.value = _uiState.value.copy(challengeProgress = progress)
                },
                onFailure = { }
            )
            readingRepository.getMyProgress(challengeId).fold(
                onSuccess = { progress ->
                    _uiState.value = _uiState.value.copy(myProgress = progress)
                },
                onFailure = { }
            )
        }
    }

    fun showLogReadingDialog() {
        _uiState.value = _uiState.value.copy(showLogReadingDialog = true)
    }

    fun hideLogReadingDialog() {
        _uiState.value = _uiState.value.copy(showLogReadingDialog = false)
    }

    fun logDailyReading(bookTitle: String, minutesRead: Int, reaction: String, note: String) {
        val challenge = _uiState.value.selectedChallenge ?: return
        viewModelScope.launch {
            readingRepository.logDailyReading(challenge.id, bookTitle, minutesRead, reaction, note).fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(showLogReadingDialog = false)
                    loadChallengeProgress(challenge.id)
                },
                onFailure = {
                    _uiState.value = _uiState.value.copy(error = it.message)
                }
            )
        }
    }

    // ============================================================
    // TAB NAVIGATION
    // ============================================================

    fun selectTab(index: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = index)
    }

    // ============================================================
    // READING TRACE FLOW
    // ============================================================

    fun startReading(text: ReadingText) {
        _uiState.value = _uiState.value.copy(
            currentText = text,
            currentBlockIndex = 0,
            blockTraces = mutableListOf(),
            showMicroReaction = false,
            microReactionAnswered = false,
            showHighlightPrompt = false,
            showMeaningPrompt = false,
            highlightedSentence = "",
            highlightReason = "",
            meaningResponse = "",
            showExitPrompt = false,
            exitSentence = "",
            exitValid = null,
            blockStartTime = System.currentTimeMillis(),
            highlightValid = null,
            highlightFeedback = "",
            meaningFeedback = "",
            meaningUnderstood = null,
            selectedMicroReaction = ""
        )
    }

    fun selectMicroReaction(answer: String) {
        _uiState.value = _uiState.value.copy(
            selectedMicroReaction = answer,
            microReactionAnswered = true,
            showHighlightPrompt = true
        )
    }

    fun setHighlightReason(reason: String) {
        _uiState.value = _uiState.value.copy(highlightReason = reason)
    }

    fun updateHighlightText(text: String) {
        _uiState.value = _uiState.value.copy(highlightedSentence = text)
    }

    fun submitHighlight() {
        val state = _uiState.value
        if (state.highlightedSentence.isBlank() || state.highlightReason.isBlank()) return

        _uiState.value = state.copy(highlightValidating = true)

        viewModelScope.launch {
            delay(1200)
            val blockText = state.currentText?.blocks?.getOrNull(state.currentBlockIndex)?.text ?: ""
            val isValid = blockText.contains(state.highlightedSentence.take(20), ignoreCase = true)

            _uiState.value = _uiState.value.copy(
                highlightValidating = false,
                highlightValid = isValid,
                highlightFeedback = if (isValid) "Good highlight! Moving on..."
                                    else "This doesn't seem to be from the text. Try selecting an actual sentence from the passage.",
                showMeaningPrompt = isValid
            )
        }
    }

    fun updateMeaningResponse(text: String) {
        _uiState.value = _uiState.value.copy(meaningResponse = text)
    }

    fun submitMeaning() {
        val state = _uiState.value
        if (state.meaningResponse.isBlank()) return

        _uiState.value = state.copy(meaningChecking = true)

        viewModelScope.launch {
            delay(1000)
            val isGenuine = state.meaningResponse.split(" ").size >= 3

            _uiState.value = _uiState.value.copy(
                meaningChecking = false,
                meaningUnderstood = isGenuine,
                meaningFeedback = if (isGenuine) "Got it! Let's move to the next part."
                                  else "Try to describe what's happening in your own words."
            )

            if (isGenuine) {
                delay(1500)
                saveBlockTraceAndAdvance()
            }
        }
    }

    private fun saveBlockTraceAndAdvance() {
        val state = _uiState.value
        val now = System.currentTimeMillis()

        val blockTrace = BlockTrace(
            blockIndex = state.currentBlockIndex,
            highlightedSentence = state.highlightedSentence,
            highlightValid = state.highlightValid ?: false,
            highlightReason = state.highlightReason,
            microReactionAnswer = state.selectedMicroReaction,
            meaningResponse = state.meaningResponse,
            timeSpentSeconds = ((now - state.blockStartTime) / 1000).toInt(),
            startedAt = state.blockStartTime,
            completedAt = now
        )

        val updatedTraces = state.blockTraces.toMutableList().apply { add(blockTrace) }
        val totalBlocks = state.currentText?.blocks?.size ?: 0
        val nextIndex = state.currentBlockIndex + 1

        if (nextIndex >= totalBlocks) {
            _uiState.value = state.copy(
                blockTraces = updatedTraces,
                showExitPrompt = true,
                showMicroReaction = false,
                showHighlightPrompt = false,
                showMeaningPrompt = false
            )
        } else {
            _uiState.value = state.copy(
                blockTraces = updatedTraces,
                currentBlockIndex = nextIndex,
                showMicroReaction = false,
                microReactionAnswered = false,
                selectedMicroReaction = "",
                showHighlightPrompt = false,
                highlightedSentence = "",
                highlightReason = "",
                highlightValid = null,
                highlightFeedback = "",
                highlightValidating = false,
                showMeaningPrompt = false,
                meaningResponse = "",
                meaningFeedback = "",
                meaningUnderstood = null,
                meaningChecking = false,
                blockStartTime = System.currentTimeMillis()
            )
        }
    }

    fun showMicroReaction() {
        _uiState.value = _uiState.value.copy(showMicroReaction = true)
    }

    // ============================================================
    // EXIT SENTENCE
    // ============================================================

    fun updateExitSentence(text: String) {
        _uiState.value = _uiState.value.copy(exitSentence = text)
    }

    fun submitExitSentence() {
        val state = _uiState.value
        if (state.exitSentence.isBlank()) return

        _uiState.value = state.copy(exitValidating = true)

        viewModelScope.launch {
            delay(1500)
            val isRelevant = state.exitSentence.split(" ").size >= 4

            _uiState.value = _uiState.value.copy(
                exitValidating = false,
                exitValid = isRelevant,
                exitFeedback = if (isRelevant) "Your reading trace is complete! Great job."
                               else "Try to write something specific about what you read."
            )
        }
    }

    fun finishReading() {
        // Save the completed trace to Firestore
        val state = _uiState.value
        val text = state.currentText
        val classroom = state.selectedClassroom

        if (text != null && classroom != null) {
            viewModelScope.launch {
                val trace = ReadingTrace(
                    userId = readingRepository.currentUserId ?: "",
                    readingTextId = text.id,
                    classroomId = classroom.id,
                    blockTraces = state.blockTraces.toList(),
                    exitSentence = state.exitSentence,
                    exitSentenceValid = state.exitValid ?: false,
                    startedAt = state.blockTraces.firstOrNull()?.startedAt ?: 0L,
                    completedAt = System.currentTimeMillis(),
                    status = "completed"
                )
                readingRepository.saveReadingTrace(trace)

                // Refresh heatmap and leaderboard
                if (state.isTeacher) {
                    loadHeatmapData(classroom)
                }
                loadLeaderboard(classroom)
            }
        }

        _uiState.value = _uiState.value.copy(
            currentText = null,
            currentBlockIndex = 0,
            showExitPrompt = false,
            exitSentence = "",
            exitValid = null,
            blockTraces = mutableListOf()
        )
    }

    private fun awardXp(xp: Int) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        viewModelScope.launch {
            com.smartclass.ai.util.StreakManager.recordActivity(uid, xp)
        }
    }
}
