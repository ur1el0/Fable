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
            "https" -> Unit
            "http" -> if (!allowCleartextHttp) {
                return Result.failure(IllegalArgumentException("Release builds require an HTTPS server URL."))
            }
            else -> return Result.failure(IllegalArgumentException("Only HTTP and HTTPS server URLs are supported."))
        }

        val cleanPath = uri.rawPath.orEmpty().trimEnd('/')
        val normalizedPath = if (cleanPath.isEmpty()) "/api/v1" else cleanPath
        return Result.success("$scheme://$authority$normalizedPath/")
    }
}
