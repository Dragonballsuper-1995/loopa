package com.loopa

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.loopa.model.ExpressivePalette
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences
import com.loopa.ui.LoopaAppShell
import com.loopa.ui.ROUTE_DETAIL
import com.loopa.ui.ROUTE_DISCOVER
import com.loopa.ui.ROUTE_MY_LISTS
import com.loopa.ui.ROUTE_SEARCH
import com.loopa.ui.ROUTE_SETTINGS
import com.loopa.ui.theme.LoopaTheme
import com.loopa.viewmodel.LoopaViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RoborazziScreenshotsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun captureScreen(
        route: String,
        darkTheme: Boolean,
        screenshotName: String,
    ) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = LoopaViewModel(app)
        val targetMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT
        val testPreferences = ThemePreferences(
            palette = ExpressivePalette.ELECTRIC_LAVENDER,
            themeMode = targetMode,
            reducedMotion = true,
        )

        composeTestRule.setContent {
            LoopaTheme(preferences = testPreferences) {
                LoopaAppShell(
                    viewModel = viewModel,
                    initialRoute = route,
                    customUiState = viewModel.uiState.value.copy(themePreferences = testPreferences),
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/$screenshotName.png")
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 1. DISCOVER SCREEN
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun discover_phone_light() {
        captureScreen(
            route = ROUTE_DISCOVER,
            darkTheme = false,
            screenshotName = "discover_phone_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun discover_phone_dark() {
        captureScreen(
            route = ROUTE_DISCOVER,
            darkTheme = true,
            screenshotName = "discover_phone_dark",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun discover_tablet_light() {
        captureScreen(
            route = ROUTE_DISCOVER,
            darkTheme = false,
            screenshotName = "discover_tablet_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun discover_tablet_dark() {
        captureScreen(
            route = ROUTE_DISCOVER,
            darkTheme = true,
            screenshotName = "discover_tablet_dark",
        )
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 2. MY LISTS (CARDFOLIO COMMAND CENTER) SCREEN
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun mylists_phone_light() {
        captureScreen(
            route = ROUTE_MY_LISTS,
            darkTheme = false,
            screenshotName = "mylists_phone_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun mylists_phone_dark() {
        captureScreen(
            route = ROUTE_MY_LISTS,
            darkTheme = true,
            screenshotName = "mylists_phone_dark",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun mylists_tablet_light() {
        captureScreen(
            route = ROUTE_MY_LISTS,
            darkTheme = false,
            screenshotName = "mylists_tablet_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun mylists_tablet_dark() {
        captureScreen(
            route = ROUTE_MY_LISTS,
            darkTheme = true,
            screenshotName = "mylists_tablet_dark",
        )
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 3. SEARCH & AI RADAR SCREEN
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun search_phone_light() {
        captureScreen(
            route = ROUTE_SEARCH,
            darkTheme = false,
            screenshotName = "search_phone_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun search_phone_dark() {
        captureScreen(
            route = ROUTE_SEARCH,
            darkTheme = true,
            screenshotName = "search_phone_dark",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun search_tablet_light() {
        captureScreen(
            route = ROUTE_SEARCH,
            darkTheme = false,
            screenshotName = "search_tablet_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun search_tablet_dark() {
        captureScreen(
            route = ROUTE_SEARCH,
            darkTheme = true,
            screenshotName = "search_tablet_dark",
        )
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 4. MEDIA DETAIL SCREEN
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun mediaDetail_phone_light() {
        captureScreen(
            route = ROUTE_DETAIL,
            darkTheme = false,
            screenshotName = "mediadetail_phone_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun mediaDetail_phone_dark() {
        captureScreen(
            route = ROUTE_DETAIL,
            darkTheme = true,
            screenshotName = "mediadetail_phone_dark",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun mediaDetail_tablet_light() {
        captureScreen(
            route = ROUTE_DETAIL,
            darkTheme = false,
            screenshotName = "mediadetail_tablet_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun mediaDetail_tablet_dark() {
        captureScreen(
            route = ROUTE_DETAIL,
            darkTheme = true,
            screenshotName = "mediadetail_tablet_dark",
        )
    }

    // ═══════════════════════════════════════════════════════════════════════
    // 5. SETTINGS SCREEN & COLOR WORLD STUDIO
    // ═══════════════════════════════════════════════════════════════════════

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun settings_phone_light() {
        captureScreen(
            route = ROUTE_SETTINGS,
            darkTheme = false,
            screenshotName = "settings_phone_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.Pixel9)
    fun settings_phone_dark() {
        captureScreen(
            route = ROUTE_SETTINGS,
            darkTheme = true,
            screenshotName = "settings_phone_dark",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun settings_tablet_light() {
        captureScreen(
            route = ROUTE_SETTINGS,
            darkTheme = false,
            screenshotName = "settings_tablet_light",
        )
    }

    @Test
    @Config(qualifiers = RobolectricDeviceQualifiers.PixelTablet)
    fun settings_tablet_dark() {
        captureScreen(
            route = ROUTE_SETTINGS,
            darkTheme = true,
            screenshotName = "settings_tablet_dark",
        )
    }
}
