package com.example.fable.domain.model

enum class HighlightColor(
    val displayName: String,
    val argb: Long
) {
    TERRACOTTA("Terracotta", 0xFFD96B43L),
    AMBER("Amber", 0xFFE6A13EL),
    SAGE("Sage", 0xFF5B9A74L),
    SKY("Sky", 0xFF4A8FE7L),
    PLUM("Plum", 0xFF9C6ADEL);

    companion object {
        fun fromWireValue(value: String?): HighlightColor =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: TERRACOTTA
    }
}

data class StoryAnnotation(
    val id: String,
    val ownerId: String,
    val storyId: String,
    val chapterNumber: Int,
    val paragraphIndex: Int,
    val selectedText: String,
    val note: String = "",
    val color: HighlightColor = HighlightColor.TERRACOTTA,
    val createdAtUtc: String = "",
    val updatedAtUtc: String = ""
)

data class InBookSearchMatch(
    val chapterIndex: Int,
    val chapterNumber: Int,
    val chapterTitle: String,
    val paragraphIndex: Int,
    val snippet: String,
    val matchedText: String
)
