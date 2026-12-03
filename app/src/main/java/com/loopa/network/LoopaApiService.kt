package com.loopa.network

import com.loopa.model.AiRecommendationResult
import com.loopa.model.FastSearchResult
import com.loopa.model.MediaDetailsResponse
import com.loopa.model.RecommendationsRequest
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface LoopaApiService {
    @GET("api/search/fast")
    suspend fun searchFast(
        @Query("q") query: String
    ): List<FastSearchResult>

    @GET("api/search/semantic")
    suspend fun searchSemantic(
        @Query("q") query: String
    ): List<FastSearchResult>

    @GET("api/media/details")
    suspend fun getMediaDetails(
        @Query("id") id: Int,
        @Query("type") type: String?,
        @Query("provider") provider: String?
    ): MediaDetailsResponse

    @POST("api/recommendations")
    suspend fun getRecommendations(
        @Body request: RecommendationsRequest
    ): List<AiRecommendationResult>

    @POST("api/recommendations")
    suspend fun getRecommendationsRaw(
        @Body request: RecommendationsRequest
    ): ResponseBody
}
