package com.smartclass.ai.ui.discover

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.auth.FirebaseAuth
import com.smartclass.ai.ui.components.EmptyStateMessage
import com.smartclass.ai.ui.offering.OfferingCard

/**
 * Lists every offering the student has bookmarked. Tapping a card navigates
 * to its detail page; the bookmark toggle on the card removes it from the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedOfferingsScreen(
    onNavigateBack: () -> Unit,
    onOfferingClick: (String) -> Unit,
    viewModel: DiscoverViewModel = viewModel()
) {
    val saved by viewModel.savedOfferings.collectAsState()
    val bookmarkedIds by viewModel.bookmarkedIds.collectAsState()

    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    LaunchedEffect(uid) {
        if (uid.isNotBlank()) viewModel.observeBookmarks(uid)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved offerings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (saved.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateMessage(
                    title = "No saved offerings",
                    subtitle = "Tap the bookmark icon on any offering to save it here for later.",
                    icon = {
                        Icon(
                            Icons.Outlined.BookmarkBorder,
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
                items(saved, key = { it.id }) { offering ->
                    OfferingCard(
                        offering = offering,
                        onClick = { onOfferingClick(offering.id) },
                        isBookmarked = bookmarkedIds.contains(offering.id),
                        onToggleBookmark = { viewModel.toggleBookmark(uid, offering.id) }
                    )
                }
            }
        }
    }
}
