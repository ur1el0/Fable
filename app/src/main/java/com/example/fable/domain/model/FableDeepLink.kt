package com.example.fable.domain.model

import java.net.URI

sealed interface FableDeepLink {
    data class Story(val storyId: String) : FableDeepLink
    data class AuthorProfile(val handle: String) : FableDeepLink

    companion object {
        const val PUBLIC_WEB_ORIGIN = "https://fable-api-cbo8.onrender.com"

        fun parse(rawUri: String?): FableDeepLink? {
            val trimmed = rawUri?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme != "https" && scheme != "http") return null
            if (uri.host.isNullOrBlank()) return null

            val segments = uri.rawPath.orEmpty()
                .split('/')
                .filter(String::isNotBlank)
            if (segments.size < 2) return null

            val target = segments[1].trim()
            if (target.isEmpty() || target == "." || target == ".." || target.any(Char::isISOControl)) {
                return null
            }

            return when (segments[0].lowercase()) {
                "s" -> Story(target)
                "u" -> AuthorProfile(target.removePrefix("@"))
                else -> null
            }
        }

        fun resolveShareOrigin(activeApiBaseUrl: String): String {
            val uri = runCatching { URI(activeApiBaseUrl.trim()) }.getOrNull() ?: return PUBLIC_WEB_ORIGIN
            val host = uri.host?.lowercase().orEmpty()
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme != "https" || host.isBlank() || host == "10.0.2.2" || host == "localhost" || host == "127.0.0.1") {
                return PUBLIC_WEB_ORIGIN
            }
            val portSuffix = if (uri.port != -1 && uri.port != 443) ":${uri.port}" else ""
            return "$scheme://$host$portSuffix"
        }

        fun buildProfileShareUrl(activeApiBaseUrl: String, handle: String): String {
            val cleanHandle = handle.trim().removePrefix("@")
            return "${resolveShareOrigin(activeApiBaseUrl)}/u/$cleanHandle"
        }
    }
}
