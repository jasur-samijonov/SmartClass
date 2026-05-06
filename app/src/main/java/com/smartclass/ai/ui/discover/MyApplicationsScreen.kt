package com.smartclass.ai.ui.discover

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.smartclass.ai.data.model.EnrollmentRequest
import com.smartclass.ai.ui.components.EmptyStateMessage

/**
 * Student's view of every offering they've applied to, with status colour-coded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyApplicationsScreen(
    onNavigateBack: () -> Unit,
    onOpenOffering: (String) -> Unit,
    viewModel: DiscoverViewModel = viewModel()
) {
    val applications by viewModel.myApplications.collectAsState()
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    LaunchedEffect(uid) {
        if (uid.isNotBlank()) viewModel.observeMyApplications(uid)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Applications", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (applications.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateMessage(
                    title = "No applications yet",
                    subtitle = "Browse Discover and apply to subjects you're interested in.",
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
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(applications, key = { it.id }) { req ->
                    ApplicationRow(
                        request = req,
                        onClick = { onOpenOffering(req.offeringId) },
                        onWithdraw = { viewModel.withdraw(req.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ApplicationRow(
    request: EnrollmentRequest,
    onClick: () -> Unit,
    onWithdraw: () -> Unit
) {
    var confirmWithdraw by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = request.offeringTitle.ifBlank { "Offering" },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (request.message.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "\"${request.message}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusBadge(status = request.status)
                if (request.status == "pending") {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { confirmWithdraw = true }) {
                        Text(
                            text = "Withdraw",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (confirmWithdraw) {
        AlertDialog(
            onDismissRequest = { confirmWithdraw = false },
            title = { Text("Withdraw application?") },
            text = { Text("Your pending application to \"${request.offeringTitle}\" will be removed. You can re-apply any time.") },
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
private fun StatusBadge(status: String) {
    val (label, bg, fg) = when (status) {
        "pending"  -> Triple("Pending review", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        "accepted" -> Triple("Accepted",        MaterialTheme.colorScheme.primaryContainer,  MaterialTheme.colorScheme.onPrimaryContainer)
        "rejected" -> Triple("Not accepted",    MaterialTheme.colorScheme.errorContainer,    MaterialTheme.colorScheme.onErrorContainer)
        else       -> Triple(status,            MaterialTheme.colorScheme.surfaceVariant,    MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
