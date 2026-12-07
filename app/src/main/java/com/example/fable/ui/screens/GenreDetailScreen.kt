package com.example.fable.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fable.domain.model.GenreCategory
import com.example.fable.domain.model.Story
import com.example.fable.ui.components.EmptyState
import com.example.fable.ui.components.StoryRow

private enum class GenreSubfilter(val label: String) {
    ALL("All"),
    POPULAR("Popular"),
    EDITORS_PICK("Editor's Pick"),
    QUICK_READS("Quick Reads")
}

@Composable
fun GenreDetailScreen(
    genre: GenreCategory,
    stories: List<Story>,
    isFollowed: Boolean,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit,
    onStorySelected: (Story) -> Unit,
    onToggleBookmark: (Story) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by rememberSaveable(genre.id) { mutableStateOf(GenreSubfilter.ALL) }

    val matchingStories = remember(stories, genre.name) {
        stories.filter { story ->
            story.genre.equals(genre.name, ignoreCase = true) ||
                story.genre.split(',', '/').any { part -> part.trim().equals(genre.name, ignoreCase = true) }
        }
    }

    val filteredStories = remember(matchingStories, selectedFilter) {
        when (selectedFilter) {
            GenreSubfilter.ALL -> matchingStories
            GenreSubfilter.POPULAR -> matchingStories.sortedWith(
                compareByDescending<Story> { it.rating ?: 0.0 }
                    .thenByDescending { it.savesCount.filter(Char::isDigit).toIntOrNull() ?: 0 }
            )
            GenreSubfilter.EDITORS_PICK -> matchingStories.filter {
                it.isTaleOfTheDay || it.isCuratorSpotlight || !it.badgeText.isNullOrBlank()
            }
            GenreSubfilter.QUICK_READS -> matchingStories.filter {
                it.readTimeMinutes in 1..10
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = genre.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold
                )
            }
            FilledTonalButton(
                onClick = onToggleFollow,
                shape = CircleShape,
                colors = if (isFollowed) {
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                } else {
                    ButtonDefaults.filledTonalButtonColors()
                }
            ) {
                Icon(
                    imageVector = if (isFollowed) Icons.Outlined.Check else Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(if (isFollowed) "Following" else "Follow")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1E293B), Color(0xFF3B59F6))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "GENRE COLLECTION",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = genre.name,
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (genre.description.isNotBlank()) {
                                Text(
                                    text = genre.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            Text(
                                text = "${matchingStories.size.coerceAtLeast(genre.storyCount)} stories",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GenreSubfilter.entries, key = GenreSubfilter::name) { filter ->
                        val active = selectedFilter == filter
                        Surface(
                            onClick = { selectedFilter = filter },
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (active) null else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = filter.label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (filteredStories.isEmpty()) {
                item {
                    EmptyState(
                        title = "No matching stories",
                        message = if (selectedFilter == GenreSubfilter.ALL) {
                            "No stories in ${genre.name} are cached yet. Pull to refresh from Library."
                        } else {
                            "Try switching to All to see every ${genre.name} story."
                        },
                        actionLabel = if (selectedFilter != GenreSubfilter.ALL) "Show all" else null,
                        onAction = if (selectedFilter != GenreSubfilter.ALL) {
                            { selectedFilter = GenreSubfilter.ALL }
                        } else {
                            null
                        }
                    )
                }
            } else {
                items(filteredStories, key = Story::id) { story ->
                    StoryRow(
                        story = story,
                        onClick = { onStorySelected(story) },
                        onToggleBookmark = { onToggleBookmark(story) }
                    )
                }
            }
        }
    }
}
