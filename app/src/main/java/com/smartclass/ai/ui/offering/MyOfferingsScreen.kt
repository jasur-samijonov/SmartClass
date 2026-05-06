package com.smartclass.ai.ui.offering

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.smartclass.ai.data.model.Offering
import com.smartclass.ai.ui.components.EmptyStateMessage

/**
 * Teacher's "My Offerings" screen — lists every Offering they've created,
 * with a FAB to create a new one and a per-card menu (open/close, edit, delete).
 *
 * Tapping a card navigates to edit. The status indicator in the card hero
 * tells teachers at-a-glance which are draft/closed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyOfferingsScreen(
    onNavigateBack: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (offeringId: String) -> Unit,
    onViewStudents: (offeringId: String) -> Unit = {},
    viewModel: OfferingViewModel = viewModel()
) {
    val offerings by viewModel.myOfferings.collectAsState()
    val auth = FirebaseAuth.getInstance()
    val teacherId = auth.currentUser?.uid ?: ""

    LaunchedEffect(teacherId) {
        if (teacherId.isNotBlank()) viewModel.observeMyOfferings(teacherId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Offerings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreate,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Create offering") }
            )
        }
    ) { padding ->
        if (offerings.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateMessage(
                    title = "No offerings yet",
                    subtitle = "Create your first offering so students can discover and apply to your classes.",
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(offerings, key = { it.id }) { offering ->
                    Box {
                        OfferingCard(offering = offering, onClick = { onEdit(offering.id) })
                        OfferingCardMenu(
                            offering = offering,
                            onToggleStatus = { viewModel.toggleStatus(offering) },
                            onDelete = { viewModel.deleteOffering(offering.id) },
                            onViewStudents = { onViewStudents(offering.id) },
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfferingCardMenu(
    offering: Offering,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit,
    onViewStudents: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = androidx.compose.ui.graphics.Color.White
            )
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = "More")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("View enrolled students") },
                onClick = { onViewStudents(); expanded = false }
            )
            DropdownMenuItem(
                text = { Text(if (offering.status == "open") "Close offering" else "Open offering") },
                onClick = { onToggleStatus(); expanded = false }
            )
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = { showDeleteConfirm = true; expanded = false }
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this offering?") },
            text = { Text("Students who already enrolled in the linked classroom will keep access. This only removes the public listing.") },
            confirmButton = {
                TextButton(
                    onClick = { onDelete(); showDeleteConfirm = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
