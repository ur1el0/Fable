package com.example.fable.domain.repository

import kotlinx.coroutines.flow.StateFlow

interface ServerConfigRepository {
    val activeBaseUrl: StateFlow<String>
    fun currentBaseUrl(): String
    fun isCustomOverride(): Boolean
    fun setCustomBaseUrl(rawUrl: String?): Result<String>
    fun resetToDefault(): String
}
