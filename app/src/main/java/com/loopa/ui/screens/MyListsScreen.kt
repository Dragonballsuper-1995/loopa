package com.loopa.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loopa.app.R
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchStatus
import com.loopa.ui.components.BoundsRef
import com.loopa.ui.components.LocalBentoMediaMenuController
import com.loopa.ui.components.LoopaCollectionIcon
import com.loopa.ui.components.LoopaPosterImage
import com.loopa.ui.components.PillInPillToggle
import com.loopa.ui.components.WavyLinearProgressBar
import com.loopa.ui.components.mediaTypePluralLabel
import com.loopa.ui.components.mediaTypeSingularLabel
import com.loopa.ui.components.themeCascadeWave
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.expressivePressBounce
import com.loopa.ui.theme.loopaSharedBounds
import com.loopa.ui.theme.loopaStaggeredEntrance
import com.loopa.ui.theme.segmentedItemShape
import com.loopa.viewmodel.LoopaUiState
import com.loopa.viewmodel.LoopaViewModel
import java.util.Locale

private enum class ListSortOption(val labelRes: Int) {
    RECENT(R.string.lists_sort_recent),
    HIGHEST_SCORE(R.string.lists_sort_highest_score),
    RATING(R.string.lists_sort_rating),
    RELEASE_YEAR(R.string.lists_sort_release_year),
    ALPHA(R.string.lists_sort_alpha),
}

@Composable
fun MyListsScreen(
    uiState: LoopaUiState,
    selectedCollectionId: String?,
    selectedTypeFilter: MediaType?,
    onClearScopeFilter: () -> Unit,
    onDeleteCollection: (String) -> Unit,
    onStatusFilterSelected: (WatchStatus) -> Unit,
    onSetGridView: (Boolean) -> Unit,
    onMediaClick: (String) -> Unit,
    onIncrementEpisode: (MediaItem) -> Unit,
    onQuickLogClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    selectedFavoritesOnly: Boolean = false,
) {
    val expressive = LoopaThemeTokens.expressive
    val activeCollection = remember(selectedCollectionId, uiState.customCollections) {
        selectedCollectionId?.let { id -> uiState.customCollections.firstOrNull { it.id == id } }
    }

    var showWatchedOnly by remember(selectedCollectionId, selectedTypeFilter, selectedFavoritesOnly) {
        mutableStateOf(false)
    }
    var customFormatFilter by remember(selectedCollectionId, selectedTypeFilter, selectedFavoritesOnly) {
        mutableStateOf<MediaType?>(null)
    }
    var sortOption by remember { mutableStateOf(ListSortOption.RECENT) }
    var sortDropdownExpanded by remember { mutableStateOf(false) }
    var useGrid by remember(selectedCollectionId, selectedTypeFilter, selectedFavoritesOnly, uiState.listsGridView) {
        mutableStateOf(uiState.listsGridView)
    }

    val isDefaultCollection = activeCollection != null && activeCollection.id in LoopaViewModel.DEFAULT_COLLECTION_IDS
    val showFormatFilterStrip = activeCollection != null && !isDefaultCollection

    val scopedCatalog = remember(uiState.catalog, activeCollection, selectedTypeFilter, selectedFavoritesOnly) {
        uiState.catalog.filter { item ->
            val inCollection = activeCollection == null || item.id in activeCollection.mediaIds
            val matchesType = selectedTypeFilter == null || item.mediaType == selectedTypeFilter
            val matchesFav = !selectedFavoritesOnly || item.watchStatus == WatchStatus.COMPLETED
            inCollection && matchesType && matchesFav
        }
    }

    val watchedCount = remember(scopedCatalog) {
        scopedCatalog.count { it.watchStatus == WatchStatus.COMPLETED }
    }

    val filteredItems = remember(scopedCatalog, showWatchedOnly, customFormatFilter, showFormatFilterStrip, sortOption) {
        var base = if (showWatchedOnly) {
            scopedCatalog.filter { it.watchStatus == WatchStatus.COMPLETED }
        } else {
            scopedCatalog
        }
        if (showFormatFilterStrip && customFormatFilter != null) {
            base = base.filter { it.mediaType == customFormatFilter }
        }
        when (sortOption) {
            ListSortOption.RECENT -> base.sortedByDescending { it.updatedAtMillis }
            ListSortOption.HIGHEST_SCORE -> base.sortedByDescending { it.communityScore }
            ListSortOption.RATING -> base.sortedByDescending { it.userRating?.toDouble() ?: -1.0 }
            ListSortOption.RELEASE_YEAR -> base.sortedByDescending { it.releaseYear }
            ListSortOption.ALPHA -> base.sortedBy { it.title.lowercase() }
        }.distinctBy { it.id }
    }

    val headerIconKey = when {
        activeCollection != null -> activeCollection.emoji
        selectedTypeFilter != null -> when (selectedTypeFilter) {
            MediaType.MOVIE -> "clapper"
            MediaType.TV -> "tv"
            MediaType.ANIME -> "torii"
        }
        else -> null
    }

    val headerTitle = when {
        activeCollection != null -> activeCollection.name
        selectedTypeFilter != null -> when (selectedTypeFilter) {
            MediaType.MOVIE -> stringResource(R.string.collection_movies_watchlist)
            MediaType.TV -> stringResource(R.string.collection_tv_series_queue)
            MediaType.ANIME -> stringResource(R.string.collection_anime_vault)
        }
        selectedFavoritesOnly -> "⭐ ${stringResource(R.string.collection_completed_favorites)}"
        else -> stringResource(R.string.lists_header_title)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val columnCount = if (maxWidth >= 600.dp) 3 else 2

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 84.dp,
                bottom = contentPadding.calculateBottomPadding() + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 108.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ═══════════════════════════════════════════════════════════════════════
            // 1. EXPRESSIVE HEADER BAND (MATCHING WEBSITE, ADAPTED FOR MOBILE)
            // ═══════════════════════════════════════════════════════════════════════
            item(key = "collection_detail_header") {
                val backInteraction = remember { MutableInteractionSource() }
                val quickLogInteraction = remember { MutableInteractionSource() }
                val watchedRatio = if (scopedCatalog.isEmpty()) 0f else {
                    (watchedCount.toFloat() / scopedCatalog.size.toFloat()).coerceIn(0f, 1f)
                }
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = expressive.stageBg,
                    contentColor = expressive.onStage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .loopaStaggeredEntrance(
                            index = 0,
                            triggerKey = selectedCollectionId ?: "all",
                            baseDelayMs = 28L,
                            offsetYDp = 12f,
                            initialScale = 0.96f,
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (showBackButton) {
                                Surface(
                                    onClick = onBack,
                                    interactionSource = backInteraction,
                                    shape = CircleShape,
                                    color = expressive.inactivePillBg,
                                    contentColor = expressive.onInactivePill,
                                    modifier = Modifier
                                        .expressivePressBounce(backInteraction, pressedScale = 0.93f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("lists_back_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(R.string.cd_nav_back),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.lists_back),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    onClick = onQuickLogClick,
                                    interactionSource = quickLogInteraction,
                                    shape = CircleShape,
                                    color = expressive.activePillBg,
                                    contentColor = expressive.onActivePill,
                                    modifier = Modifier
                                        .expressivePressBounce(quickLogInteraction, pressedScale = 0.93f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("lists_quick_log_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.lists_quick_log_cta),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                        )
                                    }
                                }

                                PillInPillToggle(
                                    leftLabel = stringResource(R.string.lists_toggle_grid),
                                    rightLabel = stringResource(R.string.lists_toggle_list),
                                    leftSelected = useGrid,
                                    onSelectLeft = {
                                        useGrid = true
                                        onSetGridView(true)
                                    },
                                    onSelectRight = {
                                        useGrid = false
                                        onSetGridView(false)
                                    },
                                    containerColor = expressive.inactivePillBg,
                                    activePillColor = expressive.activePillBg,
                                    activeContentColor = expressive.onActivePill,
                                    inactiveContentColor = expressive.onInactivePill,
                                    leftTestTag = "lists_mode_grid",
                                    rightTestTag = "lists_mode_list",
                                )

                                if (activeCollection != null && !isDefaultCollection) {
                                    Surface(
                                        onClick = { onDeleteCollection(activeCollection.id) },
                                        shape = CircleShape,
                                        color = expressive.inactivePillBg,
                                        contentColor = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("lists_delete_collection"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = stringResource(R.string.lists_delete_collection),
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(expressive.inactivePillBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                LoopaCollectionIcon(
                                    iconKey = headerIconKey ?: "clapper",
                                    tint = expressive.onInactivePill,
                                    size = 24.dp,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activeCollection != null) {
                                        stringResource(R.string.lists_collection_title_format, headerTitle)
                                    } else {
                                        headerTitle
                                    },
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        lineBreak = LineBreak.Heading,
                                    ),
                                    color = expressive.onStage,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.titles_count,
                                        filteredItems.size,
                                        filteredItems.size,
                                    ),
                                    style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                                    color = expressive.onStage.copy(alpha = 0.85f),
                                )
                            }
                        }

                        if (scopedCatalog.isNotEmpty()) {
                            WavyLinearProgressBar(
                                progress = watchedRatio,
                                activeColor = expressive.onStage,
                                trackColor = expressive.onStage.copy(alpha = 0.24f),
                                height = 16.dp,
                                amplitudeDp = 3.2.dp,
                                wavelengthDp = 22.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // ═══════════════════════════════════════════════════════════════════════
            // 2. FILTER PILLS (CUSTOM FORMAT + STATUS) & CUSTOM M3 SORT DROPDOWN
            // ═══════════════════════════════════════════════════════════════════════
            item(key = "filter_and_sort_bar") {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .loopaStaggeredEntrance(
                            index = 1,
                            triggerKey = selectedCollectionId ?: "all",
                            baseDelayMs = 34L,
                            offsetYDp = 14f,
                            initialScale = 0.96f,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showFormatFilterStrip) {
                        val formatOpts: List<Pair<MediaType?, String>> = listOf(
                            null to "All",
                            MediaType.MOVIE to "Movies",
                            MediaType.TV to "Series",
                            MediaType.ANIME to "Anime",
                        )
                        formatOpts.forEach { (fmt, label) ->
                            val selected = customFormatFilter == fmt
                            Surface(
                                onClick = { customFormatFilter = fmt },
                                shape = CircleShape,
                                color = if (selected) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (selected) expressive.onActivePill else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .semantics {
                                        this.selected = selected
                                        this.role = Role.RadioButton
                                    },
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 2.dp, vertical = 8.dp)
                                .width(1.dp)
                                .height(24.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant),
                        )
                    }

                    Surface(
                        onClick = {
                            showWatchedOnly = false
                            onStatusFilterSelected(WatchStatus.NONE)
                        },
                        shape = CircleShape,
                        color = if (!showWatchedOnly) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (!showWatchedOnly) expressive.onActivePill else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics {
                                this.selected = !showWatchedOnly
                                this.role = Role.RadioButton
                            }
                            .testTag("list_tab_all"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.lists_all_statuses),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            showWatchedOnly = true
                            onStatusFilterSelected(WatchStatus.COMPLETED)
                        },
                        shape = CircleShape,
                        color = if (showWatchedOnly) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (showWatchedOnly) expressive.onActivePill else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics {
                                this.selected = showWatchedOnly
                                this.role = Role.RadioButton
                            }
                            .testTag("list_tab_completed"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.lists_filter_watched),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Box {
                        Surface(
                            onClick = { sortDropdownExpanded = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("lists_sort_dropdown"),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.lists_sort_format, stringResource(sortOption.labelRes)),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                                val chevronRotation by animateFloatAsState(
                                    targetValue = if (sortDropdownExpanded) 180f else 0f,
                                    animationSpec = LoopaMotion.spatialQuick(),
                                    label = "lists_sort_chevron",
                                )
                                Icon(
                                    imageVector = Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = chevronRotation },
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = sortDropdownExpanded,
                            onDismissRequest = { sortDropdownExpanded = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            ListSortOption.entries.forEach { option ->
                                val isSel = sortOption == option
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(option.labelRes),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (isSel) expressive.onActivePill else MaterialTheme.colorScheme.onSurface,
                                        )
                                    },
                                    trailingIcon = if (isSel) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = expressive.onActivePill,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        sortOption = option
                                        sortDropdownExpanded = false
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSel) expressive.activePillBg else Color.Transparent),
                                )
                            }
                        }
                    }
                }
            }

            // ═══════════════════════════════════════════════════════════════════════
            // 4. 2:3 POSTER GRID (2 OR 3 COLUMNS) / LIST VIEW
            // ═══════════════════════════════════════════════════════════════════════
            if (filteredItems.isEmpty()) {
                item(key = "empty_watchlist") {
                    EmptyExpressiveCard(
                        title = stringResource(R.string.lists_empty_title),
                        subtitle = stringResource(R.string.lists_empty_subtitle),
                    )
                }
            } else if (useGrid) {
                val rows = filteredItems.chunked(columnCount)
                itemsIndexed(
                    items = rows,
                    key = { _, row -> "grid_row_" + row.joinToString("_") { it.id } },
                    contentType = { _, _ -> "list_grid_row" },
                ) { idx, rowItems ->
                    Row(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .loopaStaggeredEntrance(
                                index = idx + 2,
                                triggerKey = selectedCollectionId ?: "all",
                                baseDelayMs = 36L,
                                offsetYDp = 18f,
                                initialScale = 0.93f,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { item ->
                            CollectionPosterGridCard(
                                item = item,
                                duotonePosters = uiState.duotonePosters,
                                onClick = { onMediaClick(item.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .loopaSharedBounds("media_${item.id}"),
                            )
                        }
                        repeat((columnCount - rowItems.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredItems,
                    key = { _, item -> "list_item_${item.id}" },
                    contentType = { _, _ -> "list_row" },
                ) { idx, item ->
                    val shape = segmentedItemShape(idx, filteredItems.size)
                    val isWatched = item.watchStatus == WatchStatus.COMPLETED
                    val bentoMenu = LocalBentoMediaMenuController.current
                    val haptic = LocalHapticFeedback.current
                    val quickActionsLabel = stringResource(R.string.cd_quick_actions)
                    val rowInteraction = remember { MutableInteractionSource() }
                    val rowBoundsRef = remember { BoundsRef(Rect.Zero) }
                    Surface(
                        shape = shape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .onGloballyPositioned { rowBoundsRef.value = it.boundsInRoot() }
                            .loopaStaggeredEntrance(
                                index = idx + 2,
                                triggerKey = selectedCollectionId ?: "all",
                                baseDelayMs = 32L,
                                offsetYDp = 16f,
                                initialScale = 0.94f,
                            )
                            .expressivePressBounce(rowInteraction, pressedScale = 0.97f)
                            .themeCascadeWave()
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction(quickActionsLabel) {
                                        bentoMenu?.open(item, rowBoundsRef.value)
                                        true
                                    },
                                )
                            }
                            .combinedClickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                onClick = { onMediaClick(item.id) },
                                onLongClickLabel = quickActionsLabel,
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    bentoMenu?.open(item, rowBoundsRef.value)
                                },
                            )
                            .testTag("list_row_${item.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            LoopaPosterImage(
                                remoteUrl = item.remotePosterUrl,
                                title = item.title,
                                contentDescription = "",
                                shape = RoundedCornerShape(14.dp),
                                duotoneTint = if (uiState.duotonePosters) expressive.duotoneTint else null,
                                modifier = Modifier
                                    .width(56.dp)
                                    .aspectRatio(2f / 3f),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                AnimatedContent(
                                    targetState = item.watchedEpisodes,
                                    transitionSpec = {
                                        (slideInVertically(tween(180, easing = LoopaMotion.WebsiteSnappyEasing)) { it / 2 } + fadeIn(tween(160)))
                                            .togetherWith(slideOutVertically(tween(140, easing = LoopaMotion.WebsiteCollapseEasing)) { -it / 2 } + fadeOut(tween(120)))
                                    },
                                    label = "list_row_ep_roll_${item.id}",
                                ) { watchedEp ->
                                    Text(
                                        text = buildString {
                                            append(mediaTypeSingularLabel(item.mediaType))
                                            if (isWatched) {
                                                append(" · ")
                                                append(stringResource(R.string.lists_badge_watched))
                                            }
                                            if (item.totalEpisodes > 0) {
                                                append(" · Ep $watchedEp/${item.totalEpisodes}")
                                            }
                                        },
                                        style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (item.mediaType != MediaType.MOVIE && item.totalEpisodes > 0) {
                                    WavyLinearProgressBar(
                                        progress = item.progressFraction,
                                        activeColor = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        height = 10.dp,
                                        amplitudeDp = 2.0.dp,
                                        wavelengthDp = 16.dp,
                                        showThumb = false,
                                        modifier = Modifier.fillMaxWidth(0.92f),
                                    )
                                }
                            }
                            if (item.mediaType != MediaType.MOVIE && item.totalEpisodes > 0 && !isWatched && item.watchedEpisodes < item.totalEpisodes) {
                                Surface(
                                    onClick = { onIncrementEpisode(item) },
                                    shape = CircleShape,
                                    color = expressive.activePillBg,
                                    contentColor = expressive.onActivePill,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("list_plus_one_${item.id}"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.discover_plus_one_ep),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = item.userRating?.let { "$it/10" } ?: String.format(Locale.getDefault(), "%.1f", item.communityScore),
                                        style = LoopaExpressiveText.MonoMetaValue,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollectionPosterGridCard(
    item: MediaItem,
    duotonePosters: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val bentoMenu = LocalBentoMediaMenuController.current
    val haptic = LocalHapticFeedback.current
    val quickActionsLabel = stringResource(R.string.cd_quick_actions)
    val cardInteraction = remember { MutableInteractionSource() }
    val cardBoundsRef = remember { BoundsRef(Rect.Zero) }
    val isWatched = item.watchStatus == WatchStatus.COMPLETED
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .onGloballyPositioned { cardBoundsRef.value = it.boundsInRoot() }
            .expressivePressBounce(cardInteraction, pressedScale = 0.945f)
            .themeCascadeWave()
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(quickActionsLabel) {
                        bentoMenu?.open(item, cardBoundsRef.value)
                        true
                    },
                )
            }
            .combinedClickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onClick,
                onLongClickLabel = quickActionsLabel,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    bentoMenu?.open(item, cardBoundsRef.value)
                },
            )
            .testTag("list_grid_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f),
            ) {
                LoopaPosterImage(
                    remoteUrl = item.remotePosterUrl,
                    title = item.title,
                    contentDescription = "",
                    shape = RoundedCornerShape(16.dp),
                    duotoneTint = if (duotonePosters) expressive.duotoneTint else null,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isWatched) {
                    Surface(
                        shape = CircleShape,
                        color = expressive.activePillBg,
                        contentColor = expressive.onActivePill,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .testTag("list_watched_badge_${item.id}"),
                    ) {
                        Text(
                            text = stringResource(R.string.lists_badge_watched),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                        )
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = item.userRating?.let { "$it/10" } ?: String.format(Locale.getDefault(), "%.1f", item.communityScore),
                        style = LoopaExpressiveText.MonoMetaValue,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (item.totalEpisodes > 0) {
                    AnimatedContent(
                        targetState = item.watchedEpisodes,
                        transitionSpec = {
                            (slideInVertically(tween(180, easing = LoopaMotion.WebsiteSnappyEasing)) { it / 2 } + fadeIn(tween(160)))
                                .togetherWith(slideOutVertically(tween(140, easing = LoopaMotion.WebsiteCollapseEasing)) { -it / 2 } + fadeOut(tween(120)))
                        },
                        label = "grid_card_ep_roll_${item.id}",
                    ) { watchedEp ->
                        Text(
                            text = "Ep $watchedEp/${item.totalEpisodes}",
                            style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = "${item.releaseYear}",
                        style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyExpressiveCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
