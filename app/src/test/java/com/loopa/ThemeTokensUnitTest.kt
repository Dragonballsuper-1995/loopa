package com.loopa

import androidx.compose.animation.core.Spring
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import com.loopa.model.ArtworkKey
import com.loopa.model.Episode
import com.loopa.model.ExpressivePalette
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.Season
import com.loopa.model.SearchMode
import com.loopa.model.SyncQueueState
import com.loopa.model.ThemeMode
import com.loopa.model.ThemePreferences
import com.loopa.model.UserStats
import com.loopa.model.WatchStatus
import com.loopa.ui.theme.BigShouldersBlackFamily
import com.loopa.ui.theme.BigShouldersThinFamily
import com.loopa.ui.theme.CloverEmblemShape
import com.loopa.ui.theme.DmSansFamily
import com.loopa.ui.theme.JetBrainsMonoFamily
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaShapes
import com.loopa.ui.theme.LoopaTypography
import com.loopa.ui.theme.PentagonEmblemShape
import com.loopa.ui.theme.PlayfairDisplayFamily
import com.loopa.ui.theme.SteppedPixelArchShape
import com.loopa.ui.theme.SyneDisplayFamily
import com.loopa.ui.theme.loopaColorScheme
import com.loopa.ui.theme.loopaExpressiveColors
import com.loopa.ui.theme.paletteSwatchPreview
import com.loopa.ui.theme.scallopShape
import com.loopa.ui.theme.segmentedItemShape
import com.loopa.ui.theme.starburstShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensUnitTest {

    @Test
    fun testAllFiveExpressivePalettesBothLightAndDark() {
        for (palette in ExpressivePalette.values()) {
            val lightScheme = loopaColorScheme(palette, darkTheme = false)
            val darkScheme = loopaColorScheme(palette, darkTheme = true)
            assertNotNull("Light scheme should exist for $palette", lightScheme)
            assertNotNull("Dark scheme should exist for $palette", darkScheme)

            val lightExpressive = loopaExpressiveColors(palette, darkTheme = false)
            val darkExpressive = loopaExpressiveColors(palette, darkTheme = true)
            assertNotNull("Light expressive colors should exist for $palette", lightExpressive)
            assertNotNull("Dark expressive colors should exist for $palette", darkExpressive)

            val (first, second, third) = paletteSwatchPreview(palette)
            assertNotNull(first)
            assertNotNull(second)
            assertNotNull(third)
        }

        // Verify specific color values match design specifications
        val electricLavender = paletteSwatchPreview(ExpressivePalette.ELECTRIC_LAVENDER)
        assertEquals(Color(0xFFCA94FF), electricLavender.first)
        assertEquals(Color(0xFF3A006E), electricLavender.second)
        assertEquals(Color(0xFFEAFF96), electricLavender.third)

        val cobaltCoral = paletteSwatchPreview(ExpressivePalette.COBALT_CORAL)
        assertEquals(Color(0xFF0E42E0), cobaltCoral.first)
        assertEquals(Color(0xFFFF6B63), cobaltCoral.second)
        assertEquals(Color(0xFF00B2FF), cobaltCoral.third)

        val acidCardfolio = paletteSwatchPreview(ExpressivePalette.ACID_CARDFOLIO)
        assertEquals(Color(0xFFEAFF96), acidCardfolio.first)
        assertEquals(Color(0xFF0C0C0E), acidCardfolio.second)
        assertEquals(Color(0xFF9FA8FF), acidCardfolio.third)
    }

    @Test
    fun testTypographyDefinitionsAndFontFamilies() {
        // Full Material 3 scale slots
        assertEquals(PlayfairDisplayFamily, LoopaTypography.displayLarge.fontFamily)
        assertEquals(SyneDisplayFamily, LoopaTypography.displayMedium.fontFamily)
        assertEquals(BigShouldersBlackFamily, LoopaTypography.displaySmall.fontFamily)
        assertEquals(PlayfairDisplayFamily, LoopaTypography.headlineLarge.fontFamily)
        assertEquals(SyneDisplayFamily, LoopaTypography.headlineMedium.fontFamily)
        assertEquals(DmSansFamily, LoopaTypography.headlineSmall.fontFamily)
        assertEquals(SyneDisplayFamily, LoopaTypography.titleLarge.fontFamily)
        assertEquals(DmSansFamily, LoopaTypography.titleMedium.fontFamily)
        assertEquals(JetBrainsMonoFamily, LoopaTypography.titleSmall.fontFamily)
        assertEquals(DmSansFamily, LoopaTypography.bodyLarge.fontFamily)
        assertEquals(DmSansFamily, LoopaTypography.bodyMedium.fontFamily)
        assertEquals(JetBrainsMonoFamily, LoopaTypography.bodySmall.fontFamily)
        assertEquals(DmSansFamily, LoopaTypography.labelLarge.fontFamily)
        assertEquals(JetBrainsMonoFamily, LoopaTypography.labelMedium.fontFamily)
        assertEquals(JetBrainsMonoFamily, LoopaTypography.labelSmall.fontFamily)

        // Expressive tactical styles
        assertEquals(BigShouldersBlackFamily, LoopaExpressiveText.TallNumeralBold.fontFamily)
        assertEquals(BigShouldersThinFamily, LoopaExpressiveText.TallNumeralThin.fontFamily)
        assertEquals(JetBrainsMonoFamily, LoopaExpressiveText.MonoMetaLabel.fontFamily)
        assertEquals(JetBrainsMonoFamily, LoopaExpressiveText.MonoMetaValue.fontFamily)
        assertEquals(SyneDisplayFamily, LoopaExpressiveText.WideCobaltTitle.fontFamily)
        assertEquals(PlayfairDisplayFamily, LoopaExpressiveText.EditorialSynopsis.fontFamily)
    }

    @Test
    fun testShapesAndGeometry() {
        assertNotNull(SteppedPixelArchShape)
        assertEquals(CornerSize(10.dp), LoopaShapes.extraSmall.topStart)
        assertEquals(CornerSize(16.dp), LoopaShapes.small.topStart)
        assertEquals(CornerSize(22.dp), LoopaShapes.medium.topStart)
        assertEquals(CornerSize(30.dp), LoopaShapes.large.topStart)
        assertEquals(CornerSize(36.dp), LoopaShapes.extraLarge.topStart)

        assertNotNull(PentagonEmblemShape)
        assertNotNull(CloverEmblemShape)

        val starburst = starburstShape(points = 14)
        assertNotNull(starburst)

        val scallop = scallopShape(lobes = 10)
        assertNotNull(scallop)

        val segFirst = segmentedItemShape(index = 0, count = 3)
        val segMid = segmentedItemShape(index = 1, count = 3)
        val segLast = segmentedItemShape(index = 2, count = 3)
        val segSingle = segmentedItemShape(index = 0, count = 1)
        assertEquals(CornerSize(24.dp), segFirst.topStart)
        assertEquals(CornerSize(6.dp), segFirst.bottomStart)
        assertEquals(CornerSize(6.dp), segMid.topStart)
        assertEquals(CornerSize(6.dp), segMid.bottomStart)
        assertEquals(CornerSize(6.dp), segLast.topStart)
        assertEquals(CornerSize(24.dp), segLast.bottomStart)
        assertEquals(CornerSize(24.dp), segSingle.topStart)
        assertEquals(CornerSize(24.dp), segSingle.bottomStart)
    }

    @Test
    fun testLoopaMotionSpringSpecs() {
        val bouncy = LoopaMotion.spatialBouncy<Float>()
        assertEquals(0.50f, bouncy.dampingRatio, 0.001f)
        assertEquals(380f, bouncy.stiffness, 0.001f)

        val quick = LoopaMotion.spatialQuick<Float>()
        assertEquals(0.62f, quick.dampingRatio, 0.001f)
        assertEquals(540f, quick.stiffness, 0.001f)

        val effects = LoopaMotion.effectsSnappy<Float>()
        assertEquals(Spring.DampingRatioNoBouncy, effects.dampingRatio, 0.001f)
        assertEquals(900f, effects.stiffness, 0.001f)

        val morphSpring = LoopaMotion.morphBoundsSpring()
        assertEquals(0.58f, morphSpring.dampingRatio, 0.001f)
        assertEquals(360f, morphSpring.stiffness, 0.001f)

        val origin = LoopaMotion.computeMorphOrigin(Offset(50f, 1000f), 1000f, 1000f)
        assertEquals(0.10f, origin.pivotFractionX, 0.001f)
        assertEquals(0.90f, origin.pivotFractionY, 0.001f)
        assertEquals(TransformOrigin.Center, LoopaMotion.computeMorphOrigin(Offset.Zero, 1000f, 1000f))

        assertNotNull(LoopaMotion.primaryEnterTransition())
        assertNotNull(LoopaMotion.primaryExitTransition())
        assertNotNull(LoopaMotion.collectionEnterTransition(origin))
        assertNotNull(LoopaMotion.collectionExitTransition(origin))
        assertNotNull(LoopaMotion.secondaryEnterTransition())
        assertNotNull(LoopaMotion.secondaryExitTransition())
    }

    @Test
    fun testLoopaModelsDefaultState() {
        val prefs = ThemePreferences()
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
        assertEquals(ExpressivePalette.ELECTRIC_LAVENDER, prefs.palette)
        assertEquals(false, prefs.useDynamicColor)
        assertEquals(false, prefs.duotonePosters)

        val ep1 = Episode(
            id = "ep_1",
            seasonNumber = 1,
            episodeNumber = 1,
            title = "Pilot",
            runtimeMinutes = 45,
            synopsis = "Opening episode",
            watched = true,
        )
        val ep2 = Episode(
            id = "ep_2",
            seasonNumber = 1,
            episodeNumber = 2,
            title = "Episode 2",
            runtimeMinutes = 48,
            synopsis = "Second episode",
            watched = false,
        )
        val season1 = Season(seasonNumber = 1, episodes = listOf(ep1, ep2))
        assertEquals(1, season1.watchedCount)
        assertEquals(0.5f, season1.progress, 0.001f)

        val series = MediaItem(
            id = "item_1",
            title = "Severance",
            mediaType = MediaType.TV,
            releaseYear = 2022,
            creator = "Dan Erickson",
            genres = listOf("Sci-Fi", "Thriller"),
            synopsis = "Mark leads a team of office workers...",
            runtimeMinutes = 50,
            communityScore = 8.7,
            seasons = listOf(season1),
            artworkKey = ArtworkKey.POSTER_THRILLER,
        )
        assertEquals(2, series.totalEpisodes)
        assertEquals(1, series.watchedEpisodes)
        assertEquals(0.5f, series.progressFraction, 0.001f)
        assertEquals(1, series.currentSeasonNumber)
        assertEquals(2, series.nextEpisodeNumber)

        val movie = MediaItem(
            id = "item_2",
            title = "Blade Runner 2049",
            mediaType = MediaType.MOVIE,
            releaseYear = 2017,
            creator = "Denis Villeneuve",
            genres = listOf("Sci-Fi", "Neo-Noir"),
            synopsis = "Young Blade Runner K...",
            runtimeMinutes = 164,
            communityScore = 8.0,
            watchStatus = WatchStatus.COMPLETED,
        )
        assertEquals(1f, movie.progressFraction, 0.001f)

        val syncState = SyncQueueState()
        assertEquals(false, syncState.isSyncing)
        assertEquals(0, syncState.pendingOperationsCount)

        val userStats = UserStats()
        assertEquals(0, userStats.totalHoursLogged)
        assertEquals(0, userStats.activeTitles)

        assertEquals(2, SearchMode.values().size)
        assertEquals(3, MediaType.values().size)
        assertEquals(6, WatchStatus.values().size)
    }
}
