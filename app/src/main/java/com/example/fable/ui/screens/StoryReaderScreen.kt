package com.example.fable.ui.screens

import android.app.Activity
import android.os.SystemClock
import android.view.WindowManager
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fable.domain.audio.AudioNarrator
import com.example.fable.domain.model.Chapter
import com.example.fable.domain.model.ContentFormat
import com.example.fable.domain.model.NarratorRate
import com.example.fable.domain.model.NarratorState
import com.example.fable.domain.model.ReaderLayout
import com.example.fable.domain.model.ReaderPreferences
import com.example.fable.domain.model.Story
import com.example.fable.domain.reading.PacingEngine
import com.example.fable.domain.reading.ReaderPagePacker
import com.example.fable.domain.reading.ReaderProgressMapper
import com.example.fable.ui.screens.components.ContinuousChapterList
import com.example.fable.ui.screens.components.VoiceSelectionSheet
import com.example.fable.ui.screens.components.highlightSpokenText
import com.example.fable.ui.theme.readerPalette
import com.example.fable.ui.theme.scaledFontSize
import com.example.fable.ui.theme.scaledLineHeight
import com.example.fable.ui.theme.toFontFamily
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun StoryReaderScreen(
    story: Story,
    chapters: List<Chapter>,
    chapterNumber: Int,
    errorMessage: String?,
    readerPreferences: ReaderPreferences,
    onBack: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onSaveProgress: (Int, Int) -> Unit,
    onReadingSessionEnded: (String, Int, Boolean) -> Unit,
    onReaderPreferencesChanged: (ReaderPreferences) -> Unit,
    onResetReaderPreferences: () -> Unit,
    modifier: Modifier = Modifier,
    onEnsureChapterLoaded: (Int) -> Unit = {},
    audioNarrator: AudioNarrator? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestStory by rememberUpdatedState(story)
    val latestOnReadingSessionEnded by rememberUpdatedState(onReadingSessionEnded)
    var sessionStartedAt by remember(story.id) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var isSessionActive by remember(story.id) { mutableStateOf(true) }
    var isChromeVisible by rememberSaveable(story.id) { mutableStateOf(true) }
    var isDisplayOptionsOpen by rememberSaveable { mutableStateOf(false) }
    var isVoiceSheetOpen by rememberSaveable { mutableStateOf(false) }
    var customBrightness by remember(story.id) { mutableStateOf<Float?>(null) }
    var visibleChapterNumber by remember(story.id) { mutableIntStateOf(chapterNumber) }
    val continuousListState = rememberLazyListState()
    val pacingEngine = remember(story.id) {
        PacingEngine().apply { startSession(SystemClock.elapsedRealtime()) }
    }

    val narratorState by if (audioNarrator != null) {
        audioNarrator.state.collectAsStateWithLifecycle()
    } else {
        remember { mutableStateOf(NarratorState()) }
    }

    LaunchedEffect(story.id, chapterNumber, readerPreferences.layout) {
        if (readerPreferences.layout == ReaderLayout.SCROLL) visibleChapterNumber = chapterNumber
    }
    val requestedChapter = chapters.firstOrNull { it.chapterNumber == chapterNumber }
    val activeChapterNumber = if (readerPreferences.layout == ReaderLayout.SCROLL) {
        visibleChapterNumber
    } else {
        chapterNumber
    }
    val activeChapterIndex = chapters.indexOfFirst { it.chapterNumber == activeChapterNumber }
    val activeChapter = chapters.getOrNull(activeChapterIndex)
    val chapterTotal = maxOf(story.totalChapters, chapters.size, 1)
    val content = requestedChapter?.content?.takeIf(String::isNotBlank)
        ?: story.content.takeIf { requestedChapter == null || chapterNumber == 1 }.orEmpty()
    val activeChapterContent = (activeChapter?.content?.takeIf(String::isNotBlank)
        ?: story.content.takeIf { activeChapter == null || activeChapterNumber == 1 }.orEmpty())
        .replace("\r\n", "\n")
        .replace('\r', '\n')
    val palette = readerPalette(readerPreferences.theme)
    val showAudioControls = audioNarrator != null && story.contentFormat != ContentFormat.MANGA

    val activeRemainingWords = remember(activeChapterContent, story.progressPercent, story.contentFormat) {
        if (story.contentFormat == ContentFormat.MANGA || activeChapterContent.isBlank()) {
            0
        } else {
            val totalWords = PacingEngine.countWords(activeChapterContent)
            val remainingFraction = ((100 - story.progressPercent.coerceIn(0, 100)) / 100.0).coerceIn(0.1, 1.0)
            max(1, (totalWords * remainingFraction).roundToInt())
        }
    }
    val estimatedMinutesRemaining = remember(activeRemainingWords, narratorState.isPlaying, activeChapterNumber) {
        if (activeRemainingWords <= 0) null else pacingEngine.estimatedMinutesRemaining(activeRemainingWords)
    }

    DisposableEffect(Unit) {
        onDispose {
            val window = (context as? Activity)?.window
            if (window != null) {
                val attrs = window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attrs
            }
        }
    }

    DisposableEffect(story.id, audioNarrator) {
        onDispose {
            audioNarrator?.stop()
        }
    }

    DisposableEffect(lifecycleOwner, story.id) {
        fun endActiveSegment() {
            val elapsedSeconds = ((SystemClock.elapsedRealtime() - sessionStartedAt) / 1_000L).toInt()
            latestOnReadingSessionEnded(latestStory.id, elapsedSeconds, latestStory.isCompleted)
            isSessionActive = false
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> if (isSessionActive) endActiveSegment()
                Lifecycle.Event.ON_START -> if (!isSessionActive) {
                    sessionStartedAt = SystemClock.elapsedRealtime()
                    pacingEngine.startSession(sessionStartedAt)
                    isSessionActive = true
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            if (isSessionActive) endActiveSegment()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val activeSpokenRange = narratorState.activeCharRange?.takeIf {
        narratorState.activeStoryId == story.id &&
            (narratorState.isPlaying || narratorState.isPaused)
    }
    val activeSpokenChapter = narratorState.activeChapterNumber?.takeIf {
        narratorState.activeStoryId == story.id &&
            (narratorState.isPlaying || narratorState.isPaused)
    }

    Box(modifier.fillMaxSize().background(palette.background)) {
        key(story.id, if (readerPreferences.layout == ReaderLayout.PAGINATED) chapterNumber else 0) {
            ReaderChapterContent(
                story = story,
                chapters = chapters,
                chapter = requestedChapter,
                chapterNumber = chapterNumber,
                chapterTotal = chapterTotal,
                content = content,
                readerPreferences = readerPreferences,
                palette = palette,
                onSaveProgress = onSaveProgress,
                listState = continuousListState,
                onEnsureChapterLoaded = onEnsureChapterLoaded,
                onActiveChapterChanged = { visibleChapterNumber = it },
                onToggleChrome = { isChromeVisible = !isChromeVisible },
                pacingEngine = pacingEngine,
                highlightedChapterNumber = activeSpokenChapter,
                highlightedCharRange = activeSpokenRange,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = if (errorMessage == null) 64.dp else 104.dp, bottom = 80.dp)
            )
        }
        ReaderControlsOverlay(
            visible = isChromeVisible,
            story = story,
            chapter = activeChapter,
            chapterNumber = activeChapterNumber,
            errorMessage = errorMessage,
            palette = palette,
            canGoToPreviousChapter = activeChapterIndex > 0,
            hasNextChapter = activeChapterIndex in 0 until chapters.lastIndex,
            onBack = onBack,
            onDisplayOptions = { isDisplayOptionsOpen = true },
            onPreviousChapter = {
                chapters.getOrNull(activeChapterIndex - 1)?.let { onSelectChapter(it.chapterNumber) }
            },
            onNextChapter = {
                chapters.getOrNull(activeChapterIndex + 1)?.let { onSelectChapter(it.chapterNumber) }
            },
            onFinish = { onSaveProgress(100, activeChapterNumber) },
            estimatedMinutesRemaining = estimatedMinutesRemaining,
            showAudioControls = showAudioControls,
            narratorState = narratorState,
            onToggleNarration = {
                audioNarrator?.togglePlayback(
                    storyId = story.id,
                    storyTitle = story.title,
                    storyAuthor = story.author,
                    chapterNumber = activeChapterNumber,
                    chapterTitle = activeChapter?.title ?: story.chapter.ifBlank { "Chapter $activeChapterNumber" },
                    text = activeChapterContent
                )
            },
            onCycleNarrationRate = {
                val nextRate = NarratorRate.nextPreset(narratorState.playbackRate)
                audioNarrator?.setPlaybackRate(nextRate)
            },
            onStopNarration = { audioNarrator?.stop() }
        )
    }

    if (isDisplayOptionsOpen) {
        val selectedVoiceLabel = narratorState.availableVoices
            .firstOrNull { it.id == narratorState.selectedVoiceId }
            ?.displayName
            ?: "System Default"
        ReaderDisplayOptionsSheet(
            preferences = readerPreferences,
            showLayoutOptions = story.contentFormat != ContentFormat.MANGA,
            onPreferencesChanged = onReaderPreferencesChanged,
            onReset = onResetReaderPreferences,
            onDismiss = { isDisplayOptionsOpen = false },
            brightness = customBrightness,
            onBrightnessChanged = { level ->
                customBrightness = level
                val window = (context as? Activity)?.window
                if (window != null) {
                    val attrs = window.attributes
                    attrs.screenBrightness = level.coerceIn(0.05f, 1.0f)
                    window.attributes = attrs
                }
            },
            selectedVoiceLabel = selectedVoiceLabel,
            showNarratorVoice = showAudioControls,
            onOpenVoiceSelection = {
                isDisplayOptionsOpen = false
                audioNarrator?.loadVoices()
                isVoiceSheetOpen = true
            }
        )
    }

    if (isVoiceSheetOpen && audioNarrator != null) {
        VoiceSelectionSheet(
            voices = narratorState.availableVoices,
            selectedVoiceId = narratorState.selectedVoiceId,
            onSelectVoice = audioNarrator::selectVoice,
            onDismiss = { isVoiceSheetOpen = false }
        )
    }
}

@Composable
private fun ReaderChapterContent(
    story: Story,
    chapters: List<Chapter>,
    chapter: Chapter?,
    chapterNumber: Int,
    chapterTotal: Int,
    content: String,
    readerPreferences: ReaderPreferences,
    palette: com.example.fable.ui.theme.ReaderPalette,
    onSaveProgress: (Int, Int) -> Unit,
    listState: LazyListState,
    onEnsureChapterLoaded: (Int) -> Unit,
    onActiveChapterChanged: (Int) -> Unit,
    onToggleChrome: () -> Unit,
    pacingEngine: PacingEngine,
    highlightedChapterNumber: Int?,
    highlightedCharRange: IntRange?,
    modifier: Modifier = Modifier
) {
    val paginated = readerPreferences.layout == ReaderLayout.PAGINATED &&
        story.contentFormat != ContentFormat.MANGA
    val normalizedContent = remember(content) { content.replace("\r\n", "\n").replace('\r', '\n') }
    val pages = remember(normalizedContent, readerPreferences.fontScalePercent, paginated) {
        if (paginated) {
            ReaderPagePacker.chunkIntoPages(normalizedContent, readerPreferences.fontScalePercent)
                .ifEmpty { listOf("This chapter is not available offline yet.") }
        } else {
            emptyList()
        }
    }
    val pageParagraphMaps = remember(normalizedContent, pages, paginated) {
        if (paginated) buildPageParagraphMaps(normalizedContent, pages) else emptyList()
    }
    val fontFamily = readerPreferences.font.toFontFamily()
    val restoredChapterProgress = remember(story.id, chapterNumber, chapterTotal) {
        ReaderProgressMapper.chapterProgressPercent(
            overallProgressPercent = story.progressPercent,
            chapterNumber = chapterNumber,
            totalChapters = chapterTotal
        )
    }
    val latestOnToggleChrome by rememberUpdatedState(onToggleChrome)
    val pagerScope = rememberCoroutineScope()
    val readerModifier = modifier.pointerInput(Unit) {
        detectTapGestures(onTap = { latestOnToggleChrome() })
    }

    LaunchedEffect(story.id, chapterNumber, chapters, paginated) {
        if (!paginated) return@LaunchedEffect
        val selectedChapter = chapters.firstOrNull { it.chapterNumber == chapterNumber }
        if (chapters.isNotEmpty() && selectedChapter == null) return@LaunchedEffect
        val hasChapterBody = selectedChapter != null && (
            selectedChapter.content.isNotBlank() || selectedChapter.pageUrls.isNotEmpty()
            )
        val hasStoryFallback = chapterNumber == 1 && story.content.isNotBlank()
        if (!hasChapterBody && !hasStoryFallback) {
            onEnsureChapterLoaded(chapterNumber)
        }
    }

    if (paginated) {
        val pagerState = rememberPagerState(
            initialPage = ReaderProgressMapper.pageIndexForProgress(restoredChapterProgress, pages.size),
            pageCount = { pages.size }
        )
        val pagerTapModifier = modifier.pointerInput(pagerState, pages.size) {
            detectTapGestures { offset ->
                val targetPage = when {
                    offset.x < size.width * TAP_ZONE_WIDTH_FRACTION -> pagerState.currentPage - 1
                    offset.x > size.width * (1f - TAP_ZONE_WIDTH_FRACTION) -> pagerState.currentPage + 1
                    else -> null
                }
                if (targetPage == null) {
                    latestOnToggleChrome()
                } else if (targetPage in pages.indices) {
                    pagerScope.launch { pagerState.animateScrollToPage(targetPage) }
                }
            }
        }
        LaunchedEffect(pagerState, chapterNumber, chapterTotal, pages.size) {
            snapshotFlow { pagerState.currentPage }
                .distinctUntilChanged()
                .drop(1)
                .collect { page ->
                    val wordsOnPage = pages.getOrNull(page)?.let(PacingEngine::countWords) ?: 0
                    pacingEngine.recordPageTurn(wordsOnPage, SystemClock.elapsedRealtime())
                    val chapterProgress = (page + 1f) / pages.size
                    val overallProgress = (
                        ((chapterNumber - 1).coerceAtLeast(0) + chapterProgress) / chapterTotal * 100
                        ).roundToInt().coerceIn(1, 100)
                    onSaveProgress(overallProgress, chapterNumber)
                }
        }

        val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        HorizontalPager(
            state = pagerState,
            modifier = pagerTapModifier,
            key = { it }
        ) { page ->
            val pageText = pages[page]
            val localHighlightRange = if (highlightedChapterNumber == chapterNumber && highlightedCharRange != null) {
                mapContentRangeToPageRange(pageParagraphMaps.getOrNull(page).orEmpty(), highlightedCharRange)
            } else {
                null
            }
            val renderedPageText = remember(pageText, localHighlightRange, highlightColor) {
                highlightSpokenText(pageText, localHighlightRange, highlightColor)
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    "Page ${page + 1} of ${pages.size}",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.foreground.copy(alpha = 0.84f),
                    textAlign = TextAlign.End
                )
                if (page == 0) {
                    Text(
                        chapter?.title ?: story.chapter.ifBlank { "Chapter $chapterNumber" },
                        fontFamily = fontFamily,
                        fontSize = readerPreferences.scaledFontSize(28f).sp,
                        lineHeight = readerPreferences.scaledLineHeight(34f, 28f).sp,
                        color = palette.foreground
                    )
                }
                Text(
                    text = renderedPageText,
                    fontFamily = fontFamily,
                    fontSize = readerPreferences.scaledFontSize(18f).sp,
                    lineHeight = readerPreferences.scaledLineHeight(31f, 18f).sp,
                    color = palette.foreground
                )
                Spacer(Modifier.height(12.dp))
            }
        }
    } else {
        ContinuousChapterList(
            story = story,
            chapters = chapters,
            selectedChapterNumber = chapterNumber,
            chapterTotal = chapterTotal,
            readerPreferences = readerPreferences,
            palette = palette,
            onSaveProgress = onSaveProgress,
            onEnsureChapterLoaded = onEnsureChapterLoaded,
            onActiveChapterChanged = onActiveChapterChanged,
            modifier = readerModifier,
            listState = listState,
            highlightedChapterNumber = highlightedChapterNumber,
            highlightedCharRange = highlightedCharRange
        )
    }
}

private data class ParagraphSpanMapping(
    val contentRange: IntRange,
    val pageRange: IntRange
)

private fun buildPageParagraphMaps(
    normalizedContent: String,
    pages: List<String>
): List<List<ParagraphSpanMapping>> {
    if (normalizedContent.isBlank() || pages.isEmpty()) return emptyList()
    var contentCursor = 0
    return pages.map { page ->
        val mappings = mutableListOf<ParagraphSpanMapping>()
        var pageCursor = 0
        val paragraphs = page.split("\n\n")
        for (para in paragraphs) {
            if (para.isEmpty()) continue
            val contentIdx = normalizedContent.indexOf(para, contentCursor)
            if (contentIdx >= 0) {
                val contentRange = contentIdx until (contentIdx + para.length)
                val pageRange = pageCursor until (pageCursor + para.length)
                mappings += ParagraphSpanMapping(contentRange, pageRange)
                contentCursor = contentIdx + para.length
            }
            pageCursor += para.length + 2
        }
        mappings
    }
}

private fun mapContentRangeToPageRange(
    mappings: List<ParagraphSpanMapping>,
    contentRange: IntRange
): IntRange? {
    var localStart: Int? = null
    var localEnd: Int? = null
    for (mapping in mappings) {
        val overlapStart = max(contentRange.first, mapping.contentRange.first)
        val overlapEnd = min(contentRange.last, mapping.contentRange.last)
        if (overlapStart <= overlapEnd) {
            val mappedStart = mapping.pageRange.first + (overlapStart - mapping.contentRange.first)
            val mappedEnd = mapping.pageRange.first + (overlapEnd - mapping.contentRange.first)
            localStart = min(localStart ?: mappedStart, mappedStart)
            localEnd = max(localEnd ?: mappedEnd, mappedEnd)
        }
    }
    return if (localStart != null && localEnd != null && localStart <= localEnd) {
        localStart..localEnd
    } else {
        null
    }
}

private const val TAP_ZONE_WIDTH_FRACTION = 0.25f
