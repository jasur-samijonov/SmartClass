package com.smartclass.ai.ui.assignment

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAssignmentScreen(
    classroomId: String,
    contentType: String = "assignment", // "assignment", "quiz", "material"
    prefilledTopic: String = "",        // non-blank → topic is pre-selected and locked
    onNavigateBack: () -> Unit,
    onAssignmentCreated: () -> Unit,
    viewModel: AssignmentViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val isMaterial = contentType == "material"
    val topicIsLocked = prefilledTopic.isNotBlank()

    // Set type in ViewModel once
    LaunchedEffect(contentType) {
        viewModel.setType(contentType)
    }

    // Pre-fill topic when screen opens inside a topic context
    LaunchedEffect(prefilledTopic) {
        if (prefilledTopic.isNotBlank()) {
            viewModel.updateTopic(prefilledTopic)
        }
    }

    // Load available topics for this classroom
    LaunchedEffect(classroomId) {
        viewModel.loadClassroomTopics(classroomId)
    }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) onAssignmentCreated()
    }

    // File picker launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            // Get file name and size
            val cursor = context.contentResolver.query(it, null, null, null, null)
            var fileName = "file"
            var fileSize = 0L
            cursor?.use { c ->
                if (c.moveToFirst()) {
                    val nameIndex = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) fileName = c.getString(nameIndex)
                    if (sizeIndex >= 0) fileSize = c.getLong(sizeIndex)
                }
            }
            viewModel.addFileAttachment(it, fileName, fileSize)
        }
    }

    val screenTitle = when (contentType) {
        "quiz"     -> "Quiz Assignment"
        "material" -> "Material"
        else       -> "Assignment"
    }
    val actionLabel = if (isMaterial) "Post" else "Assign"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(screenTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                },
                actions = {
                    Button(
                        onClick = { viewModel.createAssignment(classroomId) },
                        enabled = uiState.title.isNotBlank() && !uiState.isLoading,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.padding(end = 8.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (uiState.isUploading) "Uploading..." else "Saving...")
                        } else {
                            Text(actionLabel)
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ===== TITLE =====
            item {
                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = { viewModel.updateTitle(it) },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    isError = uiState.title.isBlank() && uiState.error != null
                )
            }

            // ===== INSTRUCTIONS =====
            item {
                OutlinedTextField(
                    value = uiState.description,
                    onValueChange = { viewModel.updateDescription(it) },
                    label = { Text("Instructions (optional)") },
                    singleLine = false,
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }

            // ===== ATTACHMENTS SECTION =====
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Attach",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // Attachment buttons row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Upload button
                            AttachmentButton(
                                icon = Icons.Default.UploadFile,
                                label = "Upload",
                                onClick = { filePickerLauncher.launch("*/*") }
                            )

                            // Link button
                            AttachmentButton(
                                icon = Icons.Default.Link,
                                label = "Link",
                                onClick = { viewModel.showLinkDialog() }
                            )
                        }

                        // Show attached items
                        if (uiState.attachments.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))

                            uiState.attachments.forEachIndexed { index, attachment ->
                                AttachmentRow(
                                    attachment = attachment,
                                    onRemove = { viewModel.removeAttachment(index) }
                                )
                            }
                        }
                    }
                }
            }

            // ===== QUIZ BANNER =====
            if (contentType == "quiz") {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Quiz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "Quiz Assignment — add your quiz questions in the instructions or attach a quiz file.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // ===== SETTINGS SECTION =====
            item {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ===== POINTS (hidden for material) =====
            if (!isMaterial) {
                item {
                    SettingsRow(
                        icon = Icons.Default.Grade,
                        label = "Points",
                        value = uiState.maxPoints
                    ) {
                        OutlinedTextField(
                            value = uiState.maxPoints,
                            onValueChange = { viewModel.updateMaxPoints(it.filter { c -> c.isDigit() }) },
                            modifier = Modifier.width(80.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // ===== DUE DATE (hidden for material) =====
            if (!isMaterial) {
                item {
                    val dateText = if (uiState.dueDate > 0L) {
                        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(uiState.dueDate))
                    } else {
                        "No due date"
                    }

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.showDatePicker() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Due date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    dateText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            if (uiState.dueDate > 0L) {
                                IconButton(
                                    onClick = { viewModel.clearDueDate() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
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

            // ===== TOPIC =====
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = if (topicIsLocked)
                        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                    else
                        CardDefaults.cardColors()
                ) {
                    Column(modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                tint = if (topicIsLocked) MaterialTheme.colorScheme.primary
                                       else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))

                            if (topicIsLocked) {
                                // Read-only chip — topic was set from the topic header
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Topic",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        uiState.topic,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = "Topic locked",
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                ExposedDropdownMenuBox(
                                    expanded = uiState.showTopicDropdown,
                                    onExpandedChange = {
                                        if (it) viewModel.showTopicDropdown() else viewModel.hideTopicDropdown()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = uiState.topic,
                                        onValueChange = { viewModel.updateTopic(it) },
                                        label = { Text("Topic (optional)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .menuAnchor(),
                                        shape = RoundedCornerShape(8.dp),
                                        trailingIcon = {
                                            if (uiState.availableTopics.isNotEmpty()) {
                                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = uiState.showTopicDropdown)
                                            }
                                        },
                                        colors = OutlinedTextFieldDefaults.colors(
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                        )
                                    )
                                    if (uiState.availableTopics.isNotEmpty()) {
                                        ExposedDropdownMenu(
                                            expanded = uiState.showTopicDropdown,
                                            onDismissRequest = { viewModel.hideTopicDropdown() }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("No topic") },
                                                onClick = { viewModel.updateTopic("") }
                                            )
                                            uiState.availableTopics.forEach { topic ->
                                                DropdownMenuItem(
                                                    text = { Text(topic) },
                                                    onClick = { viewModel.updateTopic(topic) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ===== GRAMMAR CHECK TOGGLE (hidden for material) =====
            if (!isMaterial) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (uiState.grammarCheckEnabled)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Spellcheck,
                                contentDescription = null,
                                tint = if (uiState.grammarCheckEnabled)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto Grammar Check",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "AI will check grammar when students submit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.grammarCheckEnabled,
                                onCheckedChange = { viewModel.toggleGrammarCheck(it) }
                            )
                        }
                    }
                }
            }

            // ===== ERROR =====
            uiState.error?.let { error ->
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                error,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Bottom spacer
            item { Spacer(modifier = Modifier.height(40.dp)) }
        }
    }

    // Date Picker Dialog
    if (uiState.showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = if (uiState.dueDate > 0L) uiState.dueDate else null
        )
        DatePickerDialog(
            onDismissRequest = { viewModel.hideDatePicker() },
            confirmButton = {
                Button(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { viewModel.updateDueDate(it) }
                            ?: viewModel.hideDatePicker()
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.hideDatePicker() }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Link attachment dialog
    if (uiState.showLinkDialog) {
        AddLinkDialog(
            onDismiss = { viewModel.hideLinkDialog() },
            onAdd = { viewModel.addLinkAttachment(it) }
        )
    }
}

// ============================================================
// ATTACHMENT BUTTON (Upload, Link)
// ============================================================

@Composable
private fun AttachmentButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ============================================================
// ATTACHMENT ROW (showing attached file/link)
// ============================================================

@Composable
private fun AttachmentRow(
    attachment: com.smartclass.ai.data.model.AttachmentItem,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (attachment.type == "link") Icons.Default.Link else Icons.Default.InsertDriveFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                attachment.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            if (attachment.type == "file" && attachment.fileSize > 0) {
                val sizeText = when {
                    attachment.fileSize < 1024 -> "${attachment.fileSize} B"
                    attachment.fileSize < 1024 * 1024 -> "${attachment.fileSize / 1024} KB"
                    else -> "${attachment.fileSize / (1024 * 1024)} MB"
                }
                Text(
                    sizeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Remove",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ============================================================
// SETTINGS ROW
// ============================================================

@Composable
private fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    trailing: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            trailing()
        }
    }
}

// ============================================================
// ADD LINK DIALOG
// ============================================================

@Composable
private fun AddLinkDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var linkUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Link, contentDescription = null) },
        title = { Text("Add Link") },
        text = {
            OutlinedTextField(
                value = linkUrl,
                onValueChange = { linkUrl = it },
                label = { Text("URL") },
                placeholder = { Text("https://") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val url = if (linkUrl.startsWith("http")) linkUrl else "https://$linkUrl"
                    onAdd(url)
                },
                enabled = linkUrl.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
