package com.example.fable.domain.reading

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechChunkerTest {
    @Test
    fun splitsSentencesAndLinesWithExactSubstringOffsets() {
        val text = "First sentence here. Second sentence!\n\nThird question? Final line"
        val chunks = SpeechChunker.chunk(text)

        assertEquals(4, chunks.size)
        assertEquals(listOf("First sentence here.", "Second sentence!", "Third question?", "Final line"), chunks.map { it.text })
        chunks.forEachIndexed { index, chunk ->
            assertEquals(index, chunk.index)
            assertEquals(chunk.text, text.substring(chunk.startOffset, chunk.endOffset))
        }
    }

    @Test
    fun wrapsLongSegmentsOnWhitespaceWithinMaxLengthAndHandlesBlankInput() {
        assertTrue(SpeechChunker.chunk("   \n\t ").isEmpty())

        val text = (1..30).joinToString(" ") { "word$it" }
        val chunks = SpeechChunker.chunk(text, maxChunkLength = 40)

        assertTrue(chunks.size > 1)
        chunks.forEach { chunk ->
            assertTrue("Chunk exceeded max length: ${chunk.text.length}", chunk.text.length <= 40)
            assertEquals(chunk.text, text.substring(chunk.startOffset, chunk.endOffset))
        }
    }
}
