package com.example.fable.data.local

import android.content.Context
import com.example.fable.domain.model.AvatarGlyph
import com.example.fable.domain.repository.UserDiscoveryPrefsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SharedPreferencesUserDiscoveryPrefsRepository(
    context: Context
) : UserDiscoveryPrefsRepository {
    private val preferences = context.getSharedPreferences(PREFERENCES_FILE, Context.MODE_PRIVATE)
    private val mutableFollowedGenres = MutableStateFlow(readFollowedGenres())

    override val followedGenres: StateFlow<Set<String>> = mutableFollowedGenres.asStateFlow()

    override fun toggleFollowGenre(genreName: String): Boolean {
        val normalized = normalizeGenre(genreName)
        if (normalized.isEmpty()) return false
        val updated = mutableFollowedGenres.value.toMutableSet()
        val nowFollowed = if (updated.contains(normalized)) {
            updated.remove(normalized)
            false
        } else {
            updated.add(normalized)
            true
        }
        val immutableCopy = updated.toSet()
        preferences.edit().putStringSet(KEY_FOLLOWED_GENRES, immutableCopy).apply()
        mutableFollowedGenres.value = immutableCopy
        return nowFollowed
    }

    override fun isGenreFollowed(genreName: String): Boolean =
        normalizeGenre(genreName) in mutableFollowedGenres.value

    override fun getAvatarGlyph(userId: String): AvatarGlyph {
        if (userId.isBlank()) return AvatarGlyph.BOOK
        val stored = preferences.getString(avatarKey(userId), null)
        return AvatarGlyph.fromId(stored)
    }

    override fun setAvatarGlyph(userId: String, glyph: AvatarGlyph) {
        if (userId.isBlank()) return
        preferences.edit().putString(avatarKey(userId), glyph.id).apply()
    }

    override fun clearAvatarGlyph(userId: String) {
        if (userId.isBlank()) return
        preferences.edit().remove(avatarKey(userId)).apply()
    }

    private fun readFollowedGenres(): Set<String> =
        preferences.getStringSet(KEY_FOLLOWED_GENRES, emptySet())
            .orEmpty()
            .mapNotNull { it.trim().lowercase().takeIf(String::isNotEmpty) }
            .toSet()

    private fun normalizeGenre(genreName: String): String = genreName.trim().lowercase()

    private fun avatarKey(userId: String): String = "${KEY_AVATAR_PREFIX}${userId.trim()}"

    private companion object {
        const val PREFERENCES_FILE = "fable_discovery_prefs"
        const val KEY_FOLLOWED_GENRES = "followed_genres"
        const val KEY_AVATAR_PREFIX = "avatar_glyph_"
    }
}
