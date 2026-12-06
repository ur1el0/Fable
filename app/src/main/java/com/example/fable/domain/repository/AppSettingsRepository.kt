package com.example.fable.domain.repository

import com.example.fable.domain.model.AppSettings
import kotlinx.coroutines.flow.StateFlow

interface AppSettingsRepository {
    val settings: StateFlow<AppSettings>
    fun update(settings: AppSettings)
}
