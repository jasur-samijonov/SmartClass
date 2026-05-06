package com.smartclass.ai.ui.leaderboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartclass.ai.data.model.LeaderboardEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    onNavigateBack: () -> Unit,
    viewModel: LeaderboardViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Leaderboards", fontWeight = FontWeight.Bold)
                        Text(
                            "Based on graded assignment scores",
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
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Category tabs (Overall + per-classroom)
                if (viewModel.categoryLabels.size > 1) {
                    ScrollableTabRow(
                        selectedTabIndex = uiState.selectedCategory,
                        edgePadding = 16.dp
                    ) {
                        viewModel.categoryLabels.forEachIndexed { index, label ->
                            Tab(
                                selected = uiState.selectedCategory == index,
                                onClick = { viewModel.selectCategory(index) },
                                text = { Text(label, maxLines = 1) },
                                icon = {
                                    Icon(
                                        if (index == 0) Icons.Default.EmojiEvents
                                        else Icons.Default.School,
                                        contentDescription = null
                                    )
                                }
                            )
                        }
                    }
                }

                val currentCategory = viewModel.categories.getOrElse(uiState.selectedCategory) { "overall" }
                val entries = uiState.entries[currentCategory] ?: emptyList()

                if (entries.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No graded assignments yet",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Scores will appear here once teachers grade submissions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top 3 podium
                        if (entries.size >= 3) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        // 2nd place
                                        PodiumItem(entries[1], 2)
                                        // 1st place
                                        PodiumItem(entries[0], 1)
                                        // 3rd place
                                        PodiumItem(entries[2], 3)
                                    }
                                }
                            }
                        }

                        // Full list
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Full Rankings",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        itemsIndexed(entries) { index, entry ->
                            LeaderboardRow(entry, index + 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PodiumItem(entry: LeaderboardEntry, position: Int) {
    val height = when (position) {
        1 -> 100.dp
        2 -> 80.dp
        else -> 60.dp
    }
    val medal = when (position) {
        1 -> "\uD83E\uDD47"
        2 -> "\uD83E\uDD48"
        else -> "\uD83E\uDD49"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(90.dp)
    ) {
        Text(medal, style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            entry.userName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            "${entry.score.toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
            color = MaterialTheme.colorScheme.primary.copy(
                alpha = when (position) {
                    1 -> 1f
                    2 -> 0.7f
                    else -> 0.5f
                }
            )
        ) {}
    }
}

@Composable
fun LeaderboardRow(entry: LeaderboardEntry, position: Int) {
    val trendIcon = when (entry.trend) {
        "up" -> Icons.Default.TrendingUp
        "down" -> Icons.Default.TrendingDown
        else -> Icons.Default.TrendingFlat
    }
    val trendColor = when (entry.trend) {
        "up" -> MaterialTheme.colorScheme.primary
        "down" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Position
            Surface(
                shape = CircleShape,
                color = if (position <= 3) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "$position",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (position <= 3) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Name
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    entry.userName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Score
            Text(
                "${entry.score.toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Trend
            Icon(
                trendIcon,
                contentDescription = when (entry.trend) {
                    "up" -> "Improving"
                    "down" -> "Declining"
                    else -> "Stable"
                },
                tint = trendColor,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
