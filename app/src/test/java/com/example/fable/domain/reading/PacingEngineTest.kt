package com.example.fable.domain.reading

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PacingEngineTest {
    @Test
    fun ignoresFastSkimsUnderThreeSecondsAndUpdatesEmaOnValidTurn() {
        val engine = PacingEngine(alpha = 0.25, initialWpm = 200.0)
        engine.startSession(nowMs = 1_000L)

        // 1.5s skim should be ignored
        engine.recordPageTurn(wordsOnPage = 150, nowMs = 2_500L)
        assertEquals(200.0, engine.currentWpm, 0.001)

        // 30s for 150 words -> 300 WPM; EMA = 0.25 * 300 + 0.75 * 200 = 225.0
        engine.recordPageTurn(wordsOnPage = 150, nowMs = 32_500L)
        assertEquals(225.0, engine.currentWpm, 0.001)
    }

    @Test
    fun rejectsOutlierSpikesAndClampsRecordReadingPace() {
        val engine = PacingEngine(alpha = 0.25, initialWpm = 200.0)
        engine.startSession(nowMs = 0L)

        // 1000 words in 5s = 12,000 WPM (> 600), ignored
        engine.recordPageTurn(wordsOnPage = 1000, nowMs = 5_000L)
        assertEquals(200.0, engine.currentWpm, 0.001)

        // Clamped to 600 WPM max -> 0.25 * 600 + 0.75 * 200 = 300.0
        engine.recordReadingPace(wordsRead = 1000, elapsedSeconds = 10.0)
        assertEquals(300.0, engine.currentWpm, 0.001)
    }

    @Test
    fun estimatesRemainingMinutesAndCountsUnicodeWords() {
        val engine = PacingEngine(initialWpm = 200.0)
        assertEquals(0, engine.estimatedMinutesRemaining(0))
        assertEquals(1, engine.estimatedMinutesRemaining(50))
        assertEquals(3, engine.estimatedMinutesRemaining(500))

        val words = PacingEngine.countWords("Hello, world!  It's\nchapter 2 — café.")
        assertTrue(words == 6)
    }
}
