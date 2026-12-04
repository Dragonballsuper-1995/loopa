package com.loopa.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.loopa.app.R

private data class CollectionIconSpec(
    val id: String,
    @DrawableRes val resId: Int,
    val label: String,
    val legacyAliases: Set<String>,
)

private val CollectionIconSpecs: List<CollectionIconSpec> = listOf(
    CollectionIconSpec(
        id = "clapper",
        resId = R.drawable.ic_col_clapper,
        label = "Movies",
        legacyAliases = setOf("🎬", "🎥", "🎞️", "🎞", "📼"),
    ),
    CollectionIconSpec(
        id = "tv",
        resId = R.drawable.ic_col_tv,
        label = "Series",
        legacyAliases = setOf("📺"),
    ),
    CollectionIconSpec(
        id = "torii",
        resId = R.drawable.ic_col_torii,
        label = "Anime",
        legacyAliases = setOf("⛩️", "⛩"),
    ),
    CollectionIconSpec(
        id = "rocket",
        resId = R.drawable.ic_col_rocket,
        label = "Sci-Fi",
        legacyAliases = setOf("🚀"),
    ),
    CollectionIconSpec(
        id = "moon",
        resId = R.drawable.ic_col_moon,
        label = "Late Night",
        legacyAliases = setOf("🌙", "🌜", "🌛"),
    ),
    CollectionIconSpec(
        id = "planet",
        resId = R.drawable.ic_col_planet,
        label = "Space",
        legacyAliases = setOf("🪐"),
    ),
    CollectionIconSpec(
        id = "brain",
        resId = R.drawable.ic_col_brain,
        label = "Mind-Bending",
        legacyAliases = setOf("🧠"),
    ),
    CollectionIconSpec(
        id = "flame",
        resId = R.drawable.ic_col_flame,
        label = "Trending",
        legacyAliases = setOf("🔥"),
    ),
    CollectionIconSpec(
        id = "gem",
        resId = R.drawable.ic_col_gem,
        label = "Hidden Gems",
        legacyAliases = setOf("💎"),
    ),
    CollectionIconSpec(
        id = "masks",
        resId = R.drawable.ic_col_masks,
        label = "Drama",
        legacyAliases = setOf("🎭"),
    ),
    CollectionIconSpec(
        id = "trophy",
        resId = R.drawable.ic_col_trophy,
        label = "Classics",
        legacyAliases = setOf("🏆"),
    ),
    CollectionIconSpec(
        id = "ghost",
        resId = R.drawable.ic_col_ghost,
        label = "Horror",
        legacyAliases = setOf("👻"),
    ),
)

private val SpecById: Map<String, CollectionIconSpec> = CollectionIconSpecs.associateBy { it.id }

private val IdByAlias: Map<String, String> = buildMap {
    CollectionIconSpecs.forEach { spec ->
        put(spec.id, spec.id)
        spec.legacyAliases.forEach { alias -> put(alias, spec.id) }
    }
}

val CollectionIconChoices: List<String> = CollectionIconSpecs.map { it.id }

fun normalizeCollectionIconId(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "clapper"
    return IdByAlias[trimmed] ?: IdByAlias[trimmed.lowercase()] ?: "clapper"
}

@DrawableRes
fun collectionIconRes(raw: String): Int {
    val normalized = normalizeCollectionIconId(raw)
    return SpecById[normalized]?.resId ?: R.drawable.ic_col_clapper
}

fun collectionIconLabel(raw: String): String {
    val normalized = normalizeCollectionIconId(raw)
    return SpecById[normalized]?.label ?: "Movies"
}

@Composable
fun LoopaCollectionIcon(
    iconKey: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 20.dp,
) {
    Icon(
        painter = painterResource(id = collectionIconRes(iconKey)),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}
