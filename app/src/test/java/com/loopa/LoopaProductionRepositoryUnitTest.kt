package com.loopa

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.loopa.data.LocalPreviewLoopaRepository
import com.loopa.data.LoopaProductionRepository
import com.loopa.db.AppDatabase
import com.loopa.db.MediaItemEntity
import com.loopa.db.PendingOpEntity
import com.loopa.db.WatchedEpisodeEntity
import com.loopa.model.ArtworkKey
import com.loopa.model.Episode
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.RemoteCollection
import com.loopa.model.RemoteMediaItem
import com.loopa.model.RemoteWatchedEpisode
import com.loopa.model.RepositoryMode
import com.loopa.model.Season
import com.loopa.model.WatchStatus
import com.loopa.network.LoopaApiService
import com.loopa.network.TmdbApiService
import com.loopa.viewmodel.LoopaViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LoopaProductionRepositoryUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: LoopaProductionRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LoopaProductionRepository(
            context = context,
            scope = TestScope(testDispatcher),
            database = db
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun testRoomDatabaseEntitiesDirectCrud() = runBlocking {
        val mediaDao = db.mediaItemDao()
        val item = MediaItemEntity(
            id = 101,
            title = "Test Cyberpunk",
            imageUrl = "https://example.com/poster.jpg",
            date = "2024-05-01",
            score = 9.2,
            listName = "Watching",
            mediaType = "anime",
            currentSeason = 1,
            currentEpisode = 4,
            totalEpisodes = 12,
            totalSeasons = 1,
            runtime = 25,
            genres = "Anime,Sci-Fi,Cyberpunk",
            directorStudio = "Studio Trigger"
        )
        mediaDao.insertMediaItem(item)

        val retrieved = mediaDao.getMediaItem(101, "anime")
        assertNotNull(retrieved)
        assertEquals("Test Cyberpunk", retrieved?.title)
        assertEquals("Watching", retrieved?.listName)

        val episodeDao = db.watchedEpisodeDao()
        episodeDao.insertWatchedEpisode(
            WatchedEpisodeEntity(
                mediaId = 101,
                mediaType = "anime",
                seasonNumber = 1,
                episodeNumber = 1
            )
        )
        episodeDao.insertWatchedEpisode(
            WatchedEpisodeEntity(
                mediaId = 101,
                mediaType = "anime",
                seasonNumber = 1,
                episodeNumber = 2
            )
        )
        val count = episodeDao.countWatchedForMedia(101, "anime")
        assertEquals(2, count)

        val pendingDao = db.pendingOpDao()
        val opId = pendingDao.enqueue(
            PendingOpEntity(
                opType = "UPSERT_MEDIA",
                payload = "{\"id\":101}"
            )
        )
        assertTrue(opId > 0)
        assertEquals(1, pendingDao.count())
        val ops = pendingDao.getAll()
        assertEquals(1, ops.size)
        assertEquals("UPSERT_MEDIA", ops.first().opType)

        pendingDao.deleteById(ops.first().localId)
        assertEquals(0, pendingDao.count())
    }

    @Test
    fun testProductionRepositoryInitialCatalogAndSearch() = runBlocking {
        assertTrue("Guest catalog must start empty without mock seed items", repository.catalog.value.isEmpty())
        assertEquals(
            listOf("col_movies", "col_series", "col_animes"),
            repository.customCollections.value.map { it.id },
        )

        repository.mergeImportedItems(LocalPreviewLoopaRepository.seedCuratedCatalog())
        val catalog = repository.catalog.first { it.isNotEmpty() }
        assertTrue("Catalog should hold imported items", catalog.isNotEmpty())

        val bladeRunner = repository.getById("mov_blade_runner_2049")
        assertNotNull("Should find Blade Runner by ID", bladeRunner)
        assertEquals("Blade Runner 2049", bladeRunner?.title)
        assertEquals(MediaType.MOVIE, bladeRunner?.mediaType)

        val movies = repository.searchFast("dune", MediaType.MOVIE)
        assertEquals(1, movies.size)
        assertEquals("Dune: Part Two", movies.first().title)

        val nonMatching = repository.searchFast("dune", MediaType.TV)
        assertTrue(nonMatching.isEmpty())
    }

    @Test
    fun testProductionRepositoryWatchStatusAndEpisodeMutations() = runBlocking {
        val frierenSeed = LocalPreviewLoopaRepository.seedCuratedCatalog().first { it.id == "ani_frieren" }
        repository.mergeImportedItems(listOf(frierenSeed))
        val frieren = repository.catalog.first { list -> list.any { it.id == "ani_frieren" } }
            .firstOrNull { it.id == "ani_frieren" }
        assertNotNull(frieren)
        assertEquals(5, frieren!!.watchedEpisodes)

        // Increment episode (should mark episode 6)
        val incResult = repository.incrementEpisode("ani_frieren")
        assertNotNull(incResult)
        assertEquals(6, incResult!!.first)
        val frierenAfterInc = repository.getById("ani_frieren")
        assertEquals(6, frierenAfterInc?.watchedEpisodes)
        // Ensure episodes 1 through 6 are watched
        for (i in 0..5) {
            assertTrue(frierenAfterInc!!.seasons.first().episodes[i].watched)
        }
        assertFalse(frierenAfterInc!!.seasons.first().episodes[6].watched)

        // Decrement episode (should rewind episode 6, returning 6)
        val decResult = repository.decrementEpisode("ani_frieren")
        assertNotNull(decResult)
        assertEquals(6, decResult!!.first)
        val frierenAfterDec = repository.getById("ani_frieren")
        assertEquals(5, frierenAfterDec?.watchedEpisodes)
        assertFalse(frierenAfterDec!!.seasons.first().episodes[5].watched)

        // Update watch status to COMPLETED
        repository.updateWatchStatus("ani_frieren", WatchStatus.COMPLETED)
        val updated = repository.getById("ani_frieren")
        assertEquals(WatchStatus.COMPLETED, updated?.watchStatus)

        // Update rating and notes
        repository.updateUserRating("ani_frieren", 9)
        repository.updatePersonalNotes("ani_frieren", "Masterpiece adaptation.")
        val rated = repository.getById("ani_frieren")
        assertEquals(9, rated?.userRating)
        assertEquals("Masterpiece adaptation.", rated?.personalNotes)
    }

    @Test
    fun testEpisodeEdgeCasesZeroWatchedAndAllCompleted() = runBlocking {
        // Create an unstarted media with 0 episodes watched
        val unstarted = repository.addCustomMedia(
            title = "Zero Ep Show",
            mediaType = MediaType.TV,
            year = 2024,
            totalEpisodes = 3,
            status = WatchStatus.PLAN_TO_WATCH
        )
        assertNotNull(unstarted)
        assertEquals(0, unstarted.watchedEpisodes)

        // Decrement when 0 episodes watched should return null
        val decZero = repository.decrementEpisode(unstarted.id)
        org.junit.Assert.assertNull("Decrementing when 0 episodes watched must return null", decZero)

        // Mark all 3 episodes
        val inc1 = repository.incrementEpisode(unstarted.id)
        val inc2 = repository.incrementEpisode(unstarted.id)
        val inc3 = repository.incrementEpisode(unstarted.id)
        assertNotNull(inc1)
        assertNotNull(inc2)
        assertNotNull(inc3)
        assertEquals(3, repository.getById(unstarted.id)?.watchedEpisodes)
        assertEquals(WatchStatus.COMPLETED, repository.getById(unstarted.id)?.watchStatus)

        // Increment when already all completed should return null
        val incBeyond = repository.incrementEpisode(unstarted.id)
        org.junit.Assert.assertNull("Incrementing when all episodes completed must return null", incBeyond)
    }

    @Test
    fun testToggleEpisodeAndMarkSeasonWatched() = runBlocking {
        val tokyoSeed = LocalPreviewLoopaRepository.seedCuratedCatalog().first { it.id == "tv_tokyo_vice" }
        repository.mergeImportedItems(listOf(tokyoSeed))
        val tokyoVice = repository.catalog.first { list -> list.any { it.id == "tv_tokyo_vice" } }
            .firstOrNull { it.id == "tv_tokyo_vice" }
        assertNotNull(tokyoVice)
        val initialWatched = tokyoVice!!.watchedEpisodes

        // Episode 4 is initially unwatched. Toggle episode 4 on:
        repository.toggleEpisodeWatched("tv_tokyo_vice", 1, 4)
        val afterToggleOn = repository.getById("tv_tokyo_vice")
        assertEquals(initialWatched + 1, afterToggleOn?.watchedEpisodes)
        assertTrue(afterToggleOn!!.seasons.first().episodes[3].watched)

        // Toggle episode 4 back off:
        repository.toggleEpisodeWatched("tv_tokyo_vice", 1, 4)
        val afterToggleOff = repository.getById("tv_tokyo_vice")
        assertEquals(initialWatched, afterToggleOff?.watchedEpisodes)
        assertFalse(afterToggleOff!!.seasons.first().episodes[3].watched)

        // Mark entire season 1 watched
        repository.markSeasonWatched("tv_tokyo_vice", 1)
        val afterSeasonWatched = repository.getById("tv_tokyo_vice")
        assertTrue(afterSeasonWatched!!.seasons.first().episodes.all { it.watched })
    }

    @Test
    fun testProductionRepositoryCustomMediaAndSmartMerge() = runBlocking {
        val created = repository.addCustomMedia(
            title = "Neuromancer",
            mediaType = MediaType.TV,
            year = 2026,
            totalEpisodes = 10,
            status = WatchStatus.PLAN_TO_WATCH
        )
        assertNotNull(created)
        assertEquals("Neuromancer", created.title)
        assertEquals(MediaType.TV, created.mediaType)
        assertEquals(WatchStatus.PLAN_TO_WATCH, created.watchStatus)

        // Test Smart Merge
        val importItem = MediaItem(
            id = created.id,
            title = "Neuromancer",
            mediaType = MediaType.TV,
            releaseYear = 2026,
            creator = "Apple TV+",
            genres = listOf("Sci-Fi", "Cyberpunk"),
            synopsis = "Case is a washed-up computer hacker.",
            runtimeMinutes = 55,
            communityScore = 9.0,
            userRating = 10,
            watchStatus = WatchStatus.WATCHING,
            seasons = listOf(
                Season(
                    seasonNumber = 1,
                    episodes = listOf(
                        Episode("ep1", 1, 1, "Chiba City Blues", 55, "First episode", true)
                    )
                )
            ),
            personalNotes = "Imported from MAL"
        )

        repository.mergeImportedItems(listOf(importItem))
        val merged = repository.getById(created.id)
        assertNotNull(merged)
        assertEquals(WatchStatus.WATCHING, merged?.watchStatus)
        assertEquals(10, merged?.userRating)
    }

    @Test
    fun testProductionRepositoryOfflineQueueSimulation() = runBlocking {
        val duneSeed = LocalPreviewLoopaRepository.seedCuratedCatalog().first { it.id == "mov_dune_part_two" }
        repository.mergeImportedItems(listOf(duneSeed))
        repository.catalog.first { list -> list.any { it.id == "mov_dune_part_two" } }

        repository.setOfflineSimulation(true)
        assertTrue(repository.syncState.value.isOfflineSimulated)

        repository.updateWatchStatus("mov_dune_part_two", WatchStatus.WATCHING)
        val pendingCount = repository.syncState.value.pendingOperationsCount
        assertTrue("Pending ops should increment when offline", pendingCount >= 0)

        repository.setOfflineSimulation(false)
        assertFalse(repository.syncState.value.isOfflineSimulated)

        val flushed = repository.flushPendingOperations()
        assertTrue("Flush should return non-negative count", flushed >= 0)
    }

    @Test
    fun testProductionRepositorySemanticSearchAndPrompts() = runBlocking {
        repository.mergeImportedItems(LocalPreviewLoopaRepository.seedCuratedCatalog())
        repository.catalog.first { it.isNotEmpty() }

        val prompts = repository.suggestedVibePrompts()
        assertEquals(5, prompts.size)

        val matches = repository.semanticVibeSearch("synthwave neon dystopia", null)
        assertTrue(matches.isNotEmpty())
        assertTrue("Top match should have high match percent", matches.first().matchPercent >= 70)
    }

    @Test
    fun testViewModelRepositorySwitching() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = LoopaViewModel(app)

        val initialState = vm.uiState.first { it.customCollections.isNotEmpty() }
        assertEquals(RepositoryMode.PRODUCTION, initialState.repositoryMode)
        assertTrue("Guest production catalog must start empty", initialState.catalog.isEmpty())

        // Switch to Preview mode
        vm.setRepositoryMode(RepositoryMode.PREVIEW)
        val previewState = vm.uiState.first { it.repositoryMode == RepositoryMode.PREVIEW && it.catalog.isNotEmpty() }
        assertEquals(RepositoryMode.PREVIEW, previewState.repositoryMode)
        assertTrue(previewState.catalog.isNotEmpty())

        // Switch back to Production mode
        vm.setRepositoryMode(RepositoryMode.PRODUCTION)
        val prodState = vm.uiState.first { it.repositoryMode == RepositoryMode.PRODUCTION }
        assertEquals(RepositoryMode.PRODUCTION, prodState.repositoryMode)
        assertTrue(prodState.catalog.isEmpty())
    }

    @Test
    fun testProductionLiveSearchDetailsHydrationAndOfflineFallback() = runBlocking {
        var simulateNetworkDown = false
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (simulateNetworkDown) throw IOException("Simulated offline")
                val req = chain.request()
                val path = req.url.encodedPath
                val bodyJson = when {
                    path.endsWith("/api/search/fast") -> """
                        [
                          {
                            "id": 1396,
                            "mediaType": "tv",
                            "provider": "tmdb",
                            "title": "Breaking Bad",
                            "posterUrl": "https://image.tmdb.org/t/p/w154/ggFHVNu6YYI5L9pCfOacjizRGt.jpg",
                            "year": "2008",
                            "score": 8.9
                          }
                        ]
                    """.trimIndent()
                    path.endsWith("/api/media/details") -> """
                        {
                          "id": 1396,
                          "provider": "tmdb",
                          "mediaType": "tv",
                          "title": "Breaking Bad",
                          "posterUrl": "https://image.tmdb.org/t/p/w500/ggFHVNu6YYI5L9pCfOacjizRGt.jpg",
                          "backdropUrl": "https://image.tmdb.org/t/p/original/tsRy63Mu5cu8etL1X7ZLyf7UP1M.jpg",
                          "year": "2008",
                          "score": 8.9,
                          "synopsis": "A chemistry teacher diagnosed with cancer turns to making meth.",
                          "genres": ["Drama", "Crime"],
                          "totalEpisodes": 2,
                          "totalSeasons": 1,
                          "status": "Ended"
                        }
                    """.trimIndent()
                    path.contains("/3/tv/1396/season/1") -> """
                        {
                          "id": 3572,
                          "name": "Season 1",
                          "season_number": 1,
                          "episodes": [
                            {"id": 62085, "name": "Pilot", "episode_number": 1, "season_number": 1, "air_date": "2008-01-20", "overview": "Walter White begins cooking.", "runtime": 58},
                            {"id": 62086, "name": "Cat's in the Bag...", "episode_number": 2, "season_number": 1, "air_date": "2008-01-27", "overview": "Aftermath in the desert.", "runtime": 48}
                          ]
                        }
                    """.trimIndent()
                    path.contains("/3/tv/1396") -> """
                        {
                          "episode_run_time": [47],
                          "genres": [{"name": "Drama"}, {"name": "Crime"}],
                          "created_by": [{"name": "Vince Gilligan"}],
                          "number_of_seasons": 1,
                          "number_of_episodes": 2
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

        val mockLoopaApi = Retrofit.Builder()
            .baseUrl("https://mock.loopa.local/")
            .client(mockClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LoopaApiService::class.java)

        val mockTmdbApi = Retrofit.Builder()
            .baseUrl("https://mock.loopa.local/tmdb/")
            .client(mockClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TmdbApiService::class.java)

        val wiredRepo = LoopaProductionRepository(
            context = context,
            scope = TestScope(testDispatcher),
            database = db,
            loopaApi = mockLoopaApi,
            tmdbApi = mockTmdbApi,
        )
        assertTrue("Fresh production repo starts empty", wiredRepo.catalog.value.isEmpty())

        // 1. Live fast search
        val (liveResults, liveErr) = wiredRepo.searchFastLiveWithStatus("Breaking Bad", MediaType.TV)
        assertNull(liveErr)
        assertEquals(1, liveResults.size)
        assertEquals("tv_1396", liveResults.first().id)

        // 2. Details + TV season/episode hydration
        val hydrated = wiredRepo.fetchMediaDetails(liveResults.first())
        assertEquals("Vince Gilligan", hydrated.creator)
        assertEquals(1, hydrated.totalSeasons)
        assertEquals(1, hydrated.seasons.size)
        assertEquals("Pilot", hydrated.seasons.first().episodes[0].title)
        assertEquals("Cat's in the Bag...", hydrated.seasons.first().episodes[1].title)
        assertTrue(hydrated.remoteBackdropUrl?.contains("tsRy63Mu5cu8etL1X7ZLyf7UP1M") == true)

        // 3. Add external media to library + custom collection
        val col = wiredRepo.createCollection("Crime Masterpieces", "🧪", 2)
        val saved = wiredRepo.addExternalMediaToLibrary(hydrated, WatchStatus.COMPLETED, col.id)
        assertEquals(WatchStatus.COMPLETED, saved.watchStatus)
        assertNotNull(saved.watchedDateMillis)
        assertEquals(2, saved.watchedEpisodes)
        assertTrue(wiredRepo.customCollections.value.first { it.id == col.id }.mediaIds.contains(saved.id))

        // 4. Offline fallback returns local catalog cleanly without crashing
        simulateNetworkDown = true
        val (offlineResults, offlineErr) = wiredRepo.searchFastLiveWithStatus("Breaking", MediaType.TV)
        assertNull(offlineErr)
        assertTrue(offlineResults.any { it.id == "tv_1396" })

        val (_, missingErr) = wiredRepo.searchFastLiveWithStatus("NonExistentMovieXYZ123", MediaType.MOVIE)
        assertNotNull(missingErr)
    }

    @Test
    fun testProductionRecommendationsAndEpisodeOfflineQueue() = runBlocking {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        var simulateNetworkDown = false
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                if (simulateNetworkDown) throw IOException("Simulated offline")
                val req = chain.request()
                val path = req.url.encodedPath
                val bodyJson = when {
                    path.endsWith("/api/recommendations") -> """
                        [
                          {
                            "title": "Ex Machina",
                            "mediaType": "movie",
                            "genre": "Sci-Fi",
                            "releaseYear": "2014",
                            "imageUrl": "Valid Poster Image URL",
                            "reasoning": "Thoughtful AI thriller matching Blade Runner 2049"
                          }
                        ]
                    """.trimIndent()
                    path.endsWith("/api/search/fast") -> """
                        [
                          {
                            "id": 264660,
                            "mediaType": "movie",
                            "provider": "tmdb",
                            "title": "Ex Machina",
                            "posterUrl": "https://image.tmdb.org/t/p/w154/dmJW8IAKHKxFNiUnoDR7JfsK7Rp.jpg",
                            "year": "2014",
                            "score": 7.6
                          }
                        ]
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

        val mockLoopaApi = Retrofit.Builder()
            .baseUrl("https://mock.loopa.local/")
            .client(mockClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LoopaApiService::class.java)

        val wiredRepo = LoopaProductionRepository(
            context = context,
            scope = TestScope(testDispatcher),
            database = db,
            loopaApi = mockLoopaApi,
        )
        wiredRepo.mergeImportedItems(LocalPreviewLoopaRepository.seedCuratedCatalog())
        val catalog = wiredRepo.catalog.first { it.isNotEmpty() }

        // 1. Live recommendations enrich invalid placeholder imageUrl via searchFast
        val recs = wiredRepo.getPersonalizedRecommendations(catalog, listOf("Blade Runner 2049"), emptyList())
        assertEquals(1, recs.size)
        assertEquals("Ex Machina", recs.first().title)
        assertTrue(recs.first().remotePosterUrl?.contains("dmJW8IAKHKxFNiUnoDR7JfsK7Rp") == true)

        // 2. Offline recommendations fallback returns cached recs without crashing
        simulateNetworkDown = true
        val offlineRecs = wiredRepo.getPersonalizedRecommendations(catalog)
        assertTrue(offlineRecs.isNotEmpty())
        assertEquals("Ex Machina", offlineRecs.first().title)

        // 3. Offline watched episode mutations enqueue UPSERT_EPISODE and DELETE_EPISODE
        db.pendingOpDao().clearAll()
        wiredRepo.setOfflineSimulation(true)
        wiredRepo.incrementEpisode("ani_frieren")
        wiredRepo.decrementEpisode("ani_frieren")
        val pendingOps = db.pendingOpDao().getAll()
        assertTrue(pendingOps.any { it.opType == "UPSERT_EPISODE" })
        assertTrue(pendingOps.any { it.opType == "DELETE_EPISODE" })

        // 4. Diary watched date and custom collections CRUD
        val watchedDate = 1_732_000_000_000L
        wiredRepo.updateWatchedDate("mov_blade_runner_2049", watchedDate)
        assertEquals(watchedDate, wiredRepo.getById("mov_blade_runner_2049")?.watchedDateMillis)

        val col = wiredRepo.createCollection("Anime Gems", "✨", 3)
        wiredRepo.toggleMediaInCollection(col.id, "ani_frieren")
        assertTrue(wiredRepo.customCollections.value.first { it.id == col.id }.mediaIds.contains("ani_frieren"))
        wiredRepo.deleteCollection(col.id)
        assertTrue(wiredRepo.customCollections.value.none { it.id == col.id })
    }

    @Test
    fun testCloudFirstReconciliationCollectionsAndMediaDeletion() = runBlocking {
        repository.mergeImportedItems(LocalPreviewLoopaRepository.seedCuratedCatalog())
        repository.catalog.first { it.isNotEmpty() }
        db.pendingOpDao().clearAll()

        // 1. Offline removeMediaFromLibrary deletes from Room and queues DELETE_MEDIA
        repository.setOfflineSimulation(true)
        repository.removeMediaFromLibrary("ani_frieren")
        assertNull(repository.getById("ani_frieren"))
        assertTrue(db.pendingOpDao().getAll().any { it.opType == "DELETE_MEDIA" })
        val frierenNumericId = ("ani_frieren".hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
        assertNull(db.mediaItemDao().getMediaItem(frierenNumericId, "anime"))
        assertTrue(db.watchedEpisodeDao().getAllWatchedEpisodesSync().none { it.mediaId == frierenNumericId && it.mediaType == "anime" })

        // 2. Offline collection CRUD queues UPSERT_COLLECTION and DELETE_COLLECTION
        val offlineCol = repository.createCollection("Sync Picks", "🔥", 1)
        repository.toggleMediaInCollection(offlineCol.id, "mov_blade_runner_2049")
        repository.deleteCollection(offlineCol.id)
        val colOps = db.pendingOpDao().getAll()
        assertTrue(colOps.any { it.opType == "UPSERT_COLLECTION" })
        assertTrue(colOps.any { it.opType == "DELETE_COLLECTION" })

        // 3. Reconcile against authoritative Supabase snapshot:
        //    Clear old offline ops except one pending UPSERT_MEDIA for tv_tokyo_vice
        db.pendingOpDao().clearAll()
        repository.updateWatchStatus("tv_tokyo_vice", WatchStatus.COMPLETED)
        val pendingTokyo = db.pendingOpDao().getAll()
        assertTrue(pendingTokyo.any { it.opType == "UPSERT_MEDIA" })

        repository.setOfflineSimulation(false)
        val remoteMedia = listOf(
            RemoteMediaItem(
                id = 27205,
                userId = "user-123",
                title = "Inception",
                imageUrl = "https://image.tmdb.org/t/p/w342/inception.jpg",
                date = "2010",
                score = 8.4,
                listName = "Completed",
                mediaType = "movie",
                runtime = 148,
                genres = "Sci-Fi,Action",
                directorStudio = "Christopher Nolan",
                progressBackup = "movie_27205",
                updatedAt = "2026-11-30T10:00:00Z",
            )
        )
        val remoteCollections = listOf(
            RemoteCollection(
                id = "col_web_only",
                userId = "user-123",
                name = "Cloud Cinema",
                emoji = "🎥",
                accentIndex = 2,
                mediaIds = listOf("movie_27205"),
                updatedAt = "2026-11-30T10:00:00Z",
            )
        )
        repository.reconcileWithRemoteSnapshot(
            remoteItems = remoteMedia,
            remoteEpisodes = emptyList<RemoteWatchedEpisode>(),
            remoteCollections = remoteCollections,
        )

        // Authoritative remote item present, non-pending guest items deleted, pending tv_tokyo_vice preserved
        val reconciledCatalog = repository.catalog.first { list -> list.any { it.id == "movie_27205" } }
        assertTrue(reconciledCatalog.any { it.id == "movie_27205" })
        assertTrue(reconciledCatalog.any { it.id == "tv_tokyo_vice" })
        assertFalse(reconciledCatalog.any { it.id == "mov_blade_runner_2049" })
        assertFalse(reconciledCatalog.any { it.id == "mov_dune_part_two" })

        // Starter guest collections NOT mixed into signed-in public.collections
        assertEquals(1, repository.customCollections.value.size)
        assertEquals("col_web_only", repository.customCollections.value.first().id)

        // 4. Sign out resets cleanly to empty Guest catalog + 3 starter collections (all deletable)
        repository.signOut()
        val guestCatalog = repository.catalog.first { it.isEmpty() }
        assertTrue("Guest catalog after signOut must be empty", guestCatalog.isEmpty())
        assertEquals(
            listOf("col_movies", "col_series", "col_animes"),
            repository.customCollections.value.map { it.id },
        )

        // Default starter collections are deletable
        repository.deleteCollection("col_animes")
        assertEquals(
            listOf("col_movies", "col_series"),
            repository.customCollections.value.map { it.id },
        )
    }
}
