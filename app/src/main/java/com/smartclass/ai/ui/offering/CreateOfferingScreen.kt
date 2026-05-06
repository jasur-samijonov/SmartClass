package com.smartclass.ai.ui.offering

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Form for creating or editing an Offering. If `offeringId` is supplied,
 * the form is pre-loaded for edit; otherwise it's a fresh create.
 *
 * On save, the form's isSaved flag flips and we navigate back via onSaved().
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOfferingScreen(
    offeringId: String?,
    onNavigateBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: OfferingViewModel = viewModel()
) {
    val state by viewModel.formState.collectAsState()
    val auth = FirebaseAuth.getInstance()
    val uid = auth.currentUser?.uid ?: ""

    // Resolve the teacher's display name once — used to denormalise on the offering doc
    var teacherName by remember { mutableStateOf("") }
    LaunchedEffect(uid) {
        if (uid.isBlank()) return@LaunchedEffect
        teacherName = runCatching {
            FirebaseFirestore.getInstance()
                .collection("users").document(uid).get().await()
                .getString("name") ?: ""
        }.getOrDefault("")
    }

    // Initial form load
    LaunchedEffect(offeringId) {
        if (offeringId.isNullOrBlank()) viewModel.startCreate()
        else viewModel.startEdit(offeringId)
    }

    // Auto-navigate when save succeeds
    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (offeringId.isNullOrBlank()) "Create offering" else "Edit offering",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.save(uid, teacherName) },
                        enabled = !state.isLoading && state.title.isNotBlank()
                    ) {
                        if (state.isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        else Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { padding ->
        // Photo Picker — uses the modern Android Photo Picker API (no permissions needed)
        val imagePickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) viewModel.setPickedImage(uri)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Live preview hero (image OR gradient + emoji) ────────
            item { PreviewHero(state) }

            // ── Cover photo controls ─────────────────────────────────
            item {
                CoverPhotoControls(
                    hasImage = state.pickedImageUri != null || state.coverImageUrl.isNotBlank(),
                    isUploading = state.isUploadingImage,
                    onPick = {
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onRemove = { viewModel.removeCoverImage() }
                )
            }

            // ── Title ────────────────────────────────────────────────
            item {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::updateTitle,
                    label = { Text("Title *") },
                    placeholder = { Text("e.g. Conversational English – Intermediate") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ── Description ──────────────────────────────────────────
            item {
                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::updateDescription,
                    label = { Text("Description *") },
                    placeholder = { Text("What students will learn, format, expectations…") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ── Language picker ──────────────────────────────────────
            item {
                DropdownPicker(
                    label = "Subject / Language",
                    selectedKey = state.language,
                    options = OfferingTheme.LANGUAGE_OPTIONS,
                    onSelect = viewModel::updateLanguage
                )
            }

            // ── Level picker ─────────────────────────────────────────
            item {
                DropdownPicker(
                    label = "Level",
                    selectedKey = state.level,
                    options = OfferingTheme.LEVEL_OPTIONS,
                    onSelect = viewModel::updateLevel
                )
            }

            // ── Capacity ─────────────────────────────────────────────
            item {
                OutlinedTextField(
                    value = state.capacity.toString(),
                    onValueChange = { v -> viewModel.updateCapacity(v.filter { it.isDigit() }.toIntOrNull() ?: 1) },
                    label = { Text("Capacity (max students)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ── Schedule ─────────────────────────────────────────────
            item {
                OutlinedTextField(
                    value = state.schedule,
                    onValueChange = viewModel::updateSchedule,
                    label = { Text("Schedule (optional)") },
                    placeholder = { Text("e.g. Mon/Wed/Fri 18:00–19:00") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ── Color theme ──────────────────────────────────────────
            item {
                Column {
                    Text(
                        text = "Color theme",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OfferingTheme.ALL.forEach { themeKey ->
                            ThemeSwatch(
                                themeKey = themeKey,
                                selected = state.colorTheme == themeKey,
                                onClick = { viewModel.updateColorTheme(themeKey) }
                            )
                        }
                    }
                }
            }

            // ── AI tools available in this class ─────────────────────
            item {
                Column {
                    Text(
                        text = "Tools for this class",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Text(
                        text = "Pick which AI learning tools your students will see inside this class. " +
                            "Not every class needs all of them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    com.smartclass.ai.ui.classroom.ClassroomTools.ALL.forEach { tool ->
                        ToolToggleRow(
                            tool = tool,
                            enabled = state.enabledTools.contains(tool.key),
                            onToggle = { viewModel.toggleTool(tool.key) }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // ── Icon picker ──────────────────────────────────────────
            item {
                Column {
                    Text(
                        text = "Icon",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    OfferingTheme.EMOJI_OPTIONS.chunked(6).forEach { rowKeys ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            rowKeys.forEach { key ->
                                IconSwatch(
                                    iconKey = key,
                                    selected = state.emoji == key,
                                    onClick = { viewModel.updateEmoji(key) }
                                )
                            }
                        }
                    }
                }
            }

            // ── Error banner ─────────────────────────────────────────
            state.error?.let { err ->
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(48.dp)) }
        }
    }
}

@Composable
private fun PreviewHero(state: OfferingViewModel.FormState) {
    val (start, end) = OfferingTheme.gradient(state.colorTheme)

    // Priority: locally-picked image > existing remote URL > gradient + emoji
    val imageModel: Any? = state.pickedImageUri ?: state.coverImageUrl.takeIf { it.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(brush = Brush.linearGradient(listOf(start, end))),
        contentAlignment = Alignment.Center
    ) {
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = OfferingTheme.iconFor(state.emoji),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.95f),
                modifier = Modifier.size(72.dp)
            )
        }
        if (state.isUploadingImage) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color.White)
            }
        }
    }
}

@Composable
private fun CoverPhotoControls(
    hasImage: Boolean,
    isUploading: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit
) {
    Column {
        Text(
            text = "Cover photo (optional)",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = "Add a real photo to make your offering stand out. " +
                "Without one, the emoji-and-gradient preview will be used.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onPick,
                enabled = !isUploading,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (hasImage) "Replace photo" else "Add photo")
            }
            if (hasImage) {
                OutlinedButton(
                    onClick = onRemove,
                    enabled = !isUploading,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.Close, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Remove")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownPicker(
    label: String,
    selectedKey: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedKey }?.second ?: ""

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (key, lbl) ->
                DropdownMenuItem(
                    text = { Text(lbl) },
                    onClick = { onSelect(key); expanded = false }
                )
            }
        }
    }
}

@Composable
private fun ThemeSwatch(
    themeKey: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val (start, end) = OfferingTheme.gradient(themeKey)
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(brush = Brush.linearGradient(listOf(start, end)))
            .border(
                width = if (selected) 3.dp else 0.dp,
                color = MaterialTheme.colorScheme.onSurface,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "selected",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun IconSwatch(
    iconKey: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = OfferingTheme.iconFor(iconKey),
            contentDescription = iconKey,
            tint = if (selected) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun ToolToggleRow(
    tool: com.smartclass.ai.ui.classroom.ClassroomTool,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (enabled) MaterialTheme.colorScheme.primaryContainer
                 else MaterialTheme.colorScheme.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline
        ),
        onClick = onToggle
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = tool.icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { onToggle() }
            )
        }
    }
}

