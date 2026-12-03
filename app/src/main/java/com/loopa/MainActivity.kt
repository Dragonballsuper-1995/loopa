package com.loopa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
                Box(modifier = Modifier.fillMaxSize()) {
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
