package com.smartclass.ai.ui.applications

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.smartclass.ai.data.model.EnrollmentRequest
import com.smartclass.ai.ui.components.EmptyStateMessage

/**
 * Teacher's Applications inbox. Pending requests appear at top with
 * Accept/Reject buttons; resolved (accepted/rejected) requests appear below
 * for history with a status badge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationsInboxScreen(
    onNavigateBack: () -> Unit,
    viewModel: ApplicationsViewModel = viewModel()
) {
    val requests by viewModel.requests.collectAsState()
    val busyIds  by viewModel.busyIds.collectAsState()
    val error    by viewModel.error.collectAsState()

    val teacherId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    LaunchedEffect(teacherId) {
        if (teacherId.isNotBlank()) viewModel.observe(teacherId)
    }

    val pending  = requests.filter { it.status == "pending" }
    val resolved = requests.filter { it.status != "pending" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Applications", fontWeight = FontWeight.Bold)
                        if (pending.isNotEmpty()) {
                            Text(
                                text = "${pending.size} pending",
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
                }
            )
        }
    ) { padding ->

        if (requests.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateMessage(
                    title = "No applications yet",
                    subtitle = "When students apply to your offerings, they'll appear here for review.",
                    icon = {
                        Icon(
                            Icons.Default.Inbox,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pending.isNotEmpty()) {
                item { SectionHeader("Pending review") }
                items(pending, key = { it.id }) { req ->
                    PendingRow(
                        request = req,
                        isBusy = busyIds.contains(req.id),
                        onAccept = { viewModel.accept(req) },
                        onReject = { viewModel.reject(req) }
                    )
                }
            }
            if (resolved.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    SectionHeader("History")
                }
                items(resolved, key = { it.id }) { req -> ResolvedRow(req) }
            }
        }

        // Surface errors as a transient banner; we'll upgrade to a proper
        // SnackbarHost in the visual-polish phase.
        error?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(3000)
                viewModel.clearError()
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(padding)
                    .padding(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun PendingRow(
    request: EnrollmentRequest,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = request.studentName.ifBlank { "Student" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (request.studentEmail.isNotBlank()) {
                Text(
                    text = request.studentEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Wants to join: ${request.offeringTitle}",
                style = MaterialTheme.typography.bodyMedium
            )

            if (request.message.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "\"${request.message}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) { Text("Reject") }
                Button(
                    onClick = onAccept,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isBusy) CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    else Text("Accept")
                }
            }
        }
    }
}

@Composable
private fun ResolvedRow(request: EnrollmentRequest) {
    val (label, bg, fg) = when (request.status) {
        "accepted" -> Triple("Accepted",     MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        "rejected" -> Triple("Rejected",     MaterialTheme.colorScheme.errorContainer,   MaterialTheme.colorScheme.onErrorContainer)
        else       -> Triple(request.status, MaterialTheme.colorScheme.surfaceVariant,   MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.studentName.ifBlank { "Student" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = request.offeringTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = label,
                    color = fg,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
