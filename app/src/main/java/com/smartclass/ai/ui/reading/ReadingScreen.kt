package com.smartclass.ai.ui.reading

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartclass.ai.data.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingScreen(
    onNavigateBack: () -> Unit,
    viewModel: ReadingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // If reading is active, show the Reading Trace flow
    if (uiState.currentText != null) {
        ReadingTraceFlow(viewModel = viewModel, uiState = uiState, onNavigateBack = onNavigateBack)
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Reading Hub", fontWeight = FontWeight.Bold)
                        uiState.selectedClassroom?.let {
                            Text(
                                it.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Classroom switcher (if multiple classrooms)
                    if (uiState.classrooms.size > 1 && uiState.selectedClassroom != null) {
                        IconButton(onClick = { viewModel.changeClassroom() }) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Switch class")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (uiState.isTeacher && uiState.selectedClassroom != null) {
                when (uiState.selectedTab) {
                    0 -> {
                        FloatingActionButton(
                            onClick = { viewModel.showCreateReadingDialog() },
                            containerColor = MaterialTheme.colorScheme.primary
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Create Reading")
                        }
                    }
                    2 -> {
                        // Challenges tab for teacher
                        FloatingActionButton(
                            onClick = { viewModel.showCreateChallengeDialog() },
                            containerColor = MaterialTheme.colorScheme.primary
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Create Challenge")
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.classrooms.isEmpty() -> {
                    // No classrooms — empty state
                    NoClassroomState()
                }

                uiState.showClassroomPicker -> {
                    // Multiple classrooms — picker
                    ClassroomPickerScreen(
                        classrooms = uiState.classrooms,
                        onSelect = { viewModel.selectClassroom(it) }
                    )
                }

                uiState.selectedClassroom != null -> {
                    // Main reading hub content
                    ReadingHubContent(viewModel, uiState)
                }
            }
        }
    }

    // Create Reading Dialog
    if (uiState.showCreateReadingDialog) {
        CreateReadingDialog(
            onDismiss = { viewModel.hideCreateReadingDialog() },
            onCreate = { title, level, blocks ->
                viewModel.createReadingText(title, level, blocks)
            }
        )
    }

    // Create Challenge Dialog
    if (uiState.showCreateChallengeDialog) {
        CreateChallengeDialog(
            onDismiss = { viewModel.hideCreateChallengeDialog() },
            onCreate = { title, desc, days, mins ->
                viewModel.createChallenge(title, desc, days, mins)
            }
        )
    }

    // Log Daily Reading Dialog
    if (uiState.showLogReadingDialog) {
        LogReadingDialog(
            onDismiss = { viewModel.hideLogReadingDialog() },
            onLog = { bookTitle, minutes, reaction, note ->
                viewModel.logDailyReading(bookTitle, minutes, reaction, note)
            }
        )
    }
}

// ============================================================
// NO CLASSROOM STATE
// ============================================================

@Composable
fun NoClassroomState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                Icons.Default.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "No classrooms yet",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Join a classroom to access reading materials assigned by your teacher.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

// ============================================================
// CLASSROOM PICKER
// ============================================================

@Composable
fun ClassroomPickerScreen(
    classrooms: List<Classroom>,
    onSelect: (Classroom) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Choose a classroom",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                "Select which class you want to read for:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        items(classrooms) { classroom ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(classroom) },
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            classroom.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            classroom.subject,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ============================================================
// MAIN READING HUB CONTENT (after classroom selected)
// ============================================================

@Composable
fun ReadingHubContent(viewModel: ReadingViewModel, uiState: ReadingUiState) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Show error banner if any
        if (uiState.error != null) {
            Card(
                shape = RoundedCornerShape(0.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        uiState.error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Teacher: Readings(0), Heatmap(1), Challenges(2), Leaderboard(3)
        // Student: Readings(0), Challenges(1), Leaderboard(2)
        if (uiState.isTeacher) {
            ScrollableTabRow(selectedTabIndex = uiState.selectedTab.coerceIn(0, 3)) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Readings") },
                    icon = { Icon(Icons.Default.MenuBook, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Heatmap") },
                    icon = { Icon(Icons.Default.Visibility, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 2,
                    onClick = { viewModel.selectTab(2) },
                    text = { Text("Challenges") },
                    icon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 3,
                    onClick = { viewModel.selectTab(3) },
                    text = { Text("Leaderboard") },
                    icon = { Icon(Icons.Default.EmojiEvents, contentDescription = null) }
                )
            }
        } else {
            TabRow(selectedTabIndex = uiState.selectedTab.coerceIn(0, 2)) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("Readings") },
                    icon = { Icon(Icons.Default.MenuBook, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("Challenges") },
                    icon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 2,
                    onClick = { viewModel.selectTab(2) },
                    text = { Text("Leaderboard") },
                    icon = { Icon(Icons.Default.EmojiEvents, contentDescription = null) }
                )
            }
        }

        if (uiState.isTeacher) {
            when (uiState.selectedTab) {
                0 -> AssignedReadingsTab(uiState.availableTexts, viewModel)
                1 -> HeatmapTab(uiState.heatmapEntries)
                2 -> ChallengesTab(viewModel, uiState)
                3 -> ReadingLeaderboardTab(uiState.leaderboardEntries)
            }
        } else {
            when (uiState.selectedTab) {
                0 -> AssignedReadingsTab(uiState.availableTexts, viewModel)
                1 -> ChallengesTab(viewModel, uiState)
                2 -> ReadingLeaderboardTab(uiState.leaderboardEntries)
            }
        }
    }
}

// ============================================================
// TAB 1: ASSIGNED READINGS LIST
// ============================================================

@Composable
fun AssignedReadingsTab(texts: List<ReadingText>, viewModel: ReadingViewModel) {
    if (texts.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.AutoStories,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "No readings assigned yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Your teacher will add reading texts here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            "Read block by block. Highlight, react, understand. Your trace shows your teacher you read — no summary needed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            items(texts) { text ->
                ReadingTextCard(text = text, onClick = { viewModel.startReading(text) })
            }
        }
    }
}

@Composable
fun ReadingTextCard(text: ReadingText, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AutoStories,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${text.blocks.size} blocks | Level ${text.cefrLevel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(onClick = onClick) {
                    Text("Start")
                }
            }
        }
    }
}

// ============================================================
// READING TRACE FLOW — THE CORE EXPERIENCE
// ============================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingTraceFlow(
    viewModel: ReadingViewModel,
    uiState: ReadingUiState,
    onNavigateBack: () -> Unit
) {
    val text = uiState.currentText ?: return
    val currentBlock = text.blocks.getOrNull(uiState.currentBlockIndex)
    val totalBlocks = text.blocks.size
    val progress = (uiState.currentBlockIndex + 1).toFloat() / totalBlocks

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text.title, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            "Block ${uiState.currentBlockIndex + 1} of $totalBlocks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.finishReading() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
                color = MaterialTheme.colorScheme.primary,
            )

            if (uiState.showExitPrompt) {
                ExitSentenceScreen(viewModel, uiState)
            } else if (currentBlock != null) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            "Meaning-Only Mode",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Just understand. No grammar. No dictionary.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    currentBlock.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    lineHeight = 24.sp
                                )
                            }
                        }
                    }

                    if (!uiState.showMicroReaction && !uiState.microReactionAnswered) {
                        item {
                            Button(
                                onClick = { viewModel.showMicroReaction() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("I've read this block")
                            }
                        }
                    }

                    if (uiState.showMicroReaction && !uiState.microReactionAnswered) {
                        item {
                            MicroReactionCard(
                                question = currentBlock.microReaction?.question ?: "",
                                options = currentBlock.microReaction?.options ?: emptyList(),
                                onSelect = { viewModel.selectMicroReaction(it) }
                            )
                        }
                    }

                    if (uiState.showHighlightPrompt && uiState.highlightValid != true) {
                        item {
                            HighlightPromptCard(
                                highlightedSentence = uiState.highlightedSentence,
                                highlightReason = uiState.highlightReason,
                                isValidating = uiState.highlightValidating,
                                isValid = uiState.highlightValid,
                                feedback = uiState.highlightFeedback,
                                onTextChange = { viewModel.updateHighlightText(it) },
                                onReasonSelect = { viewModel.setHighlightReason(it) },
                                onSubmit = { viewModel.submitHighlight() }
                            )
                        }
                    }

                    if (uiState.showMeaningPrompt) {
                        item {
                            MeaningPromptCard(
                                meaningResponse = uiState.meaningResponse,
                                isChecking = uiState.meaningChecking,
                                understood = uiState.meaningUnderstood,
                                feedback = uiState.meaningFeedback,
                                onTextChange = { viewModel.updateMeaningResponse(it) },
                                onSubmit = { viewModel.submitMeaning() }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(40.dp)) }
                }
            }
        }
    }
}

// ============================================================
// MICRO-REACTION CARD
// ============================================================

@Composable
fun MicroReactionCard(
    question: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    question,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            options.forEach { option ->
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { onSelect(option) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "\"$option\"",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

// ============================================================
// PERSONAL HIGHLIGHT CARD
// ============================================================

@Composable
fun HighlightPromptCard(
    highlightedSentence: String,
    highlightReason: String,
    isValidating: Boolean,
    isValid: Boolean?,
    feedback: String,
    onTextChange: (String) -> Unit,
    onReasonSelect: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Highlight, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Highlight ONE sentence", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Copy a sentence you liked or didn't understand from the text above.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = highlightedSentence,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Paste or type the sentence") },
                minLines = 2,
                maxLines = 4
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text("Why this sentence?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = highlightReason == "liked", onClick = { onReasonSelect("liked") }, label = { Text("I liked it") },
                    leadingIcon = if (highlightReason == "liked") { { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) } } else null)
                FilterChip(selected = highlightReason == "didn't_get", onClick = { onReasonSelect("didn't_get") }, label = { Text("Didn't understand") },
                    leadingIcon = if (highlightReason == "didn't_get") { { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) } } else null)
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isValid == false && feedback.isNotEmpty()) {
                Text(feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = onSubmit,
                modifier = Modifier.fillMaxWidth(),
                enabled = highlightedSentence.isNotBlank() && highlightReason.isNotBlank() && !isValidating,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isValidating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking...")
                } else {
                    Text("Submit Highlight")
                }
            }
        }
    }
}

// ============================================================
// MEANING-ONLY QUESTION CARD
// ============================================================

@Composable
fun MeaningPromptCard(
    meaningResponse: String,
    isChecking: Boolean,
    understood: Boolean?,
    feedback: String,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Spacer(modifier = Modifier.width(8.dp))
                Text("What is happening?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("In your own words, briefly describe what this part is about. No need for perfect English.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(value = meaningResponse, onValueChange = onTextChange, modifier = Modifier.fillMaxWidth(), label = { Text("What is happening in this part?") }, minLines = 2, maxLines = 4)

            if (feedback.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(feedback, style = MaterialTheme.typography.bodySmall, color = if (understood == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onSubmit, modifier = Modifier.fillMaxWidth(), enabled = meaningResponse.isNotBlank() && !isChecking, shape = RoundedCornerShape(12.dp)) {
                if (isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking...")
                } else {
                    Text("Submit")
                }
            }
        }
    }
}

// ============================================================
// EXIT SENTENCE SCREEN
// ============================================================

@Composable
fun ExitSentenceScreen(viewModel: ReadingViewModel, uiState: ReadingUiState) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("All blocks completed!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("One last thing before you go...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Write ONE sentence you can say confidently", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("No grammar check. No summary. Just one thing you understood.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(value = uiState.exitSentence, onValueChange = { viewModel.updateExitSentence(it) }, modifier = Modifier.fillMaxWidth(), label = { Text("Your confident sentence") }, minLines = 2, maxLines = 3)

                    if (uiState.exitFeedback.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(uiState.exitFeedback, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium,
                            color = if (uiState.exitValid == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (uiState.exitValid == true) {
                        Button(onClick = { viewModel.finishReading() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                            Icon(Icons.Default.Done, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Done! View your trace")
                        }
                    } else {
                        Button(onClick = { viewModel.submitExitSentence() }, modifier = Modifier.fillMaxWidth(),
                            enabled = uiState.exitSentence.isNotBlank() && !uiState.exitValidating, shape = RoundedCornerShape(12.dp)) {
                            if (uiState.exitValidating) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Checking...")
                            } else {
                                Text("Submit")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// TAB 2: TEACHER HEATMAP
// ============================================================

@Composable
fun HeatmapTab(entries: List<ReadingHeatmapEntry>) {
    if (entries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Text("No reading activity yet", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Student reading traces will appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Reading Heatmap", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text("Facts, not grades. See who read and how.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                        }
                    }
                }
            }

            items(entries) { entry ->
                HeatmapStudentCard(entry)
            }
        }
    }
}

@Composable
fun HeatmapStudentCard(entry: ReadingHeatmapEntry) {
    val statusColor = when (entry.status) {
        "read carefully" -> Color(0xFF4CAF50)
        "skimmed" -> Color(0xFFFF9800)
        "incomplete" -> Color(0xFFF44336)
        "not started" -> Color(0xFF9E9E9E)
        else -> Color.Gray
    }
    val statusIcon = when (entry.status) {
        "read carefully" -> Icons.Default.CheckCircle
        "skimmed" -> Icons.Default.Warning
        "incomplete" -> Icons.Default.Error
        "not started" -> Icons.Default.RadioButtonUnchecked
        else -> Icons.Default.Help
    }

    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(statusColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(24.dp))
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(entry.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                val statusText = when (entry.status) {
                    "read carefully" -> "Completed ${entry.blocksCompleted} readings"
                    "skimmed" -> buildAnnotatedString {
                        append("${entry.blocksCompleted} readings")
                        if (entry.fastBlocks.isNotEmpty()) {
                            withStyle(SpanStyle(color = Color(0xFFFF9800))) {
                                append(" | ${entry.fastBlocks.size} fast blocks")
                            }
                        }
                    }.toString()
                    "incomplete" -> "${entry.blocksCompleted} readings started"
                    "not started" -> "Has not started"
                    else -> ""
                }
                Text(statusText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (entry.highlightQuality.isNotEmpty()) {
                    val highlightColor = when (entry.highlightQuality) {
                        "genuine" -> Color(0xFF4CAF50)
                        "random" -> Color(0xFFFF9800)
                        else -> Color.Gray
                    }
                    val highlightText = when (entry.highlightQuality) {
                        "genuine" -> "Highlights look genuine"
                        "random" -> "Highlight seems random - may have skimmed"
                        else -> ""
                    }
                    if (highlightText.isNotEmpty()) {
                        Text(highlightText, style = MaterialTheme.typography.labelSmall, color = highlightColor)
                    }
                }
            }

            if (entry.averageTimePerBlock > 0) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${entry.averageTimePerBlock / 60}m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("avg/block", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ============================================================
// TAB 3: READING LEADERBOARD
// ============================================================

@Composable
fun ReadingLeaderboardTab(entries: List<LeaderboardEntry>) {
    if (entries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                Text("No readers yet", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Complete readings to appear on the leaderboard!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top 3 podium
            if (entries.size >= 3) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            ReadingPodiumItem(entries[1], 2)
                            ReadingPodiumItem(entries[0], 1)
                            ReadingPodiumItem(entries[2], 3)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Reading Rankings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            itemsIndexed(entries) { index, entry ->
                ReadingLeaderboardRow(entry, index + 1)
            }
        }
    }
}

@Composable
fun ReadingPodiumItem(entry: LeaderboardEntry, position: Int) {
    val height = when (position) { 1 -> 100.dp; 2 -> 80.dp; else -> 60.dp }
    val medal = when (position) { 1 -> "\uD83E\uDD47"; 2 -> "\uD83E\uDD48"; else -> "\uD83E\uDD49" }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(90.dp)) {
        Text(medal, style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(entry.userName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text("${entry.score.toInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().height(height),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = when (position) { 1 -> 1f; 2 -> 0.7f; else -> 0.5f })
        ) {}
    }
}

@Composable
fun ReadingLeaderboardRow(entry: LeaderboardEntry, position: Int) {
    val trendIcon = when (entry.trend) { "up" -> Icons.Default.TrendingUp; "down" -> Icons.Default.TrendingDown; else -> Icons.Default.TrendingFlat }
    val trendColor = when (entry.trend) { "up" -> MaterialTheme.colorScheme.primary; "down" -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.onSurfaceVariant }

    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = if (position <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("$position", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = if (position <= 3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.userName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text("${entry.score.toInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(trendIcon, contentDescription = null, tint = trendColor, modifier = Modifier.size(20.dp))
        }
    }
}

// ============================================================
// CREATE READING DIALOG (Teacher)
// ============================================================

@Composable
fun CreateReadingDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, List<String>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var cefrLevel by remember { mutableStateOf("B1") }
    var blockText by remember { mutableStateOf("") }
    var blockTexts by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Reading Text") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("A2", "B1", "B2", "C1").forEach { level ->
                            FilterChip(
                                selected = cefrLevel == level,
                                onClick = { cefrLevel = level },
                                label = { Text(level) }
                            )
                        }
                    }
                }

                // Show already added blocks
                if (blockTexts.isNotEmpty()) {
                    items(blockTexts.size) { index ->
                        Card(
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Block ${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${blockTexts[index].split("\\s+".toRegex()).size} words",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = blockText,
                        onValueChange = { blockText = it },
                        label = { Text("Block text (paste a paragraph, 300-500 words)") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "AI will automatically generate micro-reaction questions for each block. Students can't guess answers without reading.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            if (blockText.isNotBlank()) {
                                blockTexts = blockTexts + blockText.trim()
                                blockText = ""
                            }
                        },
                        enabled = blockText.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Block")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, cefrLevel, blockTexts) },
                enabled = title.isNotBlank() && blockTexts.isNotEmpty()
            ) {
                Text("Create Reading")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ============================================================
// CHALLENGES TAB
// ============================================================

@Composable
fun ChallengesTab(viewModel: ReadingViewModel, uiState: ReadingUiState) {
    val selectedChallenge = uiState.selectedChallenge

    if (selectedChallenge != null) {
        // Challenge detail view
        ChallengeDetailView(viewModel, uiState, selectedChallenge)
    } else {
        // Challenge list
        if (uiState.challenges.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.LocalFireDepartment,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "No challenges yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        if (uiState.isTeacher) "Tap + to create a reading challenge for your students."
                        else "Your teacher will create reading challenges here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Join a challenge, read every day, build your streak! Compare progress with classmates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                items(uiState.challenges) { challenge ->
                    ChallengeCard(
                        challenge = challenge,
                        participantCount = challenge.participants.size,
                        onClick = { viewModel.selectChallenge(challenge) }
                    )
                }
            }
        }
    }
}

@Composable
fun ChallengeCard(
    challenge: ReadingChallenge,
    participantCount: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (challenge.isActive)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (challenge.isActive)
                                MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        challenge.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${challenge.durationDays} days | ${challenge.minutesPerDay} min/day | ${challenge.participants.size} joined",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (challenge.isActive) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            "Active",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (challenge.description.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    challenge.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ChallengeDetailView(
    viewModel: ReadingViewModel,
    uiState: ReadingUiState,
    challenge: ReadingChallenge
) {
    val isJoined = uiState.myProgress != null

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Back button + title
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { viewModel.deselectChallenge() }
                    .padding(vertical = 8.dp)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Back to challenges", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }

        // Challenge info card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        challenge.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (challenge.description.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            challenge.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column {
                            Text("Duration", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                            Text("${challenge.durationDays} days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column {
                            Text("Daily Goal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                            Text("${challenge.minutesPerDay} min", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Column {
                            Text("Participants", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.6f))
                            Text("${challenge.participants.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }

        // My progress (if joined)
        if (uiState.myProgress != null) {
            item {
                val progress = uiState.myProgress
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("My Progress", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${progress.currentStreak}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("Current Streak", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${progress.daysCompleted}/${challenge.durationDays}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text("Days Done", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "${progress.totalMinutesRead}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text("Total Min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (progress.longestStreak > 0) {
                            Text(
                                "Longest streak: ${progress.longestStreak} days",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        // Progress bar
                        LinearProgressIndicator(
                            progress = { (progress.daysCompleted.toFloat() / challenge.durationDays).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.showLogReadingDialog() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Log Today's Reading")
                        }
                    }
                }
            }
        }

        // Join button (if not yet joined and not teacher)
        if (!isJoined && !uiState.isTeacher) {
            item {
                Button(
                    onClick = { viewModel.joinChallenge(challenge.id) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Join This Challenge")
                }
            }
        }

        // Participants leaderboard
        if (uiState.challengeProgress.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text("Participants", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(uiState.challengeProgress) { progress ->
                ChallengeParticipantCard(progress, challenge.durationDays)
            }
        }

        item { Spacer(modifier = Modifier.height(60.dp)) }
    }
}

@Composable
fun ChallengeParticipantCard(progress: ReadingProgress, totalDays: Int) {
    val streakColor = when {
        progress.currentStreak >= 5 -> Color(0xFF4CAF50)
        progress.currentStreak >= 3 -> Color(0xFFFF9800)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Streak fire icon
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(streakColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${progress.currentStreak}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = streakColor
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    progress.userName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${progress.daysCompleted}/$totalDays days | ${progress.totalMinutesRead} min total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Streak indicator
            if (progress.currentStreak >= 3) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = streakColor.copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            tint = streakColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            "${progress.currentStreak}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = streakColor
                        )
                    }
                }
            }
        }
    }
}

// ============================================================
// CREATE CHALLENGE DIALOG (Teacher)
// ============================================================

@Composable
fun CreateChallengeDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, Int, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var durationDays by remember { mutableStateOf("7") }
    var minutesPerDay by remember { mutableStateOf("10") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Reading Challenge") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Challenge Title") },
                    placeholder = { Text("e.g., 7-Day Reading Sprint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    placeholder = { Text("e.g., Read any graded reader for 10 min every day") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = durationDays,
                        onValueChange = { durationDays = it.filter { c -> c.isDigit() } },
                        label = { Text("Days") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minutesPerDay,
                        onValueChange = { minutesPerDay = it.filter { c -> c.isDigit() } },
                        label = { Text("Min/day") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Students join the challenge and log their daily reading. Streaks and progress are tracked automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = durationDays.toIntOrNull() ?: 7
                    val mins = minutesPerDay.toIntOrNull() ?: 10
                    onCreate(title, description, days, mins)
                },
                enabled = title.isNotBlank() && durationDays.isNotBlank() && minutesPerDay.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ============================================================
// LOG DAILY READING DIALOG (Student)
// ============================================================

@Composable
fun LogReadingDialog(
    onDismiss: () -> Unit,
    onLog: (String, Int, String, String) -> Unit
) {
    var bookTitle by remember { mutableStateOf("") }
    var minutesRead by remember { mutableStateOf("10") }
    var selectedReaction by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val reactions = listOf("Enjoyed it", "It was OK", "Difficult", "Boring")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Today's Reading") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = bookTitle,
                    onValueChange = { bookTitle = it },
                    label = { Text("What did you read?") },
                    placeholder = { Text("Book or article title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = minutesRead,
                    onValueChange = { minutesRead = it.filter { c -> c.isDigit() } },
                    label = { Text("Minutes read") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("How was it?", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    reactions.forEach { label ->
                        FilterChip(
                            selected = selectedReaction == label,
                            onClick = { selectedReaction = label },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = if (selectedReaction == label) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Quick note (optional)") },
                    placeholder = { Text("One thing you remember...") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = minutesRead.toIntOrNull() ?: 10
                    onLog(bookTitle, mins, selectedReaction, note)
                },
                enabled = bookTitle.isNotBlank() && minutesRead.isNotBlank()
            ) {
                Text("Log Reading")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
