package com.smartclass.ai.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartclass.ai.data.model.Classroom
import com.smartclass.ai.data.model.Offering
import com.smartclass.ai.ui.components.EmptyStateMessage
import com.smartclass.ai.ui.components.LoadingScreen
import com.smartclass.ai.ui.offering.OfferingTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onClassroomClick: (String) -> Unit,
    onCreateClassroom: () -> Unit,
    onNotificationsClick: () -> Unit,
    onProfileClick: () -> Unit,
    onAIAssistantClick: () -> Unit,
    onGrammarClick: () -> Unit,
    onReadingClick: () -> Unit,
    onSpeakingClick: () -> Unit,
    onWritingClick: () -> Unit,
    onLeaderboardClick: () -> Unit,
    onMyOfferingsClick: () -> Unit = {},
    onDiscoverClick: () -> Unit = {},
    onMyApplicationsClick: () -> Unit = {},
    onSavedOfferingsClick: () -> Unit = {},
    onApplicationsInboxClick: () -> Unit = {},
    onAllClassroomsClick: () -> Unit = {},
    onCreateOffering: () -> Unit = {},
    onSignOut: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Live pending-applications count for the teacher's badge.
    var pendingApplicationsCount by remember { mutableStateOf(0) }
    val teacherUid = uiState.user?.uid
    val isTeacherForBadge = uiState.user?.role == "teacher"
    LaunchedEffect(teacherUid, isTeacherForBadge) {
        if (isTeacherForBadge && !teacherUid.isNullOrBlank()) {
            com.smartclass.ai.data.repository.EnrollmentRepository()
                .observePendingForTeacher(teacherUid)
                .collect { pendingApplicationsCount = it.size }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SmartClass", fontWeight = FontWeight.Bold)
                        uiState.user?.let {
                            Text(
                                text = "Welcome, ${it.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onProfileClick) {
                        Icon(Icons.Default.Person, contentDescription = "Profile")
                    }
                    // Notification bell with unread badge
                    BadgedBox(
                        badge = {
                            if (uiState.unreadNotificationCount > 0) {
                                Badge {
                                    Text(
                                        text = if (uiState.unreadNotificationCount > 99)
                                            "99+" else uiState.unreadNotificationCount.toString()
                                    )
                                }
                            }
                        }
                    ) {
                        IconButton(onClick = onNotificationsClick) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                        }
                    }
                    IconButton(onClick = {
                        viewModel.signOut()
                        onSignOut()
                    }) {
                        Icon(Icons.Default.Logout, contentDescription = "Sign Out")
                    }
                }
            )
        },
        floatingActionButton = {
            if (uiState.user?.role == "teacher") {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.showCreatePicker() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Create", fontWeight = FontWeight.SemiBold) }
                )
            } else if (uiState.user?.role == "student") {
                // Smaller, secondary FAB for the legacy "join by code" path.
                // Discover (in the AI Tools row) is the primary path now.
                SmallFloatingActionButton(
                    onClick = { viewModel.showJoinDialog() },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = "Join via code")
                }
            }
        }
    ) { padding ->
        if (uiState.isLoading) {
            LoadingScreen()
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                // ── Hero greeting ─────────────────────────────────────────
                if (uiState.user?.role == "student") {
                    item {
                        StudentHero(
                            name = uiState.user?.name ?: "",
                            currentStreak = uiState.user?.currentStreak ?: 0,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                } else if (uiState.user?.role == "teacher") {
                    item {
                        TeacherHero(
                            name = uiState.user?.name ?: "",
                            classroomCount = uiState.classrooms.size,
                            pendingApplicationsCount = pendingApplicationsCount,
                            currentStreak = uiState.user?.currentStreak ?: 0,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }

                // ── My Classrooms section (moved above AI Tools — current
                //    classes are the primary destination for returning users).
                //    Show first 3 inline, "See all (N)" link if there are more.
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp)
                    ) {
                        Text(
                            text = "My Classrooms",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.classrooms.size > 3) {
                            TextButton(onClick = onAllClassroomsClick) {
                                Text("See all (${uiState.classrooms.size})")
                            }
                        }
                    }
                }
                if (uiState.classrooms.isEmpty()) {
                    item {
                        EmptyStateMessage(
                            title = "No Classrooms Yet",
                            subtitle = if (uiState.user?.role == "teacher")
                                "Tap + to create your first classroom"
                            else
                                "Browse the Discover tab to find a class to apply to",
                            icon = {
                                Icon(
                                    Icons.Default.School,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        )
                    }
                } else {
                    items(uiState.classrooms.take(3), key = { it.id }) { classroom ->
                        ClassroomCard(
                            classroom = classroom,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            onClick = { onClassroomClick(classroom.id) }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                // AI Tools Section
                item {
                    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                        Text(
                            text = "Quick access",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    val isTeacher = uiState.user?.role == "teacher"
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // ── Student-only tools ────────────────────────────────────
                        // Discover: browse offerings from all teachers.
                        if (!isTeacher) {
                            item {
                                AIToolCard(
                                    title = "Discover",
                                    icon = Icons.Default.Explore,
                                    color = MaterialTheme.colorScheme.primary,
                                    onClick = onDiscoverClick
                                )
                            }
                            item {
                                AIToolCard(
                                    title = "My\nApplications",
                                    icon = Icons.Default.Inbox,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    onClick = onMyApplicationsClick
                                )
                            }
                            item {
                                AIToolCard(
                                    title = "Saved",
                                    icon = Icons.Default.Bookmark,
                                    color = MaterialTheme.colorScheme.secondary,
                                    onClick = onSavedOfferingsClick
                                )
                            }
                        }
                        // Speaking, Writing, Reading, Grammar are now per-class tools
                        // — students access them via the "Tools" tab inside each class.
                        // Teachers still get a Reading Hub link here for prep / preview.
                        if (isTeacher) {
                            item {
                                AIToolCard(
                                    title = "Reading\nHub",
                                    icon = Icons.Default.MenuBook,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    onClick = onReadingClick
                                )
                            }
                        }

                        // ── Teacher-only tools ────────────────────────────────────
                        // My Offerings: teacher publishes subjects students can discover & apply to.
                        if (isTeacher) {
                            item {
                                AIToolCard(
                                    title = "My\nOfferings",
                                    icon = Icons.Default.School,
                                    color = MaterialTheme.colorScheme.primary,
                                    onClick = onMyOfferingsClick
                                )
                            }
                            // Applications inbox with pending-count badge.
                            item {
                                BadgedBox(
                                    badge = {
                                        if (pendingApplicationsCount > 0) {
                                            Badge {
                                                Text(
                                                    text = if (pendingApplicationsCount > 99) "99+"
                                                           else pendingApplicationsCount.toString()
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    AIToolCard(
                                        title = "Applications",
                                        icon = Icons.Default.Inbox,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        onClick = onApplicationsInboxClick
                                    )
                                }
                            }
                        }
                        // AI Assistant: teacher productivity tool.
                        if (isTeacher) {
                            item {
                                AIToolCard(
                                    title = "AI\nAssistant",
                                    icon = Icons.Default.SmartToy,
                                    color = MaterialTheme.colorScheme.primary,
                                    onClick = onAIAssistantClick
                                )
                            }
                        }

                        // ── Shared tools (both roles) ─────────────────────────────
                        item {
                            AIToolCard(
                                title = "Leader\nboards",
                                icon = Icons.Default.Leaderboard,
                                color = MaterialTheme.colorScheme.secondary,
                                onClick = onLeaderboardClick
                            )
                        }
                    }
                }

                // ── Recommended for you (students only) ────────────────────
                if (uiState.user?.role == "student" && uiState.recommendedOfferings.isNotEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)
                        ) {
                            Text(
                                text = "Recommended for you",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDiscoverClick) {
                                Text("See all")
                            }
                        }
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.recommendedOfferings, key = { it.id }) { offering ->
                                RecommendedOfferingCard(
                                    offering = offering,
                                    onClick = { /* open Discover; user can tap into card from there */
                                        onDiscoverClick()
                                    }
                                )
                            }
                        }
                    }
                }

            }
        }

        // ── Teacher's "+ Create" picker dialog ────────────────────────
        if (uiState.createPickerVisible) {
            CreatePickerDialog(
                onCreateOffering = {
                    viewModel.hideCreatePicker()
                    onCreateOffering()
                },
                onCreateClassroom = {
                    viewModel.hideCreatePicker()
                    onCreateClassroom()
                },
                onDismiss = { viewModel.hideCreatePicker() }
            )
        }

        // Join classroom dialog
        if (uiState.joinDialogVisible) {
            AlertDialog(
                onDismissRequest = { viewModel.hideJoinDialog() },
                title = { Text("Join Classroom") },
                text = {
                    Column {
                        Text("Enter the class code provided by your teacher:")
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = uiState.joinCode,
                            onValueChange = { viewModel.updateJoinCode(it) },
                            label = { Text("Class Code") },
                            singleLine = true
                        )
                        uiState.joinError?.let {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { viewModel.joinClassroom() },
                        enabled = uiState.joinCode.isNotBlank() && !uiState.joinLoading
                    ) {
                        if (uiState.joinLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp))
                        else Text("Join")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.hideJoinDialog() }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

/**
 * Teacher's "+ Create" picker — a small dialog with two options:
 *  • New offering (recommended) — public, students apply
 *  • Quick classroom            — private, share a class code
 */
@Composable
private fun CreatePickerDialog(
    onCreateOffering: () -> Unit,
    onCreateClassroom: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CreatePickerRow(
                    title = "New offering",
                    subtitle = "Publish a class. Students discover and apply.",
                    icon = Icons.Default.School,
                    accent = true,
                    onClick = onCreateOffering
                )
                CreatePickerRow(
                    title = "Quick classroom",
                    subtitle = "Private — share a class code with your students.",
                    icon = Icons.Default.GroupAdd,
                    accent = false,
                    onClick = onCreateClassroom
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CreatePickerRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (accent) MaterialTheme.colorScheme.primaryContainer
                 else MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(
            width = if (accent) 1.5.dp else 1.dp,
            color = if (accent) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (accent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (accent) MaterialTheme.colorScheme.onPrimary
                           else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (accent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (accent) MaterialTheme.colorScheme.onPrimaryContainer
                       else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Returns a darker shade of [color] by mixing toward black. by = 0.2 → 20% darker. */
private fun darken(color: androidx.compose.ui.graphics.Color, by: Float = 0.2f) =
    androidx.compose.ui.graphics.Color(
        red   = (color.red   * (1f - by)).coerceIn(0f, 1f),
        green = (color.green * (1f - by)).coerceIn(0f, 1f),
        blue  = (color.blue  * (1f - by)).coerceIn(0f, 1f),
        alpha = color.alpha
    )

@Composable
fun AIToolCard(
    title: String,
    icon: ImageVector,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    // Quieter Duolingo/Notion-style tile: white card with a colored icon
    // chip. Each tile keeps its colour identity through the icon, but the
    // card itself stays neutral so the row doesn't shout in 8 different
    // colours at once.
    Card(
        modifier = Modifier
            .width(110.dp)
            .height(120.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Colored icon chip — the only colour each tile contributes
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = title,
                    modifier = Modifier.size(22.dp),
                    tint = color
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
fun ClassroomCard(
    classroom: Classroom,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // Stable per-class icon — adds identity without competing with the brand
    val iconKeys = listOf("book", "globe", "edit", "calc", "art", "science", "code", "school")
    val iconKey = iconKeys[
        classroom.name.hashCode().mod(iconKeys.size).let { if (it < 0) it + iconKeys.size else it }
    ]

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Brand-colored icon avatar — gives each class a consistent visual identity
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(
                                com.smartclass.ai.ui.theme.BrandPrimary,
                                com.smartclass.ai.ui.theme.BrandPrimaryDark
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = com.smartclass.ai.ui.offering.OfferingTheme.iconFor(iconKey),
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = classroom.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (classroom.section.isNotEmpty()) {
                    Text(
                        text = classroom.section,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (classroom.teacherName.isNotEmpty()) {
                    Text(
                        text = classroom.teacherName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.People,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${classroom.studentIds.size} students",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        Icons.Default.Key,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = classroom.classCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Chevron hint that the card is tappable
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Teacher-only hero greeting with quick stats.
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun TeacherHero(
    name: String,
    classroomCount: Int,
    pendingApplicationsCount: Int,
    currentStreak: Int = 0,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            com.smartclass.ai.ui.theme.BrandPrimary,
                            com.smartclass.ai.ui.theme.BrandPrimaryDark
                        )
                    )
                )
        ) {
            Icon(
                Icons.Default.Inbox,
                contentDescription = null,
                modifier = Modifier
                    .size(160.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 24.dp, y = 24.dp),
                tint = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f)
            )
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (name.isNotBlank()) "Welcome back, $name" else "Welcome back",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    if (currentStreak > 0) StreakChip(currentStreak)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        pendingApplicationsCount > 0 -> "$pendingApplicationsCount student${if (pendingApplicationsCount > 1) "s are" else " is"} waiting to hear from you."
                        classroomCount > 0           -> "Your classes are ready for today's lesson."
                        else                         -> "Create your first offering to start enrolling students."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f)
                )

                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatPill(
                        label = "Classes",
                        value = classroomCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatPill(
                        label = "Pending applications",
                        value = pendingApplicationsCount.toString(),
                        modifier = Modifier.weight(1f),
                        accent = pendingApplicationsCount > 0
                    )
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (accent) MaterialTheme.colorScheme.secondary
                 else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Student-only hero greeting card with a gradient and decorative element.
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun StudentHero(
    name: String,
    currentStreak: Int = 0,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(
                            com.smartclass.ai.ui.theme.BrandPrimary,
                            com.smartclass.ai.ui.theme.BrandPrimaryDark
                        )
                    )
                )
        ) {
            Icon(
                Icons.Default.School,
                contentDescription = null,
                modifier = Modifier
                    .size(160.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 24.dp, y = 24.dp),
                tint = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (name.isNotBlank()) "Welcome back, $name" else "Welcome back",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    if (currentStreak > 0) StreakChip(currentStreak)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = streakSubtitle(currentStreak),
                    style = MaterialTheme.typography.bodyLarge,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

private fun streakSubtitle(currentStreak: Int): String = when {
    currentStreak >= 30 -> "$currentStreak days of consistent learning."
    currentStreak >= 7  -> "Active for $currentStreak days running."
    currentStreak >= 2  -> "Active for $currentStreak days running."
    currentStreak == 1  -> "First day in. Welcome to SmartClass."
    else                -> "Pick up where you left off."
}

/**
 * Compact "active days" counter — the same data as a streak, presented as a
 * neutral metric instead of a gamified flame. Sits in the hero header.
 */
@Composable
private fun StreakChip(currentStreak: Int) {
    Surface(
        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = "$currentStreak",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color.White
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (currentStreak == 1) "day active" else "days active",
                style = MaterialTheme.typography.labelMedium,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Compact version of OfferingCard for the horizontal Recommended row.
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun RecommendedOfferingCard(
    offering: Offering,
    onClick: () -> Unit
) {
    val (start, end) = OfferingTheme.gradient(offering.colorTheme)
    Card(
        onClick = onClick,
        modifier = Modifier.width(220.dp),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .background(brush = androidx.compose.ui.graphics.Brush.linearGradient(listOf(start, end))),
                contentAlignment = Alignment.Center
            ) {
                if (offering.coverImageUrl.isNotBlank()) {
                    coil.compose.AsyncImage(
                        model = offering.coverImageUrl,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = com.smartclass.ai.ui.offering.OfferingTheme.iconFor(offering.emoji),
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = offering.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = offering.teacherName.ifBlank { "Teacher" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
