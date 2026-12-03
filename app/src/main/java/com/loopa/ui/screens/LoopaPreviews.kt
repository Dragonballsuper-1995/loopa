package com.loopa.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.loopa.data.ThemePreferencesStore
import com.loopa.model.AiSearchMatch
import com.loopa.model.CastMember
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.SearchMode
import com.loopa.model.WatchStatus
import com.loopa.ui.theme.LoopaTheme
import com.loopa.viewmodel.LoopaUiState

private val PreviewSampleItems = listOf(
    MediaItem(
        id = "movie_27205",
        title = "Inception",
        mediaType = MediaType.MOVIE,
        releaseYear = 2010,
        creator = "Christopher Nolan",
        genres = listOf("Sci-Fi", "Thriller"),
        synopsis = "A thief enters dreams to plant an idea.",
        runtimeMinutes = 148,
        communityScore = 8.4,
        watchStatus = WatchStatus.COMPLETED,
        aiReasoning = "Should stay hidden on Search/Vibe cards.",
        cast = listOf(
            CastMember("Leonardo DiCaprio", "Dom Cobb"),
            CastMember("Joseph Gordon-Levitt", "Arthur"),
            CastMember("Elliot Page", "Ariadne"),
        ),
    ),
    MediaItem(
        id = "anime_154587",
        title = "Frieren",
        mediaType = MediaType.ANIME,
        releaseYear = 2023,
        creator = "Madhouse",
        genres = listOf("Fantasy", "Adventure"),
        synopsis = "An elven mage reflects on time and friendship.",
        runtimeMinutes = 24,
        communityScore = 9.1,
        watchStatus = WatchStatus.NONE,
        aiReasoning = "Should stay hidden on Search/Vibe cards.",
    ),
)

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun DiscoverScreenPreview() {
    LoopaTheme {
        DiscoverScreen(
            uiState = LoopaUiState(
                catalog = PreviewSampleItems,
                customCollections = ThemePreferencesStore.defaultStarterCollections(),
            ),
            onOpenCollection = {},
            onCreateCollection = { _, _, _ -> },
            onOpenSearch = {},
            contentPadding = PaddingValues(0.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun SearchScreenBlankPreview() {
    LoopaTheme {
        SearchScreen(
            uiState = LoopaUiState(
                catalog = PreviewSampleItems,
                personalizedRecs = PreviewSampleItems,
                suggestedVibes = listOf(
                    "Dystopian neon city with synthwave rain",
                    "Whimsical floating skies & bittersweet journey",
                    "Mind-bending sci-fi mystery thriller",
                ),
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

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun SearchScreenVibeResultsPreview() {
    LoopaTheme {
        SearchScreen(
            uiState = LoopaUiState(
                searchQuery = "Mind-bending sci-fi mystery thriller",
                searchMode = SearchMode.AI_VIBE,
                aiMatches = PreviewSampleItems.map { AiSearchMatch(it, 95, it.aiReasoning) },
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

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun MediaDetailScreenPreview() {
    LoopaTheme {
        MediaDetailScreen(
            media = PreviewSampleItems.first(),
            customCollections = ThemePreferencesStore.defaultStarterCollections(),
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

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
fun SettingsScreenPreview() {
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
