package com.example.fable.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fable.BuildConfig
import com.example.fable.domain.model.AppAppearance
import com.example.fable.domain.model.ReaderFont
import com.example.fable.domain.model.ReaderPreferences
import com.example.fable.domain.model.ReaderTheme
import com.example.fable.domain.model.RuntimeDiagnostics
import com.example.fable.ui.screens.components.ServerUrlConfigDialog
import com.example.fable.ui.theme.readerPalette
import com.example.fable.ui.viewmodel.SettingsUiState
import java.util.Locale

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onAppearanceChanged: (AppAppearance) -> Unit,
    onReaderPreferencesChanged: (ReaderPreferences) -> Unit,
    onHapticFeedbackChanged: (Boolean) -> Unit,
    onAutoArchiveChanged: (Boolean) -> Unit,
    onClearImageCache: () -> Unit,
    onSaveCustomServerUrl: (String) -> Boolean,
    onUseRenderCloudServer: () -> Boolean,
    onResetServerUrl: () -> Unit,
    onClearServerError: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showServerDialog by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingsCard("APPEARANCE") {
                    Text("App theme", style = MaterialTheme.typography.titleSmall)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppAppearance.entries.forEach { appearance ->
                                val selected = state.appSettings.appearance == appearance
                                Surface(
                                    onClick = { onAppearanceChanged(appearance) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
                                    shadowElevation = if (selected) 2.dp else 0.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = appearance.displayLabel(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsCard("READING PREFERENCES") {
                    Text("Default reader font", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReaderFont.entries) { font ->
                            FilterChip(
                                selected = state.readerPreferences.font == font,
                                onClick = { onReaderPreferencesChanged(state.readerPreferences.copy(font = font)) },
                                label = { Text(font.displayLabel()) }
                            )
                        }
                    }

                    Text("Default reader theme", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReaderTheme.entries) { theme ->
                            val swatch = readerPalette(theme)
                            FilterChip(
                                selected = state.readerPreferences.theme == theme,
                                onClick = { onReaderPreferencesChanged(state.readerPreferences.copy(theme = theme)) },
                                leadingIcon = {
                                    Surface(
                                        modifier = Modifier.size(14.dp),
                                        shape = CircleShape,
                                        color = swatch.background,
                                        border = BorderStroke(1.dp, swatch.foreground.copy(alpha = 0.35f))
                                    ) {}
                                },
                                label = { Text(theme.displayLabel()) }
                            )
                        }
                    }

                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Haptic feedback",
                        subtitle = "Tactile response on reader and tab controls",
                        checked = state.appSettings.hapticFeedbackEnabled,
                        onCheckedChange = onHapticFeedbackChanged
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = "Auto-archive completed",
                        subtitle = "Hide finished stories from the Saved shelf tab",
                        checked = state.appSettings.autoArchiveCompleted,
                        onCheckedChange = onAutoArchiveChanged
                    )
                }
            }

            item {
                SettingsCard("STORAGE & CACHE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Cached cover & panel images", style = MaterialTheme.typography.titleSmall)
                            Text(
                                state.cacheNoticeMessage ?: formatBytes(state.imageCacheBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onClearImageCache,
                            enabled = !state.isClearingCache
                        ) {
                            Text(if (state.isClearingCache) "Clearing..." else "Clear")
                        }
                    }
                }
            }

            item {
                SettingsCard("BACKEND SERVER & TUNNEL") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                if (state.isCustomServer) "Custom server override" else "Build default server",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = state.activeServerUrl,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onClearServerError()
                                showServerDialog = true
                            }
                        ) {
                            Text("Change")
                        }
                    }
                }
            }

            item {
                SettingsCard("SYSTEM DIAGNOSTICS") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HealthAndSafety,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Runtime health check", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Verify API reachability, latency, Room cache, and RAM mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onRunDiagnostics,
                        enabled = !state.isRunningDiagnostics,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isRunningDiagnostics) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.size(8.dp))
                            Text("Checking...")
                        } else {
                            Text("Run Health Check")
                        }
                    }
                    state.diagnostics?.let { DiagnosticsReport(it) }
                }
            }

            item {
                SettingsCard("ACCOUNT") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenAccount)
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = null)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manage account & profile", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Sign in, edit bio, or manage published stories",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "Fable for Android • Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showServerDialog) {
        ServerUrlConfigDialog(
            initialUrl = state.activeServerUrl,
            errorMessage = state.serverErrorMessage,
            onSaveCustomUrl = onSaveCustomServerUrl,
            onUseRenderCloud = onUseRenderCloudServer,
            onResetDefault = onResetServerUrl,
            onDismiss = {
                onClearServerError()
                showServerDialog = false
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DiagnosticsReport(diagnostics: RuntimeDiagnostics) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (diagnostics.apiReachable) {
                    "API: ${diagnostics.apiStatusLabel} (${diagnostics.apiLatencyMs ?: 0} ms)"
                } else {
                    "API unreachable: ${diagnostics.apiStatusLabel}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (diagnostics.apiReachable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Text(
                text = "Room cache: ${diagnostics.cachedStoriesCount} stories, ${diagnostics.cachedChaptersCount} chapters",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Image cache: ${formatBytes(diagnostics.imageCacheBytes)} • Low-RAM mode: ${if (diagnostics.isLowRamDevice) "Enabled" else "Standard"}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun AppAppearance.displayLabel() = when (this) {
    AppAppearance.SYSTEM -> "System"
    AppAppearance.LIGHT -> "Light"
    AppAppearance.DARK -> "Dark"
}

private fun ReaderFont.displayLabel() = when (this) {
    ReaderFont.SERIF -> "Serif"
    ReaderFont.SANS -> "Sans"
    ReaderFont.ROUNDED -> "Rounded"
    ReaderFont.MONO -> "Mono"
}

private fun ReaderTheme.displayLabel() = when (this) {
    ReaderTheme.WHITE -> "White"
    ReaderTheme.PAPER -> "Paper"
    ReaderTheme.SEPIA -> "Sepia"
    ReaderTheme.CHARCOAL -> "Charcoal"
    ReaderTheme.MIDNIGHT -> "Midnight"
    ReaderTheme.OLED -> "OLED"
}
