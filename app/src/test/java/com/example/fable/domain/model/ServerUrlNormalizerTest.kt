package com.example.fable.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerUrlNormalizerTest {
    @Test
    fun appendsApiVersionPathToBareTunnelHost() {
        val result = ServerUrlNormalizer.normalize(
            rawUrl = "  https://my-tunnel.trycloudflare.com  ",
            allowCleartextHttp = false
        )

        assertEquals(Result.success("https://my-tunnel.trycloudflare.com/api/v1/"), result)
    }

    @Test
    fun preservesExplicitApiPathAndAddsTrailingSlash() {
        val result = ServerUrlNormalizer.normalize(
            rawUrl = "https://fable-api.example.com/api/v1",
            allowCleartextHttp = false
        )

        assertEquals(Result.success("https://fable-api.example.com/api/v1/"), result)
    }

    @Test
    fun allowsLanHttpWhenCleartextIsEnabled() {
        val result = ServerUrlNormalizer.normalize(
            rawUrl = "http://192.168.1.50:8001/api/v1",
            allowCleartextHttp = true
        )

        assertEquals(Result.success("http://192.168.1.50:8001/api/v1/"), result)
    }

    @Test
    fun rejectsHttpWhenCleartextIsDisabled() {
        val result = ServerUrlNormalizer.normalize(
            rawUrl = "http://192.168.1.50:8001/api/v1",
            allowCleartextHttp = false
        )

        assertTrue(result.isFailure)
        assertEquals("Release builds require an HTTPS server URL.", result.exceptionOrNull()?.message)
    }

    @Test
    fun rejectsBlankMalformedCredentialsQueryAndFragment() {
        val invalidInputs = listOf(
            "",
            "   ",
            "not-a-url",
            "ftp://fable.test/api/v1",
            "https://user:pass@fable.test/api/v1",
            "https://fable.test/api/v1?debug=1",
            "https://fable.test/api/v1#section"
        )

        invalidInputs.forEach { input ->
            assertTrue("Expected failure for '$input'", ServerUrlNormalizer.normalize(input, allowCleartextHttp = true).isFailure)
        }
    }

    @Test
    fun rejectsPrivateAndLoopbackHttpsHostsWhenCleartextIsDisabled() {
        val blockedInRelease = listOf(
            "https://localhost/api/v1",
            "https://127.0.0.1/api/v1",
            "https://192.168.1.50/api/v1",
            "https://10.0.0.5/api/v1",
            "https://172.16.0.10/api/v1",
            "https://169.254.169.254/api/v1",
            "https://[::1]/api/v1"
        )

        blockedInRelease.forEach { input ->
            val result = ServerUrlNormalizer.normalize(input, allowCleartextHttp = false)
            assertTrue("Expected release rejection for '$input'", result.isFailure)
        }
    }
}
