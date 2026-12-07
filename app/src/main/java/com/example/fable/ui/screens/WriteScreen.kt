package com.example.fable.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fable.domain.model.Story
import com.example.fable.domain.model.WriterDraft

private val DEFAULT_GENRE_SUGGESTIONS = listOf(
    "Fantasy",
    "Sci-Fi",
    "Mystery",
    "Romance",
    "Literary",
    "Horror"
)

@Composable
fun WriteScreen(
    modifier: Modifier = Modifier,
    isSignedIn: Boolean = true,
    isPublishing: Boolean = false,
    publishErrorMessage: String? = null,
    initialDraft: WriterDraft = WriterDraft(),
    availableGenres: List<String> = emptyList(),
    lastPublishedStory: Story? = null,
    onDraftChanged: (WriterDraft) -> Unit = {},
    onClearDraft: () -> Unit = {},
    onDismissPublishedStory: () -> Unit = {},
    onReadPublishedStory: (Story) -> Unit = {},
    onSignIn: () -> Unit = {},
    onPublish: (title: String, genre: String, chapter: String, synopsis: String, content: String) -> Unit = { _, _, _, _, _ -> }
) {
    var title by rememberSaveable { mutableStateOf(initialDraft.title) }
    var genre by rememberSaveable { mutableStateOf(initialDraft.genre) }
    var chapter by rememberSaveable { mutableStateOf(initialDraft.chapter) }
    var synopsis by rememberSaveable { mutableStateOf(initialDraft.synopsis) }
    var content by rememberSaveable { mutableStateOf(initialDraft.content) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }

    val genreSuggestions = remember(availableGenres) {
        (availableGenres.filter(String::isNotBlank) + DEFAULT_GENRE_SUGGESTIONS)
            .distinctBy { it.lowercase() }
            .take(10)
    }

    LaunchedEffect(title, genre, chapter, synopsis, content) {
        onDraftChanged(
            WriterDraft(
                title = title,
                genre = genre,
                chapter = chapter,
                synopsis = synopsis,
                content = content
            )
        )
    }

    LaunchedEffect(lastPublishedStory?.id) {
        if (lastPublishedStory != null) {
            title = ""
            genre = ""
            chapter = ""
            synopsis = ""
            content = ""
            onClearDraft()
        }
    }

    val hasDraftContent = title.isNotBlank() ||
        genre.isNotBlank() ||
        chapter.isNotBlank() ||
        synopsis.isNotBlank() ||
        content.isNotBlank()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "CREATE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Write", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (hasDraftContent) {
                        TextButton(
                            onClick = { showClearConfirm = true },
                            enabled = !isPublishing
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            "WRITER'S STUDIO",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Card 1: IDENTITY
        item {
            StudioCard(sectionTitle = "IDENTITY") {
                OutlinedTextField(
                    title,
                    { title = it.take(120) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Story title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    genre,
                    { genre = it.take(50) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Genre") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(genreSuggestions, key = { it }) { suggestion ->
                        val active = genre.equals(suggestion, ignoreCase = true)
                        Surface(
                            onClick = { genre = suggestion },
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = suggestion,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    chapter,
                    { chapter = it.take(120) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Chapter title (optional)") },
                    placeholder = { Text("Chapter 1") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Card 2: SYNOPSIS
        item {
            StudioCard(sectionTitle = "SYNOPSIS") {
                OutlinedTextField(
                    synopsis,
                    { synopsis = it.take(2_000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Synopsis") },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        Text("${synopsis.length} / 2,000", textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                    }
                )
            }
        }

        // Card 3: MANUSCRIPT
        item {
            StudioCard(sectionTitle = "MANUSCRIPT") {
                val words = content.trim().split(Regex("\\s+")).count { word -> word.isNotEmpty() }
                OutlinedTextField(
                    content,
                    { content = it.take(50_000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Opening chapter") },
                    minLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    supportingText = {
                        Text("$words words", textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                    }
                )
            }
        }

        if (!isSignedIn) {
            item {
                Text("Sign in to publish a story.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (publishErrorMessage != null) {
            item {
                Text(publishErrorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Button(
                onClick = {
                    if (isSignedIn) {
                        onPublish(
                            title.trim(),
                            genre.trim(),
                            chapter.trim(),
                            synopsis.trim(),
                            content.trim()
                        )
                    } else {
                        onSignIn()
                    }
                },
                enabled = !isPublishing && (!isSignedIn || title.isNotBlank() && genre.isNotBlank() && synopsis.isNotBlank() && content.isNotBlank()),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        isPublishing -> "Publishing..."
                        isSignedIn -> "Publish story"
                        else -> "Sign in to publish"
                    },
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear draft?") },
            text = { Text("Your unsaved story title, genre, synopsis, and manuscript will be erased.") },
            confirmButton = {
                Button(
                    onClick = {
                        title = ""
                        genre = ""
                        chapter = ""
                        synopsis = ""
                        content = ""
                        onClearDraft()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (lastPublishedStory != null) {
        AlertDialog(
            onDismissRequest = onDismissPublishedStory,
            title = { Text("Story Published") },
            text = {
                Text("\"${lastPublishedStory.title}\" is now live in ${lastPublishedStory.genre}.")
            },
            confirmButton = {
                Button(onClick = { onReadPublishedStory(lastPublishedStory) }) {
                    Text("Read now")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissPublishedStory) {
                    Text("Done")
                }
            }
        )
    }
}

@Composable
private fun StudioCard(
    sectionTitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                sectionTitle,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}
