package com.example.fable.data.local

import android.content.Context
import com.example.fable.domain.model.ServerUrlNormalizer
import com.example.fable.domain.repository.ServerConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SharedPreferencesServerConfigRepository(
    context: Context,
    private val defaultBaseUrl: String,
    private val allowCleartextHttp: Boolean
) : ServerConfigRepository {
    private val preferences = context.getSharedPreferences(PREFERENCES_FILE, Context.MODE_PRIVATE)
    private val mutableActiveBaseUrl = MutableStateFlow(readInitialUrl())

    override val activeBaseUrl: StateFlow<String> = mutableActiveBaseUrl.asStateFlow()

    override fun currentBaseUrl(): String = mutableActiveBaseUrl.value

    override fun isCustomOverride(): Boolean =
        !preferences.getString(KEY_CUSTOM_API_BASE_URL, null).isNullOrBlank()

    override fun setCustomBaseUrl(rawUrl: String?): Result<String> {
        if (rawUrl.isNullOrBlank()) {
            return Result.success(resetToDefault())
        }
        return ServerUrlNormalizer.normalize(rawUrl, allowCleartextHttp).onSuccess { normalized ->
            preferences.edit().putString(KEY_CUSTOM_API_BASE_URL, normalized).apply()
            mutableActiveBaseUrl.value = normalized
        }
    }

    override fun resetToDefault(): String {
        preferences.edit().remove(KEY_CUSTOM_API_BASE_URL).apply()
        mutableActiveBaseUrl.value = defaultBaseUrl
        return defaultBaseUrl
    }

    private fun readInitialUrl(): String {
        val stored = preferences.getString(KEY_CUSTOM_API_BASE_URL, null)?.trim()
        if (stored.isNullOrEmpty()) return defaultBaseUrl
        return ServerUrlNormalizer.normalize(stored, allowCleartextHttp).getOrElse {
            preferences.edit().remove(KEY_CUSTOM_API_BASE_URL).apply()
            defaultBaseUrl
        }
    }

    private companion object {
        const val PREFERENCES_FILE = "fable_server_config"
        const val KEY_CUSTOM_API_BASE_URL = "custom_api_base_url"
    }
}
