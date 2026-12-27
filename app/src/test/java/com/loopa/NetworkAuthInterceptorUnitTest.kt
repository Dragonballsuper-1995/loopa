package com.loopa

import com.loopa.network.NetworkModule
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkAuthInterceptorUnitTest {

    @After
    fun tearDown() {
        NetworkModule.accessTokenProvider = null
        NetworkModule.cachedAccessToken = null
    }

    @Test
    fun signedInProxyRequestAttachesBearerJwtAndClientKey() {
        val req = Request.Builder()
            .url("https://loopa-ai-proxy.example.workers.dev/api/search/fast?q=dune")
            .build()

        val updated = NetworkModule.attachProxyAuthHeaders(
            request = req,
            proxyHost = "loopa-ai-proxy.example.workers.dev",
            clientKey = "guest-key-123",
            accessToken = "header.payload.signature",
        )

        assertEquals("Bearer header.payload.signature", updated.header("Authorization"))
        assertEquals("guest-key-123", updated.header("X-Loopa-Client-Key"))
    }

    @Test
    fun guestProxyRequestOmitsAuthorizationAndKeepsClientKey() {
        val req = Request.Builder()
            .url("https://loopa-ai-proxy.example.workers.dev/api/search/fast?q=dune")
            .build()

        val updated = NetworkModule.attachProxyAuthHeaders(
            request = req,
            proxyHost = "loopa-ai-proxy.example.workers.dev",
            clientKey = "guest-key-123",
            accessToken = null,
        )

        assertNull(updated.header("Authorization"))
        assertEquals("guest-key-123", updated.header("X-Loopa-Client-Key"))
    }

    @Test
    fun nonProxyHostNeverReceivesJwtOrClientKey() {
        val req = Request.Builder()
            .url("https://graphql.anilist.co/")
            .build()

        val updated = NetworkModule.attachProxyAuthHeaders(
            request = req,
            proxyHost = "loopa-ai-proxy.example.workers.dev",
            clientKey = "guest-key-123",
            accessToken = "header.payload.signature",
        )

        assertNull(updated.header("Authorization"))
        assertNull(updated.header("X-Loopa-Client-Key"))
    }

    @Test
    fun explicitAuthorizationHeaderIsNotOverwritten() {
        val req = Request.Builder()
            .url("https://loopa-ai-proxy.example.workers.dev/api/recommendations")
            .header("Authorization", "Bearer explicit.token.value")
            .build()

        val updated = NetworkModule.attachProxyAuthHeaders(
            request = req,
            proxyHost = "loopa-ai-proxy.example.workers.dev",
            clientKey = "guest-key-123",
            accessToken = "cached.token.value",
        )

        assertEquals("Bearer explicit.token.value", updated.header("Authorization"))
        assertEquals("guest-key-123", updated.header("X-Loopa-Client-Key"))
    }

    @Test
    fun resolveAccessTokenPrefersProviderThenCachedAndClearsCleanly() {
        NetworkModule.cachedAccessToken = "cached-jwt"
        assertEquals("cached-jwt", NetworkModule.resolveAccessToken())

        NetworkModule.accessTokenProvider = { "provider-jwt" }
        assertEquals("provider-jwt", NetworkModule.resolveAccessToken())

        NetworkModule.accessTokenProvider = { "   " }
        assertEquals("cached-jwt", NetworkModule.resolveAccessToken())

        NetworkModule.cachedAccessToken = null
        assertNull(NetworkModule.resolveAccessToken())
    }

    @Test
    fun okHttpClientInterceptorInjectsHeadersDynamicallyPerRequest() {
        var currentToken: String? = null
        var capturedAuth: String? = null
        var capturedKey: String? = null

        val client = NetworkModule.createOkHttpClient(
            proxyHostOverride = "proxy.loopa.test",
            clientKeyProvider = { "client-k" },
            tokenProvider = { currentToken },
        ).newBuilder()
            .addInterceptor { chain ->
                capturedAuth = chain.request().header("Authorization")
                capturedKey = chain.request().header("X-Loopa-Client-Key")
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("[]".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        client.newCall(Request.Builder().url("https://proxy.loopa.test/api/search/fast?q=a").build()).execute().close()
        assertNull(capturedAuth)
        assertEquals("client-k", capturedKey)

        currentToken = "fresh.supabase.jwt"
        client.newCall(Request.Builder().url("https://proxy.loopa.test/api/search/semantic?q=a").build()).execute().close()
        assertEquals("Bearer fresh.supabase.jwt", capturedAuth)
        assertEquals("client-k", capturedKey)

        currentToken = null
        client.newCall(Request.Builder().url("https://kitsu.io/api/edge/anime").build()).execute().close()
        assertNull(capturedAuth)
        assertNull(capturedKey)

        assertTrue(NetworkModule.isProxyHost("PROXY.LOOPA.TEST", "proxy.loopa.test"))
    }
}
