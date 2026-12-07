package com.example.fable.domain.reading

import kotlin.math.ceil
import kotlin.math.max

class PacingEngine(
    private val alpha: Double = 0.25,
    initialWpm: Double = 200.0
) {
    var currentWpm: Double = initialWpm
        private set

    private var lastPageTurnMs: Long? = null

    fun startSession(nowMs: Long) {
        lastPageTurnMs = nowMs
    }

    fun recordPageTurn(wordsOnPage: Int, nowMs: Long) {
        val previous = lastPageTurnMs
        lastPageTurnMs = nowMs
        if (previous == null || wordsOnPage <= 0) return

        val elapsedMs = nowMs - previous
        if (elapsedMs < MIN_PAGE_READ_MS) return

        val clampedSeconds = elapsedMs.coerceAtMost(MAX_PAGE_READ_MS) / 1000.0
        val instantaneousWpm = wordsOnPage / (clampedSeconds / 60.0)
        if (instantaneousWpm < MIN_VALID_WPM || instantaneousWpm > MAX_VALID_WPM) return

        currentWpm = (alpha * instantaneousWpm) + ((1.0 - alpha) * currentWpm)
    }

    fun recordReadingPace(wordsRead: Int, elapsedSeconds: Double) {
        if (wordsRead <= 0 || elapsedSeconds <= 0.0) return
        val instantaneousWpm = wordsRead / (elapsedSeconds / 60.0)
        val clampedWpm = instantaneousWpm.coerceIn(MIN_RECORDED_WPM, MAX_VALID_WPM)
        currentWpm = (alpha * clampedWpm) + ((1.0 - alpha) * currentWpm)
    }

    fun estimatedMinutesRemaining(remainingWords: Int): Int {
        if (remainingWords <= 0) return 0
        val minutes = remainingWords / max(MIN_ESTIMATED_WPM, currentWpm)
        return max(1, ceil(minutes).toInt())
    }

    companion object {
        private const val MIN_PAGE_READ_MS = 3_000L
        private const val MAX_PAGE_READ_MS = 180_000L
        private const val MIN_VALID_WPM = 50.0
        private const val MIN_RECORDED_WPM = 100.0
        private const val MAX_VALID_WPM = 600.0
        private const val MIN_ESTIMATED_WPM = 80.0
        private val WORD_REGEX = Regex("[\\p{L}\\p{N}']+")

        fun countWords(text: String): Int {
            if (text.isBlank()) return 0
            return WORD_REGEX.findAll(text).count()
        }
    }
}
