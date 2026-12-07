package com.example.fable.domain.reading

data class SpeechChunk(
    val index: Int,
    val startOffset: Int,
    val endOffset: Int,
    val text: String
)

object SpeechChunker {
    fun chunk(text: String, maxChunkLength: Int = 1200): List<SpeechChunk> {
        require(maxChunkLength > 0) { "maxChunkLength must be positive" }
        if (text.isBlank()) return emptyList()

        val rawRanges = mutableListOf<IntRange>()
        var segmentStart = 0
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val isNewlineBoundary = ch == '\n'
            val isSentenceBoundary = (ch == '.' || ch == '!' || ch == '?') &&
                (i == text.lastIndex || text[i + 1].isWhitespace())
            if (isNewlineBoundary || isSentenceBoundary) {
                val endInclusive = if (isNewlineBoundary) i - 1 else i
                if (endInclusive >= segmentStart) {
                    rawRanges += segmentStart..endInclusive
                }
                segmentStart = i + 1
            }
            i++
        }
        if (segmentStart < text.length) {
            rawRanges += segmentStart..text.lastIndex
        }

        val chunks = mutableListOf<SpeechChunk>()
        for (range in rawRanges) {
            var start = range.first
            var end = range.last + 1
            while (start < end && text[start].isWhitespace()) start++
            while (end > start && text[end - 1].isWhitespace()) end--
            if (start >= end) continue

            splitSpanIfNeeded(text, start, end, maxChunkLength, chunks)
        }
        return chunks
    }

    private fun splitSpanIfNeeded(
        text: String,
        spanStart: Int,
        spanEnd: Int,
        maxChunkLength: Int,
        out: MutableList<SpeechChunk>
    ) {
        var cursor = spanStart
        while (cursor < spanEnd) {
            while (cursor < spanEnd && text[cursor].isWhitespace()) cursor++
            if (cursor >= spanEnd) break

            val remaining = spanEnd - cursor
            if (remaining <= maxChunkLength) {
                var end = spanEnd
                while (end > cursor && text[end - 1].isWhitespace()) end--
                if (end > cursor) {
                    out += SpeechChunk(out.size, cursor, end, text.substring(cursor, end))
                }
                break
            }

            val hardLimit = cursor + maxChunkLength
            var splitPos = -1
            for (pos in hardLimit downTo (cursor + 1)) {
                if (text[pos].isWhitespace()) {
                    splitPos = pos
                    break
                }
            }
            val rawEnd = if (splitPos > cursor) splitPos else hardLimit
            var trimmedEnd = rawEnd
            while (trimmedEnd > cursor && text[trimmedEnd - 1].isWhitespace()) trimmedEnd--
            if (trimmedEnd > cursor) {
                out += SpeechChunk(out.size, cursor, trimmedEnd, text.substring(cursor, trimmedEnd))
            }
            cursor = rawEnd
        }
    }
}
