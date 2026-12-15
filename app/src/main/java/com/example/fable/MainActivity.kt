package com.example.fable

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fable.domain.model.AppAppearance
import com.example.fable.ui.FableApp
import com.example.fable.ui.theme.FableTheme

class MainActivity : ComponentActivity() {
    private var incomingDeepLinkUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingDeepLinkUri = intent?.dataString
        enableEdgeToEdge()
        setContent {
            val application = applicationContext as FableApplication
            val appSettings by application.appSettingsRepository.settings.collectAsStateWithLifecycle()
            val darkTheme = when (appSettings.appearance) {
                AppAppearance.SYSTEM -> isSystemInDarkTheme()
                AppAppearance.LIGHT -> false
                AppAppearance.DARK -> true
            }
            FableTheme(darkTheme = darkTheme) {
                FableApp(
                    deepLinkUri = incomingDeepLinkUri,
                    onConsumeDeepLink = { incomingDeepLinkUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let { incomingDeepLinkUri = it }
    }
}
