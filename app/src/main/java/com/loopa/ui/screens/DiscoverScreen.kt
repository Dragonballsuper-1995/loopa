package com.loopa.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loopa.app.R
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchStatus
import com.loopa.ui.components.CollectionIconChoices
import com.loopa.ui.components.LoopaBrandMark
import com.loopa.ui.components.LoopaCollectionIcon
import com.loopa.ui.components.LoopaPosterImage
import com.loopa.ui.components.WeightMorphingStatTile
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.loopaSharedBounds
import com.loopa.viewmodel.LoopaUiState

private data class VisualCollectionCardModel(
    val id: String,
    val name: String,
    val emoji: String,
    val accentIndex: Int,
    val items: List<MediaItem>,
    val onClick: () -> Unit,
    val testTag: String,
)

@Composable
fun DiscoverScreen(
    uiState: LoopaUiState,
    onOpenCollection: (collectionId: String) -> Unit,
    onCreateCollection: (name: String, emoji: String, accentIndex: Int) -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    var activeStatTile by remember { mutableIntStateOf(-1) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }

    val moviesWatched = remember(uiState.catalog) {
        uiState.catalog.count { it.mediaType == MediaType.MOVIE && it.watchStatus == WatchStatus.COMPLETED }
    }
    val seriesWatched = remember(uiState.catalog) {
        uiState.catalog.count { it.mediaType == MediaType.TV && it.watchStatus == WatchStatus.COMPLETED }
    }
    val animeWatched = remember(uiState.catalog) {
        uiState.catalog.count { it.mediaType == MediaType.ANIME && it.watchStatus == WatchStatus.COMPLETED }
    }
    val totalHours = uiState.stats.totalHoursLogged

    val catalogById = remember(uiState.catalog) { uiState.catalog.associateBy { it.id } }

    val allVisualCollections = remember(
        uiState.customCollections,
        catalogById,
    ) {
        uiState.customCollections.map { col ->
            VisualCollectionCardModel(
                id = col.id,
                name = col.name,
                emoji = col.emoji,
                accentIndex = col.accentIndex,
                items = col.mediaIds.mapNotNull { catalogById[it] },
                onClick = { onOpenCollection(col.id) },
                testTag = "collection_card_${col.id}",
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag("discover_lazy_column"),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 108.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // ═══════════════════════════════════════════════════════════════════════
        // 1. HOME HEADER (Loopa Brand Mark + "LOOPA" + Sign-in / Username Pill)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "discover_hub_header") {
            val signedInUsername = remember(uiState.authEmail) {
                uiState.authEmail?.trim()?.takeIf { it.isNotEmpty() }?.substringBefore("@")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    LoopaBrandMark(
                        size = 34.dp,
                        loopColor = MaterialTheme.colorScheme.onSurface,
                        cutoutColor = MaterialTheme.colorScheme.surface,
                        accentColor = expressive.coralFabBg,
                    )
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    onClick = onOpenAccount,
                    shape = CircleShape,
                    color = if (signedInUsername != null) {
                        expressive.activePillBg
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (signedInUsername != null) {
                        expressive.onActivePill
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("discover_account_toggle"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (signedInUsername != null) {
                                Icons.Default.AccountCircle
                            } else {
                                Icons.AutoMirrored.Filled.Login
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = signedInUsername ?: stringResource(R.string.settings_account_sign_in),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 2. FORMAT BREAKDOWN METRICS FIRST (2x2 Bento Grid)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "format_breakdown_metrics") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.discover_metrics_heading),
                    style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WeightMorphingStatTile(
                        value = moviesWatched.toString().padStart(2, '0'),
                        label = stringResource(R.string.discover_stat_movies),
                        active = activeStatTile == 0,
                        onClick = { activeStatTile = if (activeStatTile == 0) -1 else 0 },
                        modifier = Modifier.weight(1f),
                        testTagName = "discover_stat_movies",
                    )
                    WeightMorphingStatTile(
                        value = seriesWatched.toString().padStart(2, '0'),
                        label = stringResource(R.string.discover_stat_series),
                        active = activeStatTile == 1,
                        onClick = { activeStatTile = if (activeStatTile == 1) -1 else 1 },
                        modifier = Modifier.weight(1f),
                        testTagName = "discover_stat_series",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    WeightMorphingStatTile(
                        value = animeWatched.toString().padStart(2, '0'),
                        label = stringResource(R.string.discover_stat_anime),
                        active = activeStatTile == 2,
                        onClick = { activeStatTile = if (activeStatTile == 2) -1 else 2 },
                        modifier = Modifier.weight(1f),
                        testTagName = "discover_stat_anime",
                    )
                    WeightMorphingStatTile(
                        value = "${totalHours}h",
                        label = stringResource(R.string.discover_stat_total_hours),
                        active = activeStatTile == 3,
                        onClick = { activeStatTile = if (activeStatTile == 3) -1 else 3 },
                        modifier = Modifier.weight(1f),
                        testTagName = "discover_stat_hours",
                    )
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 3. VISUAL COLLECTIONS + "+ NEW COLLECTION"
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "collections_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.discover_collections_heading),
                    style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = { showCreateCollectionDialog = true },
                    shape = CircleShape,
                    color = expressive.activePillBg,
                    contentColor = expressive.onActivePill,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("discover_new_collection_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.discover_new_collection).removePrefix("+ "),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        if (allVisualCollections.isEmpty()) {
            item(key = "collections_empty") {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    EmptyExpressiveCard(
                        title = stringResource(R.string.discover_collections_empty_title),
                        subtitle = stringResource(R.string.discover_collections_empty_subtitle),
                    )
                }
            }
        } else {
            val collectionRows = allVisualCollections.chunked(2)
            itemsIndexed(collectionRows, key = { idx, chunk -> "col_row_${idx}_" + chunk.joinToString("_") { it.id } }) { _, pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { cardModel ->
                        VisualCollectionCard(
                            model = cardModel,
                            duotonePosters = uiState.duotonePosters,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showCreateCollectionDialog) {
        CreateCollectionDialog(
            onDismiss = { showCreateCollectionDialog = false },
            onConfirm = { name, emoji, accentIndex ->
                onCreateCollection(name, emoji, accentIndex)
                showCreateCollectionDialog = false
            },
        )
    }
}

@Composable
private fun VisualCollectionCard(
    model: VisualCollectionCardModel,
    duotonePosters: Boolean,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val (accentBg, accentFg) = collectionAccentColors(model.accentIndex)
    val stackItems = remember(model.items) { model.items.take(3) }

    Surface(
        onClick = model.onClick,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .loopaSharedBounds("collection_${model.id}")
            .height(232.dp)
            .testTag(model.testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Peeking Stacked Cards Deck (or open borderless empty state)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (stackItems.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                    ) {
                        LoopaCollectionIcon(
                            iconKey = model.emoji,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 32.dp,
                            modifier = Modifier.graphicsLayer { alpha = 0.72f },
                        )
                        Text(
                            text = "Add your first title",
                            style = LoopaExpressiveText.MonoMetaLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .width(126.dp)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        // Draw back-to-front (index 2 -> 1 -> 0) so front poster sits on top
                        val layerConfigs = listOf(
                            Triple(2, 26.dp, 4.dp),
                            Triple(1, 13.dp, 2.dp),
                            Triple(0, 0.dp, 0.dp),
                        )
                        val emptySlotTint = MaterialTheme.colorScheme.surfaceContainerHighest
                        layerConfigs.forEach { (layerIdx, xOffset, yOffset) ->
                            val item = stackItems.getOrNull(layerIdx)
                            val cardScale = when (layerIdx) {
                                0 -> 1f
                                1 -> 0.94f
                                else -> 0.88f
                            }
                            val cardRotation = when (layerIdx) {
                                0 -> 0f
                                1 -> 4f
                                else -> 8f
                            }
                            val layerModifier = Modifier
                                .offset(x = xOffset, y = yOffset)
                                .fillMaxHeight()
                                .aspectRatio(2f / 3f, matchHeightConstraintsFirst = true)
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                    rotationZ = cardRotation
                                }

                            if (item != null) {
                                val posterAlpha = when (layerIdx) {
                                    0 -> 1f
                                    1 -> 0.78f
                                    else -> 0.52f
                                }
                                val tintAlpha = when (layerIdx) {
                                    0 -> 0f
                                    1 -> 0.22f
                                    else -> 0.42f
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shadowElevation = if (layerIdx == 0) 4.dp else 1.dp,
                                    modifier = layerModifier,
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        LoopaPosterImage(
                                            remoteUrl = item.remotePosterUrl,
                                            title = item.title,
                                            contentDescription = item.title,
                                            shape = RoundedCornerShape(14.dp),
                                            duotoneTint = if (duotonePosters) expressive.duotoneTint else null,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { alpha = posterAlpha },
                                        )
                                        if (tintAlpha > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(accentBg.copy(alpha = tintAlpha)),
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = emptySlotTint.copy(alpha = if (layerIdx == 1) 0.42f else 0.22f),
                                    modifier = layerModifier,
                                ) {}
                            }
                        }
                    }
                }
            }

            // Footer: Emoji badge + Title + Count + Chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentBg,
                    contentColor = accentFg,
                ) {
                    Box(
                        modifier = Modifier.padding(7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LoopaCollectionIcon(
                            iconKey = model.emoji,
                            tint = accentFg,
                            size = 18.dp,
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = model.name,
                        style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.titles_count,
                            model.items.size,
                            model.items.size,
                        ),
                        style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun collectionAccentColors(accentIndex: Int): Pair<Color, Color> {
    val expressive = LoopaThemeTokens.expressive
    return when ((accentIndex % 5 + 5) % 5) {
        0 -> expressive.deckHeroBg to expressive.onDeckHero
        1 -> expressive.deckMidBg to expressive.onDeckMid
        2 -> expressive.deckLowBg to expressive.onDeckLow
        3 -> expressive.stageBg to expressive.onStage
        else -> expressive.coralFabBg to expressive.onCoralFab
    }
}

@Composable
private fun CreateCollectionDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, emoji: String, accentIndex: Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf(CollectionIconChoices.first()) }
    var selectedAccent by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.new_collection_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.new_collection_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_collection_name_input"),
                )

                Text(
                    text = stringResource(R.string.new_collection_emoji_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CollectionIconChoices) { iconId ->
                        val selected = selectedEmoji == iconId
                        Surface(
                            onClick = { selectedEmoji = iconId },
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (selected) Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.primary,
                                        CircleShape,
                                    ) else Modifier,
                                ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                LoopaCollectionIcon(
                                    iconKey = iconId,
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    size = 24.dp,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.new_collection_accent_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    (0..4).forEach { idx ->
                        val (bg, fg) = collectionAccentColors(idx)
                        val selected = selectedAccent == idx
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .then(
                                    if (selected) Modifier.border(
                                        3.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape,
                                    ) else Modifier,
                                )
                                .clickable(role = Role.RadioButton) { selectedAccent = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), selectedEmoji, selectedAccent) },
                enabled = name.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("new_collection_confirm"),
            ) {
                Text(stringResource(R.string.new_collection_create))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(stringResource(R.string.new_collection_cancel))
            }
        },
    )
}
