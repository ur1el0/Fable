package com.example.fable.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.fable.domain.model.Chapter
import com.example.fable.domain.model.NarratorState
import com.example.fable.domain.model.Story
import com.example.fable.ui.theme.ReaderPalette
import java.util.Locale

@Composable
fun ReaderControlsOverlay(
    visible: Boolean,
    story: Story,
    chapter: Chapter?,
    chapterNumber: Int,
    errorMessage: String?,
    palette: ReaderPalette,
    canGoToPreviousChapter: Boolean,
    hasNextChapter: Boolean,
    onBack: () -> Unit,
    onDisplayOptions: () -> Unit,
    onPreviousChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    estimatedMinutesRemaining: Int? = null,
    showAudioControls: Boolean = false,
    narratorState: NarratorState = NarratorState(),
    onToggleNarration: () -> Unit = {},
    onCycleNarrationRate: () -> Unit = {},
    onStopNarration: () -> Unit = {},
    showSearchAndAnnotations: Boolean = false,
    annotationCount: Int = 0,
    onOpenSearch: () -> Unit = {},
    onOpenAnnotations: () -> Unit = {}
) {
    val showMiniNarratorBar = showAudioControls && (
        narratorState.isPlaying ||
            narratorState.isPaused ||
            narratorState.isInitializing ||
            narratorState.errorMessage != null
        )

    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxSize(),
        enter = fadeIn(tween(durationMillis = 180)) + slideInVertically(tween(180)) { -it / 16 },
        exit = fadeOut(tween(durationMillis = 140)) + slideOutVertically(tween(140)) { -it / 16 }
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(palette.background.copy(alpha = 0.94f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = palette.foreground.copy(alpha = 0.08f)
                    ) {
                        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back to story",
                                tint = palette.foreground
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            story.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.foreground,
                            maxLines = 1
                        )
                        val subtitle = buildString {
                            append(chapter?.title ?: "Chapter $chapterNumber")
                            if (estimatedMinutesRemaining != null && estimatedMinutesRemaining > 0) {
                                append(" • ~")
                                append(estimatedMinutesRemaining)
                                append("m left")
                            }
                        }
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.foreground.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                    }
                    Text(
                        "${story.progressPercent}%",
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.foreground
                    )
                    if (showSearchAndAnnotations) {
                        Surface(
                            onClick = onOpenSearch,
                            shape = CircleShape,
                            color = palette.foreground.copy(alpha = 0.08f)
                        ) {
                            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Search, contentDescription = "Search in story", tint = palette.foreground)
                            }
                        }
                        Surface(
                            onClick = onOpenAnnotations,
                            shape = CircleShape,
                            color = if (annotationCount > 0) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                palette.foreground.copy(alpha = 0.08f)
                            }
                        ) {
                            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Outlined.EditNote,
                                    contentDescription = "Highlights and notes",
                                    tint = if (annotationCount > 0) MaterialTheme.colorScheme.primary else palette.foreground
                                )
                            }
                        }
                    }
                    if (showAudioControls) {
                        Surface(
                            onClick = onToggleNarration,
                            shape = CircleShape,
                            color = if (narratorState.isPlaying || narratorState.isPaused) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            } else {
                                palette.foreground.copy(alpha = 0.08f)
                            }
                        ) {
                            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (narratorState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.Headphones,
                                    contentDescription = if (narratorState.isPlaying) "Pause narration" else "Listen to chapter",
                                    tint = if (narratorState.isPlaying || narratorState.isPaused) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        palette.foreground
                                    }
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onDisplayOptions,
                        shape = CircleShape,
                        color = palette.foreground.copy(alpha = 0.08f)
                    ) {
                        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Display options", tint = palette.foreground)
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { story.progressPercent.coerceIn(0, 100) / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = palette.foreground.copy(alpha = 0.12f)
                )
                if (errorMessage != null) {
                    Text(
                        errorMessage,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showMiniNarratorBar) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.background.copy(alpha = 0.96f),
                        border = BorderStroke(0.8.dp, palette.foreground.copy(alpha = 0.14f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = onToggleNarration,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                    if (narratorState.isInitializing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (narratorState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                            contentDescription = if (narratorState.isPlaying) "Pause audio" else "Play audio",
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        narratorState.errorMessage != null -> narratorState.errorMessage
                                        narratorState.isInitializing -> "Starting narrator..."
                                        narratorState.isPlaying -> "Narrating chapter $chapterNumber"
                                        else -> "Narration paused"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (narratorState.errorMessage != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        palette.foreground
                                    },
                                    maxLines = 1
                                )
                            }
                            Surface(
                                onClick = onCycleNarrationRate,
                                shape = RoundedCornerShape(10.dp),
                                color = palette.foreground.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = formatRateLabel(narratorState.playbackRate),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.foreground,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                onClick = onStopNarration,
                                shape = CircleShape,
                                color = palette.foreground.copy(alpha = 0.08f)
                            ) {
                                Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Stop narration",
                                        tint = palette.foreground
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = palette.background.copy(alpha = 0.94f),
                    border = BorderStroke(0.8.dp, palette.foreground.copy(alpha = 0.14f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPreviousChapter,
                            enabled = canGoToPreviousChapter,
                            shape = CircleShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.foreground),
                            border = BorderStroke(1.dp, palette.foreground.copy(alpha = 0.30f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Previous")
                        }
                        Button(
                            onClick = if (hasNextChapter) onNextChapter else onFinish,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (hasNextChapter) "Next chapter" else "Finish")
                        }
                    }
                }
            }
        }
    }
}

private fun formatRateLabel(rate: Float): String {
    val text = String.format(Locale.US, "%.2f", rate).trimEnd('0').trimEnd('.')
    return "${text}x"
}
