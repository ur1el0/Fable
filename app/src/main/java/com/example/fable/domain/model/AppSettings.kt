package com.example.fable.domain.model

enum class AppAppearance {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppSettings(
    val appearance: AppAppearance = AppAppearance.SYSTEM,
    val hapticFeedbackEnabled: Boolean = true,
    val autoArchiveCompleted: Boolean = false
)
