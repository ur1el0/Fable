package com.example.fable.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fable.FableApplication
import com.example.fable.domain.model.AvatarGlyph
import com.example.fable.domain.model.ContentFormat
import com.example.fable.domain.model.FableDeepLink
import com.example.fable.domain.model.GenreCategory
import com.example.fable.domain.model.SourceProvider
import com.example.fable.domain.model.Writer
import com.example.fable.ui.screens.AccountScreen
import com.example.fable.ui.screens.AuthorDetailScreen
import com.example.fable.ui.screens.ExploreScreen
import com.example.fable.ui.screens.GenreDetailScreen
import com.example.fable.ui.screens.LibraryScreen
import com.example.fable.ui.screens.MangaReaderScreen
import com.example.fable.ui.screens.SettingsScreen
import com.example.fable.ui.screens.ShelfScreen
import com.example.fable.ui.screens.StoryDetailScreen
import com.example.fable.ui.screens.StoryReaderScreen
import com.example.fable.ui.screens.WriteScreen
import com.example.fable.ui.viewmodel.AccountViewModel
import com.example.fable.ui.viewmodel.FableViewModel
import com.example.fable.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

private sealed interface AppDestination {
    data class Tabs(val index: Int) : AppDestination
    data object Account : AppDestination
    data object Settings : AppDestination
    data class GenreDetail(val genre: GenreCategory) : AppDestination
    data class AuthorDetail(val writer: Writer) : AppDestination
    data class StoryDetail(val storyId: String) : AppDestination
    data class StoryReader(val storyId: String) : AppDestination
}

private val tabs = listOf(
    "Library" to Icons.Outlined.Book,
    "Explore" to Icons.Outlined.Search,
    "Write" to Icons.Outlined.Edit,
    "Shelf" to Icons.Outlined.BookmarkBorder
)

@Composable
fun FableApp(
    modifier: Modifier = Modifier,
    deepLinkUri: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val application = LocalContext.current.applicationContext as FableApplication
    val viewModel: FableViewModel = viewModel(
        factory = FableViewModel.Factory(
            application.storyRepository,
            application.readingStatsRepository,
            application.readerPreferencesRepository,
            application.annotationRepository
        )
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accountViewModel: AccountViewModel = viewModel(
        factory = AccountViewModel.Factory(application.accountRepository)
    )
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            appSettingsRepository = application.appSettingsRepository,
            serverConfigRepository = application.serverConfigRepository,
            readerPreferencesRepository = application.readerPreferencesRepository,
            imageCacheManager = application.imageCacheManager,
            healthCheck = application.apiService::fetchHealth,
            countStories = application.storyDao::countStories,
            countChapters = application.storyDao::countChapters,
            isLowRamDevice = application.isLowRamDevice,
            onServerChanged = {
                accountViewModel.clearSessionForServerSwitch()
                viewModel.refreshCatalog()
            }
        )
    )
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val followedGenres by application.userDiscoveryPrefsRepository.followedGenres.collectAsStateWithLifecycle()
    val hapticFeedback = LocalHapticFeedback.current
    val hapticsEnabled = settingsState.appSettings.hapticFeedbackEnabled
    val performLightHaptic = {
        if (hapticsEnabled) hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    val selectedStory = state.selectedStory
    var selectedGenre by remember { mutableStateOf<GenreCategory?>(null) }
    var selectedWriter by remember { mutableStateOf<Writer?>(null) }
    var accountOpen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var avatarGlyph by remember(accountState.user?.id) {
        mutableStateOf(
            accountState.user?.id?.let(application.userDiscoveryPrefsRepository::getAvatarGlyph)
                ?: AvatarGlyph.BOOK
        )
    }

    val activeGenre = selectedGenre
    val activeWriter = selectedWriter
    val destination = when {
        accountOpen -> AppDestination.Account
        settingsOpen -> AppDestination.Settings
        selectedStory != null && state.isReaderOpen -> AppDestination.StoryReader(selectedStory.id)
        selectedStory != null -> AppDestination.StoryDetail(selectedStory.id)
        activeGenre != null -> AppDestination.GenreDetail(activeGenre)
        activeWriter != null -> AppDestination.AuthorDetail(activeWriter)
        else -> AppDestination.Tabs(selectedTab)
    }

    LaunchedEffect(accountState.user?.id) {
        viewModel.setShelfOwner(accountState.user?.id)
    }

    LaunchedEffect(accountOpen) {
        if (accountOpen && accountState.user != null) {
            accountViewModel.refreshPublishedStories()
        }
    }

    LaunchedEffect(state.lastPublishedStory?.id) {
        if (state.lastPublishedStory != null) {
            accountViewModel.refreshPublishedStories()
        }
    }

    LaunchedEffect(deepLinkUri) {
        val parsed = FableDeepLink.parse(deepLinkUri)
        if (parsed != null) {
            accountOpen = false
            settingsOpen = false
            selectedGenre = null
            when (parsed) {
                is FableDeepLink.Story -> {
                    selectedWriter = null
                    viewModel.openStoryById(parsed.storyId)
                }
                is FableDeepLink.AuthorProfile -> {
                    val matchedWriter = state.writers.firstOrNull {
                        it.name.equals(parsed.handle, ignoreCase = true)
                    } ?: Writer(id = parsed.handle, name = parsed.handle)
                    selectedWriter = matchedWriter
                }
            }
            onConsumeDeepLink()
        }
    }

    LaunchedEffect(selectedTab, accountState.user?.id) {
        if (selectedTab == 3 && accountState.user != null) viewModel.refreshReadingStats()
    }

    LaunchedEffect(settingsOpen) {
        if (settingsOpen) {
            settingsViewModel.refreshCacheSize()
            settingsViewModel.refreshReaderPreferences()
        }
    }

    LaunchedEffect(state.publishNoticeMessage) {
        state.publishNoticeMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (destination is AppDestination.Tabs) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tabs.forEachIndexed { index, (label, icon) ->
                                val isSelected = selectedTab == index
                                val iconTint by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    animationSpec = tween(180),
                                    label = "tabTint"
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {
                                                if (selectedTab != index) performLightHaptic()
                                                selectedTab = index
                                            }
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                else Color.Transparent
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = iconTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = iconTint
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        BackHandler(enabled = accountOpen, onBack = { accountOpen = false })
        BackHandler(enabled = settingsOpen && !accountOpen, onBack = { settingsOpen = false })
        BackHandler(
            enabled = selectedStory != null && !accountOpen && !settingsOpen,
            onBack = viewModel::navigateBackFromStory
        )
        BackHandler(
            enabled = selectedGenre != null && selectedStory == null && !accountOpen && !settingsOpen,
            onBack = { selectedGenre = null }
        )
        BackHandler(
            enabled = selectedWriter != null && selectedGenre == null && selectedStory == null && !accountOpen && !settingsOpen,
            onBack = {
                selectedWriter = null
                viewModel.clearAuthorSearch()
            }
        )

        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 28 })
                    .togetherWith(fadeOut(tween(150)))
            },
            label = "fableScreenTransition"
        ) { target ->
            when (target) {
                AppDestination.Account -> AccountScreen(
                    modifier = Modifier.padding(innerPadding),
                    state = accountState,
                    activeApiBaseUrl = settingsState.activeServerUrl,
                    avatarGlyph = avatarGlyph,
                    onSelectAvatarGlyph = { glyph ->
                        avatarGlyph = glyph
                        accountState.user?.id?.let { uid ->
                            application.userDiscoveryPrefsRepository.setAvatarGlyph(uid, glyph)
                        }
                    },
                    onBack = { accountOpen = false },
                    onSignIn = accountViewModel::signIn,
                    onRegister = accountViewModel::register,
                    onSaveProfile = accountViewModel::saveProfile,
                    onRequestPasswordReset = accountViewModel::requestPasswordReset,
                    onConfirmPasswordReset = accountViewModel::confirmPasswordReset,
                    onSignOut = accountViewModel::signOut,
                    onDeleteAccount = {
                        val deletedOwnerId = accountState.user?.id
                        accountViewModel.deleteAccount(
                            onDeleted = {
                                accountOpen = false
                                application.writerDraftRepository.clear()
                                if (!deletedOwnerId.isNullOrBlank()) {
                                    application.userDiscoveryPrefsRepository.clearAvatarGlyph(deletedOwnerId)
                                    coroutineScope.launch {
                                        application.storyDao.deleteShelfStatesForOwner(deletedOwnerId)
                                        application.annotationRepository.deleteAllForOwner(deletedOwnerId)
                                        application.readingStatsRepository.clearForOwner(deletedOwnerId)
                                    }
                                }
                            }
                        )
                    },
                    onEditStory = { storyId, title, genre, chapter, synopsis, content, onDone ->
                        viewModel.updatePublishedStory(
                            storyId = storyId,
                            title = title,
                            genre = genre,
                            chapter = chapter,
                            synopsis = synopsis,
                            content = content,
                            onSuccess = { updated ->
                                accountViewModel.onStoryUpdated(updated)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Story updated.") }
                                onDone()
                            },
                            onError = { message ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(message) }
                                onDone()
                            }
                        )
                    },
                    onDeleteStory = { storyId, onDone ->
                        viewModel.deletePublishedStory(
                            storyId = storyId,
                            onSuccess = {
                                accountViewModel.onStoryDeleted(storyId)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Story deleted.") }
                                onDone()
                            },
                            onError = { message ->
                                coroutineScope.launch { snackbarHostState.showSnackbar(message) }
                                onDone()
                            }
                        )
                    },
                    onStorySelected = { story ->
                        accountOpen = false
                        settingsOpen = false
                        selectedTab = 0
                        viewModel.openStory(story)
                    }
                )
                AppDestination.Settings -> SettingsScreen(
                    state = settingsState,
                    onBack = { settingsOpen = false },
                    onAppearanceChanged = settingsViewModel::setAppearance,
                    onReaderPreferencesChanged = { updated ->
                        settingsViewModel.updateReaderPreferences(updated)
                        viewModel.updateReaderPreferences(updated)
                    },
                    onHapticFeedbackChanged = settingsViewModel::setHapticFeedback,
                    onAutoArchiveChanged = settingsViewModel::setAutoArchiveCompleted,
                    onClearImageCache = settingsViewModel::clearImageCache,
                    onSaveCustomServerUrl = settingsViewModel::saveCustomServerUrl,
                    onUseRenderCloudServer = settingsViewModel::useRenderCloudServer,
                    onResetServerUrl = settingsViewModel::resetServerUrl,
                    onClearServerError = settingsViewModel::clearServerError,
                    onRunDiagnostics = settingsViewModel::runDiagnostics,
                    onOpenAccount = {
                        settingsOpen = false
                        accountOpen = true
                    },
                    modifier = Modifier.padding(innerPadding)
                )
                is AppDestination.StoryReader -> {
                    val story = selectedStory
                    if (story != null) {
                        val isManga = story.contentFormat == ContentFormat.MANGA ||
                            story.sourceProvider == SourceProvider.MANGADEX
                        if (isManga) {
                            MangaReaderScreen(
                                modifier = Modifier.padding(innerPadding),
                                story = story,
                                chapters = state.chapters,
                                chapterNumber = state.selectedChapterNumber
                                    ?: state.chapters.firstOrNull()?.chapterNumber
                                    ?: 1,
                                errorMessage = state.errorMessage,
                                onBack = viewModel::navigateBackFromStory,
                                onSelectChapter = viewModel::selectChapter,
                                onSaveProgress = viewModel::saveReadingProgress,
                                onReadingSessionEnded = viewModel::recordReadingSession,
                                onEnsureChapterLoaded = viewModel::ensureChapterLoaded
                            )
                        } else {
                            StoryReaderScreen(
                                modifier = Modifier.padding(innerPadding),
                                story = story,
                                chapters = state.chapters,
                                chapterNumber = state.selectedChapterNumber ?: state.chapters.firstOrNull()?.chapterNumber ?: 1,
                                errorMessage = state.errorMessage,
                                readerPreferences = state.readerPreferences,
                                onBack = viewModel::navigateBackFromStory,
                                onSelectChapter = viewModel::selectChapter,
                                onSaveProgress = viewModel::saveReadingProgress,
                                onReadingSessionEnded = viewModel::recordReadingSession,
                                onReaderPreferencesChanged = viewModel::updateReaderPreferences,
                                onResetReaderPreferences = viewModel::resetReaderPreferences,
                                onEnsureChapterLoaded = viewModel::ensureChapterLoaded,
                                audioNarrator = application.audioNarrator,
                                annotations = state.annotations,
                                onSaveAnnotation = viewModel::saveAnnotation,
                                onDeleteAnnotation = viewModel::deleteAnnotation
                            )
                        }
                    }
                }
                is AppDestination.StoryDetail -> {
                    val story = selectedStory
                    if (story != null) {
                        StoryDetailScreen(
                            modifier = Modifier.padding(innerPadding),
                            story = story,
                            chapters = state.chapters,
                            isLoading = state.isLoadingStory,
                            errorMessage = state.errorMessage,
                            onBack = viewModel::closeStory,
                            onRead = viewModel::startReading,
                            onSelectChapter = viewModel::startReading,
                            onToggleBookmark = {
                                performLightHaptic()
                                viewModel.toggleBookmark(story)
                            }
                        )
                    }
                }
                is AppDestination.GenreDetail -> GenreDetailScreen(
                    genre = target.genre,
                    stories = state.stories,
                    isFollowed = target.genre.name.trim().lowercase() in followedGenres,
                    onBack = { selectedGenre = null },
                    onToggleFollow = { application.userDiscoveryPrefsRepository.toggleFollowGenre(target.genre.name) },
                    onStorySelected = viewModel::openStory,
                    onToggleBookmark = viewModel::toggleBookmark,
                    modifier = Modifier.padding(innerPadding)
                )
                is AppDestination.AuthorDetail -> AuthorDetailScreen(
                    writer = target.writer,
                    works = state.authorSearchResults,
                    isSearching = state.isSearchingAuthor,
                    errorMessage = state.authorSearchError,
                    onBack = {
                        selectedWriter = null
                        viewModel.clearAuthorSearch()
                    },
                    onSearchAuthorWorks = viewModel::searchAuthorWorks,
                    onStorySelected = viewModel::openStory,
                    onToggleBookmark = viewModel::toggleBookmark,
                    modifier = Modifier.padding(innerPadding)
                )
                is AppDestination.Tabs -> when (target.index) {
                    0 -> LibraryScreen(
                        modifier = Modifier.padding(innerPadding),
                        stories = state.stories,
                        genres = state.genres,
                        updateFeed = state.updateFeed,
                        isRefreshing = state.isRefreshing,
                        errorMessage = state.errorMessage,
                        onRefresh = viewModel::refreshCatalog,
                        onAccount = { accountOpen = true },
                        onStorySelected = viewModel::openStory,
                        onToggleBookmark = viewModel::toggleBookmark
                    )
                    1 -> ExploreScreen(
                        modifier = Modifier.padding(innerPadding),
                        stories = state.stories,
                        providerStories = state.providerStories,
                        genres = state.genres,
                        writers = state.writers,
                        followedGenres = followedGenres,
                        isSearchingProvider = state.isSearchingProvider,
                        providerErrorMessage = state.providerErrorMessage,
                        onSearchProvider = viewModel::searchProvider,
                        onGenreSelected = { genre -> selectedGenre = genre },
                        onWriterSelected = { writer -> selectedWriter = writer },
                        onStorySelected = viewModel::openStory,
                        onToggleBookmark = viewModel::toggleBookmark
                    )
                    2 -> WriteScreen(
                        modifier = Modifier.padding(innerPadding),
                        isSignedIn = accountState.user != null,
                        isPublishing = state.isPublishing,
                        publishErrorMessage = state.publishErrorMessage,
                        initialDraft = remember { application.writerDraftRepository.read() },
                        availableGenres = state.genres.map(GenreCategory::name),
                        lastPublishedStory = state.lastPublishedStory,
                        onDraftChanged = application.writerDraftRepository::save,
                        onClearDraft = application.writerDraftRepository::clear,
                        onDismissPublishedStory = viewModel::dismissPublishedStory,
                        onReadPublishedStory = { story ->
                            viewModel.dismissPublishedStory()
                            viewModel.openStory(story)
                        },
                        onSignIn = { accountOpen = true },
                        onPublish = { title, genre, chapter, synopsis, content ->
                            viewModel.publishStory(
                                title = title,
                                genre = genre,
                                synopsis = synopsis,
                                content = content,
                                chapter = chapter
                            )
                        }
                    )
                    else -> ShelfScreen(
                        modifier = Modifier.padding(innerPadding),
                        stories = state.shelfStories,
                        readingStats = state.readingStats,
                        showReadingStats = accountState.user != null,
                        autoArchiveCompleted = settingsState.appSettings.autoArchiveCompleted,
                        onStorySelected = viewModel::openStory,
                        onToggleBookmark = viewModel::toggleBookmark,
                        onOpenAccount = { accountOpen = true },
                        onOpenSettings = { settingsOpen = true }
                    )
                }
            }
        }
    }
}
