package com.loopa.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.json.JSONObject

@JsonClass(generateAdapter = true)
data class AiRecommendationResult(
    val title: String,
    val mediaType: String,
    val genre: String? = null,
    val releaseYear: String? = null,
    val imageUrl: String? = null,
    val reasoning: String? = null
)

@JsonClass(generateAdapter = true)
data class RecommendationHistoryItem(
    @param:Json(name = "title") val title: String,
    @param:Json(name = "mediaType") val mediaType: String,
)

@JsonClass(generateAdapter = true)
data class RecommendationsRequest(
    @param:Json(name = "history") val history: List<RecommendationHistoryItem> = emptyList(),
    @param:Json(name = "likedTitles") val likedTitles: List<String> = emptyList(),
    @param:Json(name = "dislikedTitles") val dislikedTitles: List<String> = emptyList(),
    @param:Json(name = "prompt") val prompt: String? = null,
)

data class ChatMessage(
    val role: String, // "user" or "model"
    val text: String,
    val recommendations: List<AiRecommendationResult> = emptyList()
)

object AiRecommendationParser {
    private val defaultMoshi: Moshi by lazy {
        Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    }

    /**
     * Parses Gemini / Groq / OpenRouter responses from `/api/recommendations`,
     * tolerating markdown fences and object wrappers like `{"recommendations": [...]}`.
     */
    fun parseRecommendationsJson(rawText: String, moshi: Moshi = defaultMoshi): List<AiRecommendationResult> {
        var cleaned = rawText.trim()
        if (cleaned.isEmpty()) return emptyList()

        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replace(Regex("^```json\\s*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("^```\\s*"), "")
                .replace(Regex("\\s*```$"), "")
                .trim()
        }

        if (cleaned.startsWith("{")) {
            runCatching {
                val obj = JSONObject(cleaned)
                val preferred = obj.optJSONArray("recommendations")
                    ?: obj.optJSONArray("results")
                    ?: obj.optJSONArray("titles")
                if (preferred != null) {
                    cleaned = preferred.toString()
                } else {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val arr = obj.optJSONArray(keys.next())
                        if (arr != null) {
                            cleaned = arr.toString()
                            break
                        }
                    }
                }
            }
        }

        if (!cleaned.startsWith("[")) return emptyList()

        val listType = Types.newParameterizedType(List::class.java, AiRecommendationResult::class.java)
        val adapter = moshi.adapter<List<AiRecommendationResult>>(listType)
        return runCatching { adapter.fromJson(cleaned).orEmpty() }.getOrDefault(emptyList())
    }
}
