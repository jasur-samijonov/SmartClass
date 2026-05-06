package com.smartclass.ai.ui.classroom

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.smartclass.ai.data.model.Classroom
import com.smartclass.ai.data.repository.AuthRepository
import com.smartclass.ai.data.repository.ClassroomRepository
import com.smartclass.ai.ui.components.SmartClassButton
import com.smartclass.ai.ui.components.SmartClassTextField
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateClassroomScreen(
    onNavigateBack: () -> Unit,
    onClassroomCreated: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val repository = remember { ClassroomRepository() }
    val authRepository = remember { AuthRepository() }
    var teacherName by remember { mutableStateOf("Teacher") }

    LaunchedEffect(Unit) {
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            authRepository.getUserProfile(uid).fold(
                onSuccess = { user -> teacherName = user.name },
                onFailure = { /* keep default */ }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Classroom") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SmartClassTextField(
                value = name,
                onValueChange = { name = it },
                label = "Class Name"
            )
            SmartClassTextField(
                value = section,
                onValueChange = { section = it },
                label = "Section (optional)"
            )
            SmartClassTextField(
                value = subject,
                onValueChange = { subject = it },
                label = "Subject"
            )
            SmartClassTextField(
                value = description,
                onValueChange = { description = it },
                label = "Description (optional)",
                singleLine = false,
                maxLines = 4
            )

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.weight(1f))

            SmartClassButton(
                text = "Create Classroom",
                onClick = {
                    scope.launch {
                        isLoading = true
                        val classroom = Classroom(
                            name = name,
                            section = section,
                            subject = subject,
                            description = description,
                            teacherName = teacherName
                        )
                        repository.createClassroom(classroom).fold(
                            onSuccess = {
                                isLoading = false
                                onClassroomCreated()
                            },
                            onFailure = {
                                isLoading = false
                                error = it.message
                            }
                        )
                    }
                },
                isLoading = isLoading,
                enabled = name.isNotBlank() && subject.isNotBlank()
            )
        }
    }
}
