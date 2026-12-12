package com.example.fable.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FableDeepLinkTest {
    @Test
    fun parsesStoryAndProfileLinks() {
        assertEquals(
            FableDeepLink.Story("00000000-0000-0000-0000-000000000042"),
            FableDeepLink.parse("https://fable-api-cbo8.onrender.com/s/00000000-0000-0000-0000-000000000042")
        )
        assertEquals(
            FableDeepLink.AuthorProfile("jane_austen"),
            FableDeepLink.parse("https://fable-api-cbo8.onrender.com/u/@jane_austen")
        )
    }

    @Test
    fun rejectsUnsupportedSchemesOrEmptyTargets() {
        assertNull(FableDeepLink.parse(null))
        assertNull(FableDeepLink.parse("javascript:alert(1)"))
        assertNull(FableDeepLink.parse("https://fable-api-cbo8.onrender.com/s/"))
        assertNull(FableDeepLink.parse("https://fable-api-cbo8.onrender.com/unknown/abc"))
    }

    @Test
    fun resolvesPublicShareOriginFromActiveApiUrl() {
        assertEquals(
            "https://fable-api-cbo8.onrender.com/u/reader",
            FableDeepLink.buildProfileShareUrl("http://10.0.2.2:8001/api/v1/", "@reader")
        )
        assertEquals(
            "https://custom.fable.app/u/reader",
            FableDeepLink.buildProfileShareUrl("https://custom.fable.app/api/v1/", "reader")
        )
    }
}
