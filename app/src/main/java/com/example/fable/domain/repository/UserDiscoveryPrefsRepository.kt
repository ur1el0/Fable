package com.example.fable.domain.repository

import com.example.fable.domain.model.AvatarGlyph
import kotlinx.coroutines.flow.StateFlow

interface UserDiscoveryPrefsRepository {
    val followedGenres: StateFlow<Set<String>>
    fun toggleFollowGenre(genreName: String): Boolean
    fun isGenreFollowed(genreName: String): Boolean
    fun getAvatarGlyph(userId: String): AvatarGlyph
    fun setAvatarGlyph(userId: String, glyph: AvatarGlyph)
    fun clearAvatarGlyph(userId: String)
}
