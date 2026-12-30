package com.loopa

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.loopa.ui.LoopaAppShell
import com.loopa.ui.components.LoopaSplashOverlay
import com.loopa.ui.theme.LoopaTheme
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.viewmodel.LoopaViewModel

class MainActivity : ComponentActivity() {
    private val pendingOAuthCallbackUri = mutableStateOf<Uri?>(null)

    private fun captureOAuthCallbackIfPresent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme.equals("app", ignoreCase = true) &&
            uri.host.equals("loopa.sync", ignoreCase = true)
        ) {
            pendingOAuthCallbackUri.value = uri
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val initialBarStyle = if (systemDark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(
            statusBarStyle = initialBarStyle,
            navigationBarStyle = initialBarStyle,
        )
        super.onCreate(savedInstanceState)
        captureOAuthCallbackIfPresent(intent)
        setContent {
            val loopaViewModel: LoopaViewModel = viewModel()
            val uiState by loopaViewModel.uiState.collectAsStateWithLifecycle()
            val oauthCallbackUri by pendingOAuthCallbackUri
            LaunchedEffect(oauthCallbackUri) {
                val uri = oauthCallbackUri ?: return@LaunchedEffect
                pendingOAuthCallbackUri.value = null
                loopaViewModel.handleOAuthCallback(uri)
            }
            var showSplash by rememberSaveable { mutableStateOf(true) }
            val view = LocalView.current
            LoopaTheme(preferences = uiState.themePreferences) {
                val isDarkTheme = LoopaThemeTokens.isDark
                if (!view.isInEditMode) {
                    LaunchedEffect(view, isDarkTheme) {
                        val controller = WindowCompat.getInsetsController(window, view)
                        controller.isAppearanceLightStatusBars = !isDarkTheme
                        controller.isAppearanceLightNavigationBars = !isDarkTheme
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    LoopaAppShell(
                        viewModel = loopaViewModel,
                        customUiState = uiState,
                    )
                    if (showSplash) {
                        LoopaSplashOverlay(
                            onFinished = { showSplash = false },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureOAuthCallbackIfPresent(intent)
    }
}
