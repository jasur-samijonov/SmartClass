package com.smartclass.ai.ui.discover

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Search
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
import com.smartclass.ai.ui.offering.OfferingTheme

/**
 * Student-facing list of all open offerings, with a horizontal language-filter
 * row at the top. Tapping a card navigates to OfferingDetailScreen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    onNavigateBack: () -> Unit,
    onOfferingClick: (String) -> Unit,
    viewModel: DiscoverViewModel = viewModel()
) {
    val offerings by viewModel.offerings.collectAsState()
    val filter    by viewModel.languageFilter.collectAsState()
    val level     by viewModel.levelFilter.collectAsState()
    val query     by viewModel.searchQuery.collectAsState()
    val bookmarkedIds by viewModel.bookmarkedIds.collectAsState()

    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
    LaunchedEffect(uid) {
        if (uid.isNotBlank()) viewModel.observeBookmarks(uid)
    }

    // Client-side filtering on top of the language-filtered server query.
    // Cheap for the realistic offering volume; cleaner than another Firestore index.
    val visibleOfferings = remember(offerings, query, level) {
        offerings
            .filter { o ->
                query.isBlank() ||
                o.title.contains(query, ignoreCase = true) ||
                o.description.contains(query, ignoreCase = true) ||
                o.teacherName.contains(query, ignoreCase = true)
            }
            .filter { o -> level == "all" || o.level == level }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Discover", fontWeight = FontWeight.Bold) },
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
        ) {
            // ── Search bar ────────────────────────────────────────────
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text("Search subjects, teachers, descriptions…") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = if (query.isNotBlank()) {
                    {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                } else null,
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            // ── Language filter chips ─────────────────────────────────
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filter == "all",
                        onClick = { viewModel.selectLanguageFilter("all") },
                        label = { Text("All subjects") }
                    )
                }
                items(OfferingTheme.LANGUAGE_OPTIONS) { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { viewModel.selectLanguageFilter(key) },
                        label = { Text(label) }
                    )
                }
            }

            // ── Level filter chips ────────────────────────────────────
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = level == "all",
                        onClick = { viewModel.selectLevelFilter("all") },
                        label = { Text("Any level") }
                    )
                }
                items(OfferingTheme.LEVEL_OPTIONS.filter { it.first.isNotBlank() }) { (key, label) ->
                    FilterChip(
                        selected = level == key,
                        onClick = { viewModel.selectLevelFilter(key) },
                        label = { Text(label) }
                    )
                }
            }

            HorizontalDivider()

            // ── Offerings list ────────────────────────────────────────
            if (visibleOfferings.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateMessage(
                        title = if (query.isNotBlank()) "No matches" else "Nothing here yet",
                        subtitle = when {
                            query.isNotBlank() ->
                                "No offerings match \"$query\". Try a different search or clear it."
                            filter == "all" && level == "all" ->
                                "No open offerings right now. Check back soon!"
                            else ->
                                "No open offerings in this category. Try a different filter."
                        },
                        icon = {
                            Icon(
                                Icons.Default.Explore,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleOfferings, key = { it.id }) { offering ->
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
}
