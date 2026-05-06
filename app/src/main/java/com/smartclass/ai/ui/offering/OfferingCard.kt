package com.smartclass.ai.ui.offering

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.smartclass.ai.data.model.Offering

/**
 * Shared card used by MyOfferingsScreen, DiscoverScreen, and OfferingDetail.
 *
 * Visual model is the "hybrid" the user picked:
 *   • If coverImageUrl set → image hero (TODO: wire up Coil in Phase 2.5)
 *   • Otherwise → gradient hero with the offering's emoji centered
 *
 * Also exposes: language flag, level chip, enrolled / capacity counter.
 */
@Composable
fun OfferingCard(
    offering: Offering,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    trailingBadge: @Composable (() -> Unit)? = null,
    isBookmarked: Boolean = false,
    onToggleBookmark: (() -> Unit)? = null
) {
    val (gradStart, gradEnd) = OfferingTheme.gradient(offering.colorTheme)

    Card(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            // ── Hero (image if coverImageUrl set, otherwise gradient + emoji) ─
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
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
                        tint = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.size(56.dp)
                    )
                }
                // Status pill, top-right
                if (offering.status != "open") {
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = offering.status.replaceFirstChar { it.uppercase() },
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                // Optional caller-supplied badge (e.g. application status)
                trailingBadge?.let { badge ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) { badge() }
                }
                // Bookmark toggle (top-right when status is "open" so it doesn't
                // overlap the status pill)
                onToggleBookmark?.let { handler ->
                    if (offering.status == "open") {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.25f),
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = handler,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) Icons.Default.Bookmark
                                                       else Icons.Outlined.BookmarkBorder,
                                        contentDescription = if (isBookmarked) "Remove from saved"
                                                              else "Save"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Body ─────────────────────────────────────────────────
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = offering.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = offering.teacherName.ifBlank { "Teacher" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (offering.description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = offering.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LanguageChip(language = offering.language)
                    if (offering.level.isNotBlank()) LevelChip(level = offering.level)
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Default.Group,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${offering.enrolledCount}/${offering.capacity}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageChip(language: String) {
    val label = OfferingTheme.LANGUAGE_OPTIONS.firstOrNull { it.first == language }?.second ?: language
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun LevelChip(level: String) {
    val label = OfferingTheme.LEVEL_OPTIONS.firstOrNull { it.first == level }?.second ?: level
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
