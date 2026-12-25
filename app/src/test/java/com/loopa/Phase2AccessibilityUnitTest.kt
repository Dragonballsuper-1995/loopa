package com.loopa

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.loopa.model.Episode
import com.loopa.model.ExpressivePalette
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.Season
import com.loopa.model.ThemePreferences
import com.loopa.model.WatchStatus
import com.loopa.ui.components.WeightMorphingStatTile
import com.loopa.ui.screens.MediaDetailScreen
import com.loopa.ui.screens.SettingsScreen
import com.loopa.ui.theme.LoopaTheme
import com.loopa.ui.theme.loopaColorScheme
import com.loopa.ui.theme.loopaExpressiveColors
import com.loopa.viewmodel.LoopaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class Phase2AccessibilityUnitTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = fg.luminance().toDouble()
        val l2 = bg.luminance().toDouble()
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun expressiveAndSchemeContrastFloorsPassAcrossAllTenVariants() {
        for (palette in ExpressivePalette.entries) {
            for (dark in listOf(false, true)) {
                val scheme = loopaColorScheme(palette, dark)
                val exp = loopaExpressiveColors(palette, dark)
                val tag = "$palette/${if (dark) "dark" else "light"}"

                assertTrue(
                    "stickerBg/onSticker AA failed for $tag",
                    contrastRatio(exp.onSticker, exp.stickerBg) >= 4.5,
                )
                assertTrue(
                    "secondary/onSecondary AA failed for $tag",
                    contrastRatio(scheme.onSecondary, scheme.secondary) >= 4.5,
                )
                assertTrue(
                    "royalSquircleBg/onRoyalSquircle AA failed for $tag",
                    contrastRatio(exp.onRoyalSquircle, exp.royalSquircleBg) >= 4.5,
                )
                assertTrue(
                    "outline vs surface UI boundary failed for $tag",
                    contrastRatio(scheme.outline, scheme.surface) >= 3.0,
                )
                assertTrue(
                    "outline vs surfaceContainerHighest UI boundary failed for $tag",
                    contrastRatio(scheme.outline, scheme.surfaceContainerHighest) >= 3.0,
                )
                assertTrue(
                    "primary vs surfaceContainerHigh UI contrast failed for $tag",
                    contrastRatio(scheme.primary, scheme.surfaceContainerHigh) >= 3.0,
                )
            }
        }
    }

    @Test
    fun settingsDoesNotExposeReducedMotionToggle() {
        composeTestRule.setContent {
            LoopaTheme(preferences = ThemePreferences()) {
                SettingsScreen(
                    uiState = LoopaUiState(),
                    onSignIn = { _, _ -> },
                    onSignUp = { _, _ -> },
                    onSignOut = {},
                    onSyncNow = {},
                    onThemeModeChange = {},
                    onDynamicColorChange = {},
                    onPaletteChange = {},
                    onBuildJsonExport = { "{}" to 0 },
                    onBuildCsvExport = { "" to 0 },
                    onImportRawPayload = {},
                    onStatusMessage = {},
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }

        assertEquals(
            0,
            composeTestRule.onAllNodes(hasTestTag("settings_reduced_motion_switch")).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun statTileExposesSelectedStateDescription() {
        composeTestRule.setContent {
            LoopaTheme {
                WeightMorphingStatTile(
                    value = "04",
                    label = "Movies Watched",
                    active = true,
                    onClick = {},
                    testTagName = "stat_tile_active",
                )
            }
        }

        composeTestRule.onNodeWithTag("stat_tile_active")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected"))
    }

    @Test
    fun detailEpisodeRowAndSliderExposeProperSemantics() {
        val sample = MediaItem(
            id = "tv_severance",
            title = "Severance",
            mediaType = MediaType.TV,
            releaseYear = 2022,
            creator = "Dan Erickson",
            genres = listOf("Thriller"),
            synopsis = "Mark leads a team of office workers.",
            runtimeMinutes = 50,
            communityScore = 8.7,
            userRating = 9,
            watchStatus = WatchStatus.WATCHING,
            seasons = listOf(
                Season(
                    seasonNumber = 1,
                    episodes = listOf(
                        Episode(
                            id = "s1e1",
                            seasonNumber = 1,
                            episodeNumber = 1,
                            title = "Good News About Hell",
                            runtimeMinutes = 57,
                            synopsis = "Pilot episode",
                            watched = true,
                        ),
                    ),
                ),
            ),
        )

        composeTestRule.setContent {
            LoopaTheme {
                MediaDetailScreen(
                    media = sample,
                    customCollections = emptyList(),
                    showBackButton = true,
                    onBack = {},
                    onStatusSelected = {},
                    onToggleEpisode = { _, _ -> },
                    onMarkSeasonWatched = {},
                    onRatingSelected = {},
                    onToggleMediaInCollection = { _, _ -> },
                    onUpdateWatchedDate = { _, _ -> },
                    onSaveNotes = {},
                    onSyncPing = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("detail_lazy_column")
            .performScrollToNode(hasTestTag("detail_rating_slider"))
        composeTestRule.onNodeWithTag("detail_rating_slider")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "9 out of 10"))

        composeTestRule.onNodeWithTag("detail_lazy_column")
            .performScrollToNode(hasTestTag("episode_row_s1e1"))
        composeTestRule.onNodeWithTag("episode_row_s1e1")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
    }
}
