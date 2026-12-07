package com.example.fable.ui.screens.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.fable.domain.model.Chapter
import com.example.fable.domain.model.ContentFormat
import com.example.fable.domain.model.ReaderPreferences
import com.example.fable.domain.model.Story
import com.example.fable.domain.model.StoryAnnotation
import com.example.fable.domain.reading.ReaderPassageMatcher
import com.example.fable.domain.reading.ReaderProgressMapper
import com.example.fable.ui.theme.ReaderPalette
import com.example.fable.ui.theme.scaledFontSize
import com.example.fable.ui.theme.scaledLineHeight
import com.example.fable.ui.theme.toFontFamily
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(FlowPreview::class)
@Composable
fun ContinuousChapterList(
    story: Story,
    chapters: List<Chapter>,
    selectedChapterNumber: Int,
    chapterTotal: Int,
    readerPreferences: ReaderPreferences,
    palette: ReaderPalette,
    onSaveProgress: (Int, Int) -> Unit,
    onEnsureChapterLoaded: (Int) -> Unit,
    onActiveChapterChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    highlightedChapterNumber: Int? = null,
    highlightedCharRange: IntRange? = null,
    annotations: List<StoryAnnotation> = emptyList(),
    onToggleChrome: () -> Unit = {},
    onParagraphLongPress: (chapterNumber: Int, paragraphIndex: Int, paragraphText: String) -> Unit = { _, _, _ -> }
) {
    val orderedChapters = remember(chapters) { chapters.sortedBy(Chapter::chapterNumber) }
    val latestChapters = rememberUpdatedState(orderedChapters)
    val latestOnSaveProgress = rememberUpdatedState(onSaveProgress)
    val latestOnEnsureChapterLoaded = rememberUpdatedState(onEnsureChapterLoaded)
    val latestOnActiveChapterChanged = rememberUpdatedState(onActiveChapterChanged)
    val latestOnToggleChrome = rememberUpdatedState(onToggleChrome)
    val latestOnParagraphLongPress = rememberUpdatedState(onParagraphLongPress)
    val initialChapterProgress = remember(story.id, selectedChapterNumber, chapterTotal) {
        if (story.lastReadChapterNumber != null && story.lastReadChapterNumber != selectedChapterNumber) {
            0
        } else {
            ReaderProgressMapper.chapterProgressPercent(
                overallProgressPercent = story.progressPercent,
                chapterNumber = selectedChapterNumber,
                totalChapters = chapterTotal
            )
        }
    }

    LaunchedEffect(listState, story.id, selectedChapterNumber, chapterTotal, orderedChapters.size) {
        val targetIndex = snapshotFlow {
            val currentChapters = latestChapters.value
            if (currentChapters.isEmpty() && story.content.isBlank()) {
                -1
            } else {
                currentChapters.indexOfFirst { it.chapterNumber == selectedChapterNumber }
                    .takeIf { it >= 0 }
                    ?: 0
            }
        }.first { it >= 0 }

        listState.scrollToItem(targetIndex)
        if (initialChapterProgress == 0) return@LaunchedEffect

        val targetReady = snapshotFlow {
            val target = latestChapters.value.getOrNull(targetIndex)
            target?.content?.isNotBlank() == true || target?.pageUrls?.isNotEmpty() == true ||
                ((target == null || target.chapterNumber == 1) && story.content.isNotBlank())
        }.first { it }
        if (!targetReady) return@LaunchedEffect

        val targetItem = snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
        }.first { it?.size?.let { size -> size > 0 } == true } ?: return@LaunchedEffect
        val layoutInfo = listState.layoutInfo
        val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(0)
        val scrollRange = (targetItem.size - viewportHeight).coerceAtLeast(0)
        val offset = ReaderProgressMapper.scrollOffsetForProgress(initialChapterProgress, scrollRange)
        if (offset > 0) listState.scrollToItem(targetIndex, offset)
    }

    LaunchedEffect(listState, story.id, selectedChapterNumber, orderedChapters.size, chapterTotal) {
        val positions = snapshotFlow {
            currentChapterPosition(listState, latestChapters.value, selectedChapterNumber)
        }
            .filterNotNull()
            .distinctUntilChanged()
        launch {
            positions
                .map { it.chapterNumber }
                .distinctUntilChanged()
                .collect { latestOnActiveChapterChanged.value(it) }
        }
        launch {
            positions
                .drop(1)
                .debounce(PROGRESS_SAVE_DEBOUNCE_MS)
                .collect { position ->
                    val progress = ReaderProgressMapper.overallProgressPercent(
                        chapterProgressPercent = position.progressPercent,
                        chapterNumber = position.chapterNumber,
                        totalChapters = chapterTotal
                    )
                    latestOnSaveProgress.value(progress, position.chapterNumber)
                }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize()
    ) {
        if (orderedChapters.isEmpty()) {
            item(key = "story-content") {
                val hasContent = story.content.isNotBlank()
                LaunchedEffect(story.id, selectedChapterNumber, hasContent) {
                    if (!hasContent) latestOnEnsureChapterLoaded.value(selectedChapterNumber)
                }
                ChapterContent(
                    story = story,
                    chapter = null,
                    chapterNumber = selectedChapterNumber,
                    content = story.content,
                    readerPreferences = readerPreferences,
                    palette = palette,
                    highlightedCharRange = if (highlightedChapterNumber == selectedChapterNumber) highlightedCharRange else null,
                    chapterAnnotations = annotations.filter { it.chapterNumber == selectedChapterNumber },
                    onToggleChrome = { latestOnToggleChrome.value() },
                    onParagraphLongPress = { paraIndex, paraText ->
                        latestOnParagraphLongPress.value(selectedChapterNumber, paraIndex, paraText)
                    }
                )
            }
        }
        itemsIndexed(orderedChapters, key = { _, chapter -> chapter.id }) { _, chapter ->
            val content = chapter.content.takeIf(String::isNotBlank)
                ?: story.content.takeIf { chapter.chapterNumber == 1 && it.isNotBlank() }
                ?: ""
            val hasContent = content.isNotBlank() || chapter.pageUrls.isNotEmpty()
            LaunchedEffect(chapter.id, hasContent) {
                if (!hasContent) latestOnEnsureChapterLoaded.value(chapter.chapterNumber)
            }
            ChapterContent(
                story = story,
                chapter = chapter,
                chapterNumber = chapter.chapterNumber,
                content = content,
                readerPreferences = readerPreferences,
                palette = palette,
                highlightedCharRange = if (highlightedChapterNumber == chapter.chapterNumber) highlightedCharRange else null,
                chapterAnnotations = annotations.filter { it.chapterNumber == chapter.chapterNumber },
                onToggleChrome = { latestOnToggleChrome.value() },
                onParagraphLongPress = { paraIndex, paraText ->
                    latestOnParagraphLongPress.value(chapter.chapterNumber, paraIndex, paraText)
                }
            )
        }
    }
}

@Composable
private fun ChapterContent(
    story: Story,
    chapter: Chapter?,
    chapterNumber: Int,
    content: String,
    readerPreferences: ReaderPreferences,
    palette: ReaderPalette,
    highlightedCharRange: IntRange?,
    chapterAnnotations: List<StoryAnnotation>,
    onToggleChrome: () -> Unit,
    onParagraphLongPress: (paragraphIndex: Int, paragraphText: String) -> Unit
) {
    val fontFamily = readerPreferences.font.toFontFamily()
    val normalizedContent = remember(content) { content.replace("\r\n", "\n").replace('\r', '\n') }
    val paragraphEntries = remember(normalizedContent) {
        buildParagraphEntries(normalizedContent)
    }
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            chapter?.title ?: story.chapter.ifBlank { "Chapter $chapterNumber" },
            fontFamily = fontFamily,
            fontSize = readerPreferences.scaledFontSize(28f).sp,
            lineHeight = readerPreferences.scaledLineHeight(34f, 28f).sp,
            color = palette.foreground
        )
        if (story.contentFormat == ContentFormat.MANGA && chapter?.pageUrls?.isNotEmpty() == true) {
            chapter.pageUrls.forEachIndexed { index, pageUrl ->
                AsyncImage(
                    model = pageUrl,
                    contentDescription = "Page ${index + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(460.dp)
                        .clip(MaterialTheme.shapes.small)
                )
            }
        } else if (paragraphEntries.isNotEmpty()) {
            paragraphEntries.forEachIndexed { paraIndex, entry ->
                val matchingAnnotation = chapterAnnotations.firstOrNull { it.paragraphIndex == paraIndex }
                val localSpokenRange = if (highlightedCharRange != null) {
                    val overlapStart = max(highlightedCharRange.first, entry.contentRange.first)
                    val overlapEnd = min(highlightedCharRange.last, entry.contentRange.last)
                    if (overlapStart <= overlapEnd) {
                        (overlapStart - entry.contentRange.first)..(overlapEnd - entry.contentRange.first)
                    } else {
                        null
                    }
                } else {
                    null
                }
                val displayBody = remember(entry.text, localSpokenRange, highlightColor) {
                    highlightSpokenText(entry.text, localSpokenRange, highlightColor)
                }
                val paragraphBg = matchingAnnotation?.let {
                    Color(it.color.argb).copy(alpha = 0.14f)
                } ?: Color.Transparent
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(paragraphBg)
                        .pointerInput(chapterNumber, paraIndex, entry.text) {
                            detectTapGestures(
                                onTap = { onToggleChrome() },
                                onLongPress = { onParagraphLongPress(paraIndex, entry.text) }
                            )
                        }
                        .padding(
                            horizontal = if (matchingAnnotation != null) 8.dp else 0.dp,
                            vertical = if (matchingAnnotation != null) 4.dp else 0.dp
                        )
                ) {
                    Text(
                        text = displayBody,
                        fontFamily = fontFamily,
                        fontSize = readerPreferences.scaledFontSize(18f).sp,
                        lineHeight = readerPreferences.scaledLineHeight(31f, 18f).sp,
                        color = palette.foreground
                    )
                }
            }
        } else {
            Text(
                "This chapter is not available offline yet.",
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground.copy(alpha = 0.84f),
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

private data class ParagraphEntry(
    val text: String,
    val contentRange: IntRange
)

private fun buildParagraphEntries(normalizedContent: String): List<ParagraphEntry> {
    val paragraphs = ReaderPassageMatcher.paragraphs(normalizedContent)
    if (paragraphs.isEmpty()) return emptyList()
    var cursor = 0
    return paragraphs.map { para ->
        val idx = normalizedContent.indexOf(para, cursor).takeIf { it >= 0 } ?: cursor
        val range = idx until (idx + para.length)
        cursor = (idx + para.length).coerceAtMost(normalizedContent.length)
        ParagraphEntry(para, range)
    }
}

internal fun highlightSpokenText(
    text: String,
    range: IntRange?,
    highlightColor: Color
): AnnotatedString = buildAnnotatedString {
    append(text)
    if (range == null || text.isEmpty()) return@buildAnnotatedString
    val start = range.first.coerceIn(0, text.length)
    val endExclusive = (range.last + 1).coerceIn(start, text.length)
    if (endExclusive > start) {
        addStyle(
            style = SpanStyle(background = highlightColor),
            start = start,
            end = endExclusive
        )
    }
}

private data class ChapterViewportPosition(
    val chapterNumber: Int,
    val progressPercent: Int
)

private fun currentChapterPosition(
    listState: LazyListState,
    chapters: List<Chapter>,
    fallbackChapterNumber: Int
): ChapterViewportPosition? {
    val layoutInfo = listState.layoutInfo
    val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull() ?: return null
    val chapterNumber = chapters.getOrNull(firstVisible.index)?.chapterNumber
        ?: fallbackChapterNumber.takeIf { chapters.isEmpty() }
        ?: return null
    val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
    val scrollRange = (firstVisible.size - viewportHeight).coerceAtLeast(1)
    val scrolledOffset = (layoutInfo.viewportStartOffset - firstVisible.offset).coerceIn(0, scrollRange)
    val rawProgress = (scrolledOffset * 100f / scrollRange).roundToInt().coerceIn(0, 100)
    return ChapterViewportPosition(chapterNumber, rawProgress / 5 * 5)
}

private const val PROGRESS_SAVE_DEBOUNCE_MS = 900L
