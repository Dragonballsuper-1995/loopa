package com.loopa.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loopa.app.R
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchStatus
import com.loopa.ui.components.CollectionIconChoices
import com.loopa.ui.components.LoopaCollectionIcon
import com.loopa.ui.components.LoopaPosterImage
import com.loopa.ui.components.WeightMorphingStatTile
import com.loopa.ui.components.collectionIconLabelRes
import com.loopa.ui.components.themeCascadeWave
import com.loopa.ui.theme.JetBrainsMonoFamily
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.expressivePressBounce
import com.loopa.ui.theme.loopaSharedBounds
import com.loopa.ui.theme.loopaStaggeredEntrance
import com.loopa.viewmodel.LoopaUiState

private data class VisualCollectionCardModel(
    val id: String,
    val name: String,
    val emoji: String,
    val accentIndex: Int,
    val items: List<MediaItem>,
    val onClick: (TransformOrigin) -> Unit,
    val testTag: String,
)

@Composable
fun DiscoverScreen(
    uiState: LoopaUiState,
    onOpenCollection: (collectionId: String) -> Unit,
    onCreateCollection: (name: String, emoji: String, accentIndex: Int) -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    onOpenCollectionWithOrigin: ((collectionId: String, origin: TransformOrigin) -> Unit)? = null,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    var activeStatTile by remember { mutableIntStateOf(-1) }
    var showNewCollectionCreator by remember { mutableStateOf(false) }
    var rootSize by remember { mutableStateOf(Size.Zero) }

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
        uiState.customCollections.distinctBy { it.id }.map { col ->
            VisualCollectionCardModel(
                id = col.id,
                name = col.name,
                emoji = col.emoji,
                accentIndex = col.accentIndex,
                items = col.mediaIds.mapNotNull { catalogById[it] },
                onClick = { origin ->
                    if (onOpenCollectionWithOrigin != null) {
                        onOpenCollectionWithOrigin(col.id, origin)
                    } else {
                        onOpenCollection(col.id)
                    }
                },
                testTag = "collection_card_${col.id}",
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .onGloballyPositioned { coords ->
                rootSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            }
            .background(MaterialTheme.colorScheme.surface)
            .testTag("discover_lazy_column"),
        contentPadding = PaddingValues(
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 84.dp,
            bottom = contentPadding.calculateBottomPadding() + 116.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
                    modifier = Modifier.semantics { heading() },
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
                        modifier = Modifier.weight(1f).themeCascadeWave(),
                        testTagName = "discover_stat_movies",
                    )
                    WeightMorphingStatTile(
                        value = seriesWatched.toString().padStart(2, '0'),
                        label = stringResource(R.string.discover_stat_series),
                        active = activeStatTile == 1,
                        onClick = { activeStatTile = if (activeStatTile == 1) -1 else 1 },
                        modifier = Modifier.weight(1f).themeCascadeWave(),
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
                        modifier = Modifier.weight(1f).themeCascadeWave(),
                        testTagName = "discover_stat_anime",
                    )
                    WeightMorphingStatTile(
                        value = "${totalHours}h",
                        label = stringResource(R.string.discover_stat_total_hours),
                        active = activeStatTile == 3,
                        onClick = { activeStatTile = if (activeStatTile == 3) -1 else 3 },
                        modifier = Modifier.weight(1f).themeCascadeWave(),
                        testTagName = "discover_stat_hours",
                    )
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 3. VISUAL COLLECTIONS + "+ NEW COLLECTION"
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "collections_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.discover_collections_heading),
                        style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    val newColInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { showNewCollectionCreator = !showNewCollectionCreator },
                        interactionSource = newColInteraction,
                        shape = CircleShape,
                        color = expressive.activePillBg,
                        contentColor = expressive.onActivePill,
                        modifier = Modifier
                            .expressivePressBounce(newColInteraction, pressedScale = 0.93f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("discover_new_collection_btn"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (showNewCollectionCreator) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_ms_close),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.new_collection_cancel),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    ),
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.discover_new_collection),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    ),
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showNewCollectionCreator,
                    enter = fadeIn() + expandVertically(
                        animationSpec = spring(dampingRatio = 0.60f, stiffness = 380f),
                    ) + scaleIn(
                        initialScale = 0.94f,
                        animationSpec = LoopaMotion.spatialBouncy(),
                    ),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    InlineCreateCollectionCard(
                        onConfirm = { name, emoji, accentIndex ->
                            onCreateCollection(name, emoji, accentIndex)
                            showNewCollectionCreator = false
                        },
                        modifier = Modifier.padding(top = 14.dp),
                    )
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
            itemsIndexed(
                items = collectionRows,
                key = { _, chunk -> "col_row_" + chunk.joinToString("_") { it.id } },
                contentType = { _, _ -> "collection_row" },
            ) { rowIdx, pair ->
                Row(
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .loopaStaggeredEntrance(index = rowIdx, triggerKey = "discover_cols", baseDelayMs = 42L, offsetYDp = 16f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { cardModel ->
                        VisualCollectionCard(
                            model = cardModel,
                            duotonePosters = uiState.duotonePosters,
                            rootSize = rootSize,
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
    if (activeStatTile >= 0) {
        val (statTitle, statItems) = when (activeStatTile) {
            0 -> stringResource(R.string.discover_stat_movies) to uiState.catalog.filter { it.mediaType == MediaType.MOVIE && it.watchStatus == WatchStatus.COMPLETED }
            1 -> stringResource(R.string.discover_stat_series) to uiState.catalog.filter { it.mediaType == MediaType.TV && it.watchStatus == WatchStatus.COMPLETED }
            2 -> stringResource(R.string.discover_stat_anime) to uiState.catalog.filter { it.mediaType == MediaType.ANIME && it.watchStatus == WatchStatus.COMPLETED }
            else -> stringResource(R.string.discover_stat_total_hours) to uiState.catalog.filter { it.watchStatus == WatchStatus.COMPLETED || it.watchedEpisodes > 0 }
        }
        AlertDialog(
            onDismissRequest = { activeStatTile = -1 },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = statTitle,
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                if (statItems.isEmpty()) {
                    Text(
                        text = stringResource(R.string.discover_stat_modal_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    ) {
                        itemsIndexed(
                            items = statItems,
                            key = { _, item -> "stat_${item.id}" },
                        ) { _, item ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    val metaText = when {
                                        item.userRating != null -> "★ ${item.userRating}"
                                        item.releaseYear > 0 -> "${item.releaseYear}"
                                        else -> ""
                                    }
                                    if (metaText.isNotEmpty()) {
                                        Text(
                                            text = metaText,
                                            style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeStatTile = -1 }) {
                    Text(stringResource(R.string.discover_stat_modal_close))
                }
            },
        )
    }
}

@Composable
private fun VisualCollectionCard(
    model: VisualCollectionCardModel,
    duotonePosters: Boolean,
    rootSize: Size,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val (accentBg, accentFg) = collectionAccentColors(model.accentIndex)
    val stackItems = remember(model.items) { model.items.take(3) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val cardCenterRef = remember { com.loopa.ui.components.BoundsRef(Offset.Zero) }
    val fanSpread by animateFloatAsState(
        targetValue = if (isPressed) 1.65f else 1f,
        animationSpec = LoopaMotion.spatialBouncy(),
        label = "col_deck_fan_${model.id}",
    )

    Surface(
        onClick = {
            val origin = LoopaMotion.computeMorphOrigin(cardCenterRef.value, rootSize.width, rootSize.height)
            model.onClick(origin)
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .onGloballyPositioned { coords ->
                cardCenterRef.value = coords.boundsInRoot().center
            }
            .expressivePressBounce(interactionSource, pressedScale = 0.945f)
            .themeCascadeWave()
            .height(196.dp)
            .semantics(mergeDescendants = true) {}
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
                        Icon(
                            painter = painterResource(R.drawable.ic_ms_movie_filter),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = stringResource(R.string.discover_empty_add_first),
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
                                1 -> 4f * fanSpread
                                else -> 8f * fanSpread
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
                                            contentDescription = "",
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
                    shape = RoundedCornerShape(14.dp),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineCreateCollectionCard(
    onConfirm: (name: String, emoji: String, accentIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    var name by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf(CollectionIconChoices.first()) }
    var selectedAccent by remember { mutableIntStateOf(0) }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("new_collection_creator_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.discover_create_collection_heading),
                style = LoopaExpressiveText.MonoMetaLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CollectionIconChoices.forEach { iconId ->
                    val selected = selectedEmoji == iconId
                    val iconLabel = stringResource(collectionIconLabelRes(iconId))
                    Surface(
                        onClick = { selectedEmoji = iconId },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (selected) {
                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                this.contentDescription = iconLabel
                                this.selected = selected
                                this.role = Role.RadioButton
                            }
                            .testTag("new_collection_icon_$iconId"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            LoopaCollectionIcon(
                                iconKey = iconId,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                size = 22.dp,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(stringResource(R.string.new_collection_name_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_collection_name_input"),
            )

            // Swatches row + dedicated full-width Create Collection button below (LOOPA-054)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    (0..4).forEach { idx ->
                        val (bg, fg) = collectionAccentColors(idx)
                        val selected = selectedAccent == idx
                        val accentCd = stringResource(R.string.discover_accent_style, idx + 1)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape,
                                )
                                .semantics {
                                    this.contentDescription = accentCd
                                    this.selected = selected
                                }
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

                Surface(
                    onClick = {
                        onConfirm(name.trim(), selectedEmoji, selectedAccent)
                        name = ""
                    },
                    enabled = name.isNotBlank(),
                    shape = CircleShape,
                    color = if (name.isNotBlank()) {
                        expressive.activePillBg
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (name.isNotBlank()) {
                        expressive.onActivePill
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("new_collection_confirm"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.new_collection_create),
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            ),
                        )
                    }
                }
            }
        }
    }
}
