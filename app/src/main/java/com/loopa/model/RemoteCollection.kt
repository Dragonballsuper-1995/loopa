package com.loopa.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Supabase-serialisable representation of a `public.collections` row.
 */
@Serializable
data class RemoteCollection(
    @SerialName("id") val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("name") val name: String,
    @SerialName("emoji") val emoji: String = "clapper",
    @SerialName("accent_index") val accentIndex: Int = 0,
    @SerialName("media_ids") val mediaIds: List<String> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null,
)
