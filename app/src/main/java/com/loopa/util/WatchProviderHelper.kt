package com.loopa.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchProvider
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Tracks a streaming hand-off so Loopa can show a "Return-to-Track" confirmation
 * when the user switches back from a streaming app or browser tab.
 */
data class PendingWatchCheckIn(
    val mediaId: String,
    val title: String,
    val mediaType: MediaType,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val providerName: String,
    val launchedAtMillis: Long = System.currentTimeMillis(),
)

/**
 * Result of attempting to deep-link into a streaming app or browser fallback.
 */
data class ProviderLaunchResult(
    val launched: Boolean,
    val usedNativeApp: Boolean,
    val targetLabel: String,
    val pendingCheckIn: PendingWatchCheckIn,
)

/**
 * Play Store-safe Where-to-Watch helper using scoped `<queries>` package visibility.
 * Never requires QUERY_ALL_PACKAGES.
 */
object WatchProviderHelper {

    data class ProviderSpec(
        val canonicalName: String,
        val tmdbIds: Set<Int>,
        val aliases: Set<String>,
        val packageNames: List<String>,
        val searchUrlTemplate: String,
    )

    private val PROVIDERS: List<ProviderSpec> = listOf(
        ProviderSpec(
            canonicalName = "Netflix",
            tmdbIds = setOf(8, 1796),
            aliases = setOf("netflix", "netflix basic with ads"),
            packageNames = listOf("com.netflix.mediaclient"),
            searchUrlTemplate = "https://www.netflix.com/search?q=%s",
        ),
        ProviderSpec(
            canonicalName = "Prime Video",
            tmdbIds = setOf(9, 119, 10),
            aliases = setOf("amazon prime video", "prime video", "amazon video", "amazon prime"),
            packageNames = listOf("com.amazon.avod.thirdpartyclient"),
            searchUrlTemplate = "https://www.primevideo.com/search/ref=atv_nb_sr?phrase=%s",
        ),
        ProviderSpec(
            canonicalName = "JioHotstar",
            tmdbIds = setOf(122, 2336),
            aliases = setOf("jiohotstar", "hotstar", "disney+ hotstar", "disney plus hotstar", "jiocinema"),
            packageNames = listOf("in.startv.hotstar"),
            searchUrlTemplate = "https://www.hotstar.com/in/explore?search_query=%s",
        ),
        ProviderSpec(
            canonicalName = "Disney+",
            tmdbIds = setOf(337),
            aliases = setOf("disney plus", "disney+", "disneyplus"),
            packageNames = listOf("com.disney.disneyplus"),
            searchUrlTemplate = "https://www.disneyplus.com/search?q=%s",
        ),
        ProviderSpec(
            canonicalName = "Crunchyroll",
            tmdbIds = setOf(283, 1968),
            aliases = setOf("crunchyroll", "crunchyroll amazon channel"),
            packageNames = listOf("com.crunchyroll.crunchyroid"),
            searchUrlTemplate = "https://www.crunchyroll.com/search?q=%s",
        ),
        ProviderSpec(
            canonicalName = "Apple TV+",
            tmdbIds = setOf(350, 2),
            aliases = setOf("apple tv+", "apple tv plus", "apple tv"),
            packageNames = listOf("com.apple.atve.androidtv.appletv"),
            searchUrlTemplate = "https://tv.apple.com/search?term=%s",
        ),
        ProviderSpec(
            canonicalName = "Max",
            tmdbIds = setOf(1899, 384),
            aliases = setOf("max", "hbo max", "hbo"),
            packageNames = listOf("com.wbd.stream", "com.hbo.hbonow"),
            searchUrlTemplate = "https://play.max.com/search?q=%s",
        ),
        ProviderSpec(
            canonicalName = "Hulu",
            tmdbIds = setOf(15),
            aliases = setOf("hulu"),
            packageNames = listOf("com.hulu.plus"),
            searchUrlTemplate = "https://www.hulu.com/search?q=%s",
        ),
        ProviderSpec(
            canonicalName = "YouTube",
            tmdbIds = setOf(192, 188),
            aliases = setOf("youtube", "youtube premium", "youtube movies"),
            packageNames = listOf("com.google.android.youtube"),
            searchUrlTemplate = "https://www.youtube.com/results?search_query=%s",
        ),
        ProviderSpec(
            canonicalName = "SonyLIV",
            tmdbIds = setOf(237),
            aliases = setOf("sonyliv", "sony liv"),
            packageNames = listOf("com.sonyliv"),
            searchUrlTemplate = "https://www.sonyliv.com/search?query=%s",
        ),
        ProviderSpec(
            canonicalName = "ZEE5",
            tmdbIds = setOf(232),
            aliases = setOf("zee5", "zee 5"),
            packageNames = listOf("com.graymatrix.did"),
            searchUrlTemplate = "https://www.zee5.com/search?q=%s",
        ),
    )

    private val INDIAN_LANGUAGES = setOf("hi", "ta", "te", "bn", "mr", "ml", "kn", "gu", "pa", "or")

    /**
     * Detects a 2-letter ISO region code using locale country, defaulting to IN for
     * Indian languages or US otherwise.
     */
    fun detectRegion(locale: Locale = Locale.getDefault()): String {
        val country = locale.country.trim().uppercase(Locale.US)
        if (country.length == 2 && country.all { it in 'A'..'Z' }) {
            return country
        }
        return if (locale.language.lowercase(Locale.US) in INDIAN_LANGUAGES) "IN" else "US"
    }

    /**
     * Extracts a numeric TMDB ID from a Loopa [MediaItem] when available.
     */
    fun extractTmdbId(media: MediaItem): Int? {
        val provider = media.provider?.trim()?.lowercase(Locale.US)
        if (provider != null && provider != "tmdb") return null
        val raw = media.id.trim()
        val match = Regex("^(?:movie_|tv_|anime_)?(\\d+)$").find(raw) ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }

    /**
     * Matches a provider by TMDB ID or name to its known Android package list.
     */
    fun resolveCandidatePackages(provider: WatchProvider): List<String> {
        val packages = linkedSetOf<String>()
        provider.androidPackage?.trim()?.takeIf { it.isNotEmpty() }?.let { packages.add(it) }
        val spec = findSpec(provider.name, provider.providerId)
        if (spec != null) {
            packages.addAll(spec.packageNames)
        }
        return packages.toList()
    }

    /**
     * Returns the primary known Android package name for a provider name/ID, if any.
     */
    fun resolvePackageName(name: String, providerId: Int = 0): String? =
        findSpec(name, providerId)?.packageNames?.firstOrNull()

    /**
     * Returns the best safe https URL for opening a provider in a browser.
     */
    fun resolveFallbackWebUrl(provider: WatchProvider, title: String): String {
        val explicit = provider.webUrl?.trim()
        if (!explicit.isNullOrEmpty() && explicit.startsWith("https://", ignoreCase = true)) {
            return explicit
        }
        return buildSearchUrl(provider.name, title, provider.providerId)
    }

    /**
     * Builds a safe HTTPS search URL for the given streaming service and media title.
     */
    fun buildSearchUrl(providerName: String, title: String, providerId: Int = 0): String {
        val encoded = encodeQuery(title.trim().ifEmpty { providerName })
        val spec = findSpec(providerName, providerId)
        if (spec != null) {
            return spec.searchUrlTemplate.replace("%s", encoded)
        }
        return "https://www.justwatch.com/search?q=$encoded"
    }

    /**
     * Local search-only provider shortcuts shown cleanly when live `/api/media/providers`
     * data is unavailable or empty.
     */
    fun fallbackSearchProviders(title: String, region: String = detectRegion()): List<WatchProvider> {
        val encoded = encodeQuery(title.trim())
        val isIndia = region.equals("IN", ignoreCase = true)
        return buildList {
            add(
                WatchProvider(
                    providerId = 8,
                    name = "Netflix",
                    webUrl = "https://www.netflix.com/search?q=$encoded",
                    androidPackage = "com.netflix.mediaclient",
                )
            )
            add(
                WatchProvider(
                    providerId = 119,
                    name = "Prime Video",
                    webUrl = "https://www.primevideo.com/search/ref=atv_nb_sr?phrase=$encoded",
                    androidPackage = "com.amazon.avod.thirdpartyclient",
                )
            )
            if (isIndia) {
                add(
                    WatchProvider(
                        providerId = 2336,
                        name = "JioHotstar",
                        webUrl = "https://www.hotstar.com/in/explore?search_query=$encoded",
                        androidPackage = "in.startv.hotstar",
                    )
                )
            } else {
                add(
                    WatchProvider(
                        providerId = 337,
                        name = "Disney+",
                        webUrl = "https://www.disneyplus.com/search?q=$encoded",
                        androidPackage = "com.disney.disneyplus",
                    )
                )
            }
            add(
                WatchProvider(
                    providerId = 283,
                    name = "Crunchyroll",
                    webUrl = "https://www.crunchyroll.com/search?q=$encoded",
                    androidPackage = "com.crunchyroll.crunchyroid",
                )
            )
        }
    }

    /**
     * Checks if a streaming app is installed and launchable using scoped `<queries>` visibility.
     */
    fun isAppInstalled(context: Context, packageName: String?): Boolean {
        val pkg = packageName?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(pkg) != null
        }.getOrDefault(false)
    }

    /**
     * Checks if any known package for this [WatchProvider] is installed on device.
     */
    fun findInstalledPackage(context: Context, provider: WatchProvider): String? =
        resolveCandidatePackages(provider).firstOrNull { isAppInstalled(context, it) }

    /**
     * Launches the streaming app (or falls back to browser via ACTION_VIEW) for a [MediaItem],
     * targeting the next unwatched episode for TV/ANIME or the movie itself.
     */
    fun launchProvider(
        context: Context,
        provider: WatchProvider,
        media: MediaItem,
        nowMillis: Long = System.currentTimeMillis(),
    ): ProviderLaunchResult {
        val isEpisodic = media.mediaType != MediaType.MOVIE && media.totalEpisodes > 0
        return launchProvider(
            context = context,
            provider = provider,
            mediaId = media.id,
            title = media.title,
            mediaType = media.mediaType,
            seasonNumber = if (isEpisodic) media.currentSeasonNumber else null,
            episodeNumber = if (isEpisodic) media.nextEpisodeNumber else null,
            nowMillis = nowMillis,
        )
    }

    /**
     * Launches the streaming app if installed via `PackageManager.getLaunchIntentForPackage`,
     * otherwise falls back to opening a safe `https://` URL via `ACTION_VIEW`.
     */
    fun launchProvider(
        context: Context,
        provider: WatchProvider,
        mediaId: String,
        title: String,
        mediaType: MediaType,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null,
        nowMillis: Long = System.currentTimeMillis(),
    ): ProviderLaunchResult {
        val pending = PendingWatchCheckIn(
            mediaId = mediaId,
            title = title,
            mediaType = mediaType,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            providerName = provider.name.ifBlank { "Streaming App" },
            launchedAtMillis = nowMillis,
        )

        val installedPkg = findInstalledPackage(context, provider)
        if (installedPkg != null) {
            val launchIntent = runCatching {
                context.packageManager.getLaunchIntentForPackage(installedPkg)
            }.getOrNull()
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val started = runCatching { context.startActivity(launchIntent) }.isSuccess
                if (started) {
                    return ProviderLaunchResult(
                        launched = true,
                        usedNativeApp = true,
                        targetLabel = provider.name,
                        pendingCheckIn = pending,
                    )
                }
            }
        }

        val fallbackUrl = resolveFallbackWebUrl(provider, title)
        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val browserStarted = runCatching { context.startActivity(viewIntent) }.isSuccess
        return ProviderLaunchResult(
            launched = browserStarted,
            usedNativeApp = false,
            targetLabel = provider.name,
            pendingCheckIn = pending,
        )
    }

    private fun findSpec(name: String, providerId: Int): ProviderSpec? {
        if (providerId > 0) {
            PROVIDERS.firstOrNull { providerId in it.tmdbIds }?.let { return it }
        }
        val normalized = name.trim().lowercase(Locale.US)
        if (normalized.isEmpty()) return null
        PROVIDERS.firstOrNull { normalized in it.aliases || normalized == it.canonicalName.lowercase(Locale.US) }
            ?.let { return it }
        return PROVIDERS.firstOrNull { spec ->
            spec.aliases.any { alias -> normalized.contains(alias) }
        }
    }

    private fun encodeQuery(value: String): String =
        runCatching { URLEncoder.encode(value, StandardCharsets.UTF_8.name()) }
            .getOrDefault(value.replace(" ", "+"))
}
