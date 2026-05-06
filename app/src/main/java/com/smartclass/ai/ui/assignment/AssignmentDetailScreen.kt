package com.smartclass.ai.ui.assignment

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartclass.ai.data.model.Assignment
import com.smartclass.ai.data.model.Submission
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignmentDetailScreen(
    classroomId: String,
    assignmentId: String,
    onNavigateBack: () -> Unit,
    viewModel: AssignmentDetailViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(classroomId, assignmentId) {
        viewModel.loadAssignment(classroomId, assignmentId)
    }

    // File picker for submission attachments
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val cursor = context.contentResolver.query(it, null, null, null, null)
            var fileName = "file"
            cursor?.use { c ->
                if (c.moveToFirst()) {
                    val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) fileName = c.getString(nameIndex)
                }
            }
            viewModel.addSubmissionAttachment(it, fileName)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(uiState.assignment?.title ?: "Assignment") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val assignment = uiState.assignment
            if (assignment == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Assignment not found",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ===== ASSIGNMENT INFO CARD =====
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    assignment.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Points & Due date row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                                ) {
                                    // Points
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Grade,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            "${assignment.maxPoints} points",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }

                                    // Due date
                                    if (assignment.dueDate > 0) {
                                        val dueDateInfo = getDueDateInfo(assignment.dueDate)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Schedule,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = dueDateInfo.second
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                dueDateInfo.first,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = dueDateInfo.second,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }

                                // Topic
                                if (assignment.topic.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)
                                    ) {
                                        Text(
                                            assignment.topic,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                // Grammar check indicator
                                if (assignment.grammarCheckEnabled) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Spellcheck,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "Auto grammar check enabled",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ===== INSTRUCTIONS =====
                    if (assignment.description.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(12.dp)) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "Instructions",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        assignment.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // ===== TEACHER ATTACHMENTS =====
                    val allAttachments = assignment.attachmentUrls + assignment.linkAttachments
                    if (allAttachments.isNotEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(12.dp)) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "Attachments",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    assignment.attachmentUrls.forEach { url ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { uriHandler.openUri(url) }
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.InsertDriveFile,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                "Attached file",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    assignment.linkAttachments.forEach { url ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { uriHandler.openUri(url) }
                                                .padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Link,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                url.removePrefix("https://").removePrefix("http://").take(50),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ===== SUBMISSION SECTION =====
                    if (!uiState.isTeacher) {
                        // Check if already submitted
                        val mySubmission = uiState.mySubmission

                        if (mySubmission != null) {
                            // Already submitted
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(20.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                when (mySubmission.status) {
                                                    "graded" -> "Graded"
                                                    "returned" -> "Returned"
                                                    else -> "Submitted"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        if (mySubmission.content.isNotEmpty()) {
                                            Text(
                                                mySubmission.content,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }

                                        if (mySubmission.grade != null) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                "Grade: ${mySubmission.grade}/${assignment.maxPoints}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        if (mySubmission.feedback.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                "Feedback: ${mySubmission.feedback}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }

                                        // Show grammar report if visible to student
                                        if (mySubmission.grammarChecked && mySubmission.grammarVisibleToStudent && mySubmission.grammarReport.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Card(
                                                shape = RoundedCornerShape(8.dp),
                                                colors = CardDefaults.cardColors(
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                                )
                                            ) {
                                                Column(modifier = Modifier.padding(12.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            Icons.Default.Spellcheck,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp),
                                                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(
                                                            "Grammar Report",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        mySubmission.grammarReport,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Submission form
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(20.dp)) {
                                        Text(
                                            "Your work",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))

                                        OutlinedTextField(
                                            value = uiState.submissionText,
                                            onValueChange = { viewModel.updateSubmissionText(it) },
                                            label = { Text("Type your answer here") },
                                            minLines = 4,
                                            maxLines = 10,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        // Attachment buttons
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { filePickerLauncher.launch("*/*") },
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.UploadFile,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Upload file")
                                            }
                                        }

                                        // Show attached files
                                        if (uiState.submissionAttachments.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            uiState.submissionAttachments.forEachIndexed { index, att ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        Icons.Default.InsertDriveFile,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        att.second,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1
                                                    )
                                                    IconButton(
                                                        onClick = { viewModel.removeSubmissionAttachment(index) },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Close,
                                                            contentDescription = "Remove",
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(16.dp))

                                        // Error
                                        if (uiState.error != null) {
                                            Text(
                                                uiState.error!!,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(bottom = 8.dp)
                                            )
                                        }

                                        // Submit button
                                        Button(
                                            onClick = { viewModel.submitAssignment(classroomId) },
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            enabled = (uiState.submissionText.isNotBlank() || uiState.submissionAttachments.isNotEmpty()) && !uiState.isSubmitting,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            if (uiState.isSubmitting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Submitting...")
                                            } else {
                                                Icon(Icons.Default.Send, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Submit")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // ===== TEACHER VIEW: Submissions list =====
                        item {
                            Text(
                                "Submissions (${uiState.submissions.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (uiState.submissions.isEmpty()) {
                            item {
                                Card(shape = RoundedCornerShape(12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "No submissions yet",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(uiState.submissions) { submission ->
                                SubmissionCard(
                                    submission = submission,
                                    maxPoints = assignment.maxPoints,
                                    onGradeClick = { viewModel.openGradingDialog(submission) }
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(40.dp)) }
                }
            }
        }

        // ── Teacher grading dialog (overlay) ─────────────────────────
        uiState.gradingSubmission?.let { sub ->
            GradingDialog(
                studentName = sub.studentName.ifBlank { "Student" },
                content = sub.content,
                grade = uiState.gradingGrade,
                feedback = uiState.gradingFeedback,
                maxPoints = uiState.assignment?.maxPoints ?: 100,
                isLoading = uiState.gradingInProgress,
                error = uiState.error,
                onGradeChange = viewModel::updateGradingGrade,
                onFeedbackChange = viewModel::updateGradingFeedback,
                onConfirm = { viewModel.submitGrade(classroomId) },
                onDismiss = viewModel::closeGradingDialog
            )
        }
    }
}

@Composable
private fun GradingDialog(
    studentName: String,
    content: String,
    grade: String,
    feedback: String,
    maxPoints: Int,
    isLoading: Boolean,
    error: String?,
    onGradeChange: (String) -> Unit,
    onFeedbackChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Grade $studentName") },
        text = {
            Column {
                if (content.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = content,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 6,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = grade,
                    onValueChange = onGradeChange,
                    label = { Text("Grade (0–$maxPoints)") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = feedback,
                    onValueChange = onFeedbackChange,
                    label = { Text("Feedback (optional)") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isLoading && grade.isNotBlank()) {
                if (isLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp))
                else Text("Save grade", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Cancel") }
        }
    )
}

@Composable
private fun getDueDateInfo(dueDate: Long): Pair<String, androidx.compose.ui.graphics.Color> {
    val now = System.currentTimeMillis()
    val remaining = dueDate - now
    val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    val text = when {
        remaining < 0 -> "Overdue"
        remaining < 60 * 60 * 1000L -> "Due in less than 1 hour"
        remaining < 24 * 60 * 60 * 1000L -> {
            val hours = remaining / (60 * 60 * 1000L)
            "Due in $hours hour${if (hours > 1) "s" else ""}"
        }
        remaining < 7 * 24 * 60 * 60 * 1000L -> {
            val days = remaining / (24 * 60 * 60 * 1000L)
            "Due in $days day${if (days > 1) "s" else ""}"
        }
        else -> "Due ${dateFormat.format(Date(dueDate))}"
    }

    val color = when {
        remaining < 0 -> MaterialTheme.colorScheme.error
        remaining < 24 * 60 * 60 * 1000L -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    return text to color
}

@Composable
private fun SubmissionCard(
    submission: Submission,
    maxPoints: Int,
    onGradeClick: () -> Unit
) {
    Card(
        onClick = onGradeClick,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Student avatar
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        submission.studentName.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    submission.studentName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (submission.content.length > 60) submission.content.take(60) + "..."
                    else submission.content.ifEmpty { "File submission" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                val dateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                Text(
                    dateFormat.format(Date(submission.submittedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Grade or status badge
            if (submission.grade != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        "${submission.grade}/$maxPoints",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        submission.status.replaceFirstChar { it.uppercase() },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
