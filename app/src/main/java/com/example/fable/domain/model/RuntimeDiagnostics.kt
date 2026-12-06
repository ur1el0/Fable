package com.example.fable.domain.model

data class RuntimeDiagnostics(
    val activeServerUrl: String,
    val isCustomServer: Boolean,
    val apiReachable: Boolean,
    val apiStatusLabel: String,
    val apiLatencyMs: Long?,
    val cachedStoriesCount: Int,
    val cachedChaptersCount: Int,
    val imageCacheBytes: Long,
    val isLowRamDevice: Boolean
)
