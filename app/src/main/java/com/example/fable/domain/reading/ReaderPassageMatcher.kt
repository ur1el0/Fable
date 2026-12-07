package com.example.fable.domain.reading

import com.example.fable.domain.model.Chapter
import com.example.fable.domain.model.InBookSearchMatch
import com.example.fable.domain.model.StoryAnnotation

object ReaderPassageMatcher {
    private val PARAGRAPH_SPLIT = Regex("\\n\\s*\\n")

    fun paragraphs(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split(PARAGRAPH_SPLIT)
            .map(String::trim)
            .filter(String::isNotEmpty)
    }

    fun generateSnippet(query: String, text: String, contextRadius: Int = 45): String {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return text.take(contextRadius * 2)
        val matchIndex = text.indexOf(trimmedQuery, ignoreCase = true)
        if (matchIndex < 0) return text.take(contextRadius * 2)

        val start = (matchIndex - contextRadius).coerceAtLeast(0)
        val end = (matchIndex + trimmedQuery.length + contextRadius).coerceAtMost(text.length)
        val core = text.substring(start, end).replace('\n', ' ').trim()
        return buildString {
            if (start > 0) append("...")
            append(core)
            if (end < text.length) append("...")
        }
    }

    fun search(
        query: String,
        chapters: List<Chapter>,
        fallbackText: String = "",
        fallbackTitle: String = "Chapter 1",
        maxResults: Int = 100
    ): List<InBookSearchMatch> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || maxResults <= 0) return emptyList()

        val matches = mutableListOf<InBookSearchMatch>()
        if (chapters.isNotEmpty()) {
            val ordered = chapters.sortedBy(Chapter::chapterNumber)
            for ((chapIdx, chapter) in ordered.withIndex()) {
                val body = chapter.content.takeIf(String::isNotBlank)
                    ?: fallbackText.takeIf { chapter.chapterNumber == 1 }.orEmpty()
                val paras = paragraphs(body)
                val chapterTitle = chapter.title.ifBlank { "Chapter ${chapter.chapterNumber}" }
                for ((paraIdx, para) in paras.withIndex()) {
                    if (para.contains(trimmed, ignoreCase = true)) {
                        matches += InBookSearchMatch(
                            chapterIndex = chapIdx,
                            chapterNumber = chapter.chapterNumber,
                            chapterTitle = chapterTitle,
                            paragraphIndex = paraIdx,
                            snippet = generateSnippet(trimmed, para),
                            matchedText = trimmed
                        )
                        if (matches.size >= maxResults) return matches
                    }
                }
            }
        } else {
            val paras = paragraphs(fallbackText)
            for ((paraIdx, para) in paras.withIndex()) {
                if (para.contains(trimmed, ignoreCase = true)) {
                    matches += InBookSearchMatch(
                        chapterIndex = 0,
                        chapterNumber = 1,
                        chapterTitle = fallbackTitle,
                        paragraphIndex = paraIdx,
                        snippet = generateSnippet(trimmed, para),
                        matchedText = trimmed
                    )
                    if (matches.size >= maxResults) return matches
                }
            }
        }
        return matches
    }

    fun exportAnnotationsAsMarkdown(
        storyTitle: String,
        storyAuthor: String,
        annotations: List<StoryAnnotation>
    ): String {
        val sorted = annotations.sortedWith(
            compareBy<StoryAnnotation>(
                { it.chapterNumber },
                { it.paragraphIndex },
                { it.createdAtUtc }
            )
        )
        return buildString {
            appendLine("# Highlights & Marginalia: $storyTitle")
            if (storyAuthor.isNotBlank()) {
                appendLine("**Author:** $storyAuthor")
            }
            appendLine("**Total Highlights:** ${sorted.size}")
            appendLine()
            appendLine("---")
            var currentChapter: Int? = null
            for (annotation in sorted) {
                if (annotation.chapterNumber != currentChapter) {
                    currentChapter = annotation.chapterNumber
                    appendLine()
                    appendLine("## Chapter $currentChapter")
                    appendLine()
                }
                appendLine("> “${annotation.selectedText.trim()}”")
                appendLine(">")
                appendLine("> — *${annotation.color.displayName} highlight*")
                val trimmedNote = annotation.note.trim()
                if (trimmedNote.isNotEmpty()) {
                    appendLine()
                    appendLine("*Note: $trimmedNote*")
                }
                appendLine()
                appendLine("---")
            }
        }
    }
}
