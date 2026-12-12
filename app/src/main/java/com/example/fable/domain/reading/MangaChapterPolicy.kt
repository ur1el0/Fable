package com.example.fable.domain.reading

import com.example.fable.domain.model.Chapter
import java.net.URI
import kotlin.math.roundToInt

enum class MangaReadingMode(val displayName: String) {
    WEBTOON("Webtoon"),
    PAGED_LTR("Paging"),
    MANGA_RTL("Manga (RTL)")
}

enum class MangaTapZone {
    LEFT,
    CENTER,
    RIGHT
}

enum class MangaTapAction {
    PREVIOUS_PAGE,
    TOGGLE_CHROME,
    NEXT_PAGE
}

object MangaChapterPolicy {
    fun resolveTapAction(mode: MangaReadingMode, zone: MangaTapZone): MangaTapAction {
        if (mode == MangaReadingMode.WEBTOON || zone == MangaTapZone.CENTER) {
            return MangaTapAction.TOGGLE_CHROME
        }
        return when (mode) {
            MangaReadingMode.PAGED_LTR -> when (zone) {
                MangaTapZone.LEFT -> MangaTapAction.PREVIOUS_PAGE
                MangaTapZone.RIGHT -> MangaTapAction.NEXT_PAGE
                MangaTapZone.CENTER -> MangaTapAction.TOGGLE_CHROME
            }
            MangaReadingMode.MANGA_RTL -> when (zone) {
                MangaTapZone.LEFT -> MangaTapAction.NEXT_PAGE
                MangaTapZone.RIGHT -> MangaTapAction.PREVIOUS_PAGE
                MangaTapZone.CENTER -> MangaTapAction.TOGGLE_CHROME
            }
            MangaReadingMode.WEBTOON -> MangaTapAction.TOGGLE_CHROME
        }
    }

    fun extractExternalReleaseUrl(chapter: Chapter?): String? {
        val raw = chapter?.content?.trim().orEmpty()
        if (raw.isEmpty() || raw.any(Char::isWhitespace)) return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.rawUserInfo != null) return null
        val host = uri.host?.lowercase()?.trimEnd('.')?.takeIf(String::isNotBlank) ?: return null
        if (isPrivateOrLocalHost(host)) return null
        return raw
    }

    fun publisherDisplayName(url: String): String {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull().orEmpty()
        return when {
            host.contains("manga-up") -> "Manga UP (Square Enix)"
            host.contains("mangaplus") -> "MANGA Plus (Shueisha)"
            host.contains("viz.com") -> "VIZ Media"
            host.contains("kodansha") -> "Kodansha"
            host.contains("webtoons") -> "WEBTOON"
            host.isNotBlank() -> host.removePrefix("www.")
            else -> "Official Publisher"
        }
    }

    fun computeProgressPercent(
        chapterIndex: Int,
        totalChapters: Int,
        pageIndex: Int,
        totalPages: Int
    ): Int {
        val safeChapters = totalChapters.coerceAtLeast(1)
        val safePages = totalPages.coerceAtLeast(1)
        val safeChapterIndex = chapterIndex.coerceIn(0, safeChapters - 1)
        val safePageIndex = pageIndex.coerceIn(0, safePages - 1)
        val chapterFraction = (safePageIndex + 1).toDouble() / safePages.toDouble()
        val overall = ((safeChapterIndex + chapterFraction) / safeChapters.toDouble()) * 100.0
        return overall.roundToInt().coerceIn(1, 100)
    }

    private fun isPrivateOrLocalHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host == "::1" || host == "[::1]") return true
        val stripped = host.trim('[', ']')
        if (stripped.startsWith("fc") || stripped.startsWith("fd") || stripped.startsWith("fe80")) return true
        val parts = stripped.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            if (a == 127 || a == 10 || a == 0) return true
            if (a == 192 && b == 168) return true
            if (a == 169 && b == 254) return true
            if (a == 172 && b in 16..31) return true
        }
        return false
    }
}
