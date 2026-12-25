package com.loopa

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.loopa.app.R
import com.loopa.data.LocalPreviewLoopaRepository
import com.loopa.data.LoopaPortabilityCodecImpl
import com.loopa.data.ThemePreferencesStore
import com.loopa.ui.components.CollectionIconChoices
import com.loopa.ui.components.collectionIconLabel
import com.loopa.ui.components.collectionIconRes
import com.loopa.ui.components.normalizeCollectionIconId
import com.loopa.model.AiRecommendationParser
import com.loopa.model.ArtworkKey
import com.loopa.model.CustomCollection
import com.loopa.model.Episode
import com.loopa.model.ExpressivePalette
import com.loopa.model.FastSearchResult
import com.loopa.model.MediaDetailsResponse
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.RecommendationHistoryItem
import com.loopa.model.RecommendationsRequest
import com.loopa.model.RepositoryMode
import com.loopa.model.Season
import com.loopa.model.SearchMode
import com.loopa.model.ThemeMode
import com.loopa.model.WatchStatus
import com.loopa.network.LoopaApiService
import com.loopa.viewmodel.LoopaViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase3ComponentsAndDataUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testLocalPreviewRepositoryInitialCatalog() {
        val repo = LocalPreviewLoopaRepository()
        val items = repo.catalog.value
        assertTrue("Catalog should be pre-seeded", items.isNotEmpty())

        val bladeRunner = repo.getById("mov_blade_runner_2049")
        assertNotNull(bladeRunner)
        assertEquals(MediaType.MOVIE, bladeRunner?.mediaType)

        val tokyoVice = repo.getById("tv_tokyo_vice")
        assertNotNull(tokyoVice)
        assertEquals(MediaType.TV, tokyoVice?.mediaType)

        val frieren = repo.getById("ani_frieren")
        assertNotNull(frieren)
        assertEquals(MediaType.ANIME, frieren?.mediaType)
    }

    @Test
    fun testLocalPreviewRepositorySearchFast() {
        val repo = LocalPreviewLoopaRepository()

        val resultsMovie = repo.searchFast("blade", MediaType.MOVIE)
        assertEquals(1, resultsMovie.size)
        assertEquals("Blade Runner 2049", resultsMovie.first().title)

        val resultsMismatchType = repo.searchFast("blade", MediaType.TV)
        assertTrue(resultsMismatchType.isEmpty())

        val allSciFi = repo.searchFast("sci-fi", null)
        assertTrue("Should find sci-fi titles", allSciFi.size >= 1)

        val emptySearch = repo.searchFast("", null)
        assertEquals(repo.catalog.value.size, emptySearch.size)
    }

    @Test
    fun testLocalPreviewRepositorySemanticVibeSearch() = runBlocking {
        val repo = LocalPreviewLoopaRepository()
        val prompts = repo.suggestedVibePrompts()
        assertTrue(prompts.isNotEmpty())

        val results = repo.semanticVibeSearch("synthwave neon rain", null)
        assertTrue(results.isNotEmpty())
        assertTrue("Top match should have high match percent", results.first().matchPercent >= 70)
        assertNotNull(results.first().reasoning)

        // Empty prompt fallback
        val emptyPromptResults = repo.semanticVibeSearch("", null)
        assertTrue(emptyPromptResults.isNotEmpty())
    }

    @Test
    fun testLocalPreviewRepositoryEpisodeOperations() = runBlocking {
        val repo = LocalPreviewLoopaRepository()
        val tokyoVice = repo.getById("tv_tokyo_vice")!!
        val initialWatched = tokyoVice.watchedEpisodes

        // Increment episode
        val incResult = repo.incrementEpisode("tv_tokyo_vice")
        assertNotNull(incResult)
        val updatedTokyoVice = repo.getById("tv_tokyo_vice")!!
        assertEquals(initialWatched + 1, updatedTokyoVice.watchedEpisodes)

        // Decrement episode
        val decResult = repo.decrementEpisode("tv_tokyo_vice")
        assertNotNull(decResult)
        val revertedTokyoVice = repo.getById("tv_tokyo_vice")!!
        assertEquals(initialWatched, revertedTokyoVice.watchedEpisodes)

        // Toggle specific episode
        repo.toggleEpisodeWatched("tv_tokyo_vice", seasonNumber = 1, episodeNumber = 1)
        val toggled = repo.getById("tv_tokyo_vice")!!
        val ep1 = toggled.seasons.first().episodes.first()
        assertFalse(ep1.watched)

        // Mark entire season watched
        repo.markSeasonWatched("tv_tokyo_vice", seasonNumber = 1)
        val seasonWatched = repo.getById("tv_tokyo_vice")!!
        assertTrue(seasonWatched.seasons.first().episodes.all { it.watched })
    }

    @Test
    fun testLocalPreviewRepositoryStatusRatingNotes() = runBlocking {
        val repo = LocalPreviewLoopaRepository()

        repo.updateWatchStatus("tv_tokyo_vice", WatchStatus.COMPLETED)
        assertEquals(WatchStatus.COMPLETED, repo.getById("tv_tokyo_vice")?.watchStatus)

        repo.updateUserRating("tv_tokyo_vice", 10)
        assertEquals(10, repo.getById("tv_tokyo_vice")?.userRating)

        repo.updatePersonalNotes("tv_tokyo_vice", "Masterpiece of neon atmosphere.")
        assertEquals("Masterpiece of neon atmosphere.", repo.getById("tv_tokyo_vice")?.personalNotes)
    }

    @Test
    fun testLocalPreviewRepositoryCustomMediaAndSync() = runBlocking {
        val repo = LocalPreviewLoopaRepository()

        val custom = repo.addCustomMedia(
            title = "Custom Cyberpunk Show",
            mediaType = MediaType.TV,
            year = 2025,
            totalEpisodes = 10,
            status = WatchStatus.WATCHING,
        )
        assertNotNull(custom)
        assertEquals("Custom Cyberpunk Show", custom.title)
        assertEquals(10, custom.totalEpisodes)
        assertEquals(WatchStatus.WATCHING, custom.watchStatus)
        assertNotNull(repo.getById(custom.id))

        // Offline simulation and sync queue
        repo.setOfflineSimulation(true)
        assertTrue(repo.syncState.value.isOfflineSimulated)

        val flushed = repo.flushPendingOperations()
        assertEquals(0, flushed)

        repo.setOfflineSimulation(false)
        assertFalse(repo.syncState.value.isOfflineSimulated)
    }

    @Test
    fun testPortabilityCodecExportAndImportJson() {
        val codec = LoopaPortabilityCodecImpl()
        val testItem = MediaItem(
            id = "test_item_1",
            title = "Test Movie",
            mediaType = MediaType.MOVIE,
            releaseYear = 2024,
            creator = "Test Director",
            genres = listOf("Sci-Fi"),
            synopsis = "A test synopsis.",
            runtimeMinutes = 120,
            communityScore = 8.5,
            userRating = 9,
            watchStatus = WatchStatus.COMPLETED,
            personalNotes = "Great movie",
        )

        val json = codec.exportToJson(listOf(testItem))
        assertTrue(json.contains("loopa.export.v2.3"))
        assertTrue(json.contains("Test Movie"))

        val importSummary = codec.parseImportPayload(json)
        assertEquals("Loopa JSON", importSummary.detectedFormat)
        assertEquals(1, importSummary.importedItems.size)
        val imported = importSummary.importedItems.first()
        assertEquals("Test Movie", imported.title)
        assertEquals(MediaType.MOVIE, imported.mediaType)
        assertEquals(WatchStatus.COMPLETED, imported.watchStatus)
        assertEquals(9, imported.userRating)
    }

    @Test
    fun testPortabilityCodecExportAndImportCsv() {
        val codec = LoopaPortabilityCodecImpl()
        val testItem = MediaItem(
            id = "test_item_2",
            title = "Test Show",
            mediaType = MediaType.TV,
            releaseYear = 2023,
            creator = "Showrunner",
            genres = listOf("Drama"),
            synopsis = "A show synopsis.",
            runtimeMinutes = 45,
            communityScore = 8.0,
            userRating = 8,
            watchStatus = WatchStatus.WATCHING,
        )

        val csv = codec.exportToCsv(listOf(testItem))
        assertTrue(csv.contains("id,title,media_type,release_year,status"))
        assertTrue(csv.contains("Test Show"))

        val importSummary = codec.parseImportPayload(csv)
        assertEquals("Loopa CSV", importSummary.detectedFormat)
        assertEquals(1, importSummary.importedItems.size)
        assertEquals("Test Show", importSummary.importedItems.first().title)
    }

    @Test
    fun testPortabilityCodecEdgeCases() {
        val codec = LoopaPortabilityCodecImpl()

        // Empty payload
        val emptyResult = codec.parseImportPayload("")
        assertEquals("Empty File", emptyResult.detectedFormat)
        assertTrue(emptyResult.importedItems.isEmpty())

        val whitespaceResult = codec.parseImportPayload("   \n\t  ")
        assertEquals("Empty File", whitespaceResult.detectedFormat)
        assertTrue(whitespaceResult.importedItems.isEmpty())

        // Letterboxd CSV simulation
        val letterboxdCsv = """
            Date,Name,Year,Letterboxd URI,Rating,Rewatch
            2024-01-15,Dune: Part Two,2024,https://boxd.it/test,4.5,No
        """.trimIndent()
        val lbResult = codec.parseImportPayload(letterboxdCsv)
        assertEquals("Letterboxd CSV", lbResult.detectedFormat)
        assertEquals(1, lbResult.importedItems.size)
        assertEquals("Dune: Part Two", lbResult.importedItems.first().title)

        // IMDb CSV simulation
        val imdbCsv = """
            Const,Your Rating,Date Rated,Title,URL,Title Type,IMDb Rating,Runtime (mins),Year,Genres,Num Votes,Release Date,Directors
            tt15239678,9,2024-03-01,Dune: Part Two,https://www.imdb.com/title/tt15239678/,movie,8.6,166,2024,Action,500000,2024-03-01,Denis Villeneuve
        """.trimIndent()
        val imdbResult = codec.parseImportPayload(imdbCsv)
        assertEquals("IMDb CSV", imdbResult.detectedFormat)
        assertEquals(1, imdbResult.importedItems.size)
        assertEquals("Dune: Part Two", imdbResult.importedItems.first().title)

        // MAL XML simulation
        val malXml = """
            <?xml version="1.0" encoding="UTF-8" ?>
            <myanimelist>
                <myinfo><user_name>TestUser</user_name></myinfo>
                <anime>
                    <series_animedb_id>52991</series_animedb_id>
                    <series_title>Sousou no Frieren</series_title>
                    <series_type>TV</series_type>
                    <series_episodes>28</series_episodes>
                    <my_watched_episodes>28</my_watched_episodes>
                    <my_score>10</my_score>
                    <my_status>Completed</my_status>
                </anime>
            </myanimelist>
        """.trimIndent()
        val malResult = codec.parseImportPayload(malXml)
        assertEquals("MyAnimeList XML", malResult.detectedFormat)
        assertEquals(1, malResult.importedItems.size)
        assertEquals("Sousou no Frieren", malResult.importedItems.first().title)
    }

    @Test
    fun testThemePreferencesStore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ThemePreferencesStore(context)

        store.setPalette(ExpressivePalette.CYAN_SURGE)
        store.setThemeMode(ThemeMode.DARK)
        store.setReducedMotion(true)
        store.setDuotonePosters(true)

        val prefs = store.preferencesFlow.first()
        assertEquals(ExpressivePalette.CYAN_SURGE, prefs.palette)
        assertEquals(ThemeMode.DARK, prefs.themeMode)
        assertTrue(prefs.reducedMotion)
        assertFalse(prefs.useDynamicColor)
        assertTrue(prefs.duotonePosters)

        store.setDuotonePosters(false)
        assertFalse(store.preferencesFlow.first().duotonePosters)

        store.resetCustomCollectionsToStarter()
        val starter = store.customCollectionsFlow.first()
        assertEquals(listOf("col_movies", "col_series", "col_animes"), starter.map { it.id })
        assertEquals(listOf("Movies", "Series", "Anime"), starter.map { it.name })

        // Legacy persisted starter label "Animes" migrates to "Anime", while user-created names are kept verbatim
        store.setCustomCollections(
            listOf(
                CustomCollection(id = "col_animes", name = "Animes", emoji = "torii", accentIndex = 2),
                CustomCollection(id = "col_custom_1", name = "Animes", emoji = "flame", accentIndex = 0),
            ),
        )
        val migrated = store.customCollectionsFlow.first()
        assertEquals("Anime", migrated.first { it.id == "col_animes" }.name)
        assertEquals("Animes", migrated.first { it.id == "col_custom_1" }.name)
        store.resetCustomCollectionsToStarter()
    }

    @Test
    fun testLoopaViewModelInteractions() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        ThemePreferencesStore(app).resetCustomCollectionsToStarter()
        val vm = LoopaViewModel(app)

        val state = vm.uiState.first { it.customCollections.isNotEmpty() }
        assertTrue("Guest catalog must start empty", state.catalog.isEmpty())
        assertEquals(listOf("col_movies", "col_series", "col_animes"), state.customCollections.map { it.id })

        val bladeRunner = LocalPreviewLoopaRepository.seedCuratedCatalog().first { it.id == "mov_blade_runner_2049" }
        vm.addFromSearch(bladeRunner, WatchStatus.PLAN_TO_WATCH)
        val stateWithItem = vm.uiState.first { ui ->
            ui.catalog.any { m -> m.id == "mov_blade_runner_2049" } &&
                ui.customCollections.firstOrNull { it.id == "col_movies" }?.mediaIds?.contains("mov_blade_runner_2049") == true
        }
        assertNotNull(stateWithItem.spotlightItem)
        assertTrue(stateWithItem.watchingCount >= 0)
        assertTrue(
            "Movie should auto-categorize into col_movies when no user collections exist",
            stateWithItem.customCollections.first { it.id == "col_movies" }.mediaIds.contains("mov_blade_runner_2049"),
        )

        // Discover filtering
        vm.setDiscoverFilter(MediaType.MOVIE)
        val stateFilterMovie = vm.uiState.first { it.discoverFilter == MediaType.MOVIE }
        assertEquals(MediaType.MOVIE, stateFilterMovie.discoverFilter)

        vm.setDiscoverFilter(null)
        val stateFilterNull = vm.uiState.first { it.discoverFilter == null }
        assertNull(stateFilterNull.discoverFilter)

        // List status filtering
        vm.setListStatusFilter(WatchStatus.COMPLETED)
        val stateStatus = vm.uiState.first { it.listStatusFilter == WatchStatus.COMPLETED }
        assertEquals(WatchStatus.COMPLETED, stateStatus.listStatusFilter)

        // Search mode
        vm.setSearchMode(SearchMode.AI_VIBE)
        val stateSearchMode = vm.uiState.first { it.searchMode == SearchMode.AI_VIBE }
        assertEquals(SearchMode.AI_VIBE, stateSearchMode.searchMode)

        // Fast search query
        vm.updateSearchQuery("Blade")
        val stateQuery = vm.uiState.first { it.searchQuery == "Blade" }
        assertEquals("Blade", stateQuery.searchQuery)
        assertTrue(stateQuery.fastSearchResults.any { it.title.contains("Blade") })

        // Theme palette change
        vm.setPalette(ExpressivePalette.SOLAR_AMBER)
        // Vivid default (duotonePosters = false) and Duotone toggle persistence
        val prevDuotone = vm.uiState.value.duotonePosters
        assertFalse("Duotone posters must default to false (Vivid)", prevDuotone)
        vm.toggleDuotonePosters()
        val stateDuotone = vm.uiState.first { it.duotonePosters != prevDuotone }
        assertTrue(stateDuotone.duotonePosters)
        val persistedPrefs = ThemePreferencesStore(app).preferencesFlow.first { it.duotonePosters }
        assertTrue(persistedPrefs.duotonePosters)

        vm.toggleDuotonePosters()
        vm.removeMediaFromLibrary("mov_blade_runner_2049")
        vm.uiState.first { it.catalog.none { m -> m.id == "mov_blade_runner_2049" } && !it.duotonePosters }
        ThemePreferencesStore(app).resetCustomCollectionsToStarter()
    }

    @Test
    fun testLiveSearchAndDetailsDtosParsing() = runBlocking {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val path = req.url.encodedPath
                val bodyJson = when {
                    path.endsWith("/api/search/fast") -> """
                        [
                          {
                            "id": 27205,
                            "mediaType": "movie",
                            "provider": "tmdb",
                            "title": "Inception",
                            "posterUrl": "https://image.tmdb.org/t/p/w154/edv5CZvWj09upOsy2Y6IwDhK8bt.jpg",
                            "year": "2010",
                            "score": 8.4
                          },
                          {
                            "id": 154587,
                            "mediaType": "anime",
                            "provider": "anilist",
                            "title": "Frieren: Beyond Journey's End",
                            "posterUrl": "https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587.jpg",
                            "year": "2023",
                            "score": 9.1
                          }
                        ]
                    """.trimIndent()
                    path.endsWith("/api/search/semantic") -> """
                        [
                          {
                            "id": 335984,
                            "mediaType": "movie",
                            "provider": "tmdb",
                            "title": "Blade Runner 2049",
                            "posterUrl": "https://image.tmdb.org/t/p/w154/gajva2L0rPYkEWjzgFlBXCAVBE5.jpg",
                            "year": "2017",
                            "score": 7.6,
                            "isAiMatch": true,
                            "aiReason": "Neon dystopia with haunting synthwave score"
                          }
                        ]
                    """.trimIndent()
                    path.endsWith("/api/media/details") -> """
                        {
                          "id": 27205,
                          "provider": "tmdb",
                          "mediaType": "movie",
                          "title": "Inception",
                          "posterUrl": "https://image.tmdb.org/t/p/w500/edv5CZvWj09upOsy2Y6IwDhK8bt.jpg",
                          "backdropUrl": "https://image.tmdb.org/t/p/original/s3TBrRGB1iav7gFOCNx3H31MoES.jpg",
                          "year": "2010",
                          "score": 8.4,
                          "synopsis": "A thief who steals corporate secrets through dream-sharing technology.",
                          "genres": ["Action", "Science Fiction", "Adventure"],
                          "totalEpisodes": 0,
                          "totalSeasons": 0,
                          "status": "Released",
                          "tagline": "Your mind is the scene of the crime.",
                          "runtime": "148 min"
                        }
                    """.trimIndent()
                    else -> "[]"
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(bodyJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val api = Retrofit.Builder()
            .baseUrl("https://loopa-test.local/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LoopaApiService::class.java)

        val fastResults = api.searchFast("inception")
        assertEquals(2, fastResults.size)
        val movieItem = fastResults[0].toMediaItem()
        assertEquals("movie_27205", movieItem.id)
        assertEquals("tmdb", movieItem.provider)
        assertEquals(MediaType.MOVIE, movieItem.mediaType)
        assertEquals(2010, movieItem.releaseYear)
        assertEquals(8.4, movieItem.communityScore, 0.01)
        assertTrue(movieItem.remotePosterUrl!!.contains("/w342/"))

        val animeItem = fastResults[1].toMediaItem()
        assertEquals("anime_154587", animeItem.id)
        assertEquals("anilist", animeItem.provider)
        assertEquals(MediaType.ANIME, animeItem.mediaType)
        assertEquals("https://s4.anilist.co/file/anilistcdn/media/anime/cover/large/bx154587.jpg", animeItem.remotePosterUrl)

        val semanticResults = api.searchSemantic("neon dystopia")
        assertEquals(1, semanticResults.size)
        assertEquals(true, semanticResults.first().isAiMatch)
        assertEquals("Neon dystopia with haunting synthwave score", semanticResults.first().aiReason)

        val details = api.getMediaDetails(id = 27205, type = "movie", provider = "tmdb")
        assertEquals(148, details.parsedRuntimeMinutes(120))
        val hydrated = details.toMediaItem(movieItem)
        assertEquals(148, hydrated.runtimeMinutes)
        assertEquals(listOf("Action", "Science Fiction", "Adventure"), hydrated.genres)
        assertEquals("https://image.tmdb.org/t/p/w1280/s3TBrRGB1iav7gFOCNx3H31MoES.jpg", hydrated.remoteBackdropUrl)
        assertEquals("Your mind is the scene of the crime.", hydrated.aiReasoning)
    }

    @Test
    fun testRecommendationsPayloadAndParsing() = runBlocking {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        var capturedRequestJson = ""

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val buf = Buffer()
                req.body?.writeTo(buf)
                capturedRequestJson = buf.readUtf8()
                val bodyJson = """
                    [
                      {
                        "title": "Paprika",
                        "mediaType": "anime",
                        "genre": "Sci-Fi",
                        "releaseYear": "2006",
                        "imageUrl": "https://s4.anilist.co/paprika.jpg",
                        "reasoning": "Surreal dream-diving thriller akin to Inception"
                      },
                      {
                        "title": "Dark City",
                        "mediaType": "movie",
                        "genre": "Neo-Noir",
                        "releaseYear": "1998",
                        "imageUrl": "",
                        "reasoning": "Shifting nocturnal metropolis mystery"
                      }
                    ]
                """.trimIndent()
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(bodyJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val api = Retrofit.Builder()
            .baseUrl("https://loopa-test.local/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LoopaApiService::class.java)

        val payload = RecommendationsRequest(
            history = listOf(RecommendationHistoryItem("Inception", "movie")),
            likedTitles = listOf("Blade Runner 2049"),
            dislikedTitles = listOf("Cats"),
        )
        val recs = api.getRecommendations(payload)

        assertTrue(capturedRequestJson.contains("\"history\""))
        assertTrue(capturedRequestJson.contains("\"likedTitles\""))
        assertTrue(capturedRequestJson.contains("\"dislikedTitles\""))
        assertTrue(capturedRequestJson.contains("Blade Runner 2049"))
        assertEquals(2, recs.size)
        assertEquals("Paprika", recs[0].title)
        assertEquals("anime", recs[0].mediaType)

        // Verify lenient markdown & wrapper parsing
        val fenced = """
            ```json
            {"recommendations":[{"title":"Akira","mediaType":"anime","genre":"Cyberpunk","releaseYear":"1988","reasoning":"Iconic neo-tokyo"}]}
            ```
        """.trimIndent()
        val parsedWrapped = AiRecommendationParser.parseRecommendationsJson(fenced, moshi)
        assertEquals(1, parsedWrapped.size)
        assertEquals("Akira", parsedWrapped.first().title)
    }

    @Test
    fun testCustomCollectionsAndDiaryUpdatesInPreviewViewModel() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = LoopaViewModel(app)
        vm.setRepositoryMode(RepositoryMode.PREVIEW)

        val previewState = vm.uiState.first { it.repositoryMode == RepositoryMode.PREVIEW && it.catalog.isNotEmpty() }
        val initialCollectionCount = previewState.customCollections.size

        // Create collection
        vm.createCollection(name = "90s Classics", emoji = "📼", accentIndex = 2)
        val afterCreate = vm.uiState.first { it.customCollections.size == initialCollectionCount + 1 }
        val createdCol = afterCreate.customCollections.first { it.name == "90s Classics" }
        assertEquals("📼", createdCol.emoji)

        // Toggle media into collection
        vm.toggleMediaInCollection(createdCol.id, "mov_blade_runner_2049")
        val afterAdd = vm.uiState.first { state ->
            state.customCollections.firstOrNull { it.id == createdCol.id }?.mediaIds?.contains("mov_blade_runner_2049") == true
        }
        assertTrue(afterAdd.customCollections.first { it.id == createdCol.id }.mediaIds.contains("mov_blade_runner_2049"))

        // Toggle media back out
        vm.toggleMediaInCollection(createdCol.id, "mov_blade_runner_2049")
        val afterRemove = vm.uiState.first { state ->
            state.customCollections.firstOrNull { it.id == createdCol.id }?.mediaIds?.contains("mov_blade_runner_2049") == false
        }
        assertFalse(afterRemove.customCollections.first { it.id == createdCol.id }.mediaIds.contains("mov_blade_runner_2049"))

        // Update diary date & rating
        val diaryTs = 1_730_000_000_000L
        vm.updateWatchedDate("mov_blade_runner_2049", diaryTs)
        vm.updateRating("mov_blade_runner_2049", 9)
        val afterDiary = vm.uiState.first { state ->
            val m = state.catalog.firstOrNull { it.id == "mov_blade_runner_2049" }
            m?.watchedDateMillis == diaryTs && m.userRating == 9
        }
        assertEquals(diaryTs, afterDiary.catalog.first { it.id == "mov_blade_runner_2049" }.watchedDateMillis)

        // Live fast search, personalized recs & external media add in Preview mode
        vm.performFastSearch("Dune", MediaType.MOVIE)
        val afterSearch = vm.uiState.first { !it.isSearchingFast && it.liveSearchResults.isNotEmpty() }
        assertTrue(afterSearch.liveSearchResults.any { it.title.contains("Dune") })
        assertEquals(com.loopa.model.SearchMode.FAST, afterSearch.searchMode)

        // Intent-looking queries & 0-match fast queries must stay in FAST mode (never auto-hijack to AI_VIBE)
        vm.performFastSearch("shah rukh khan movies", null)
        val afterActorQuery = vm.uiState.first { !it.isSearchingFast && it.searchQuery == "shah rukh khan movies" }
        assertEquals(com.loopa.model.SearchMode.FAST, afterActorQuery.searchMode)
        assertTrue(afterActorQuery.liveSearchResults.isEmpty())

        vm.refreshPersonalizedRecommendations()
        val afterRecs = vm.uiState.first { !it.isLoadingRecs && it.personalizedRecs.isNotEmpty() }
        assertTrue(afterRecs.personalizedRecs.isNotEmpty())

        val externalItem = MediaItem(
            id = "movie_999999",
            title = "Ghost in the Shell",
            mediaType = MediaType.ANIME,
            releaseYear = 1995,
            creator = "Mamoru Oshii",
            genres = listOf("Sci-Fi", "Cyberpunk"),
            synopsis = "A cyborg policewoman hunts a mysterious hacker.",
            runtimeMinutes = 83,
            communityScore = 8.5,
        )
        vm.addExternalMediaToLibrary(externalItem, WatchStatus.COMPLETED, createdCol.id)
        val afterExtAdd = vm.uiState.first { it.catalog.any { m -> m.id == "movie_999999" } }
        val savedExt = afterExtAdd.catalog.first { it.id == "movie_999999" }
        assertEquals(WatchStatus.COMPLETED, savedExt.watchStatus)
        assertNotNull(savedExt.watchedDateMillis)
        assertTrue(afterExtAdd.customCollections.first { it.id == createdCol.id }.mediaIds.contains("movie_999999"))

        // Remove media from library
        vm.removeMediaFromLibrary("movie_999999")
        val afterRemoveMedia = vm.uiState.first { state ->
            state.catalog.none { it.id == "movie_999999" }
        }
        assertTrue(afterRemoveMedia.catalog.none { it.id == "movie_999999" })
        assertFalse(afterRemoveMedia.customCollections.first { it.id == createdCol.id }.mediaIds.contains("movie_999999"))

        // Delete collection
        vm.deleteCollection(createdCol.id)
        val afterDelete = vm.uiState.first { state ->
            state.customCollections.none { it.id == createdCol.id }
        }
        assertTrue(afterDelete.customCollections.none { it.id == createdCol.id })
    }

    @Test
    fun testSearchAutoCategorizationAndPickerDetectionLogic() {
        val defaults = ThemePreferencesStore.defaultStarterCollections()
        assertEquals(3, defaults.size)
        assertEquals(listOf("col_movies", "col_series", "col_animes"), defaults.map { it.id })
        assertFalse(LoopaViewModel.hasUserCreatedCollections(defaults))

        assertEquals("col_movies", LoopaViewModel.resolveAutoCollectionId(MediaType.MOVIE, defaults))
        assertEquals("col_series", LoopaViewModel.resolveAutoCollectionId(MediaType.TV, defaults))
        assertEquals("col_animes", LoopaViewModel.resolveAutoCollectionId(MediaType.ANIME, defaults))

        // If a default collection was deleted, auto-resolve returns null for that type instead of crashing
        val withoutAnimes = defaults.filterNot { it.id == "col_animes" }
        assertFalse(LoopaViewModel.hasUserCreatedCollections(withoutAnimes))
        assertNull(LoopaViewModel.resolveAutoCollectionId(MediaType.ANIME, withoutAnimes))
        assertEquals("col_movies", LoopaViewModel.resolveAutoCollectionId(MediaType.MOVIE, withoutAnimes))

        // If user created any custom collection, hasUserCreatedCollections is true and auto-resolve defers to picker
        val withCustom = defaults + com.loopa.model.CustomCollection(
            id = "col_custom12",
            name = "Weekend Picks",
            emoji = "🔥",
            accentIndex = 3,
        )
        assertTrue(LoopaViewModel.hasUserCreatedCollections(withCustom))
        assertNull(LoopaViewModel.resolveAutoCollectionId(MediaType.MOVIE, withCustom))
    }

    @Test
    fun testCollectionIconNormalizationAndDrawableResolution() {
        assertEquals(12, CollectionIconChoices.size)

        val expectedMappings = listOf(
            Triple("clapper", "🎬", R.drawable.ic_col_clapper),
            Triple("tv", "📺", R.drawable.ic_col_tv),
            Triple("torii", "⛩️", R.drawable.ic_col_torii),
            Triple("rocket", "🚀", R.drawable.ic_col_rocket),
            Triple("moon", "🌙", R.drawable.ic_col_moon),
            Triple("planet", "🪐", R.drawable.ic_col_planet),
            Triple("brain", "🧠", R.drawable.ic_col_brain),
            Triple("flame", "🔥", R.drawable.ic_col_flame),
            Triple("gem", "💎", R.drawable.ic_col_gem),
            Triple("masks", "🎭", R.drawable.ic_col_masks),
            Triple("trophy", "🏆", R.drawable.ic_col_trophy),
            Triple("ghost", "👻", R.drawable.ic_col_ghost),
        )

        expectedMappings.forEach { (id, legacyEmoji, expectedRes) ->
            assertEquals(id, normalizeCollectionIconId(id))
            assertEquals(id, normalizeCollectionIconId(legacyEmoji))
            assertEquals(expectedRes, collectionIconRes(id))
            assertEquals(expectedRes, collectionIconRes(legacyEmoji))
            assertTrue(collectionIconLabel(id).isNotBlank())
        }

        // Legacy VHS / camera emojis and fallback behavior
        assertEquals("clapper", normalizeCollectionIconId("📼"))
        assertEquals(R.drawable.ic_col_clapper, collectionIconRes("📼"))
        assertEquals("clapper", normalizeCollectionIconId("  "))
        assertEquals("clapper", normalizeCollectionIconId("unknown_icon"))
        assertEquals(R.drawable.ic_col_clapper, collectionIconRes("unknown_icon"))
    }
}
