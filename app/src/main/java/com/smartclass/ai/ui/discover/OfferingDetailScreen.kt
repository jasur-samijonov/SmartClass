package com.smartclass.ai.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.smartclass.ai.data.model.EnrollmentRequest
import com.smartclass.ai.data.model.Offering
import com.smartclass.ai.ui.offering.OfferingTheme
import kotlinx.coroutines.tasks.await

/**
 * Full detail view of a single Offering, with the Apply button + status pill.
 *
 * Status pill semantics:
 *   • no request    → Apply button visible
 *   • pending       → "Application sent" pill, button disabled
 *   • accepted      → "Accepted! Check My Classrooms"
 *   • rejected      → "Application not accepted" (no re-apply for v1)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferingDetailScreen(
    offeringId: String,
    onNavigateBack: () -> Unit,
    onOfferingClick: (String) -> Unit = {},
    viewModel: DiscoverViewModel = viewModel()
) {
    val state by viewModel.detail.collectAsState()
    val auth = FirebaseAuth.getInstance()
    val uid = auth.currentUser?.uid ?: ""

    var studentName by remember { mutableStateOf("") }
    var studentEmail by remember { mutableStateOf(auth.currentUser?.email ?: "") }

    LaunchedEffect(uid) {
        if (uid.isBlank()) return@LaunchedEffect
        runCatching {
            FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
        }.onSuccess { doc ->
            studentName = doc.getString("name") ?: ""
            studentEmail = doc.getString("email") ?: studentEmail
        }
    }

    LaunchedEffect(offeringId, uid) {
        if (offeringId.isNotBlank() && uid.isNotBlank()) {
            viewModel.loadDetail(offeringId, uid)
            viewModel.observeBookmarks(uid)
        }
    }

    val bookmarkedIds by viewModel.bookmarkedIds.collectAsState()
    val isBookmarked = bookmarkedIds.contains(offeringId)
    var showApplyDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Offering", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleBookmark(uid, offeringId) }
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark
                                           else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove from saved" else "Save",
                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            state.offering == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) { Text("Offering not found") }
            }
            else -> DetailBody(
                offering = state.offering!!,
                existingRequest = state.existingRequest,
                applyLoading = state.applyLoading,
                onApplyClick = { showApplyDialog = true },
                onWithdraw = { state.existingRequest?.id?.let(viewModel::withdraw) },
                moreFromTeacher = state.moreFromTeacher,
                onOfferingClick = onOfferingClick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
    }

    if (showApplyDialog) {
        ApplyDialog(
            applyMessage = state.applyMessage,
            isLoading    = state.applyLoading,
            error        = state.applyError,
            onMessageChange = viewModel::updateApplyMessage,
            onConfirm = {
                viewModel.apply(uid, studentName, studentEmail)
            },
            onDismiss = { showApplyDialog = false }
        )
    }

    LaunchedEffect(state.justApplied) {
        if (state.justApplied) showApplyDialog = false
    }
}

@Composable
private fun DetailBody(
    offering: Offering,
    existingRequest: EnrollmentRequest?,
    applyLoading: Boolean,
    onApplyClick: () -> Unit,
    onWithdraw: () -> Unit,
    moreFromTeacher: List<Offering> = emptyList(),
    onOfferingClick: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState())
    ) {
        // ── Hero (image if cover set, gradient + emoji otherwise) ────
        val (start, end) = OfferingTheme.gradient(offering.colorTheme)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(brush = Brush.linearGradient(listOf(start, end))),
            contentAlignment = Alignment.Center
        ) {
            if (offering.coverImageUrl.isNotBlank()) {
                AsyncImage(
                    model = offering.coverImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = OfferingTheme.iconFor(offering.emoji),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.95f),
                    modifier = Modifier.size(96.dp)
                )
            }
        }

        Column(modifier = Modifier.padding(20.dp)) {

            Text(
                text = offering.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "with ${offering.teacherName.ifBlank { "Teacher" }}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetaChip(label = OfferingTheme.LANGUAGE_OPTIONS.firstOrNull { it.first == offering.language }?.second ?: offering.language)
                if (offering.level.isNotBlank()) {
                    MetaChip(label = OfferingTheme.LEVEL_OPTIONS.firstOrNull { it.first == offering.level }?.second ?: offering.level)
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "About this class",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = offering.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (offering.schedule.isNotBlank()) {
                Spacer(Modifier.height(20.dp))
                InfoRow(icon = Icons.Default.Schedule, label = "Schedule", value = offering.schedule)
            }

            Spacer(Modifier.height(12.dp))
            InfoRow(
                icon = Icons.Default.Group,
                label = "Class size",
                value = "${offering.enrolledCount} of ${offering.capacity} enrolled"
            )

            Spacer(Modifier.height(28.dp))

            // ── Apply CTA / status ───────────────────────────────────
            ApplyOrStatusButton(
                offering = offering,
                existingRequest = existingRequest,
                applyLoading = applyLoading,
                onApplyClick = onApplyClick,
                onWithdraw = onWithdraw
            )

            // ── More from this teacher ───────────────────────────────
            if (moreFromTeacher.isNotEmpty()) {
                Spacer(Modifier.height(32.dp))
                Text(
                    text = "More from ${offering.teacherName.ifBlank { "this teacher" }}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                moreFromTeacher.forEach { other ->
                    MoreFromTeacherRow(
                        offering = other,
                        onClick = { onOfferingClick(other.id) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun MoreFromTeacherRow(
    offering: Offering,
    onClick: () -> Unit
) {
    val (gradStart, gradEnd) = OfferingTheme.gradient(offering.colorTheme)
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                    .background(brush = Brush.linearGradient(listOf(gradStart, gradEnd))),
                contentAlignment = Alignment.Center
            ) {
                if (offering.coverImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = offering.coverImageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = OfferingTheme.iconFor(offering.emoji),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = offering.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    OfferingTheme.LANGUAGE_OPTIONS.firstOrNull { it.first == offering.language }?.second,
                    offering.level.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${offering.enrolledCount}/${offering.capacity}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ApplyOrStatusButton(
    offering: Offering,
    existingRequest: EnrollmentRequest?,
    applyLoading: Boolean,
    onApplyClick: () -> Unit,
    onWithdraw: () -> Unit
) {
    val full = offering.enrolledCount >= offering.capacity
    var confirmWithdraw by remember { mutableStateOf(false) }

    when (existingRequest?.status) {
        "pending" -> {
            Column {
                StatusPill(
                    label = "Application sent — waiting for teacher",
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { confirmWithdraw = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Withdraw application",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        "accepted" -> StatusPill(
            label = "Accepted! Check My Classrooms",
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = Icons.Default.CheckCircle
        )
        "rejected" -> StatusPill(
            label = "Application not accepted",
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
        else -> Button(
            onClick = onApplyClick,
            enabled = !applyLoading && !full && offering.status == "open",
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (applyLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = when {
                        offering.status != "open" -> "Closed"
                        full                      -> "Class full"
                        else                      -> "Apply to join"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (confirmWithdraw) {
        AlertDialog(
            onDismissRequest = { confirmWithdraw = false },
            title = { Text("Withdraw application?") },
            text = { Text("Your pending application will be removed. You can re-apply any time.") },
            confirmButton = {
                TextButton(
                    onClick = { onWithdraw(); confirmWithdraw = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Withdraw") }
            },
            dismissButton = {
                TextButton(onClick = { confirmWithdraw = false }) { Text("Keep") }
            }
        )
    }
}

@Composable
private fun StatusPill(
    label: String,
    color: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            icon?.let {
                Icon(it, contentDescription = null, tint = contentColor)
            }
            Text(
                text = label,
                color = contentColor,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun MetaChip(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun ApplyDialog(
    applyMessage: String,
    isLoading: Boolean,
    error: String?,
    onMessageChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Apply to join") },
        text = {
            Column {
                Text("Add a short message for the teacher (optional):")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = applyMessage,
                    onValueChange = onMessageChange,
                    placeholder = { Text("e.g. I'm preparing for IELTS B2 …") },
                    minLines = 2,
                    maxLines = 4,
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
            TextButton(onClick = onConfirm, enabled = !isLoading) {
                if (isLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp))
                else Text("Send application")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Cancel") }
        }
    )
}
