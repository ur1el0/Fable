package com.example.fable.domain.audio

import com.example.fable.domain.model.NarratorState
import kotlinx.coroutines.flow.StateFlow

interface AudioNarrator {
    val state: StateFlow<NarratorState>

    fun togglePlayback(
        storyId: String,
        storyTitle: String,
        storyAuthor: String,
        chapterNumber: Int,
        chapterTitle: String,
        text: String
    )

    fun pause()
    fun resume()
    fun stop()
    fun setPlaybackRate(rate: Float)
    fun selectVoice(voiceId: String)
    fun loadVoices()
    fun release()
}
