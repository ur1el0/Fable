package com.example.fable.domain.model

data class NarratorVoice(
    val id: String,
    val displayName: String,
    val localeTag: String,
    val isNetworkRequired: Boolean,
    val isHighQuality: Boolean
)

data class NarratorState(
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isInitializing: Boolean = false,
    val playbackRate: Float = 1.0f,
    val activeStoryId: String? = null,
    val activeChapterNumber: Int? = null,
    val activeCharRange: IntRange? = null,
    val selectedVoiceId: String? = null,
    val availableVoices: List<NarratorVoice> = emptyList(),
    val errorMessage: String? = null
)

object NarratorRate {
    const val MIN = 0.75f
    const val MAX = 1.75f
    val PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f)

    fun clamp(rate: Float): Float = rate.coerceIn(MIN, MAX)

    fun nextPreset(current: Float): Float =
        PRESETS.firstOrNull { it > current + 0.01f } ?: PRESETS.first()
}
