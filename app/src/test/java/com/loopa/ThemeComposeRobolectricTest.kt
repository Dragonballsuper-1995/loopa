package com.loopa

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.loopa.model.ExpressivePalette
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences
import com.loopa.ui.theme.LocalIsDarkTheme
import com.loopa.ui.theme.LocalReducedMotion
import com.loopa.ui.theme.LoopaExpressiveColors
import com.loopa.ui.theme.LoopaTheme
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.LoopaTypography
import com.loopa.ui.theme.loopaExpressiveColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemeComposeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testLoopaThemeProvidesTokensAndRenders() {
        var isDarkCaptured: Boolean? = null
        var colorsCaptured: LoopaExpressiveColors? = null
        var reducedMotionCaptured: Boolean? = null

        composeTestRule.setContent {
            LoopaTheme(
                preferences = ThemePreferences(
                    palette = ExpressivePalette.COBALT_CORAL,
                    themeMode = ThemeMode.DARK,
                    reducedMotion = true,
                )
            ) {
                isDarkCaptured = LoopaThemeTokens.isDark
                colorsCaptured = LoopaThemeTokens.expressive
                reducedMotionCaptured = LocalReducedMotion.current

                Text(
                    text = "Hello Loopa M3",
                    style = LoopaTypography.displayLarge,
                )
            }
        }

        composeTestRule.onNodeWithText("Hello Loopa M3").assertIsDisplayed()
        assertEquals(true, isDarkCaptured)
        assertEquals(true, reducedMotionCaptured)
        assertNotNull(colorsCaptured)
        assertEquals(
            loopaExpressiveColors(ExpressivePalette.COBALT_CORAL, darkTheme = true),
            colorsCaptured,
        )
    }

    @Test
    fun testAllFivePalettesRenderInLoopaTheme() {
        val capturedColors = mutableMapOf<Pair<ExpressivePalette, Boolean>, LoopaExpressiveColors>()

        composeTestRule.setContent {
            Column {
                for (palette in ExpressivePalette.values()) {
                    for (dark in listOf(false, true)) {
                        LoopaTheme(
                            preferences = ThemePreferences(
                                palette = palette,
                                themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                            )
                        ) {
                            capturedColors[palette to dark] = LoopaThemeTokens.expressive
                            Text(text = "Card ${palette.name} dark=$dark")
                        }
                    }
                }
            }
        }

        for (palette in ExpressivePalette.values()) {
            for (dark in listOf(false, true)) {
                composeTestRule.onNodeWithText("Card ${palette.name} dark=$dark").assertIsDisplayed()
                val captured = capturedColors[palette to dark]
                assertNotNull("Colors should be captured for $palette dark=$dark", captured)
                assertEquals(loopaExpressiveColors(palette, darkTheme = dark), captured)
            }
        }
    }
}
