package com.example.fable.domain.model

enum class AvatarGlyph(val id: String, val label: String) {
    BOOK("book", "Book"),
    QUILL("quill", "Writer"),
    COMPASS("compass", "Explorer"),
    STAR("star", "Star"),
    SPARK("spark", "Thinker"),
    PALETTE("palette", "Artist"),
    COFFEE("coffee", "Cafe"),
    MOON("moon", "Night Owl");

    companion object {
        fun fromId(id: String?): AvatarGlyph = entries.firstOrNull { it.id == id } ?: BOOK
    }
}
