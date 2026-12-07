package com.example.fable.domain.reading

import com.example.fable.domain.model.Chapter
import com.example.fable.domain.model.HighlightColor
import com.example.fable.domain.model.StoryAnnotation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderPassageMatcherTest {
    @Test
    fun splitsParagraphsAndGeneratesBoundedSnippets() {
        val text = "First paragraph.\r\n\r\nSecond paragraph has a hidden lantern in the middle of a very long sentence.\n\nThird."
        val paras = ReaderPassageMatcher.paragraphs(text)
        assertEquals(3, paras.size)
        assertEquals("First paragraph.", paras[0])
        assertEquals("Third.", paras[2])

        val snippet = ReaderPassageMatcher.generateSnippet("lantern", paras[1], contextRadius = 12)
        assertTrue(snippet.startsWith("..."))
        assertTrue(snippet.endsWith("..."))
        assertTrue(snippet.contains("lantern"))
    }

    @Test
    fun searchesMultiChapterAndFallbackTextWithMaxCap() {
        val chapters = listOf(
            Chapter("c1", "s1", 1, "Dawn", "Lantern by the shore.\n\nQuiet waves."),
            Chapter("c2", "s1", 2, "Dusk", "Another lantern glows.")
        )
        assertTrue(ReaderPassageMatcher.search("   ", chapters).isEmpty())

        val matches = ReaderPassageMatcher.search("lantern", chapters)
        assertEquals(2, matches.size)
        assertEquals(1, matches[0].chapterNumber)
        assertEquals(0, matches[0].paragraphIndex)
        assertEquals("Dawn", matches[0].chapterTitle)
        assertEquals(2, matches[1].chapterNumber)

        val capped = ReaderPassageMatcher.search("lantern", chapters, maxResults = 1)
        assertEquals(1, capped.size)

        val fallbackMatches = ReaderPassageMatcher.search(
            query = "ember",
            chapters = emptyList(),
            fallbackText = "Cold ash.\n\nBright ember.",
            fallbackTitle = "Prologue"
        )
        assertEquals(1, fallbackMatches.size)
        assertEquals(1, fallbackMatches.single().paragraphIndex)
        assertEquals("Prologue", fallbackMatches.single().chapterTitle)
    }

    @Test
    fun exportsAnnotationsSortedByChapterAndParagraphAsMarkdown() {
        val annotations = listOf(
            StoryAnnotation("a2", "u1", "s1", 2, 0, "Chapter two quote", "", HighlightColor.SAGE, "2026-01-02T00:00:00Z"),
            StoryAnnotation("a1", "u1", "s1", 1, 1, "Opening passage", "Favorite line", HighlightColor.TERRACOTTA, "2026-01-01T00:00:00Z")
        )

        val markdown = ReaderPassageMatcher.exportAnnotationsAsMarkdown("The Fable", "Jane Doe", annotations)
        assertTrue(markdown.contains("# Highlights & Marginalia: The Fable"))
        assertTrue(markdown.contains("**Author:** Jane Doe"))
        assertTrue(markdown.contains("## Chapter 1"))
        assertTrue(markdown.contains("> “Opening passage”"))
        assertTrue(markdown.contains("*Note: Favorite line*"))
        assertTrue(markdown.indexOf("## Chapter 1") < markdown.indexOf("## Chapter 2"))
    }
}
