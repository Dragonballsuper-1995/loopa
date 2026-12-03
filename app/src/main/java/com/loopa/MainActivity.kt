package com.loopa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.loopa.ui.LoopaAppShell
import com.loopa.ui.theme.LoopaTheme
import com.loopa.viewmodel.LoopaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val loopaViewModel: LoopaViewModel = viewModel()
            val uiState by loopaViewModel.uiState.collectAsStateWithLifecycle()
            LoopaTheme(preferences = uiState.themePreferences) {
                LoopaAppShell(
                    viewModel = loopaViewModel,
                    customUiState = uiState,
                )
            }
        }
    }
}
