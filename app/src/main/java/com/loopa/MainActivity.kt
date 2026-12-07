package com.loopa

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.loopa.ui.LoopaAppShell
import com.loopa.ui.components.LoopaSplashOverlay
import com.loopa.ui.theme.LoopaTheme
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.viewmodel.LoopaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val loopaViewModel: LoopaViewModel = viewModel()
            val uiState by loopaViewModel.uiState.collectAsStateWithLifecycle()
            var showSplash by rememberSaveable { mutableStateOf(true) }
            LoopaTheme(preferences = uiState.themePreferences) {
                val isDarkTheme = LoopaThemeTokens.isDark
                LaunchedEffect(isDarkTheme) {
                    val barStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT,
                        )
                    }
                    enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding(),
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
}
