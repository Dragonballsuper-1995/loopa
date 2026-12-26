package com.loopa.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.loopa.model.ExpressivePalette
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences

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

    val baseColorScheme = if (preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        loopaColorScheme(preferences.palette, darkTheme)
    }

    // LOOPA-105: Respect Android 14+ system contrast setting without diverging generated Color.kt tokens.
    val systemContrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        context.getSystemService(Context.UI_MODE_SERVICE)
            ?.let { it as? UiModeManager }
            ?.contrast
            ?: 0f
    } else {
        0f
    }
    val colorScheme = if (systemContrast >= 0.5f) {
        baseColorScheme.copy(
            outline = baseColorScheme.onSurface,
            outlineVariant = baseColorScheme.outline,
        )
    } else {
        baseColorScheme
    }

    // When Android 12+ Dynamic Color is enabled, harmonize expressive tokens with wallpaper tones
    val expressive = if (preferences.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        baseExpressive.copy(
            stageBg = colorScheme.primaryContainer,
            onStage = colorScheme.onPrimaryContainer,
            stageSubtle = colorScheme.secondaryContainer,
            activePillBg = colorScheme.primary,
            onActivePill = colorScheme.onPrimary,
            inactivePillBg = colorScheme.surfaceContainerLowest,
            onInactivePill = colorScheme.onSurface,
            breathingBg = colorScheme.inverseSurface,
            onBreathing = colorScheme.inverseOnSurface,
            breathingWave = colorScheme.inversePrimary,
            breathingWaveTrack = colorScheme.outlineVariant,
            orchidSheetBg = colorScheme.surfaceContainerLow,
            onOrchidSheet = colorScheme.onSurface,
            royalSquircleBg = colorScheme.primary,
            onRoyalSquircle = colorScheme.onPrimary,
            scrubberTrack = colorScheme.surfaceContainerHighest,
            scrubberThumb = colorScheme.primary,
            toolbarBg = colorScheme.primaryContainer,
            onToolbar = colorScheme.onPrimaryContainer,
            splitButtonBg = colorScheme.primary,
            onSplitButton = colorScheme.onPrimary,
            coralFabBg = colorScheme.tertiaryContainer,
            onCoralFab = colorScheme.onTertiaryContainer,
            deckHeroBg = colorScheme.primaryContainer,
            onDeckHero = colorScheme.onPrimaryContainer,
            deckMidBg = colorScheme.secondaryContainer,
            onDeckMid = colorScheme.onSecondaryContainer,
            deckLowBg = colorScheme.tertiaryContainer,
            onDeckLow = colorScheme.onTertiaryContainer,
            cobaltCardBg = colorScheme.secondary,
            cobaltAccent = colorScheme.tertiary,
            onCobaltCard = colorScheme.onSecondary,
            statActiveBg = colorScheme.tertiary,
            onStatActive = colorScheme.onTertiary,
            statInactiveBg = colorScheme.surfaceContainerLow,
            onStatInactive = colorScheme.onSurfaceVariant,
            stickerBg = colorScheme.secondary,
            onSticker = colorScheme.onSecondary,
            duotoneTint = colorScheme.primary,
            vividInputBarBg = colorScheme.secondaryContainer,
            onVividInputBar = colorScheme.onSecondaryContainer,
        )
    } else {
        baseExpressive
    }

    CompositionLocalProvider(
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
