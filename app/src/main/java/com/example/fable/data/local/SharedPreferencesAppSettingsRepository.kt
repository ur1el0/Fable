package com.example.fable.data.local

import android.content.Context
import com.example.fable.domain.model.AppAppearance
import com.example.fable.domain.model.AppSettings
import com.example.fable.domain.repository.AppSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SharedPreferencesAppSettingsRepository(context: Context) : AppSettingsRepository {
    private val preferences = context.getSharedPreferences(PREFERENCES_FILE, Context.MODE_PRIVATE)
    private val mutableSettings = MutableStateFlow(readSettings())

    override val settings: StateFlow<AppSettings> = mutableSettings.asStateFlow()

    override fun update(settings: AppSettings) {
        preferences.edit()
            .putString(KEY_APPEARANCE, settings.appearance.name)
            .putBoolean(KEY_HAPTICS, settings.hapticFeedbackEnabled)
            .putBoolean(KEY_AUTO_ARCHIVE, settings.autoArchiveCompleted)
            .apply()
        mutableSettings.value = settings
    }

    private fun readSettings(): AppSettings {
        val defaults = AppSettings()
        val appearance = preferences.getString(KEY_APPEARANCE, null)
            ?.let { stored -> runCatching { AppAppearance.valueOf(stored) }.getOrNull() }
            ?: defaults.appearance
        return AppSettings(
            appearance = appearance,
            hapticFeedbackEnabled = preferences.getBoolean(KEY_HAPTICS, defaults.hapticFeedbackEnabled),
            autoArchiveCompleted = preferences.getBoolean(KEY_AUTO_ARCHIVE, defaults.autoArchiveCompleted)
        )
    }

    private companion object {
        const val PREFERENCES_FILE = "fable_app_settings"
        const val KEY_APPEARANCE = "appearance"
        const val KEY_HAPTICS = "haptic_feedback_enabled"
        const val KEY_AUTO_ARCHIVE = "auto_archive_completed"
    }
}
