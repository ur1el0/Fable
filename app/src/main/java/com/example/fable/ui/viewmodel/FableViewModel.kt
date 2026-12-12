package com.example.fable.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.fable.domain.model.Chapter
import com.example.fable.domain.model.GenreCategory
import com.example.fable.domain.model.HighlightColor
import com.example.fable.domain.model.ReadingStats
import com.example.fable.domain.model.ReaderPreferences
import com.example.fable.domain.model.SourceProvider
import com.example.fable.domain.model.Story
import com.example.fable.domain.model.StoryAnnotation
import com.example.fable.domain.model.StoryCatalog
import com.example.fable.domain.model.UpdateFeed
import com.example.fable.domain.model.Writer
import com.example.fable.domain.repository.AnnotationRepository
import com.example.fable.domain.repository.StoryRepository
import com.example.fable.domain.repository.ReadingStatsRepository
import com.example.fable.domain.repository.ReaderPreferencesRepository
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class FableUiState(
    val stories: List<Story> = emptyList(),
    val shelfStories: List<Story> = emptyList(),
    val providerStories: List<Story> = emptyList(),
    val selectedStory: Story? = null,
    val chapters: List<Chapter> = emptyList(),
    val annotations: List<StoryAnnotation> = emptyList(),
    val selectedChapterNumber: Int? = null,
    val isLoadingStory: Boolean = false,
    val isReaderOpen: Boolean = false,
    val genres: List<GenreCategory> = emptyList(),
    val writers: List<Writer> = emptyList(),
    val updateFeed: UpdateFeed? = null,
    val readingStats: ReadingStats = ReadingStats(),
    val readerPreferences: ReaderPreferences = ReaderPreferences(),
    val isRefreshing: Boolean = false,
    val isPublishing: Boolean = false,
    val publishErrorMessage: String? = null,
    val publishNoticeMessage: String? = null,
    val lastPublishedStory: Story? = null,
    val isSearchingProvider: Boolean = false,
    val providerErrorMessage: String? = null,
    val authorSearchResults: List<Story> = emptyList(),
    val isSearchingAuthor: Boolean = false,
    val authorSearchError: String? = null,
    val errorMessage: String? = null
)

class FableViewModel(
    private val repository: StoryRepository,
    private val readingStatsRepository: ReadingStatsRepository,
    private val readerPreferencesRepository: ReaderPreferencesRepository,
    private val annotationRepository: AnnotationRepository? = null
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(
        FableUiState(readerPreferences = readerPreferencesRepository.read())
    )
    val uiState: StateFlow<FableUiState> = mutableUiState.asStateFlow()
    private var selectedStoryJob: Job? = null
    private var chaptersJob: Job? = null
    private var annotationsJob: Job? = null
    private var providerSearchJob: Job? = null
    private var authorSearchJob: Job? = null
    private var shelfOwnerJob: Job? = null
    private var readingStatsJob: Job? = null
    private val loadingChapterRequests = mutableSetOf<Pair<String, Int>>()
    private var activeShelfOwnerId = GUEST_OWNER_ID
    private var readerSessionStoryId: String? = null
    private var readerSessionOwnerId = GUEST_OWNER_ID
    private var readerSessionCompleted = false

    init {
        repository.observeCatalog()
            .onEach { stories ->
                val byId = stories.associateBy(Story::id)
                mutableUiState.update { state ->
                    state.copy(
                        stories = stories,
                        providerStories = state.providerStories.map { item -> byId[item.id] ?: item },
                        authorSearchResults = state.authorSearchResults.map { item -> byId[item.id] ?: item },
                        lastPublishedStory = state.lastPublishedStory?.let { byId[it.id] ?: it }
                    )
                }
            }
            .launchIn(viewModelScope)
        repository.observeShelf()
            .onEach { stories -> mutableUiState.update { it.copy(shelfStories = stories) } }
            .launchIn(viewModelScope)
        refreshCatalog()
    }

    fun refreshCatalog() {
        if (mutableUiState.value.isRefreshing) return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            var firstError: Throwable? = null

            repository.refreshStories().onFailure { firstError = it }
            runCatching { repository.fetchGenres() }
                .onSuccess { genres -> mutableUiState.update { it.copy(genres = genres) } }
                .onFailure { if (firstError == null) firstError = it }
            runCatching { repository.fetchTopAuthors() }
                .onSuccess { writers -> mutableUiState.update { it.copy(writers = writers) } }
                .onFailure { if (firstError == null) firstError = it }
            repository.refreshUpdateFeed()
                .onSuccess { feed -> mutableUiState.update { it.copy(updateFeed = feed) } }
                .onFailure { if (firstError == null) firstError = it }

            mutableUiState.update {
                it.copy(
                    isRefreshing = false,
                    errorMessage = firstError?.message?.takeIf(String::isNotBlank)
                )
            }
        }
    }

    fun toggleBookmark(story: Story) {
        viewModelScope.launch {
            val result = repository.toggleBookmark(story.id)
            result.onFailure { error ->
                mutableUiState.update { it.copy(errorMessage = error.message) }
            }
            if (result.isSuccess) repository.syncShelfState(story.id)
        }
    }

    fun searchProvider(catalog: StoryCatalog, query: String) {
        providerSearchJob?.cancel()
        if (catalog == StoryCatalog.FABLE) {
            mutableUiState.update {
                it.copy(providerStories = emptyList(), isSearchingProvider = false, providerErrorMessage = null)
            }
            return
        }
        val cachedStories = cachedProviderStories(catalog, query)
        mutableUiState.update {
            it.copy(providerStories = cachedStories, isSearchingProvider = true, providerErrorMessage = null)
        }
        providerSearchJob = viewModelScope.launch {
            delay(350)
            val normalizedQuery = query.trim().take(200).takeIf(String::isNotEmpty)
            val result = when (catalog) {
                StoryCatalog.FABLE -> Result.success(emptyList())
                StoryCatalog.GUTENBERG -> repository.searchGutenberg(search = normalizedQuery)
                StoryCatalog.STANDARD_EBOOKS -> repository.searchStandardEbooks(search = normalizedQuery)
                StoryCatalog.MANGA -> repository.searchManga(search = normalizedQuery)
            }
            result.fold(
                onSuccess = { stories ->
                    mutableUiState.update {
                        it.copy(providerStories = stories, isSearchingProvider = false, providerErrorMessage = null)
                    }
                },
                onFailure = { error ->
                    mutableUiState.update {
                        it.copy(
                            isSearchingProvider = false,
                            providerErrorMessage = error.message?.takeIf(String::isNotBlank)
                                ?: "Could not refresh the provider catalog."
                        )
                    }
                }
            )
        }
    }

    private fun cachedProviderStories(catalog: StoryCatalog, query: String): List<Story> {
        val provider = when (catalog) {
            StoryCatalog.FABLE -> return emptyList()
            StoryCatalog.GUTENBERG -> SourceProvider.GUTENBERG
            StoryCatalog.STANDARD_EBOOKS -> SourceProvider.STANDARD_EBOOKS
            StoryCatalog.MANGA -> SourceProvider.MANGADEX
        }
        val normalizedQuery = query.trim().take(200)
        return mutableUiState.value.stories.filter { story ->
            story.sourceProvider == provider &&
                (normalizedQuery.isEmpty() || listOf(story.title, story.author, story.genre, story.synopsis)
                    .any { field -> field.contains(normalizedQuery, ignoreCase = true) })
        }
    }

    fun publishStory(
        title: String,
        genre: String,
        synopsis: String,
        content: String,
        chapter: String = ""
    ) {
        if (mutableUiState.value.isPublishing) return
        mutableUiState.update {
            it.copy(
                isPublishing = true,
                publishErrorMessage = null,
                publishNoticeMessage = null,
                lastPublishedStory = null
            )
        }
        viewModelScope.launch {
            repository.publishStory(title, genre, synopsis, content, chapter).fold(
                onSuccess = { story ->
                    mutableUiState.update {
                        it.copy(
                            isPublishing = false,
                            publishErrorMessage = null,
                            publishNoticeMessage = "Story published.",
                            lastPublishedStory = story
                        )
                    }
                },
                onFailure = { error ->
                    mutableUiState.update {
                        it.copy(
                            isPublishing = false,
                            publishErrorMessage = error.message ?: "Story could not be published."
                        )
                    }
                }
            )
        }
    }

    fun dismissPublishedStory() {
        mutableUiState.update { it.copy(lastPublishedStory = null, publishNoticeMessage = null) }
    }

    fun updatePublishedStory(
        storyId: String,
        title: String,
        genre: String,
        chapter: String,
        synopsis: String,
        content: String,
        onSuccess: (Story) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateStory(storyId, title, genre, chapter, synopsis, content).fold(
                onSuccess = { updated ->
                    if (mutableUiState.value.selectedStory?.id == storyId) {
                        mutableUiState.update { it.copy(selectedStory = updated) }
                    }
                    onSuccess(updated)
                },
                onFailure = { error ->
                    val message = error.message ?: "Story could not be updated."
                    setError(error)
                    onError(message)
                }
            )
        }
    }

    fun deletePublishedStory(
        storyId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.deleteStory(storyId).fold(
                onSuccess = {
                    if (mutableUiState.value.selectedStory?.id == storyId) {
                        closeStory()
                    }
                    mutableUiState.update { state ->
                        state.copy(
                            providerStories = state.providerStories.filterNot { it.id == storyId },
                            authorSearchResults = state.authorSearchResults.filterNot { it.id == storyId },
                            lastPublishedStory = state.lastPublishedStory?.takeIf { it.id != storyId }
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    val message = error.message ?: "Story could not be deleted."
                    setError(error)
                    onError(message)
                }
            )
        }
    }

    fun searchAuthorWorks(authorName: String) {
        val trimmed = authorName.trim()
        authorSearchJob?.cancel()
        if (trimmed.isEmpty()) {
            mutableUiState.update {
                it.copy(authorSearchResults = emptyList(), isSearchingAuthor = false, authorSearchError = null)
            }
            return
        }
        val cachedMatches = mutableUiState.value.stories.filter {
            it.author.contains(trimmed, ignoreCase = true)
        }
        mutableUiState.update {
            it.copy(
                authorSearchResults = cachedMatches,
                isSearchingAuthor = true,
                authorSearchError = null
            )
        }
        authorSearchJob = viewModelScope.launch {
            val fableDeferred = async { repository.refreshStories(search = trimmed) }
            val gutenbergDeferred = async { repository.searchGutenberg(search = trimmed) }
            val standardEbooksDeferred = async { repository.searchStandardEbooks(search = trimmed) }

            val fableResult = fableDeferred.await()
            val gutenbergResult = gutenbergDeferred.await()
            val standardEbooksResult = standardEbooksDeferred.await()

            val merged = (
                mutableUiState.value.stories +
                    gutenbergResult.getOrDefault(emptyList()) +
                    standardEbooksResult.getOrDefault(emptyList())
                )
                .distinctBy(Story::id)
                .filter { it.author.contains(trimmed, ignoreCase = true) }

            val allFailed = fableResult.isFailure && gutenbergResult.isFailure && standardEbooksResult.isFailure
            val firstError = fableResult.exceptionOrNull()
                ?: gutenbergResult.exceptionOrNull()
                ?: standardEbooksResult.exceptionOrNull()

            mutableUiState.update {
                it.copy(
                    authorSearchResults = merged,
                    isSearchingAuthor = false,
                    authorSearchError = if (allFailed && merged.isEmpty()) {
                        firstError?.message?.takeIf(String::isNotBlank)
                            ?: "Could not load author works."
                    } else {
                        null
                    }
                )
            }
        }
    }

    fun clearAuthorSearch() {
        authorSearchJob?.cancel()
        mutableUiState.update {
            it.copy(authorSearchResults = emptyList(), isSearchingAuthor = false, authorSearchError = null)
        }
    }

    fun setShelfOwner(ownerId: String?) {
        val nextOwnerId = ownerId?.takeIf(String::isNotBlank) ?: GUEST_OWNER_ID
        shelfOwnerJob?.cancel()
        shelfOwnerJob = viewModelScope.launch {
            repository.setShelfOwner(ownerId)
            activeShelfOwnerId = nextOwnerId
            mutableUiState.update { it.copy(readingStats = ReadingStats()) }
            readingStatsJob?.cancel()
            readingStatsJob = readingStatsRepository.observeStats(nextOwnerId)
                .onEach { stats ->
                    if (activeShelfOwnerId == nextOwnerId) {
                        mutableUiState.update { it.copy(readingStats = stats) }
                    }
                }
                .launchIn(viewModelScope)
            if (nextOwnerId != GUEST_OWNER_ID) {
                repository.syncShelf()
                readingStatsRepository.sync(nextOwnerId)
            }
            mutableUiState.value.selectedStory?.id?.let(::observeAnnotationsForStory)
        }
    }

    fun refreshReadingStats() {
        val ownerId = activeShelfOwnerId
        if (ownerId == GUEST_OWNER_ID) return
        viewModelScope.launch { readingStatsRepository.sync(ownerId) }
    }

    fun updateReaderPreferences(preferences: ReaderPreferences) {
        if (preferences == mutableUiState.value.readerPreferences) return
        readerPreferencesRepository.save(preferences)
        mutableUiState.update { it.copy(readerPreferences = preferences) }
    }

    fun resetReaderPreferences() {
        updateReaderPreferences(ReaderPreferences())
    }

    fun openStoryById(storyId: String) {
        val trimmed = storyId.trim()
        if (trimmed.isEmpty()) return
        val cached = mutableUiState.value.stories.firstOrNull { it.id == trimmed }
            ?: mutableUiState.value.providerStories.firstOrNull { it.id == trimmed }
        if (cached != null) {
            openStory(cached)
            return
        }
        openStory(
            Story(
                id = trimmed,
                title = "Loading story...",
                author = "",
                genre = "",
                synopsis = "",
                content = ""
            )
        )
    }

    fun openStory(story: Story) {
        selectedStoryJob?.cancel()
        chaptersJob?.cancel()
        annotationsJob?.cancel()
        mutableUiState.update {
            it.copy(
                selectedStory = story,
                chapters = emptyList(),
                annotations = emptyList(),
                selectedChapterNumber = story.lastReadChapterNumber,
                isLoadingStory = true,
                isReaderOpen = false,
                errorMessage = null
            )
        }
        observeAnnotationsForStory(story.id)
        selectedStoryJob = repository.observeStory(story.id)
            .onEach { cached ->
                if (cached != null) {
                    mutableUiState.update { state ->
                        state.copy(
                            selectedStory = cached,
                            providerStories = state.providerStories.map { item ->
                                if (item.id == cached.id) cached else item
                            }
                        )
                    }
                }
            }
            .launchIn(viewModelScope)
        chaptersJob = repository.observeChapters(story.id)
            .onEach { chapters -> mutableUiState.update { it.copy(chapters = chapters) } }
            .launchIn(viewModelScope)
        viewModelScope.launch {
            repository.refreshStory(story.id).onFailure(::setError)
            repository.refreshChapters(story.id).onFailure(::setError)
            mutableUiState.update { it.copy(isLoadingStory = false) }
        }
    }

    fun startReading(chapterNumber: Int? = null) {
        val state = mutableUiState.value
        val story = state.selectedStory ?: return
        val number = chapterNumber
            ?: state.selectedChapterNumber
            ?: state.chapters.firstOrNull()?.chapterNumber
            ?: 1
        readerSessionStoryId = story.id
        readerSessionOwnerId = activeShelfOwnerId
        readerSessionCompleted = story.isCompleted
        mutableUiState.update { it.copy(isReaderOpen = true, selectedChapterNumber = number) }
        loadChapter(story.id, number)
    }

    fun selectChapter(chapterNumber: Int) {
        val story = mutableUiState.value.selectedStory ?: return
        mutableUiState.update { it.copy(selectedChapterNumber = chapterNumber) }
        loadChapter(story.id, chapterNumber)
    }

    fun ensureChapterLoaded(chapterNumber: Int) {
        val story = mutableUiState.value.selectedStory ?: return
        loadChapter(story.id, chapterNumber)
    }

    fun closeStory() {
        selectedStoryJob?.cancel()
        chaptersJob?.cancel()
        annotationsJob?.cancel()
        mutableUiState.update {
            it.copy(
                selectedStory = null,
                chapters = emptyList(),
                annotations = emptyList(),
                selectedChapterNumber = null,
                isLoadingStory = false,
                isReaderOpen = false
            )
        }
    }

    fun saveAnnotation(
        storyId: String,
        chapterNumber: Int,
        paragraphIndex: Int,
        selectedText: String,
        note: String,
        color: HighlightColor,
        existingId: String? = null
    ) {
        val repo = annotationRepository ?: return
        val trimmedText = selectedText.trim()
        if (trimmedText.isEmpty()) return
        val nowIso = Instant.now().toString()
        val existing = existingId?.let { id ->
            mutableUiState.value.annotations.firstOrNull { it.id == id }
        }
        val annotation = StoryAnnotation(
            id = existing?.id ?: UUID.randomUUID().toString(),
            ownerId = activeShelfOwnerId,
            storyId = storyId,
            chapterNumber = chapterNumber,
            paragraphIndex = paragraphIndex,
            selectedText = trimmedText,
            note = note.trim(),
            color = color,
            createdAtUtc = existing?.createdAtUtc?.takeIf(String::isNotBlank) ?: nowIso,
            updatedAtUtc = nowIso
        )
        viewModelScope.launch {
            repo.upsert(annotation)
        }
    }

    fun deleteAnnotation(annotationId: String) {
        val repo = annotationRepository ?: return
        val ownerId = activeShelfOwnerId
        viewModelScope.launch {
            repo.delete(ownerId, annotationId)
        }
    }

    private fun observeAnnotationsForStory(storyId: String) {
        val repo = annotationRepository ?: return
        annotationsJob?.cancel()
        val ownerId = activeShelfOwnerId
        annotationsJob = repo.observeForStory(ownerId, storyId)
            .onEach { list ->
                if (activeShelfOwnerId == ownerId && mutableUiState.value.selectedStory?.id == storyId) {
                    mutableUiState.update { it.copy(annotations = list) }
                }
            }
            .launchIn(viewModelScope)
    }

    fun navigateBackFromStory() {
        if (mutableUiState.value.isReaderOpen) {
            mutableUiState.update { it.copy(isReaderOpen = false) }
        } else {
            closeStory()
        }
    }

    fun saveReadingProgress(progressPercent: Int, chapterNumber: Int) {
        val story = mutableUiState.value.selectedStory ?: return
        if (progressPercent >= 100) readerSessionCompleted = true
        val page = if (story.totalPages > 0) {
            (story.totalPages * progressPercent.coerceIn(0, 100) / 100).coerceAtLeast(1)
        } else {
            chapterNumber.coerceAtLeast(1)
        }
        viewModelScope.launch {
            val result = repository.saveProgress(
                storyId = story.id,
                progressPercent = progressPercent,
                currentPage = page,
                chapterId = mutableUiState.value.chapters
                    .firstOrNull { it.chapterNumber == chapterNumber }?.id,
                chapterNumber = chapterNumber
            )
            result.onFailure(::setError)
            if (result.isSuccess) repository.syncShelfState(story.id)
        }
    }

    fun recordReadingSession(storyId: String, secondsRead: Int, isCompleted: Boolean) {
        if (secondsRead < MIN_READING_SESSION_SECONDS) return
        if (readerSessionStoryId != storyId) return
        val ownerId = readerSessionOwnerId
        if (ownerId == GUEST_OWNER_ID) return
        viewModelScope.launch {
            val result = readingStatsRepository.recordSession(
                ownerId = ownerId,
                storyId = storyId,
                secondsRead = secondsRead,
                isCompleted = readerSessionCompleted || isCompleted
            )
            result.onFailure(::setError)
            if (result.isSuccess && ownerId == activeShelfOwnerId) {
                readingStatsRepository.sync(ownerId)
            }
        }
    }

    private fun loadChapter(storyId: String, chapterNumber: Int) {
        val state = mutableUiState.value
        val chapter = state.chapters.firstOrNull { it.chapterNumber == chapterNumber }
        if (state.chapters.isNotEmpty() && chapter == null) return
        if (
            chapter != null && (
                chapter.content.isNotBlank() || chapter.pageUrls.isNotEmpty() ||
                    (chapterNumber == 1 && state.selectedStory?.content?.isNotBlank() == true)
                )
        ) return
        if (chapter == null && chapterNumber == 1 && state.selectedStory?.content?.isNotBlank() == true) return
        val requestKey = storyId to chapterNumber
        if (!loadingChapterRequests.add(requestKey)) return
        viewModelScope.launch {
            try {
                repository.refreshChapter(storyId, chapterNumber).onFailure { error ->
                    if (mutableUiState.value.selectedStory?.id == storyId) setError(error)
                }
            } finally {
                loadingChapterRequests.remove(requestKey)
            }
        }
    }

    private fun setError(error: Throwable) {
        mutableUiState.update { it.copy(errorMessage = error.message) }
    }

    class Factory(
        private val repository: StoryRepository,
        private val readingStatsRepository: ReadingStatsRepository,
        private val readerPreferencesRepository: ReaderPreferencesRepository,
        private val annotationRepository: AnnotationRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(FableViewModel::class.java))
            return FableViewModel(
                repository = repository,
                readingStatsRepository = readingStatsRepository,
                readerPreferencesRepository = readerPreferencesRepository,
                annotationRepository = annotationRepository
            ) as T
        }
    }

    private companion object {
        const val GUEST_OWNER_ID = "guest"
        const val MIN_READING_SESSION_SECONDS = 3
    }
}
