package com.loopa

import com.loopa.data.ConnectedAccount
import com.loopa.data.ConnectedAccountsStore
import com.loopa.data.LoopaPortabilityCodecImpl
import com.loopa.data.TrackerProvider
import com.loopa.data.TrackerSyncManager
import com.loopa.model.MediaDetailsResponse
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchProvider
import com.loopa.model.WatchProvidersResponse
import com.loopa.model.WatchStatus
import com.loopa.util.WatchProviderHelper
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PortabilityAndWatchProvidersUnitTest {

    private val codec = LoopaPortabilityCodecImpl()

    @Test
    fun testNetflixViewingActivityCsvParsesShowsLimitedSeriesAndMoviesWithDedup() {
        val netflixCsv = "\uFEFF" + """
            Title,Date
            "Stranger Things: Season 1: Chapter One: The Vanishing of Will Byers","12/25/23"
            "Stranger Things: Season 1: Chapter Two: The Weirdo on Maple Street","12/26/23"
            "Stranger Things: Season 1: Chapter One: The Vanishing of Will Byers","12/27/23"
            "Stranger Things: Season 2: Chapter One: MADMAX","1/2/24"
            "The Queen's Gambit: Limited Series: Openings","3/10/24"
            "Squid Game: Season 1: Red Light, Green Light","4/1/24"
            "Star Wars: The Clone Wars: Season 1: Ambush","4/2/24"
            "Dune: Part Two","4/5/24"
            "Dune: Part Two","4/6/24"
            "Glass Onion: A Knives Out Mystery","4/7/24"
        """.trimIndent()

        val summary = codec.parseImportPayload(netflixCsv)
        assertEquals("Netflix CSV", summary.detectedFormat)

        val byTitle = summary.importedItems.associateBy { it.title }
        assertEquals(6, byTitle.size)

        val strangerThings = byTitle["Stranger Things"]
        assertNotNull(strangerThings)
        assertEquals(MediaType.TV, strangerThings!!.mediaType)
        assertEquals(3, strangerThings.watchedEpisodes)
        assertEquals(2, strangerThings.totalSeasons)
        assertEquals(2023, strangerThings.releaseYear)
        assertNotNull(strangerThings.watchedDateMillis)

        val queensGambit = byTitle["The Queen's Gambit"]
        assertNotNull(queensGambit)
        assertEquals(MediaType.TV, queensGambit!!.mediaType)
        assertEquals(1, queensGambit.watchedEpisodes)

        val squidGame = byTitle["Squid Game"]
        assertNotNull(squidGame)
        assertEquals(MediaType.TV, squidGame!!.mediaType)
        assertEquals(1, squidGame.watchedEpisodes)
        assertEquals("Red Light, Green Light", squidGame.seasons.first().episodes.first().title)

        val cloneWars = byTitle["Star Wars: The Clone Wars"]
        assertNotNull(cloneWars)
        assertEquals(MediaType.TV, cloneWars!!.mediaType)
        assertEquals(1, cloneWars.watchedEpisodes)

        val dune = byTitle["Dune: Part Two"]
        assertNotNull(dune)
        assertEquals(MediaType.MOVIE, dune!!.mediaType)
        assertEquals(WatchStatus.COMPLETED, dune.watchStatus)

        val glassOnion = byTitle["Glass Onion: A Knives Out Mystery"]
        assertNotNull(glassOnion)
        assertEquals(MediaType.MOVIE, glassOnion!!.mediaType)
    }

    @Test
    fun testTvTimeGdprCsvParsesShowsAndMoviesAndSkipsEvents() {
        val tvTimeCsv = "\uFEFF" + """
            created_at,type,show_name,season_number,episode_number,episode_name,movie_name,watched_at,rating,status
            2024-05-01T10:00:00Z,episode,Severance,1,1,Good News About Hell,,2024-05-01T10:00:00Z,5,watching
            2024-05-02T11:30:00Z,episode,Severance,1,2,Half Loop,,2024-05-02T11:30:00Z,4.5,watching
            2024-05-02T11:30:00Z,episode,Severance,1,2,Half Loop,,2024-05-03T12:00:00Z,,watching
            2024-05-04T20:00:00Z,movie,,,,,Past Lives,2024-05-04T20:00:00Z,4.5,completed
            2024-05-05T09:00:00Z,comment,Severance,,,,,,,
        """.trimIndent()

        val summary = codec.parseImportPayload(tvTimeCsv)
        assertEquals("TV Time CSV", summary.detectedFormat)
        assertEquals(2, summary.importedItems.size)

        val severance = summary.importedItems.firstOrNull { it.title == "Severance" }
        assertNotNull(severance)
        assertEquals(MediaType.TV, severance!!.mediaType)
        assertEquals(2, severance.watchedEpisodes)
        assertEquals(9, severance.userRating)
        assertEquals(WatchStatus.WATCHING, severance.watchStatus)
        assertNotNull(severance.watchedDateMillis)

        val pastLives = summary.importedItems.firstOrNull { it.title == "Past Lives" }
        assertNotNull(pastLives)
        assertEquals(MediaType.MOVIE, pastLives!!.mediaType)
        assertEquals(9, pastLives.userRating)
        assertEquals(WatchStatus.COMPLETED, pastLives.watchStatus)
    }

    @Test
    fun testExistingPortabilityFormatsRemainIntact() {
        val letterboxd = """
            Date,Name,Year,Letterboxd URI,Rating
            2024-01-10,Oppenheimer,2023,https://boxd.it/abc,5
        """.trimIndent()
        assertEquals("Letterboxd CSV", codec.parseImportPayload(letterboxd).detectedFormat)

        val imdb = """
            Const,Your Rating,Title,Title Type,Year
            tt15398776,10,Oppenheimer,movie,2023
        """.trimIndent()
        assertEquals("IMDb CSV", codec.parseImportPayload(imdb).detectedFormat)

        val trakt = """[{"movie":{"title":"Heat","year":1995},"rating":9}]"""
        assertEquals("Trakt.tv JSON", codec.parseImportPayload(trakt).detectedFormat)

        val mal = """<myanimelist><anime><series_title>Monster</series_title><my_status>Completed</my_status><my_score>10</my_score><my_watched_episodes>74</my_watched_episodes><series_episodes>74</series_episodes></anime></myanimelist>"""
        assertEquals("MyAnimeList XML", codec.parseImportPayload(mal).detectedFormat)

        val loopaJson = codec.exportToJson(
            listOf(
                MediaItem(
                    id = "mov_1",
                    title = "Arrival",
                    mediaType = MediaType.MOVIE,
                    releaseYear = 2016,
                    creator = "Denis Villeneuve",
                    genres = listOf("Sci-Fi"),
                    synopsis = "Linguist meets aliens.",
                    runtimeMinutes = 116,
                    communityScore = 8.0,
                    watchStatus = WatchStatus.COMPLETED,
                )
            )
        )
        assertEquals("Loopa JSON", codec.parseImportPayload(loopaJson).detectedFormat)

        val genericCsv = "title,release_year,media_type,status\nArrival,2016,movie,completed"
        assertEquals("Loopa CSV", codec.parseImportPayload(genericCsv).detectedFormat)
    }

    @Test
    fun testWatchProviderHelperMappingsAndFallbacks() {
        assertEquals("com.netflix.mediaclient", WatchProviderHelper.resolvePackageName("Netflix", 8))
        assertEquals("com.amazon.avod.thirdpartyclient", WatchProviderHelper.resolvePackageName("Amazon Prime Video", 119))
        assertEquals("in.startv.hotstar", WatchProviderHelper.resolvePackageName("JioHotstar", 2336))
        assertEquals("com.crunchyroll.crunchyroid", WatchProviderHelper.resolvePackageName("Crunchyroll", 283))
        assertEquals("com.graymatrix.did", WatchProviderHelper.resolvePackageName("ZEE5", 232))

        val inFallbacks = WatchProviderHelper.fallbackSearchProviders("Interstellar", "IN")
        assertTrue(inFallbacks.any { it.name == "JioHotstar" })
        assertTrue(inFallbacks.all { it.webUrl?.startsWith("https://") == true })

        val usFallbacks = WatchProviderHelper.fallbackSearchProviders("Interstellar", "US")
        assertTrue(usFallbacks.any { it.name == "Disney+" })

        val customProvider = WatchProvider(providerId = 9999, name = "UnknownService", webUrl = null)
        val fallbackUrl = WatchProviderHelper.resolveFallbackWebUrl(customProvider, "Spirited Away")
        assertTrue(fallbackUrl.startsWith("https://"))
        assertTrue(fallbackUrl.contains("Spirited"))

        assertEquals("IN", WatchProviderHelper.detectRegion(Locale("en", "IN")))
        assertEquals("IN", WatchProviderHelper.detectRegion(Locale("hi", "")))
        assertEquals("US", WatchProviderHelper.detectRegion(Locale("en", "")))
        assertEquals("GB", WatchProviderHelper.detectRegion(Locale("en", "GB")))

        val movie = MediaItem(
            id = "movie_27205",
            title = "Inception",
            mediaType = MediaType.MOVIE,
            releaseYear = 2010,
            creator = "TMDB",
            genres = listOf("Sci-Fi"),
            synopsis = "",
            runtimeMinutes = 148,
            communityScore = 8.8,
            provider = "tmdb",
        )
        assertEquals(27205, WatchProviderHelper.extractTmdbId(movie))
        assertNull(WatchProviderHelper.extractTmdbId(movie.copy(provider = "anilist")))
    }

    @Test
    fun testWatchProvidersResponseAndDetailsBackwardsCompatibility() {
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(MediaDetailsResponse::class.java)

        val oldPayload = """{"id": 100, "title": "Old Payload"}"""
        val oldDetails = adapter.fromJson(oldPayload)
        assertNotNull(oldDetails)
        assertNull(oldDetails!!.watchProviders)

        val withProviders = """
            {
              "id": 27205,
              "title": "Inception",
              "watchProviders": {
                "provider": "tmdb",
                "region": "IN",
                "flatrate": [{"providerId": 8, "name": "Netflix", "androidPackage": "com.netflix.mediaclient"}],
                "rent": [{"providerId": 2, "name": "Apple TV"}],
                "free": [{"providerId": 8, "name": "Netflix"}]
              }
            }
        """.trimIndent()
        val details = adapter.fromJson(withProviders)
        assertNotNull(details?.watchProviders)
        assertTrue(details!!.watchProviders!!.hasAnyProvider)
        val ordered = details.watchProviders!!.allOrdered()
        assertEquals(listOf("Netflix", "Apple TV"), ordered.map { it.name })
    }

    @Test
    fun testTrackerSyncManagerOAuthPkceCallbackAndWebhook() {
        val pkce = TrackerSyncManager.generatePkcePair(TrackerProvider.MAL)
        assertTrue(pkce.codeVerifier.length >= 43)
        assertTrue(pkce.codeChallenge.length >= 43)
        assertTrue(pkce.state.startsWith("mal_"))

        val malUrl = TrackerSyncManager.buildAuthorizeUrl(
            provider = TrackerProvider.MAL,
            clientId = "mal-client-123",
            pkce = pkce,
        )
        assertNotNull(malUrl)
        assertTrue(malUrl!!.contains("code_challenge_method=plain"))
        assertTrue(malUrl.contains("code_challenge=${pkce.codeVerifier}"))
        assertTrue(malUrl.contains("client_id=mal-client-123"))

        val anilistUrl = TrackerSyncManager.buildAuthorizeUrl(
            provider = TrackerProvider.ANILIST,
            clientId = "9999",
        )
        assertNotNull(anilistUrl)
        assertTrue(anilistUrl!!.contains("response_type=token"))

        assertNull(TrackerSyncManager.buildAuthorizeUrl(TrackerProvider.TMDB, "abc"))

        val codeCallback = TrackerSyncManager.parseOAuthCallback(
            "app://loopa.sync/callback?provider=mal&code=auth_code_xyz&state=${pkce.state}"
        )
        assertNotNull(codeCallback)
        assertEquals(TrackerProvider.MAL, codeCallback!!.provider)
        assertEquals("auth_code_xyz", codeCallback.code)
        assertEquals(pkce.state, codeCallback.state)

        val anilistFragment = TrackerSyncManager.parseOAuthCallback(
            "app://loopa.sync/callback#access_token=secret_tok_123&token_type=Bearer&expires_in=3600"
        )
        assertNotNull(anilistFragment)
        assertEquals(TrackerProvider.ANILIST, anilistFragment!!.provider)
        assertEquals("secret_tok_123", anilistFragment.accessToken)
        assertEquals(3600L, anilistFragment.expiresInSeconds)

        // Unrelated Supabase Auth callback must be ignored
        assertNull(TrackerSyncManager.parseOAuthCallback("app://supabase.com/login-callback?code=123"))

        val endpoints = TrackerSyncManager.buildWebhookEndpoints(
            proxyBaseUrl = "https://worker.example.com/",
            webhookKey = "lp_testkey",
        )
        assertEquals("https://worker.example.com/api/webhook/scrobble?key=lp_testkey", endpoints.genericUrl)
        assertTrue(endpoints.jellyfinUrl.endsWith("&source=jellyfin"))
        assertTrue(endpoints.kodiUrl.endsWith("&source=kodi"))
        assertTrue(endpoints.plexUrl.endsWith("&source=plex"))
        assertTrue(endpoints.stremioUrl.endsWith("&source=stremio"))

        assertTrue(TrackerSyncManager.TRAKT_API_LIMITS_NOTE.contains("Trakt"))
        assertTrue(TrackerSyncManager.TRAKT_API_LIMITS_NOTE.contains("2025"))

        // Token redaction in toString()
        val acct = ConnectedAccount(provider = TrackerProvider.ANILIST, isConnected = true, accessToken = "SUPER_SECRET_TOKEN")
        assertFalse(acct.toString().contains("SUPER_SECRET_TOKEN"))
    }

    @Test
    fun testConnectedAccountsStorePersistenceAndPkceLifecycle() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ConnectedAccountsStore(context)
        store.clearAll()

        store.saveConnection(
            provider = TrackerProvider.ANILIST,
            accessToken = "tok_abc",
            username = "loopa_fan",
            accountId = "42",
        )
        val saved = store.getAccount(TrackerProvider.ANILIST)
        assertNotNull(saved)
        assertTrue(saved!!.isConnected)
        assertEquals("loopa_fan", saved.username)
        assertEquals("42", saved.accountId)

        store.savePendingPkce(TrackerProvider.MAL, "ver123", "mal_state")
        val consumed = store.consumePendingPkce(TrackerProvider.MAL)
        assertEquals("ver123" to "mal_state", consumed)
        assertNull(store.consumePendingPkce(TrackerProvider.MAL))

        val key1 = store.getOrCreateWebhookKey()
        val key2 = store.getOrCreateWebhookKey()
        assertEquals(key1, key2)
        assertTrue(key1.startsWith("lp_"))

        store.disconnect(TrackerProvider.ANILIST)
        assertNull(store.getAccount(TrackerProvider.ANILIST))
    }
}
