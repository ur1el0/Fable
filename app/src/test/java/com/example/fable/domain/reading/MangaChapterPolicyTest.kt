package com.example.fable.domain.reading

import com.example.fable.domain.model.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MangaChapterPolicyTest {
    @Test
    fun resolvesTapZonesAcrossWebtoonLtrAndRtlModes() {
        assertEquals(MangaTapAction.TOGGLE_CHROME, MangaChapterPolicy.resolveTapAction(MangaReadingMode.WEBTOON, MangaTapZone.LEFT))
        assertEquals(MangaTapAction.TOGGLE_CHROME, MangaChapterPolicy.resolveTapAction(MangaReadingMode.WEBTOON, MangaTapZone.RIGHT))

        assertEquals(MangaTapAction.PREVIOUS_PAGE, MangaChapterPolicy.resolveTapAction(MangaReadingMode.PAGED_LTR, MangaTapZone.LEFT))
        assertEquals(MangaTapAction.TOGGLE_CHROME, MangaChapterPolicy.resolveTapAction(MangaReadingMode.PAGED_LTR, MangaTapZone.CENTER))
        assertEquals(MangaTapAction.NEXT_PAGE, MangaChapterPolicy.resolveTapAction(MangaReadingMode.PAGED_LTR, MangaTapZone.RIGHT))

        assertEquals(MangaTapAction.NEXT_PAGE, MangaChapterPolicy.resolveTapAction(MangaReadingMode.MANGA_RTL, MangaTapZone.LEFT))
        assertEquals(MangaTapAction.TOGGLE_CHROME, MangaChapterPolicy.resolveTapAction(MangaReadingMode.MANGA_RTL, MangaTapZone.CENTER))
        assertEquals(MangaTapAction.PREVIOUS_PAGE, MangaChapterPolicy.resolveTapAction(MangaReadingMode.MANGA_RTL, MangaTapZone.RIGHT))
    }

    @Test
    fun validatesPublicHttpsExternalReleaseUrlsAndBlocksUnsafeOnes() {
        val valid = Chapter("c1", "s1", 1, "Ch 1", "https://mangaplus.shueisha.co.jp/viewer/12345")
        assertEquals("https://mangaplus.shueisha.co.jp/viewer/12345", MangaChapterPolicy.extractExternalReleaseUrl(valid))
        assertEquals("MANGA Plus (Shueisha)", MangaChapterPolicy.publisherDisplayName(valid.content))

        val blocked = listOf(
            "http://mangaplus.shueisha.co.jp/viewer/12345",
            "https://localhost:8001/viewer/1",
            "https://192.168.1.20/chapter/1",
            "https://172.16.0.5/chapter/1",
            "https://user:pass@viz.com/read",
            "https://viz.com/read some prose",
            "Just normal chapter prose"
        )
        blocked.forEach { text ->
            assertNull("Expected null for '$text'", MangaChapterPolicy.extractExternalReleaseUrl(valid.copy(content = text)))
        }
    }

    @Test
    fun computesOverallProgressAcrossChaptersAndPages() {
        assertEquals(25, MangaChapterPolicy.computeProgressPercent(chapterIndex = 0, totalChapters = 2, pageIndex = 4, totalPages = 10))
        assertEquals(100, MangaChapterPolicy.computeProgressPercent(chapterIndex = 1, totalChapters = 2, pageIndex = 9, totalPages = 10))
        assertEquals(1, MangaChapterPolicy.computeProgressPercent(chapterIndex = 0, totalChapters = 10, pageIndex = 0, totalPages = 20))
    }
}
