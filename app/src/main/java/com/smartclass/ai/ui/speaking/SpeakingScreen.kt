package com.smartclass.ai.ui.speaking

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakingScreen(
    onNavigateBack: () -> Unit,
    viewModel: SpeakingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            viewModel.startRecording(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Speaking Examiner", fontWeight = FontWeight.Bold)
                        Text(
                            "Practice IELTS & Duolingo speaking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        androidx.compose.foundation.lazy.LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.currentTask == null && uiState.feedback == null) {
                // Exam type selection
                item {
                    Text(
                        "Choose Exam Format",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    ExamCard(
                        title = "IELTS Speaking",
                        description = "Practice all 3 parts of IELTS Speaking exam",
                        icon = Icons.Default.RecordVoiceOver,
                        parts = listOf("Part 1: Introduction", "Part 2: Cue Card", "Part 3: Discussion"),
                        onPartClick = { part -> viewModel.generateTask("IELTS", part) }
                    )
                }

                item {
                    ExamCard(
                        title = "Duolingo English Test",
                        description = "Practice Duolingo-style speaking tasks",
                        icon = Icons.Default.Mic,
                        parts = listOf("Read Aloud", "Describe Image", "Short Answer"),
                        onPartClick = { part -> viewModel.generateTask("Duolingo", part) }
                    )
                }
            }

            // Loading
            if (uiState.isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Generating speaking task...")
                        }
                    }
                }
            }

            // Current task
            uiState.currentTask?.let { task ->
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                "Your Topic",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                task.topic,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Ideas
                if (task.ideas.isNotEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(12.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Ideas to help you", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                task.ideas.forEach { idea ->
                                    Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Text("\u2022 ", style = MaterialTheme.typography.bodyMedium)
                                        Text(idea, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                // Vocabulary
                if (task.vocabulary.isNotEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(12.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Useful Vocabulary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                task.vocabulary.forEach { vocab ->
                                    Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Text(vocab.word, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text(" \u2014 ${vocab.meaning}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                // Grammar tips
                if (task.grammar.isNotEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(12.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Helpful Grammar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                task.grammar.forEach { g ->
                                    Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Text("\u2022 ", style = MaterialTheme.typography.bodyMedium)
                                        Text(g, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                // Audio recording section
                if (uiState.feedback == null) {
                    item {
                        Text(
                            "Record Your Answer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Animated mic button
                                val micScale by animateFloatAsState(
                                    targetValue = if (uiState.isRecording) 1.2f else 1f,
                                    animationSpec = if (uiState.isRecording) {
                                        infiniteRepeatable(
                                            animation = tween(600, easing = EaseInOut),
                                            repeatMode = RepeatMode.Reverse
                                        )
                                    } else {
                                        tween(300)
                                    },
                                    label = "micScale"
                                )

                                val micColor by animateColorAsState(
                                    targetValue = if (uiState.isRecording)
                                        MaterialTheme.colorScheme.error
                                    else if (uiState.hasRecording)
                                        MaterialTheme.colorScheme.tertiary
                                    else
                                        MaterialTheme.colorScheme.primary,
                                    label = "micColor"
                                )

                                FloatingActionButton(
                                    onClick = {
                                        when {
                                            uiState.isRecording -> viewModel.stopRecording()
                                            uiState.hasRecording -> {
                                                // Re-record: delete old and start new
                                                viewModel.deleteRecording()
                                                if (hasAudioPermission) {
                                                    viewModel.startRecording(context)
                                                } else {
                                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                            else -> {
                                                if (hasAudioPermission) {
                                                    viewModel.startRecording(context)
                                                } else {
                                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .size(80.dp)
                                        .scale(micScale),
                                    shape = CircleShape,
                                    containerColor = micColor
                                ) {
                                    Icon(
                                        when {
                                            uiState.isRecording -> Icons.Default.Stop
                                            uiState.hasRecording -> Icons.Default.Mic
                                            else -> Icons.Default.Mic
                                        },
                                        contentDescription = when {
                                            uiState.isRecording -> "Stop recording"
                                            uiState.hasRecording -> "Re-record"
                                            else -> "Start recording"
                                        },
                                        modifier = Modifier.size(36.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = when {
                                        uiState.isRecording -> "Recording... Tap to stop"
                                        uiState.hasRecording -> "Recording saved (${uiState.recordingDurationSec}s)\nTap mic to re-record"
                                        else -> "Tap the mic and speak your answer"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (uiState.isRecording)
                                        MaterialTheme.colorScheme.error
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )

                                // Show recording indicator
                                if (uiState.hasRecording) {
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.GraphicEq,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Audio recorded",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    "Duration: ${uiState.recordingDurationSec} seconds",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.deleteRecording() }
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete recording",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Action buttons
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.reset() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("New Topic")
                            }
                            Button(
                                onClick = { viewModel.submitRecording() },
                                modifier = Modifier.weight(1f),
                                enabled = uiState.hasRecording && !uiState.isEvaluating,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (uiState.isEvaluating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Get Feedback")
                                }
                            }
                        }
                    }
                }
            }

            // Feedback
            uiState.feedback?.let { feedback ->
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                "Feedback",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            // Scores
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ScoreCircle("Fluency", feedback.scores.fluency)
                                ScoreCircle("Vocab", feedback.scores.vocabulary)
                                ScoreCircle("Grammar", feedback.scores.grammar)
                                ScoreCircle("Pronun.", feedback.scores.pronunciation)
                                ScoreCircle("Overall", feedback.scores.overall)
                            }

                            // Transcription
                            if (feedback.transcription.isNotBlank()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("What you said:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                Spacer(modifier = Modifier.height(4.dp))
                                Card(
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Text(
                                        feedback.transcription,
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            if (feedback.strengths.isNotEmpty()) {
                                Text("Strengths:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                feedback.strengths.forEach {
                                    Text("\u2022 $it", style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            if (feedback.improvements.isNotEmpty()) {
                                Text("To improve:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                feedback.improvements.forEach {
                                    Text("\u2022 $it", style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            if (feedback.pronunciationNotes.isNotEmpty()) {
                                Text("Pronunciation notes:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                                feedback.pronunciationNotes.forEach {
                                    Text("\u2022 $it", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { viewModel.reset() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Try Another Topic")
                    }
                }
            }

            // Error
            uiState.error?.let {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Text(it, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }
    }
}

@Composable
fun ExamCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    parts: List<String>,
    onPartClick: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            parts.forEach { part ->
                OutlinedButton(
                    onClick = { onPartClick(part) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(part, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}

@Composable
fun ScoreCircle(label: String, score: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "$score",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
