package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.example.model.ExpressivePalette
import com.example.model.ThemeMode
import com.example.model.ThemePreferences

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalLoopaExpressiveColors = staticCompositionLocalOf {
    loopaExpressiveColors(ExpressivePalette.ELECTRIC_LAVENDER, darkTheme = false)
}

object LoopaThemeTokens {
    val expressive: LoopaExpressiveColors
        @Composable get() = LocalLoopaExpressiveColors.current

    val isDark: Boolean
        @Composable get() = LocalIsDarkTheme.current
}

@Composable
fun LoopaTheme(
    preferences: ThemePreferences = ThemePreferences(),
    content: @Composable () -> Unit,
) {
    val darkTheme = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val baseExpressive = loopaExpressiveColors(preferences.palette, darkTheme)

    val colorScheme = if (preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        loopaColorScheme(preferences.palette, darkTheme)
    }

    // When Android 12+ Dynamic Color is enabled, harmonize primary stage & pills with wallpaper tones
    val expressive = if (preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        baseExpressive.copy(
            stageBg = colorScheme.primaryContainer,
            onStage = colorScheme.onPrimaryContainer,
            activePillBg = colorScheme.primary,
            onActivePill = colorScheme.onPrimary,
            toolbarBg = colorScheme.primaryContainer,
            onToolbar = colorScheme.onPrimaryContainer,
            splitButtonBg = colorScheme.primary,
            onSplitButton = colorScheme.onPrimary,
            royalSquircleBg = colorScheme.primary,
            onRoyalSquircle = colorScheme.onPrimary,
        )
    } else {
        baseExpressive
    }

    CompositionLocalProvider(
        LocalReducedMotion provides preferences.reducedMotion,
        LocalIsDarkTheme provides darkTheme,
        LocalLoopaExpressiveColors provides expressive,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LoopaTypography,
            shapes = LoopaShapes,
            content = content,
        )
    }
}
