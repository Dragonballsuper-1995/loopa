package com.loopa

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.loopa.data.ThemePreferencesStore
import com.loopa.model.AiSearchMatch
import com.loopa.model.CastMember
import com.loopa.model.CustomCollection
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.SearchMode
import com.loopa.model.Season
import com.loopa.model.WatchStatus
import com.loopa.ui.components.LoopaPosterImage
import com.loopa.ui.screens.DiscoverScreen
import com.loopa.ui.screens.MediaDetailScreen
import com.loopa.ui.screens.SearchScreen
import com.loopa.ui.screens.SettingsScreen
import com.loopa.ui.theme.LoopaTheme
import com.loopa.viewmodel.LoopaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel9, sdk = [34])
class CleanGuestUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun posterImageWithoutUrlDisplaysTitleCenteredOnSurface() {
        composeTestRule.setContent {
            LoopaTheme {
                LoopaPosterImage(
                    remoteUrl = null,
                    title = "Spirited Away",
                    contentDescription = "Open details for Spirited Away",
                    showFallbackTitleText = true,
                    modifier = Modifier.size(120.dp, 180.dp),
                )
            }
        }

        composeTestRule.onNodeWithText("Spirited Away").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Open details for Spirited Away").assertCountEquals(0)
    }

    @Test
    fun posterImageWithoutUrlDisplaysFallbackIconByDefault() {
        composeTestRule.setContent {
            LoopaTheme {
                LoopaPosterImage(
                    remoteUrl = null,
                    title = "Spirited Away",
                    contentDescription = "Open details for Spirited Away",
                    modifier = Modifier.size(120.dp, 180.dp),
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Open details for Spirited Away").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Spirited Away").assertCountEquals(0)
    }

    @Test
    fun discoverScreenRendersOnlyCustomCollectionsNoHardcodedBuiltIns() {
        val starter = ThemePreferencesStore.defaultStarterCollections()
        composeTestRule.setContent {
            LoopaTheme {
                DiscoverScreen(
                    uiState = LoopaUiState(
                        catalog = emptyList(),
                        customCollections = starter,
                    ),
                    onOpenCollection = {},
                    onCreateCollection = { _, _, _ -> },
                    onOpenSearch = {},
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }

        composeTestRule.onNodeWithTag("discover_lazy_column")
            .performScrollToNode(hasTestTag("collection_card_col_movies"))
        composeTestRule.onNodeWithTag("collection_card_col_movies").assertIsDisplayed()

        composeTestRule.onNodeWithTag("discover_lazy_column")
            .performScrollToNode(hasTestTag("collection_card_col_series"))
        composeTestRule.onNodeWithTag("collection_card_col_series").assertIsDisplayed()

        composeTestRule.onNodeWithTag("discover_lazy_column")
            .performScrollToNode(hasTestTag("collection_card_col_animes"))
        composeTestRule.onNodeWithTag("collection_card_col_animes").assertIsDisplayed()

        // Hardcoded non-deletable smart cards must not be rendered
        composeTestRule.onAllNodesWithText("Movies Watchlist").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("TV Series Queue").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Anime Vault").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Completed Favorites").assertCountEquals(0)
    }

    @Test
    fun searchAddAutoCategorizesToDefaultCollectionWhenNoUserCollectionsExist() {
        val starter = ThemePreferencesStore.defaultStarterCollections()
        val animeResult = MediaItem(
            id = "anime_154587",
            title = "Frieren",
            mediaType = MediaType.ANIME,
            releaseYear = 2023,
            creator = "Madhouse",
            genres = listOf("Fantasy"),
            synopsis = "Elven mage journey.",
            runtimeMinutes = 24,
            communityScore = 9.1,
            watchStatus = WatchStatus.NONE,
        )

        var addedMedia: MediaItem? = null
        var addedCollectionId: String? = "unset"

        composeTestRule.setContent {
            LoopaTheme {
                SearchScreen(
                    uiState = LoopaUiState(
                        searchQuery = "Frieren",
                        liveSearchResults = listOf(animeResult),
                        customCollections = starter,
                    ),
                    onQueryChange = {},
                    onModeChange = {},
                    onFilterChange = {},
                    onPerformFastSearch = { _, _ -> },
                    onSubmitAiPrompt = {},
                    onRefreshRecs = {},
                    onLikeRec = {},
                    onDislikeRec = {},
                    onAddToLibrary = { media, colId ->
                        addedMedia = media
                        addedCollectionId = colId
                    },
                    onMediaClick = {},
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }

        composeTestRule.onNodeWithTag("search_lazy_column")
            .performScrollToNode(hasTestTag("search_add_anime_154587"))
        composeTestRule.onNodeWithTag("search_add_anime_154587").performClick()

        // No Collection Picker dialog should appear; auto-assigned to col_animes
        composeTestRule.onAllNodesWithText("Add to Collection").assertCountEquals(0)
        assertEquals("anime_154587", addedMedia?.id)
        assertEquals("col_animes", addedCollectionId)
    }

    @Test
    fun searchAddShowsCollectionPickerDialogWhenUserCreatedCollectionExists() {
        val customCol = CustomCollection(
            id = "col_custom99",
            name = "Cozy Night",
            emoji = "🌙",
            accentIndex = 3,
        )
        val collections = ThemePreferencesStore.defaultStarterCollections() + customCol
        val movieResult = MediaItem(
            id = "movie_27205",
            title = "Inception",
            mediaType = MediaType.MOVIE,
            releaseYear = 2010,
            creator = "Christopher Nolan",
            genres = listOf("Sci-Fi"),
            synopsis = "Dream heist.",
            runtimeMinutes = 148,
            communityScore = 8.4,
            watchStatus = WatchStatus.NONE,
        )

        var addedMedia: MediaItem? = null
        var addedCollectionId: String? = null

        composeTestRule.setContent {
            LoopaTheme {
                SearchScreen(
                    uiState = LoopaUiState(
                        searchQuery = "Inception",
                        liveSearchResults = listOf(movieResult),
                        customCollections = collections,
                    ),
                    onQueryChange = {},
                    onModeChange = {},
                    onFilterChange = {},
                    onPerformFastSearch = { _, _ -> },
                    onSubmitAiPrompt = {},
                    onRefreshRecs = {},
                    onLikeRec = {},
                    onDislikeRec = {},
                    onAddToLibrary = { media, colId ->
                        addedMedia = media
                        addedCollectionId = colId
                    },
                    onMediaClick = {},
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }

        composeTestRule.onNodeWithTag("search_lazy_column")
            .performScrollToNode(hasTestTag("search_add_movie_27205"))
        composeTestRule.onNodeWithTag("search_add_movie_27205").performClick()

        // Must NOT add yet; Collection Picker Dialog must be shown
        assertNull(addedMedia)
        composeTestRule.onNodeWithText("Add to Collection").assertIsDisplayed()
        composeTestRule.onNodeWithTag("collection_picker_option_col_custom99").performClick()

        assertEquals("movie_27205", addedMedia?.id)
        assertEquals("col_custom99", addedCollectionId)
    }

    @Test
    fun searchScreenVibeResultsUseUnifiedGridWithoutDescriptionsOrMoodPrompts() {
        val movieResult = MediaItem(
            id = "movie_27205",
            title = "Inception",
            mediaType = MediaType.MOVIE,
            releaseYear = 2010,
            creator = "Christopher Nolan",
            genres = listOf("Sci-Fi"),
            synopsis = "Dream heist.",
            runtimeMinutes = 148,
            communityScore = 8.4,
            aiReasoning = "Hidden description reasoning",
            watchStatus = WatchStatus.NONE,
        )

        composeTestRule.setContent {
            LoopaTheme {
                SearchScreen(
                    uiState = LoopaUiState(
                        searchQuery = "Mind-bending sci-fi",
                        searchMode = SearchMode.AI_VIBE,
                        aiMatches = listOf(AiSearchMatch(movieResult, 96, "Hidden description reasoning")),
                        suggestedVibes = listOf("Dystopian neon city with synthwave rain"),
                    ),
                    onQueryChange = {},
                    onModeChange = {},
                    onFilterChange = {},
                    onPerformFastSearch = { _, _ -> },
                    onSubmitAiPrompt = {},
                    onRefreshRecs = {},
                    onLikeRec = {},
                    onDislikeRec = {},
                    onAddToLibrary = { _, _ -> },
                    onMediaClick = {},
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }

        // Unified 2-column FastSearchPosterCard grid without aiReasoning or mood prompts or VIBE! sticker
        composeTestRule.onNodeWithTag("search_result_movie_27205").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 matches · Vibe").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Hidden description reasoning").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("VIBE!").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Dystopian neon city with synthwave rain").assertCountEquals(0)
    }

    @Test
    fun searchScreenFastEmptyShowsTryVibeButtonAndLeadingIconTogglesCleanly() {
        var submittedAiPrompt: String? = null
        var toggledMode: SearchMode? = null

        composeTestRule.setContent {
            LoopaTheme {
                SearchScreen(
                    uiState = LoopaUiState(
                        searchQuery = "shah rukh khan movies",
                        searchMode = SearchMode.FAST,
                        liveSearchResults = emptyList(),
                        suggestedVibes = listOf("Dystopian neon city with synthwave rain"),
                    ),
                    onQueryChange = {},
                    onModeChange = { toggledMode = it },
                    onFilterChange = {},
                    onPerformFastSearch = { _, _ -> },
                    onSubmitAiPrompt = { submittedAiPrompt = it },
                    onRefreshRecs = {},
                    onLikeRec = {},
                    onDislikeRec = {},
                    onAddToLibrary = { _, _ -> },
                    onMediaClick = {},
                    contentPadding = PaddingValues(0.dp),
                )
            }
        }

        // Leading icon toggles mode cleanly without auto-submitting AI prompt
        composeTestRule.onNodeWithTag("search_bar_mode_icon").performClick()
        assertEquals(SearchMode.AI_VIBE, toggledMode)
        assertNull(submittedAiPrompt)

        // Empty state offers explicit "Try Vibe AI" button
        composeTestRule.onNodeWithTag("search_try_vibe_button").assertIsDisplayed().performClick()
        assertEquals("shah rukh khan movies", submittedAiPrompt)
    }

    @Test
    fun mediaDetailScreenOmitsShareAndDuotoneAndShowsPopupCollectionsSliderEpisodesAndCast() {
        val episodes = (1..7).map { epNum ->
            Episode("ep_$epNum", 1, epNum, "Episode $epNum", 42, "Summary $epNum", false)
        }
        val media = MediaItem(
            id = "tv_27205",
            title = "Severance",
            mediaType = MediaType.TV,
            releaseYear = 2022,
            creator = "Dan Erickson",
            genres = listOf("Sci-Fi"),
            synopsis = "Work-life severance.",
            runtimeMinutes = 48,
            communityScore = 8.7,
            watchStatus = WatchStatus.WATCHING,
            seasons = listOf(Season(1, episodes)),
            cast = listOf(CastMember("Adam Scott", "Mark Scout")),
        )
        var createdName: String? = null

        composeTestRule.setContent {
            LoopaTheme {
                MediaDetailScreen(
                    media = media,
                    customCollections = ThemePreferencesStore.defaultStarterCollections(),
                    showBackButton = true,
                    onBack = {},
                    onStatusSelected = {},
                    onToggleEpisode = { _, _ -> },
                    onMarkSeasonWatched = {},
                    onRatingSelected = {},
                    onToggleMediaInCollection = { _, _ -> },
                    onCreateAndAddCollection = { createdName = it },
                    onUpdateWatchedDate = { _, _ -> },
                    onSaveNotes = {},
                    onSyncPing = {},
                )
            }
        }

        // Share & Duotone toggle must be removed; top-right Remove & metadata-row Add to Collection visible
        composeTestRule.onAllNodesWithText("Share").assertCountEquals(0)
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("detail_toolbar_share")).fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("detail_duotone_toggle")).fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("detail_remove_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_add_collection_btn").assertIsDisplayed()

        // Rating slider replaces 10-star row
        composeTestRule.onNodeWithTag("detail_rating_slider").assertExists()
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("detail_rate_1")).fetchSemanticsNodes().size)

        // Clicking metadata-row Add to Collection opens AlertDialog pop-up
        composeTestRule.onNodeWithTag("detail_add_collection_btn").performClick()
        composeTestRule.onNodeWithTag("detail_collection_row_col_movies").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_new_collection_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithText("Done").performClick()
        assertNull(createdName)

        // Initially shows 5 episodes with expandable toggle for 7 episodes
        composeTestRule.onNodeWithTag("detail_lazy_column")
            .performScrollToNode(hasTestTag("detail_episodes_expand_toggle"))
        composeTestRule.onNodeWithTag("episode_row_ep_5").assertExists()
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("episode_row_ep_6")).fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("detail_episodes_expand_toggle").performClick()
        composeTestRule.onNodeWithTag("detail_lazy_column")
            .performScrollToNode(hasTestTag("episode_row_ep_7"))
        composeTestRule.onNodeWithTag("episode_row_ep_7").assertIsDisplayed()

        // Cast section renders at bottom
        composeTestRule.onNodeWithTag("detail_lazy_column")
            .performScrollToNode(hasTestTag("detail_cast_section"))
        composeTestRule.onNodeWithTag("detail_cast_section").assertIsDisplayed()
        composeTestRule.onNodeWithText("Adam Scott").assertIsDisplayed()
    }

    @Test
    fun settingsScreenRendersThreeWebParitySectionsWithoutSyncOrAccessibilityBlocks() {
        composeTestRule.setContent {
            LoopaTheme {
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

        composeTestRule.onNodeWithText("SUPABASE CLOUD ACCOUNT & LWW SYNC").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_duotone_switch"))
        composeTestRule.onNodeWithText("EXPRESSIVE COLOR WORLDS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_lazy_column")
            .performScrollToNode(hasTestTag("settings_import_file"))
        composeTestRule.onNodeWithText("DATA PORTABILITY (IMPORT & EXPORT)").assertIsDisplayed()

        // Removed blocks must remain absent (including reduced motion toggle)
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("settings_reduced_motion_switch")).fetchSemanticsNodes().size)
        composeTestRule.onAllNodesWithText("Reduce Expressive Motion").assertCountEquals(0)
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("settings_offline_toggle")).fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("settings_flush_sync_button")).fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodes(hasTestTag("settings_rtl_switch")).fetchSemanticsNodes().size)
    }
}
