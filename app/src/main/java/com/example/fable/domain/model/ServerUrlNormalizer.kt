package com.example.fable.domain.model

import java.net.URI

object ServerUrlNormalizer {
    const val CLOUD_RENDER_BASE_URL = "https://fable-api-cbo8.onrender.com/api/v1/"

    fun normalize(rawUrl: String, allowCleartextHttp: Boolean): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a valid server URL."))
        }

        val uri = runCatching { URI(trimmed) }.getOrElse {
            return Result.failure(IllegalArgumentException("Enter a valid server URL."))
        }

        val scheme = uri.scheme?.lowercase()
        val authority = uri.rawAuthority
        if (scheme == null || authority.isNullOrBlank() || uri.host.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Include http:// or https:// and a valid host."))
        }
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
            return Result.failure(IllegalArgumentException("Server URL must not include credentials, queries, or fragments."))
        }
        when (scheme) {
            "https" -> if (!allowCleartextHttp && isPrivateOrLocalHost(uri.host.orEmpty())) {
                return Result.failure(IllegalArgumentException("Release builds require a public HTTPS server host."))
            }
            "http" -> if (!allowCleartextHttp) {
                return Result.failure(IllegalArgumentException("Release builds require an HTTPS server URL."))
            }
            else -> return Result.failure(IllegalArgumentException("Only HTTP and HTTPS server URLs are supported."))
        }

        val cleanPath = uri.rawPath.orEmpty().trimEnd('/')
        val normalizedPath = if (cleanPath.isEmpty()) "/api/v1" else cleanPath
        return Result.success("$scheme://$authority$normalizedPath/")
    }

    private fun isPrivateOrLocalHost(rawHost: String): Boolean {
        val host = rawHost.trim().trim('[', ']').lowercase()
        if (host.isEmpty() || host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) {
            return true
        }
        if (host == "::1" || host == "0:0:0:0:0:0:0:1" || host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")) {
            return true
        }
        val ipv4Parts = host.split('.')
        if (ipv4Parts.size == 4 && ipv4Parts.all { it.toIntOrNull() in 0..255 }) {
            val first = ipv4Parts[0].toInt()
            val second = ipv4Parts[1].toInt()
            return first == 0 ||
                first == 10 ||
                first == 127 ||
                (first == 169 && second == 254) ||
                (first == 172 && second in 16..31) ||
                (first == 192 && second == 168)
        }
        return false
    }
}
