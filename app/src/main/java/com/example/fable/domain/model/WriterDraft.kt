package com.example.fable.domain.model

data class WriterDraft(
    val title: String = "",
    val genre: String = "",
    val chapter: String = "",
    val synopsis: String = "",
    val content: String = ""
) {
    val isBlank: Boolean
        get() = title.isBlank() &&
            genre.isBlank() &&
            chapter.isBlank() &&
            synopsis.isBlank() &&
            content.isBlank()
}
