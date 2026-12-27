package com.loopa.network

import android.content.Context
import com.loopa.app.BuildConfig
import com.squareup.moshi.Moshi
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object NetworkModule {

    private const val FALLBACK_SUPABASE_URL = "https://placeholder.supabase.co"
    private const val FALLBACK_AI_PROXY_URL = "https://loopa-ai-proxy.sujalsanjay-chhajed2023.workers.dev"

    private val supabaseJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val isSupabaseConfigured: Boolean
        get() {
            val url = BuildConfig.SUPABASE_URL.trim()
            val key = BuildConfig.SUPABASE_KEY.trim()
            return url.isNotEmpty() &&
                url != "MY_SUPABASE_URL" &&
                (url.startsWith("https://") || url.startsWith("http://")) &&
                key.isNotEmpty() &&
                key != "MY_SUPABASE_KEY"
        }

    val isAiProxyConfigured: Boolean
        get() {
            val url = BuildConfig.AI_PROXY_URL.trim()
            return url.isNotEmpty() &&
                url != "YOUR_CLOUDFLARE_WORKER_URL" &&
                url != "https://proxy.example.com" &&
                url.toHttpUrlOrNull() != null
        }

    fun resolveAiProxyBaseUrl(): String {
        val raw = BuildConfig.AI_PROXY_URL.trim()
        val valid = raw.takeIf {
            it.isNotEmpty() &&
                it != "YOUR_CLOUDFLARE_WORKER_URL" &&
                it != "https://proxy.example.com" &&
                it.toHttpUrlOrNull() != null
        } ?: FALLBACK_AI_PROXY_URL
        return valid.trimEnd('/') + "/"
    }

    private fun resolveClientKey(): String? {
        val raw = BuildConfig.LOOPA_CLIENT_KEY.trim()
        return raw.takeIf { it.isNotEmpty() && it != "MY_LOOPA_CLIENT_KEY" }
    }

    @Volatile
    private var supabaseInitialized: Boolean = false

    @Volatile
    internal var cachedAccessToken: String? = null

    @Volatile
    internal var accessTokenProvider: (() -> String?)? = null

    internal fun resolveAccessToken(): String? {
        accessTokenProvider?.invoke()?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        cachedAccessToken?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        if (supabaseInitialized && isSupabaseConfigured) {
            return runCatching { supabase.auth.currentAccessTokenOrNull()?.trim()?.takeIf { it.isNotEmpty() } }
                .getOrNull()
        }
        return null
    }

    internal fun isProxyHost(requestHost: String, proxyHost: String?): Boolean =
        proxyHost == null || requestHost.equals(proxyHost, ignoreCase = true)

    internal fun attachProxyAuthHeaders(
        request: okhttp3.Request,
        proxyHost: String?,
        clientKey: String? = resolveClientKey(),
        accessToken: String? = resolveAccessToken(),
    ): okhttp3.Request {
        if (!isProxyHost(request.url.host, proxyHost)) return request
        val builder = request.newBuilder()
        var modified = false
        if (!clientKey.isNullOrBlank()) {
            builder.header("X-Loopa-Client-Key", clientKey)
            modified = true
        }
        if (!accessToken.isNullOrBlank() && request.header("Authorization") == null) {
            builder.header("Authorization", "Bearer $accessToken")
            modified = true
        }
        return if (modified) builder.build() else request
    }

    val supabase by lazy {
        val url = BuildConfig.SUPABASE_URL.trim()
        val key = BuildConfig.SUPABASE_KEY.trim()
        val safeUrl = if (isSupabaseConfigured) url else FALLBACK_SUPABASE_URL
        val safeKey = if (isSupabaseConfigured) key else "placeholder"

        createSupabaseClient(
            supabaseUrl = safeUrl,
            supabaseKey = safeKey
        ) {
            defaultSerializer = KotlinXSerializer(supabaseJson)
            install(Auth) {
                scheme = "app"
                host = "supabase.com"
            }
            install(Postgrest)
            install(Realtime)
        }.also {
            supabaseInitialized = true
        }
    }

    internal val moshi: Moshi = Moshi.Builder().build()

    internal fun createOkHttpClient(
        cache: Cache? = null,
        proxyHostOverride: String? = resolveAiProxyBaseUrl().toHttpUrlOrNull()?.host,
        clientKeyProvider: () -> String? = ::resolveClientKey,
        tokenProvider: () -> String? = ::resolveAccessToken,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val updated = attachProxyAuthHeaders(
                    request = original,
                    proxyHost = proxyHostOverride,
                    clientKey = clientKeyProvider(),
                    accessToken = tokenProvider(),
                )
                chain.proceed(updated)
            }
            .addInterceptor(HttpLoggingInterceptor().apply {
                redactHeader("Authorization")
                redactHeader("X-Loopa-Client-Key")
                level = if (BuildConfig.DEBUG)
                    HttpLoggingInterceptor.Level.BODY
                else
                    HttpLoggingInterceptor.Level.NONE
            })

        if (cache != null) {
            builder.cache(cache)
        }
        return builder.build()
    }

    @Volatile
    var okHttpClient: OkHttpClient = createOkHttpClient()
        private set

    @Volatile
    private var isInitialized: Boolean = false

    fun initialize(context: Context) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            try {
                val previous = okHttpClient
                val cacheDir = File(context.cacheDir, "loopa_http_cache")
                val cache = Cache(cacheDir, 30L * 1024 * 1024) // 30 MB
                okHttpClient = createOkHttpClient(cache)
                previous.connectionPool.evictAll()
                isInitialized = true
            } catch (_: Exception) {
            }
        }
        prewarmConnections()
    }

    private val callFactory = okhttp3.Call.Factory { request ->
        okHttpClient.newCall(request)
    }

    val tmdbApi: TmdbApiService by lazy {
        val proxyBase = resolveAiProxyBaseUrl() + "tmdb/"
        Retrofit.Builder()
            .baseUrl(proxyBase)
            .callFactory(callFactory)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(TmdbApiService::class.java)
    }

    val kitsuApi: KitsuApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://kitsu.io/api/edge/")
            .callFactory(callFactory)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(KitsuApiService::class.java)
    }

    val anilistApi: AniListApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://graphql.anilist.co/")
            .callFactory(callFactory)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AniListApiService::class.java)
    }

    val jikanApi: JikanApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.jikan.moe/v4/")
            .callFactory(callFactory)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(JikanApiService::class.java)
    }

    val loopaApi: LoopaApiService by lazy {
        val proxyBase = resolveAiProxyBaseUrl()
        Retrofit.Builder()
            .baseUrl(proxyBase)
            .callFactory(callFactory)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LoopaApiService::class.java)
    }

    fun prewarmConnections() {
        try {
            if (!isAiProxyConfigured) return
            val proxyBase = resolveAiProxyBaseUrl()
            val req = okhttp3.Request.Builder()
                .url(proxyBase)
                .method("OPTIONS", null)
                .build()
            okHttpClient.newCall(req).enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {}
                override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                    response.close()
                }
            })
        } catch (_: Exception) {
        }
    }
}
