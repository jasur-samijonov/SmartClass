package com.smartclass.ai.ui.classroom

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartclass.ai.ui.theme.BrandPrimary
import com.smartclass.ai.ui.theme.BrandPrimaryDark
import com.smartclass.ai.data.model.Announcement
import com.smartclass.ai.data.model.Assignment
import com.smartclass.ai.data.model.Lesson
import com.smartclass.ai.data.model.Submission
import com.smartclass.ai.data.model.User
import com.smartclass.ai.ui.components.LoadingScreen
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassroomDetailScreen(
    classroomId: String,
    onNavigateBack: () -> Unit,
    onCreateContent: (type: String, topic: String) -> Unit = { _, _ -> },   // type: "assignment"|"quiz"|"material", topic
    onAssignmentClick: (String, String) -> Unit = { _, _ -> },
    onJoinLesson: (roomId: String, userName: String) -> Unit = { _, _ -> }, // navigate to in-app video
    onToolClick: (toolKey: String) -> Unit = {},                            // grammar | speaking | writing | reading
    viewModel: ClassroomViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(classroomId) {
        viewModel.loadClassroom(classroomId)
    }

    // Auto-navigate to the embedded video screen for the teacher right after
    // they create a live lesson. Fires once — pendingJitsiRoomId is cleared immediately.
    LaunchedEffect(uiState.pendingJitsiRoomId) {
        uiState.pendingJitsiRoomId?.let { roomId ->
            val teacherName = uiState.currentUser?.name ?: "Teacher"
            onJoinLesson(roomId, teacherName)
            viewModel.clearPendingJitsiRoom()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // Subdued title — the hero card carries the real classroom name
                    Text(
                        text = uiState.classroom?.name ?: "Classroom",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    uiState.classroom?.let { classroom ->
                        IconButton(onClick = {}) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = "Info",
                                tint = Color.White
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BrandPrimary
                )
            )
        },
        floatingActionButton = {
            if (uiState.currentUser?.role == "teacher") {
                when (uiState.selectedTab) {
                    1 -> FloatingActionButton(
                        onClick = { viewModel.showContentTypePicker() },
                        containerColor = MaterialTheme.colorScheme.primary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create Content")
                    }
                    4 -> FloatingActionButton(
                        onClick = { viewModel.showCreateLessonDialog() },
                        containerColor = MaterialTheme.colorScheme.primary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create Lesson")
                    }
                }
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            LoadingScreen()
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // ── Class hero: gradient header with stats + copy-code chip ─
                uiState.classroom?.let { classroom ->
                    val context = LocalContext.current
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                brush = Brush.verticalGradient(
                                    listOf(BrandPrimary, BrandPrimaryDark)
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        Column {
                            // Subject pill (small label above the title)
                            if (classroom.subject.isNotBlank()) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = classroom.subject,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                            Text(
                                text = classroom.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (classroom.teacherName.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "with ${classroom.teacherName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            // Stat row: students + tappable class code
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.People,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "${classroom.studentIds.size} students",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("classCode", classroom.classCode))
                                    },
                                    color = Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Key,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = classroom.classCode.ifBlank { "—" },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Copy",
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tabs
                ScrollableTabRow(selectedTabIndex = uiState.selectedTab) {
                    Tab(
                        selected = uiState.selectedTab == 0,
                        onClick = { viewModel.selectTab(0) },
                        text = { Text("Stream") },
                        icon = { Icon(Icons.Default.Forum, contentDescription = null) }
                    )
                    Tab(
                        selected = uiState.selectedTab == 1,
                        onClick = { viewModel.selectTab(1) },
                        text = { Text("Classwork") },
                        icon = { Icon(Icons.Default.Assignment, contentDescription = null) }
                    )
                    Tab(
                        selected = uiState.selectedTab == 2,
                        onClick = { viewModel.selectTab(2) },
                        text = { Text("People") },
                        icon = { Icon(Icons.Default.People, contentDescription = null) }
                    )
                    Tab(
                        selected = uiState.selectedTab == 3,
                        onClick = { viewModel.selectTab(3) },
                        text = { Text("Grades") },
                        icon = { Icon(Icons.Default.Grading, contentDescription = null) }
                    )
                    Tab(
                        selected = uiState.selectedTab == 4,
                        onClick = { viewModel.selectTab(4) },
                        text = { Text("Lessons") },
                        icon = { Icon(Icons.Default.OndemandVideo, contentDescription = null) }
                    )
                    Tab(
                        selected = uiState.selectedTab == 5,
                        onClick = { viewModel.selectTab(5) },
                        text = { Text("Tools") },
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) }
                    )
                }

                when (uiState.selectedTab) {
                    0 -> StreamTab(
                        announcements = uiState.announcements,
                        announcementText = uiState.announcementText,
                        isTeacher = uiState.currentUser?.role == "teacher",
                        onTextChange = { viewModel.updateAnnouncementText(it) },
                        onPost = {
                            viewModel.postAnnouncement(
                                classroomId,
                                uiState.currentUser?.name ?: "Unknown"
                            )
                        }
                    )
                    1 -> ClassworkTab(
                        assignments = uiState.assignments,
                        topics = uiState.classroom?.topics ?: emptyList(),
                        isTeacher = uiState.currentUser?.role == "teacher",
                        onAssignmentClick = { assignment ->
                            onAssignmentClick(classroomId, assignment.id)
                        },
                        onAddToTopic = if (uiState.currentUser?.role == "teacher") {
                            { topicName -> viewModel.showContentTypePickerForTopic(topicName) }
                        } else null
                    )
                    2 -> PeopleTab(
                        teacherName = uiState.classroom?.teacherName ?: "",
                        students = uiState.students
                    )
                    3 -> GradesTab(
                        assignments = uiState.assignments,
                        submissions = uiState.submissions,
                        students = uiState.students,
                        currentUser = uiState.currentUser,
                        isTeacher = uiState.currentUser?.role == "teacher",
                        onToggleGrammarVisibility = { submissionId, visible ->
                            viewModel.toggleGrammarVisibility(submissionId, visible)
                        }
                    )
                    4 -> LessonsTab(
                        classroomId = classroomId,
                        lessons = uiState.lessons,
                        isTeacher = uiState.currentUser?.role == "teacher",
                        currentUserName = uiState.currentUser?.name ?: "User",
                        onCreateLesson = { viewModel.showCreateLessonDialog() },
                        onEndLesson = { lessonId -> viewModel.endLiveLesson(classroomId, lessonId) },
                        onUploadRecording = { title, uri ->
                            viewModel.uploadRecordedLesson(classroomId, title, uri)
                        },
                        onJoinLesson = onJoinLesson
                    )
                    5 -> ToolsTab(
                        enabledTools = uiState.classroom?.enabledTools ?: emptyList(),
                        onToolClick = onToolClick
                    )
                }
            }
        }
    }

    // Create Lesson Dialog
    if (uiState.showCreateLessonDialog) {
        CreateLessonDialog(
            onDismiss = { viewModel.hideCreateLessonDialog() },
            onCreateLive = { title ->
                viewModel.createLiveLesson(classroomId, title)
            },
            onCreateRecorded = { title, uri ->
                viewModel.uploadRecordedLesson(classroomId, title, uri)
            }
        )
    }

    // ===== CONTENT TYPE PICKER BOTTOM SHEET =====
    if (uiState.showContentTypePicker) {
        val pendingTopic = uiState.pendingTopicForContent
        ModalBottomSheet(
            onDismissRequest = { viewModel.hideContentTypePicker() },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
            ) {
                // Header — show topic context if opened from a topic
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Text(
                        "Create",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (pendingTopic.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Inside topic: $pendingTopic",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Assignment
                ContentTypeOption(
                    icon = Icons.Default.Assignment,
                    title = "Assignment",
                    subtitle = "Students submit work, get grades and feedback",
                    onClick = {
                        viewModel.hideContentTypePicker()
                        onCreateContent("assignment", pendingTopic)
                    }
                )

                // Quiz Assignment
                ContentTypeOption(
                    icon = Icons.Default.Quiz,
                    title = "Quiz Assignment",
                    subtitle = "Timed quiz with questions and auto-grading",
                    onClick = {
                        viewModel.hideContentTypePicker()
                        onCreateContent("quiz", pendingTopic)
                    }
                )

                // Material
                ContentTypeOption(
                    icon = Icons.Default.LibraryBooks,
                    title = "Material",
                    subtitle = "Share resources, files and links — no submission",
                    onClick = {
                        viewModel.hideContentTypePicker()
                        onCreateContent("material", pendingTopic)
                    }
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))

                // Topic — only shown when NOT already inside a topic
                if (pendingTopic.isBlank()) {
                    ContentTypeOption(
                        icon = Icons.Default.Folder,
                        title = "Topic",
                        subtitle = "Create a topic to organise classwork into sections",
                        onClick = { viewModel.showCreateTopicDialog() }
                    )
                }
            }
        }
    }

    // ===== CREATE TOPIC DIALOG =====
    if (uiState.showCreateTopicDialog) {
        var topicName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { viewModel.hideCreateTopicDialog() },
            title = { Text("New Topic") },
            text = {
                OutlinedTextField(
                    value = topicName,
                    onValueChange = { topicName = it },
                    label = { Text("Topic name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.createTopic(classroomId, topicName) },
                    enabled = topicName.isNotBlank()
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.hideCreateTopicDialog() }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ============================================================
// CONTENT TYPE OPTION ROW (in the bottom sheet)
// ============================================================

@Composable
fun ContentTypeOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                subtitle,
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

@Composable
fun CreateLessonDialog(
    onDismiss: () -> Unit,
    onCreateLive: (String) -> Unit,
    onCreateRecorded: (String, Uri) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var lessonType by remember { mutableStateOf("live") } // "live" or "recorded"
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedVideoUri = uri
    }

    val videoRecordLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (!success) {
            selectedVideoUri = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Lesson") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Lesson Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "Lesson Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = lessonType == "live",
                        onClick = { lessonType = "live" },
                        label = { Text("Live") },
                        leadingIcon = if (lessonType == "live") {
                            { Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                    FilterChip(
                        selected = lessonType == "recorded",
                        onClick = { lessonType = "recorded" },
                        label = { Text("Recorded") },
                        leadingIcon = if (lessonType == "recorded") {
                            { Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }

                if (lessonType == "recorded") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { videoPickerLauncher.launch("video/*") }
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pick Video")
                        }
                    }
                    if (selectedVideoUri != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Video selected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (lessonType == "live") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "A live video call will be started. Students can join from the Lessons tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (lessonType == "live") {
                        onCreateLive(title)
                    } else if (selectedVideoUri != null) {
                        onCreateRecorded(title, selectedVideoUri!!)
                    }
                },
                enabled = title.isNotBlank() && (lessonType == "live" || selectedVideoUri != null)
            ) {
                Text(if (lessonType == "live") "Start Live Lesson" else "Upload Lesson")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun StreamTab(
    announcements: List<Announcement>,
    announcementText: String,
    isTeacher: Boolean,
    onTextChange: (String) -> Unit,
    onPost: () -> Unit
) {
    val placeholder = if (isTeacher) "Share something with your class..." else "Say something to your class..."

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Post box — available to all users (teachers and students)
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = announcementText,
                        onValueChange = onTextChange,
                        placeholder = { Text(placeholder) },
                        modifier = Modifier.weight(1f),
                        maxLines = 3
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onPost,
                        enabled = announcementText.isNotBlank()
                    ) {
                        Icon(
                            Icons.Default.Send,
                            contentDescription = "Post",
                            tint = if (announcementText.isNotBlank())
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(announcements) { announcement ->
            AnnouncementCard(announcement)
        }
    }
}

@Composable
fun AnnouncementCard(announcement: Announcement) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault())

    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = announcement.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = dateFormat.format(Date(announcement.createdAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = announcement.content,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun ClassworkTab(
    assignments: List<Assignment>,
    topics: List<String> = emptyList(),
    isTeacher: Boolean = false,
    onAssignmentClick: (Assignment) -> Unit = {},
    /** Called when teacher taps "+" on a topic header. Null = hide the button. */
    onAddToTopic: ((topicName: String) -> Unit)? = null
) {
    if (assignments.isEmpty() && topics.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.Assignment,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "No classwork yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isTeacher) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Tap + to add an assignment, quiz, material, or topic",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        // Build topic sections:
        // All explicitly-created topics (even if empty), then "No Topic" for unassigned items
        val assignmentsByTopic = assignments.groupBy { it.topic.trim() }
        val noTopicAssignments = assignmentsByTopic[""] ?: emptyList()

        // Collapse state per topic
        val collapsedTopics = remember { mutableStateOf(setOf<String>()) }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // ===== Named topic sections (teacher-created topics first) =====
            val allTopicNames = (topics + assignmentsByTopic.keys.filter { it.isNotEmpty() }).distinct()

            allTopicNames.forEach { topicName ->
                val topicAssignments = assignmentsByTopic[topicName] ?: emptyList()
                val isCollapsed = collapsedTopics.value.contains(topicName)

                item(key = "header_$topicName") {
                    // Topic header row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                collapsedTopics.value = if (isCollapsed) {
                                    collapsedTopics.value - topicName
                                } else {
                                    collapsedTopics.value + topicName
                                }
                            }
                            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            topicName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (topicAssignments.isNotEmpty()) {
                            Text(
                                "${topicAssignments.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        // Teacher "add to this topic" button
                        if (onAddToTopic != null) {
                            IconButton(
                                onClick = { onAddToTopic(topicName) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Add to $topicName",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Icon(
                            if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                            contentDescription = if (isCollapsed) "Expand" else "Collapse",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }

                if (!isCollapsed) {
                    if (topicAssignments.isEmpty()) {
                        item(key = "empty_$topicName") {
                            Text(
                                "No items in this topic yet",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp)
                            )
                        }
                    } else {
                        items(topicAssignments, key = { it.id }) { assignment ->
                            AssignmentCard(
                                assignment = assignment,
                                onClick = { onAssignmentClick(assignment) },
                                indented = true
                            )
                        }
                    }
                }
            }

            // ===== No-topic section =====
            if (noTopicAssignments.isNotEmpty()) {
                if (allTopicNames.isNotEmpty()) {
                    item(key = "header_notopic") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "No topic",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
                items(noTopicAssignments, key = { it.id }) { assignment ->
                    AssignmentCard(
                        assignment = assignment,
                        onClick = { onAssignmentClick(assignment) },
                        indented = allTopicNames.isNotEmpty()
                    )
                }
            }
        }
    }
}

@Composable
fun AssignmentCard(assignment: Assignment, onClick: () -> Unit = {}, indented: Boolean = false) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())

    // Type-specific icon and color
    val typeIcon = when (assignment.type) {
        "quiz"     -> Icons.Default.Quiz
        "material" -> Icons.Default.LibraryBooks
        else       -> Icons.Default.Assignment
    }
    val typeColor = when (assignment.type) {
        "quiz"     -> MaterialTheme.colorScheme.tertiary
        "material" -> MaterialTheme.colorScheme.secondary
        else       -> MaterialTheme.colorScheme.primary
    }
    val typeLabel = when (assignment.type) {
        "quiz"     -> "Quiz"
        "material" -> "Material"
        else       -> null
    }

    // Calculate remaining time
    val dueDateText = if (assignment.dueDate > 0) {
        val now = System.currentTimeMillis()
        val remaining = assignment.dueDate - now
        when {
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
            else -> "Due ${dateFormat.format(Date(assignment.dueDate))}"
        }
    } else null

    val isOverdue = assignment.dueDate > 0 && assignment.dueDate < System.currentTimeMillis()
    val isUrgent = assignment.dueDate > 0 && !isOverdue &&
            (assignment.dueDate - System.currentTimeMillis()) < 24 * 60 * 60 * 1000L

    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (indented) 16.dp else 0.dp,
                end = 0.dp,
                top = 0.dp,
                bottom = 0.dp
            )
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Type icon with colored background
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = typeColor.copy(alpha = 0.12f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        typeIcon,
                        contentDescription = null,
                        tint = typeColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                // Type label badge
                if (typeLabel != null) {
                    Text(
                        text = typeLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = typeColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = assignment.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (dueDateText != null) {
                    Text(
                        text = dueDateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            isOverdue -> MaterialTheme.colorScheme.error
                            isUrgent -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isOverdue || isUrgent) FontWeight.Medium else FontWeight.Normal
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (assignment.type != "material" && assignment.maxPoints > 0) {
                        Text(
                            text = "${assignment.maxPoints} pts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (assignment.grammarCheckEnabled) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            Icons.Default.Spellcheck,
                            contentDescription = "Grammar check enabled",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    val totalAttachments = assignment.attachmentUrls.size + assignment.linkAttachments.size
                    if (totalAttachments > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            Icons.Default.AttachFile,
                            contentDescription = "$totalAttachments attachments",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$totalAttachments",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PeopleTab(teacherName: String, students: List<User>) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Teacher", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(12.dp))
                Text(teacherName, style = MaterialTheme.typography.bodyLarge)
            }
        }
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            Text("Students (${students.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(students) { student ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(student.name, style = MaterialTheme.typography.bodyLarge)
                    Text(student.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ============================================================
// GRADES TAB
// ============================================================

@Composable
fun GradesTab(
    assignments: List<Assignment>,
    submissions: List<Submission>,
    students: List<User>,
    currentUser: User?,
    isTeacher: Boolean,
    onToggleGrammarVisibility: (String, Boolean) -> Unit
) {
    if (isTeacher) {
        TeacherGradesView(assignments, submissions, students, onToggleGrammarVisibility)
    } else {
        StudentGradesView(assignments, submissions, currentUser)
    }
}

// ---------- TEACHER VIEW: Per-assignment, see all students ----------

@Composable
fun TeacherGradesView(
    assignments: List<Assignment>,
    submissions: List<Submission>,
    students: List<User>,
    onToggleGrammarVisibility: (String, Boolean) -> Unit
) {
    var selectedView by remember { mutableStateOf(0) } // 0 = by assignment, 1 = by student

    Column {
        // View toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedView == 0,
                onClick = { selectedView = 0 },
                label = { Text("By Assignment") },
                leadingIcon = if (selectedView == 0) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null
            )
            FilterChip(
                selected = selectedView == 1,
                onClick = { selectedView = 1 },
                label = { Text("By Student") },
                leadingIcon = if (selectedView == 1) {
                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null
            )
        }

        if (assignments.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Grading,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "No assignments to grade",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (selectedView == 0) {
            // By Assignment view
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(assignments) { assignment ->
                    val assignmentSubs = submissions.filter { it.assignmentId == assignment.id }
                    TeacherAssignmentGradeCard(assignment, assignmentSubs, students, onToggleGrammarVisibility)
                }
            }
        } else {
            // By Student view
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(students) { student ->
                    val studentSubs = submissions.filter { it.studentId == student.uid }
                    TeacherStudentGradeCard(student, studentSubs, assignments)
                }
            }
        }
    }
}

@Composable
fun TeacherAssignmentGradeCard(
    assignment: Assignment,
    submissions: List<Submission>,
    students: List<User>,
    onToggleGrammarVisibility: (String, Boolean) -> Unit
) {
    val studentMap = students.associateBy { it.uid }
    val gradedCount = submissions.count { it.grade != null }

    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Assignment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = assignment.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${assignment.maxPoints} pts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$gradedCount/${submissions.size} graded",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (submissions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                submissions.forEach { submission ->
                    val studentName = studentMap[submission.studentId]?.name ?: submission.studentName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = studentName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = submission.status.replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = when (submission.status) {
                                    "graded" -> MaterialTheme.colorScheme.primary
                                    "returned" -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }

                        // Grammar check indicator
                        if (submission.grammarChecked) {
                            IconButton(
                                onClick = {
                                    onToggleGrammarVisibility(
                                        submission.id,
                                        !submission.grammarVisibleToStudent
                                    )
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    if (submission.grammarVisibleToStudent)
                                        Icons.Default.Visibility
                                    else
                                        Icons.Default.VisibilityOff,
                                    contentDescription = if (submission.grammarVisibleToStudent)
                                        "Grammar visible to student"
                                    else
                                        "Grammar hidden from student",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Grade display
                        if (submission.grade != null) {
                            Text(
                                text = "${submission.grade}/${assignment.maxPoints}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = "---",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No submissions yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun TeacherStudentGradeCard(
    student: User,
    submissions: List<Submission>,
    assignments: List<Assignment>
) {
    val assignmentMap = assignments.associateBy { it.id }
    val totalPoints = submissions.filter { it.grade != null }.sumOf { it.grade ?: 0 }
    val maxPossible = submissions.filter { it.grade != null }.sumOf { sub ->
        assignmentMap[sub.assignmentId]?.maxPoints ?: 100
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = student.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (maxPossible > 0) {
                    val percentage = (totalPoints.toFloat() / maxPossible * 100).toInt()
                    Text(
                        text = "$percentage%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            percentage >= 80 -> MaterialTheme.colorScheme.primary
                            percentage >= 60 -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.error
                        }
                    )
                }
            }

            if (submissions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                submissions.forEach { submission ->
                    val assignment = assignmentMap[submission.assignmentId]
                    if (assignment != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = assignment.title,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (submission.grade != null) {
                                Text(
                                    text = "${submission.grade}/${assignment.maxPoints}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Text(
                                    text = "Not graded",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No submissions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------- STUDENT VIEW: Own grades across assignments ----------

@Composable
fun StudentGradesView(
    assignments: List<Assignment>,
    submissions: List<Submission>,
    currentUser: User?
) {
    val mySubmissions = submissions.filter { it.studentId == currentUser?.uid }
    val assignmentMap = assignments.associateBy { it.id }

    val totalPoints = mySubmissions.filter { it.grade != null }.sumOf { it.grade ?: 0 }
    val maxPossible = mySubmissions.filter { it.grade != null }.sumOf { sub ->
        assignmentMap[sub.assignmentId]?.maxPoints ?: 100
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "My Overall Grade",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (maxPossible > 0) {
                        val percentage = (totalPoints.toFloat() / maxPossible * 100).toInt()
                        Text(
                            text = "$percentage%",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "$totalPoints / $maxPossible points",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    } else {
                        Text(
                            text = "No grades yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Per-assignment grades
        items(assignments) { assignment ->
            val submission = mySubmissions.find { it.assignmentId == assignment.id }
            StudentAssignmentGradeCard(assignment, submission)
        }
    }
}

@Composable
fun StudentAssignmentGradeCard(assignment: Assignment, submission: Submission?) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Assignment,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = assignment.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (submission != null) {
                    Text(
                        text = submission.status.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = when (submission.status) {
                            "graded" -> MaterialTheme.colorScheme.primary
                            "returned" -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (submission.feedback.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = submission.feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Show grammar results if teacher made them visible
                    if (submission.grammarChecked && submission.grammarVisibleToStudent) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Spellcheck,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Grammar feedback available",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Not submitted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Grade display
            if (submission?.grade != null) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${submission.grade}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "/${assignment.maxPoints}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ============================================================
// LESSONS TAB
// ============================================================

@Composable
fun LessonsTab(
    classroomId: String,
    lessons: List<Lesson>,
    isTeacher: Boolean,
    currentUserName: String,
    onCreateLesson: () -> Unit,
    onEndLesson: (String) -> Unit,
    onUploadRecording: (String, Uri) -> Unit,
    onJoinLesson: (roomId: String, userName: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val liveLessons = lessons.filter { it.type == "live" && it.isLive }
    val pastLessons = lessons.filter { !(it.type == "live" && it.isLive) }
    val dateFormat = SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault())

    if (lessons.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.OndemandVideo,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "No lessons yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isTeacher) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Tap + to create a live or recorded lesson",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live now section
            if (liveLessons.isNotEmpty()) {
                item {
                    Text(
                        "Live Now",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                items(liveLessons) { lesson ->
                    LiveLessonCard(
                        lesson = lesson,
                        isTeacher = isTeacher,
                        onJoin = { onJoinLesson(lesson.jitsiRoomId, currentUserName) },
                        onEnd = { onEndLesson(lesson.id) }
                    )
                }
            }

            // Past / recorded lessons
            if (pastLessons.isNotEmpty()) {
                item {
                    if (liveLessons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        "All Lessons",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(pastLessons) { lesson ->
                    LessonCard(
                        lesson = lesson,
                        dateFormat = dateFormat,
                        onPlayRecording = { url ->
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            context.startActivity(intent)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun LiveLessonCard(
    lesson: Lesson,
    isTeacher: Boolean,
    onJoin: () -> Unit,
    onEnd: () -> Unit
) {
    val pulseColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.error,
        label = "pulse"
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.FiberManualRecord,
                    contentDescription = "Live",
                    tint = pulseColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "LIVE",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = lesson.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = "by ${lesson.teacherName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onJoin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Join Now")
                }
                if (isTeacher) {
                    OutlinedButton(
                        onClick = onEnd,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("End")
                    }
                }
            }
        }
    }
}

@Composable
fun LessonCard(
    lesson: Lesson,
    dateFormat: SimpleDateFormat,
    onPlayRecording: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                when {
                    lesson.type == "recorded" && lesson.recordingUrl.isNotBlank() -> Icons.Default.PlayCircle
                    lesson.type == "live" && !lesson.isLive -> Icons.Default.VideocamOff
                    else -> Icons.Default.OndemandVideo
                },
                contentDescription = null,
                tint = if (lesson.type == "recorded") MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "by ${lesson.teacherName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateFormat.format(Date(lesson.createdAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (lesson.type == "live" && !lesson.isLive) {
                    Text(
                        text = "Ended",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (lesson.type == "recorded" && lesson.recordingUrl.isNotBlank()) {
                FilledTonalButton(
                    onClick = { onPlayRecording(lesson.recordingUrl) }
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play")
                }
            }
        }
    }
}

// launchJitsiMeet() removed — live lessons now open in LiveLessonScreen (embedded WebView)
