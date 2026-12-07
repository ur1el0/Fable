package com.example.fable.ui.screens.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fable.data.media.QuoteCardRenderer
import com.example.fable.domain.model.HighlightColor
import com.example.fable.domain.model.StoryAnnotation
import com.example.fable.domain.reading.ReaderPassageMatcher
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationEditorSheet(
    selectedText: String,
    chapterNumber: Int,
    initialNote: String,
    initialColor: HighlightColor,
    isEditing: Boolean,
    onSave: (note: String, color: HighlightColor) -> Unit,
    onDelete: () -> Unit,
    onOpenQuoteCard: (note: String, color: HighlightColor) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var note by rememberSaveable(selectedText, initialNote) { mutableStateOf(initialNote) }
    var color by rememberSaveable(selectedText, initialColor) { mutableStateOf(initialColor) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (isEditing) "Edit highlight" else "Highlight passage",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(color.argb).copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color(color.argb).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "CHAPTER $chapterNumber",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(color.argb),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "“${selectedText.trim()}”",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HighlightColor.entries.forEach { entry ->
                    val isSelected = color == entry
                    IconButton(
                        onClick = { color = entry },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(32.dp),
                            shape = CircleShape,
                            color = Color(entry.argb),
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent
                            )
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = entry.displayName,
                                    tint = Color.White,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(500) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Marginalia note (optional)") },
                minLines = 3,
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenQuoteCard(note, color) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.FormatQuote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Quote Card")
                }
                Button(
                    onClick = {
                        onSave(note, color)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isEditing) "Update" else "Save")
                }
            }

            if (isEditing) {
                TextButton(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(4.dp))
                    Text("Delete highlight", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationsListSheet(
    storyTitle: String,
    storyAuthor: String,
    annotations: List<StoryAnnotation>,
    onJumpToAnnotation: (StoryAnnotation) -> Unit,
    onEditAnnotation: (StoryAnnotation) -> Unit,
    onQuoteAnnotation: (StoryAnnotation) -> Unit,
    onDeleteAnnotation: (StoryAnnotation) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Highlights & Notes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (annotations.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            val markdown = ReaderPassageMatcher.exportAnnotationsAsMarkdown(
                                storyTitle = storyTitle,
                                storyAuthor = storyAuthor,
                                annotations = annotations
                            )
                            QuoteCardRenderer.shareMarkdownText(context, storyTitle, markdown)
                        }
                    ) {
                        Icon(Icons.Outlined.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export")
                    }
                }
            }

            if (annotations.isEmpty()) {
                Text(
                    "Long-press any paragraph while reading to highlight a passage, add marginalia, or create a quote card.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(annotations, key = StoryAnnotation::id) { annotation ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, Color(annotation.color.argb).copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onJumpToAnnotation(annotation)
                                    onDismiss()
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(Color(annotation.color.argb), CircleShape)
                                        )
                                        Text(
                                            "Chapter ${annotation.chapterNumber}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row {
                                        TextButton(onClick = { onQuoteAnnotation(annotation) }) {
                                            Text("Quote")
                                        }
                                        TextButton(onClick = { onEditAnnotation(annotation) }) {
                                            Text("Edit")
                                        }
                                        TextButton(onClick = { onDeleteAnnotation(annotation) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                Text(
                                    "“${annotation.selectedText}”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = FontFamily.Serif,
                                    fontStyle = FontStyle.Italic,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (annotation.note.isNotBlank()) {
                                    Text(
                                        "Note: ${annotation.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuoteCardShareSheet(
    quoteText: String,
    storyTitle: String,
    storyAuthor: String,
    chapterNumber: Int?,
    note: String?,
    color: HighlightColor,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Quote Card", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = onDismiss) { Text("Done") }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFFCF9F4),
                border = BorderStroke(1.5.dp, Color(color.argb).copy(alpha = 0.45f)),
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "FABLE READS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(color.argb)
                        )
                        if (chapterNumber != null) {
                            Text(
                                "CHAPTER $chapterNumber",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF736B67)
                            )
                        }
                    }
                    Text(
                        "“${quoteText.trim()}”",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        color = Color(0xFF242120)
                    )
                    if (!note.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(color.argb).copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                note.trim(),
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                color = Color(0xFF574E4A)
                            )
                        }
                    }
                    HorizontalDivider(color = Color(0xFFE3DCD5))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                storyTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF242120)
                            )
                            Text(
                                "— $storyAuthor",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF736B67)
                            )
                        }
                        Text(
                            "fable",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = Color(color.argb)
                        )
                    }
                }
            }

            if (statusMessage != null) {
                Text(
                    statusMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Button(
                onClick = {
                    scope.launch {
                        isBusy = true
                        statusMessage = null
                        val renderResult = QuoteCardRenderer.renderQuoteCardPng(
                            context = context,
                            quoteText = quoteText,
                            storyTitle = storyTitle,
                            storyAuthor = storyAuthor,
                            chapterNumber = chapterNumber,
                            note = note,
                            color = color
                        )
                        isBusy = false
                        renderResult.fold(
                            onSuccess = { file -> QuoteCardRenderer.shareQuoteCardFile(context, file, storyTitle) },
                            onFailure = { error -> statusMessage = error.message ?: "Unable to render quote card." }
                        )
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Share Quote Card")
            }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        isBusy = true
                        statusMessage = null
                        val renderResult = QuoteCardRenderer.renderQuoteCardPng(
                            context = context,
                            quoteText = quoteText,
                            storyTitle = storyTitle,
                            storyAuthor = storyAuthor,
                            chapterNumber = chapterNumber,
                            note = note,
                            color = color
                        )
                        val saveResult = renderResult.fold(
                            onSuccess = { file ->
                                QuoteCardRenderer.saveQuoteCardToGallery(
                                    context = context,
                                    pngFile = file,
                                    displayName = "Fable_Quote_${System.currentTimeMillis()}"
                                )
                            },
                            onFailure = { Result.failure(it) }
                        )
                        isBusy = false
                        statusMessage = saveResult.fold(
                            onSuccess = { "Saved to Pictures/Fable." },
                            onFailure = { it.message ?: "Could not save quote card." }
                        )
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save to Photos")
            }
        }
    }
}
