package com.example.fable.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.SubcomposeAsyncImage
import com.example.fable.domain.model.Chapter
import com.example.fable.domain.model.Story
import com.example.fable.domain.reading.MangaChapterPolicy
import com.example.fable.domain.reading.MangaReadingMode
import com.example.fable.domain.reading.MangaTapAction
import com.example.fable.domain.reading.MangaTapZone
import com.example.fable.ui.screens.components.MangaChapterPickerSheet
import com.example.fable.ui.screens.components.MangaExternalReleaseView
import com.example.fable.ui.screens.components.MangaReaderBottomBar
import com.example.fable.ui.screens.components.MangaReaderTopBar
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@Composable
fun MangaReaderScreen(
    story: Story,
    chapters: List<Chapter>,
    chapterNumber: Int,
    errorMessage: String?,
    onBack: () -> Unit,
    onSelectChapter: (Int) -> Unit,
    onSaveProgress: (Int, Int) -> Unit,
    onReadingSessionEnded: (String, Int, Boolean) -> Unit,
    onEnsureChapterLoaded: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestStory by rememberUpdatedState(story)
    val latestOnReadingSessionEnded by rememberUpdatedState(onReadingSessionEnded)
    var sessionStartedAt by remember(story.id) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var isSessionActive by remember(story.id) { mutableStateOf(true) }

    val orderedChapters = remember(chapters) { chapters.sortedBy(Chapter::chapterNumber) }
    val activeChapterIndex = orderedChapters.indexOfFirst { it.chapterNumber == chapterNumber }.coerceAtLeast(0)
    val activeChapter = orderedChapters.getOrNull(activeChapterIndex)
    val activeChapterNumber = activeChapter?.chapterNumber ?: chapterNumber
    val pageUrls = activeChapter?.pageUrls.orEmpty()
    val externalUrl = remember(activeChapter) { MangaChapterPolicy.extractExternalReleaseUrl(activeChapter) }
    val chapterTotal = maxOf(story.totalChapters, orderedChapters.size, 1)

    var readingMode by rememberSaveable(story.id) { mutableStateOf(MangaReadingMode.WEBTOON) }
    var isChromeVisible by rememberSaveable(story.id) { mutableStateOf(true) }
    var isInvertedColor by rememberSaveable(story.id) { mutableStateOf(false) }
    var isChapterPickerOpen by rememberSaveable { mutableStateOf(false) }
    var currentPageIndex by rememberSaveable(story.id, activeChapterNumber) {
        mutableIntStateOf((story.currentPage - 1).coerceIn(0, (pageUrls.size - 1).coerceAtLeast(0)))
    }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val webtoonListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(story.id, activeChapterNumber, pageUrls.isEmpty(), externalUrl) {
        if (pageUrls.isEmpty() && externalUrl == null) {
            onEnsureChapterLoaded(activeChapterNumber)
        }
    }

    LaunchedEffect(activeChapterNumber, pageUrls.size) {
        if (currentPageIndex >= pageUrls.size && pageUrls.isNotEmpty()) {
            currentPageIndex = 0
        }
        zoomScale = 1f
        panOffset = Offset.Zero
    }

    LaunchedEffect(currentPageIndex, activeChapterNumber) {
        zoomScale = 1f
        panOffset = Offset.Zero
    }

    LaunchedEffect(activeChapterNumber, pageUrls.size, chapterTotal) {
        if (pageUrls.isEmpty()) return@LaunchedEffect
        snapshotFlow { currentPageIndex }
            .distinctUntilChanged()
            .drop(1)
            .debounce(600L)
            .collect { page ->
                val percent = MangaChapterPolicy.computeProgressPercent(
                    chapterIndex = activeChapterIndex,
                    totalChapters = chapterTotal,
                    pageIndex = page,
                    totalPages = pageUrls.size
                )
                onSaveProgress(percent, activeChapterNumber)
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

    val invertColorFilter = remember(isInvertedColor) {
        if (isInvertedColor) ColorFilter.colorMatrix(ColorMatrix(INVERT_MATRIX)) else null
    }

    fun goPrevChapter() {
        orderedChapters.getOrNull(activeChapterIndex - 1)?.let { prev ->
            currentPageIndex = 0
            onSelectChapter(prev.chapterNumber)
        }
    }

    fun goNextChapter() {
        orderedChapters.getOrNull(activeChapterIndex + 1)?.let { next ->
            currentPageIndex = 0
            onSelectChapter(next.chapterNumber)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when {
            pageUrls.isNotEmpty() -> {
                if (readingMode == MangaReadingMode.WEBTOON) {
                    LaunchedEffect(webtoonListState, pageUrls.size) {
                        snapshotFlow { webtoonListState.firstVisibleItemIndex }
                            .distinctUntilChanged()
                            .collect { visibleIdx ->
                                if (visibleIdx in pageUrls.indices) currentPageIndex = visibleIdx
                            }
                    }

                    LazyColumn(
                        state = webtoonListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (zoomScale > 1f) {
                                    Modifier.pointerInput(zoomScale) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            panOffset += dragAmount
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            },
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(
                            items = pageUrls,
                            key = { idx, url -> "${activeChapterNumber}_${idx}_$url" }
                        ) { idx, url ->
                            MangaPanelItem(
                                url = url,
                                pageNumber = idx + 1,
                                colorFilter = invertColorFilter,
                                fillHeight = false,
                                onTapZone = { isChromeVisible = !isChromeVisible },
                                onDoubleTap = {
                                    zoomScale = if (zoomScale > 1f) 1f else 2f
                                    if (zoomScale == 1f) panOffset = Offset.Zero
                                }
                            )
                        }
                    }
                } else {
                    val pagerState = rememberPagerState(
                        initialPage = currentPageIndex.coerceIn(0, (pageUrls.size - 1).coerceAtLeast(0)),
                        pageCount = { pageUrls.size }
                    )

                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.currentPage }
                            .distinctUntilChanged()
                            .collect { page -> currentPageIndex = page }
                    }

                    LaunchedEffect(currentPageIndex) {
                        if (pagerState.currentPage != currentPageIndex && currentPageIndex in pageUrls.indices) {
                            pagerState.animateScrollToPage(currentPageIndex)
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        reverseLayout = readingMode == MangaReadingMode.MANGA_RTL,
                        beyondViewportPageCount = 1,
                        key = { idx -> "${activeChapterNumber}_${idx}_${pageUrls[idx]}" },
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (zoomScale > 1f) {
                                    Modifier.pointerInput(zoomScale) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            panOffset += dragAmount
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                    ) { page ->
                        MangaPanelItem(
                            url = pageUrls[page],
                            pageNumber = page + 1,
                            colorFilter = invertColorFilter,
                            fillHeight = true,
                            onTapZone = { zone ->
                                when (MangaChapterPolicy.resolveTapAction(readingMode, zone)) {
                                    MangaTapAction.TOGGLE_CHROME -> isChromeVisible = !isChromeVisible
                                    MangaTapAction.NEXT_PAGE -> {
                                        if (currentPageIndex < pageUrls.lastIndex) {
                                            scope.launch { pagerState.animateScrollToPage(currentPageIndex + 1) }
                                        } else {
                                            goNextChapter()
                                        }
                                    }
                                    MangaTapAction.PREVIOUS_PAGE -> {
                                        if (currentPageIndex > 0) {
                                            scope.launch { pagerState.animateScrollToPage(currentPageIndex - 1) }
                                        } else {
                                            goPrevChapter()
                                        }
                                    }
                                }
                            },
                            onDoubleTap = {
                                zoomScale = if (zoomScale > 1f) 1f else 2f
                                if (zoomScale == 1f) panOffset = Offset.Zero
                            }
                        )
                    }
                }
            }
            externalUrl != null -> {
                MangaExternalReleaseView(
                    story = story,
                    chapter = activeChapter,
                    externalUrl = externalUrl
                )
            }
            errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = errorMessage,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = { onEnsureChapterLoaded(activeChapterNumber) }) {
                        Text("Retry")
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text("Loading panels...", color = Color.White.copy(alpha = 0.72f))
                }
            }
        }

        AnimatedVisibility(
            visible = isChromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            MangaReaderTopBar(
                storyTitle = story.title,
                chapterTitle = activeChapter?.title?.ifBlank { "Chapter $activeChapterNumber" } ?: "Chapter $activeChapterNumber",
                readingMode = readingMode,
                isInvertedColor = isInvertedColor,
                hasMultipleChapters = orderedChapters.size > 1,
                onClose = onBack,
                onToggleInvert = { isInvertedColor = !isInvertedColor },
                onSelectMode = { mode ->
                    readingMode = mode
                    if (mode == MangaReadingMode.WEBTOON && currentPageIndex in pageUrls.indices) {
                        scope.launch { webtoonListState.scrollToItem(currentPageIndex) }
                    }
                },
                onOpenChapters = { isChapterPickerOpen = true }
            )
        }

        AnimatedVisibility(
            visible = isChromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            MangaReaderBottomBar(
                readingMode = readingMode,
                currentPageIndex = currentPageIndex.coerceIn(0, (pageUrls.size - 1).coerceAtLeast(0)),
                pageCount = pageUrls.size,
                isExternalRelease = externalUrl != null,
                canGoPrevChapter = activeChapterIndex > 0,
                canGoNextChapter = activeChapterIndex in 0 until orderedChapters.lastIndex,
                onScrubPage = { target ->
                    currentPageIndex = target
                    if (readingMode == MangaReadingMode.WEBTOON) {
                        scope.launch { webtoonListState.scrollToItem(target) }
                    }
                },
                onPrevChapter = ::goPrevChapter,
                onNextChapter = ::goNextChapter
            )
        }
    }

    if (isChapterPickerOpen) {
        MangaChapterPickerSheet(
            chapters = orderedChapters,
            activeChapterNumber = activeChapterNumber,
            onSelectChapter = { number ->
                currentPageIndex = 0
                onSelectChapter(number)
            },
            onDismiss = { isChapterPickerOpen = false }
        )
    }
}

@Composable
private fun MangaPanelItem(
    url: String,
    pageNumber: Int,
    colorFilter: ColorFilter?,
    fillHeight: Boolean,
    onTapZone: (MangaTapZone) -> Unit,
    onDoubleTap: () -> Unit
) {
    Box(
        modifier = (if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
            .pointerInput(pageNumber) {
                detectTapGestures(
                    onTap = { offset ->
                        val zone = when {
                            offset.x < size.width * 0.30f -> MangaTapZone.LEFT
                            offset.x > size.width * 0.70f -> MangaTapZone.RIGHT
                            else -> MangaTapZone.CENTER
                        }
                        onTapZone(zone)
                    },
                    onDoubleTap = { onDoubleTap() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = "Manga page $pageNumber",
            contentScale = if (fillHeight) ContentScale.Fit else ContentScale.FillWidth,
            colorFilter = colorFilter,
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Unable to load page $pageNumber",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            modifier = if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        )
    }
}

private val INVERT_MATRIX = floatArrayOf(
    -1f, 0f, 0f, 0f, 255f,
    0f, -1f, 0f, 0f, 255f,
    0f, 0f, -1f, 0f, 255f,
    0f, 0f, 0f, 1f, 0f
)
