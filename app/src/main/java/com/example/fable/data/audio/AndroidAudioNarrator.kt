package com.example.fable.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.fable.domain.audio.AudioNarrator
import com.example.fable.domain.model.NarratorRate
import com.example.fable.domain.model.NarratorState
import com.example.fable.domain.model.NarratorVoice
import com.example.fable.domain.reading.SpeechChunk
import com.example.fable.domain.reading.SpeechChunker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

class AndroidAudioNarrator(
    context: Context
) : AudioNarrator {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val mutableState = MutableStateFlow(
        NarratorState(
            selectedVoiceId = preferences.getString(KEY_VOICE_ID, null),
            playbackRate = NarratorRate.clamp(preferences.getFloat(KEY_PLAYBACK_RATE, 1.0f))
        )
    )
    override val state: StateFlow<NarratorState> = mutableState.asStateFlow()

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var isInitializingTts = false
    private var mediaSession: MediaSession? = null
    private var focusRequest: AudioFocusRequest? = null

    private var chunks: List<SpeechChunk> = emptyList()
    private var currentChunkIndex = 0
    private var playbackGeneration = 0L

    private var activeStoryTitle: String = ""
    private var activeStoryAuthor: String = ""
    private var activeChapterTitle: String = ""
    private var pendingPlayRequest: PendingPlayback? = null

    private data class PendingPlayback(
        val storyId: String,
        val storyTitle: String,
        val storyAuthor: String,
        val chapterNumber: Int,
        val chapterTitle: String,
        val text: String
    )

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        mainHandler.post {
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    if (mutableState.value.isPlaying) {
                        pause()
                    }
                }
            }
        }
    }

    override fun togglePlayback(
        storyId: String,
        storyTitle: String,
        storyAuthor: String,
        chapterNumber: Int,
        chapterTitle: String,
        text: String
    ) {
        mainHandler.post {
            val current = mutableState.value
            val sameTarget = current.activeStoryId == storyId && current.activeChapterNumber == chapterNumber
            if (sameTarget && current.isPlaying) {
                pause()
                return@post
            }
            if (sameTarget && current.isPaused && chunks.isNotEmpty()) {
                resume()
                return@post
            }

            if (text.isBlank()) {
                mutableState.update { it.copy(errorMessage = "No readable text in this chapter.") }
                return@post
            }

            val request = PendingPlayback(
                storyId = storyId,
                storyTitle = storyTitle,
                storyAuthor = storyAuthor,
                chapterNumber = chapterNumber,
                chapterTitle = chapterTitle,
                text = text
            )
            if (!isTtsReady) {
                pendingPlayRequest = request
                mutableState.update {
                    it.copy(
                        isInitializing = true,
                        activeStoryId = storyId,
                        activeChapterNumber = chapterNumber,
                        errorMessage = null
                    )
                }
                ensureTtsInitialized()
            } else {
                startPlayback(request)
            }
        }
    }

    override fun pause() {
        mainHandler.post {
            val current = mutableState.value
            if (!current.isPlaying) return@post
            playbackGeneration++
            tts?.stop()
            abandonAudioFocus()
            mutableState.update { it.copy(isPlaying = false, isPaused = true, errorMessage = null) }
            updateMediaSessionPlaybackState(PlaybackState.STATE_PAUSED)
        }
    }

    override fun resume() {
        mainHandler.post {
            val current = mutableState.value
            if (!current.isPaused || chunks.isEmpty()) return@post
            if (!isTtsReady) {
                ensureTtsInitialized()
                return@post
            }
            if (!requestAudioFocus()) {
                mutableState.update { it.copy(errorMessage = "Audio focus is currently unavailable.") }
                return@post
            }
            mutableState.update { it.copy(isPlaying = true, isPaused = false, errorMessage = null) }
            updateMediaSessionMetadata()
            updateMediaSessionPlaybackState(PlaybackState.STATE_PLAYING)
            speakCurrentChunk()
        }
    }

    override fun stop() {
        mainHandler.post {
            stopInternal()
        }
    }

    override fun setPlaybackRate(rate: Float) {
        val clamped = NarratorRate.clamp(rate)
        mainHandler.post {
            preferences.edit().putFloat(KEY_PLAYBACK_RATE, clamped).apply()
            mutableState.update { it.copy(playbackRate = clamped) }
            if (mutableState.value.isPlaying && isTtsReady && chunks.isNotEmpty()) {
                playbackGeneration++
                tts?.stop()
                updateMediaSessionPlaybackState(PlaybackState.STATE_PLAYING)
                speakCurrentChunk()
            }
        }
    }

    override fun selectVoice(voiceId: String) {
        mainHandler.post {
            preferences.edit().putString(KEY_VOICE_ID, voiceId).apply()
            mutableState.update { it.copy(selectedVoiceId = voiceId) }
            applySelectedVoiceToEngine()
            if (mutableState.value.isPlaying && isTtsReady && chunks.isNotEmpty()) {
                playbackGeneration++
                tts?.stop()
                speakCurrentChunk()
            }
        }
    }

    override fun loadVoices() {
        mainHandler.post {
            if (isTtsReady) {
                publishAvailableVoices()
            } else {
                ensureTtsInitialized()
            }
        }
    }

    override fun release() {
        mainHandler.post {
            stopInternal()
            mediaSession?.release()
            mediaSession = null
            tts?.shutdown()
            tts = null
            isTtsReady = false
            isInitializingTts = false
            pendingPlayRequest = null
        }
    }

    private fun ensureTtsInitialized() {
        if (tts != null || isInitializingTts) return
        isInitializingTts = true
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(appContext) { status ->
            mainHandler.post {
                isInitializingTts = false
                if (tts !== engine) {
                    engine.shutdown()
                    return@post
                }
                if (status != TextToSpeech.SUCCESS) {
                    isTtsReady = false
                    pendingPlayRequest = null
                    mutableState.update {
                        it.copy(
                            isInitializing = false,
                            isPlaying = false,
                            isPaused = false,
                            errorMessage = "Text-to-speech is unavailable on this device."
                        )
                    }
                    return@post
                }

                isTtsReady = true
                configureUtteranceListener(engine)
                publishAvailableVoices()
                applySelectedVoiceToEngine()

                val pending = pendingPlayRequest
                pendingPlayRequest = null
                if (pending != null) {
                    startPlayback(pending)
                } else {
                    mutableState.update { it.copy(isInitializing = false) }
                }
            }
        }
        tts = engine
    }

    private fun configureUtteranceListener(engine: TextToSpeech) {
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val parsed = parseUtteranceId(utteranceId) ?: return
                mainHandler.post {
                    if (parsed.first != playbackGeneration) return@post
                    val chunk = chunks.getOrNull(parsed.second) ?: return@post
                    currentChunkIndex = parsed.second
                    mutableState.update {
                        it.copy(
                            isInitializing = false,
                            isPlaying = true,
                            isPaused = false,
                            activeCharRange = chunk.startOffset until chunk.endOffset
                        )
                    }
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                val parsed = parseUtteranceId(utteranceId) ?: return
                mainHandler.post {
                    if (parsed.first != playbackGeneration) return@post
                    val chunk = chunks.getOrNull(parsed.second) ?: return@post
                    val absStart = (chunk.startOffset + start).coerceIn(chunk.startOffset, chunk.endOffset)
                    val absEnd = (chunk.startOffset + end).coerceIn(absStart, chunk.endOffset)
                    if (absEnd > absStart) {
                        mutableState.update { it.copy(activeCharRange = absStart until absEnd) }
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                val parsed = parseUtteranceId(utteranceId) ?: return
                mainHandler.post {
                    if (parsed.first != playbackGeneration) return@post
                    val nextIndex = parsed.second + 1
                    if (nextIndex < chunks.size) {
                        currentChunkIndex = nextIndex
                        speakCurrentChunk()
                    } else {
                        finishPlayback()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleUtteranceError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleUtteranceError(utteranceId)
            }
        })
    }

    private fun handleUtteranceError(utteranceId: String?) {
        val parsed = parseUtteranceId(utteranceId)
        mainHandler.post {
            if (parsed != null && parsed.first != playbackGeneration) return@post
            playbackGeneration++
            abandonAudioFocus()
            updateMediaSessionPlaybackState(PlaybackState.STATE_STOPPED)
            mediaSession?.isActive = false
            mutableState.update {
                it.copy(
                    isPlaying = false,
                    isPaused = false,
                    isInitializing = false,
                    activeCharRange = null,
                    errorMessage = "Unable to play chapter audio."
                )
            }
        }
    }

    private fun startPlayback(request: PendingPlayback) {
        val maxLen = TextToSpeech.getMaxSpeechInputLength().coerceIn(400, 1200)
        val builtChunks = SpeechChunker.chunk(request.text, maxChunkLength = maxLen)
        if (builtChunks.isEmpty()) {
            mutableState.update {
                it.copy(
                    isInitializing = false,
                    errorMessage = "No readable text in this chapter."
                )
            }
            return
        }
        if (!requestAudioFocus()) {
            mutableState.update {
                it.copy(
                    isInitializing = false,
                    errorMessage = "Audio focus is currently unavailable."
                )
            }
            return
        }

        playbackGeneration++
        tts?.stop()
        chunks = builtChunks
        currentChunkIndex = 0
        activeStoryTitle = request.storyTitle
        activeStoryAuthor = request.storyAuthor
        activeChapterTitle = request.chapterTitle

        mutableState.update {
            it.copy(
                isInitializing = false,
                isPlaying = true,
                isPaused = false,
                activeStoryId = request.storyId,
                activeChapterNumber = request.chapterNumber,
                activeCharRange = builtChunks.first().let { chunk -> chunk.startOffset until chunk.endOffset },
                errorMessage = null
            )
        }

        ensureMediaSession()
        updateMediaSessionMetadata()
        updateMediaSessionPlaybackState(PlaybackState.STATE_PLAYING)
        speakCurrentChunk()
    }

    private fun speakCurrentChunk() {
        val engine = tts ?: return
        val chunk = chunks.getOrNull(currentChunkIndex) ?: run {
            finishPlayback()
            return
        }
        applySelectedVoiceToEngine()
        engine.setPitch(0.95f)
        engine.setSpeechRate(mutableState.value.playbackRate)
        val utteranceId = "fable_${playbackGeneration}_${chunk.index}"
        val result = engine.speak(chunk.text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            handleUtteranceError(utteranceId)
        }
    }

    private fun finishPlayback() {
        playbackGeneration++
        chunks = emptyList()
        currentChunkIndex = 0
        abandonAudioFocus()
        updateMediaSessionPlaybackState(PlaybackState.STATE_STOPPED)
        mediaSession?.isActive = false
        mutableState.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                isInitializing = false,
                activeStoryId = null,
                activeChapterNumber = null,
                activeCharRange = null
            )
        }
    }

    private fun stopInternal() {
        playbackGeneration++
        pendingPlayRequest = null
        tts?.stop()
        chunks = emptyList()
        currentChunkIndex = 0
        abandonAudioFocus()
        updateMediaSessionPlaybackState(PlaybackState.STATE_STOPPED)
        mediaSession?.isActive = false
        mutableState.update {
            it.copy(
                isPlaying = false,
                isPaused = false,
                isInitializing = false,
                activeStoryId = null,
                activeChapterNumber = null,
                activeCharRange = null,
                errorMessage = null
            )
        }
    }

    private fun publishAvailableVoices() {
        val engine = tts ?: return
        val rawVoices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val englishVoices = rawVoices.filter { it.locale?.language.equals("en", ignoreCase = true) }
        val pool = if (englishVoices.isNotEmpty()) englishVoices else rawVoices
        val mapped = pool
            .sortedWith(
                compareBy<Voice>(
                    { it.isNetworkConnectionRequired },
                    { -(if (it.quality >= Voice.QUALITY_HIGH) 1 else 0) },
                    { it.locale?.toLanguageTag().orEmpty() },
                    { it.name }
                )
            )
            .map { voice ->
                val localeTag = voice.locale?.toLanguageTag().orEmpty()
                val localeDisplay = voice.locale?.displayName?.takeIf(String::isNotBlank) ?: localeTag
                NarratorVoice(
                    id = voice.name,
                    displayName = formatVoiceName(voice, localeDisplay),
                    localeTag = localeTag,
                    isNetworkRequired = voice.isNetworkConnectionRequired,
                    isHighQuality = voice.quality >= Voice.QUALITY_HIGH
                )
            }
        mutableState.update { it.copy(availableVoices = mapped) }
    }

    private fun formatVoiceName(voice: Voice, localeDisplay: String): String {
        val suffix = voice.name.substringAfterLast('-').substringAfterLast('#')
        return if (suffix.isNotBlank() && suffix.length <= 16) {
            "$localeDisplay ($suffix)"
        } else {
            localeDisplay
        }
    }

    private fun applySelectedVoiceToEngine() {
        val engine = tts ?: return
        val selectedId = mutableState.value.selectedVoiceId
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val chosen = selectedId?.let { id -> voices.firstOrNull { it.name == id } }
        if (chosen != null) {
            engine.voice = chosen
        } else {
            val langResult = engine.setLanguage(Locale.getDefault())
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
        }
    }

    private fun ensureMediaSession() {
        if (mediaSession != null) {
            mediaSession?.isActive = true
            return
        }
        val session = MediaSession(appContext, "FableAudioNarrator").apply {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                @Suppress("DEPRECATION")
                setFlags(
                    MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                        MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
                )
            }
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    resume()
                }

                override fun onPause() {
                    pause()
                }

                override fun onStop() {
                    stop()
                }
            }, mainHandler)
            isActive = true
        }
        mediaSession = session
    }

    private fun updateMediaSessionMetadata() {
        val session = mediaSession ?: return
        val chapterNumber = mutableState.value.activeChapterNumber
        val title = if (chapterNumber != null) {
            "$activeStoryTitle • Ch. $chapterNumber"
        } else {
            activeStoryTitle
        }
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, activeStoryAuthor)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, activeChapterTitle)
            .build()
        session.setMetadata(metadata)
    }

    private fun updateMediaSessionPlaybackState(stateCode: Int) {
        val session = mediaSession ?: return
        val rate = if (stateCode == PlaybackState.STATE_PLAYING) mutableState.value.playbackRate else 0f
        val state = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_STOP
            )
            .setState(stateCode, PlaybackState.PLAYBACK_POSITION_UNKNOWN, rate)
            .build()
        session.setPlaybackState(state)
    }

    private fun requestAudioFocus(): Boolean {
        val manager = audioManager ?: return true
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
                .build()
                .also { focusRequest = it }
            manager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(audioFocusChangeListener)
        }
    }

    private fun parseUtteranceId(utteranceId: String?): Pair<Long, Int>? {
        if (utteranceId.isNullOrBlank() || !utteranceId.startsWith("fable_")) return null
        val parts = utteranceId.split('_')
        if (parts.size != 3) return null
        val generation = parts[1].toLongOrNull() ?: return null
        val index = parts[2].toIntOrNull() ?: return null
        return generation to index
    }

    private companion object {
        const val PREFS_NAME = "fable_narrator_prefs"
        const val KEY_VOICE_ID = "narrator_voice_id"
        const val KEY_PLAYBACK_RATE = "narrator_playback_rate"
    }
}
