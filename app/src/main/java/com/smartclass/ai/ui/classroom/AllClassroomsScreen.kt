package com.smartclass.ai.ui.classroom

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartclass.ai.ui.components.EmptyStateMessage
import com.smartclass.ai.ui.home.ClassroomCard
import com.smartclass.ai.ui.home.HomeViewModel

/**
 * Full vertical list of every classroom the user is in. Reached via the "See
 * all" link on the home screen. Reuses HomeViewModel so the data is already
 * loaded — no extra Firestore listener required.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllClassroomsScreen(
    onNavigateBack: () -> Unit,
    onClassroomClick: (String) -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("My Classrooms", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${uiState.classrooms.size} class${if (uiState.classrooms.size == 1) "" else "es"}",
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
        if (uiState.classrooms.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateMessage(
                    title = "No classrooms yet",
                    subtitle = if (uiState.user?.role == "teacher")
                        "Create an offering and accept your first student to get started."
                    else
                        "Browse Discover to find a class to apply to.",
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
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.classrooms, key = { it.id }) { classroom ->
                    ClassroomCard(
                        classroom = classroom,
                        onClick = { onClassroomClick(classroom.id) }
                    )
                }
            }
        }
    }
}
