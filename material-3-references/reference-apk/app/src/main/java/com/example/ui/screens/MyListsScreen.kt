package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.WatchStatus
import com.example.ui.components.LoopaPosterImage
import com.example.ui.components.PillInPillToggle
import com.example.ui.components.StackedWalletDeck
import com.example.ui.components.WeightMorphingStatTile
import com.example.ui.components.mediaTypeSingularLabel
import com.example.ui.components.watchStatusLabel
import com.example.ui.theme.LoopaExpressiveText
import com.example.ui.theme.LoopaThemeTokens
import com.example.ui.theme.microDotBackground
import com.example.ui.theme.segmentedItemShape
import com.example.viewmodel.LoopaUiState
import java.util.Locale

@Composable
fun MyListsScreen(
    uiState: LoopaUiState,
    onStatusFilterSelected: (WatchStatus) -> Unit,
    onSetGridView: (Boolean) -> Unit,
    onMediaClick: (String) -> Unit,
    onIncrementEpisode: (MediaItem) -> Unit,
    onQuickLogClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    var activeStatTile by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(expressive.dottedCanvasBg)
            .microDotBackground(
                dotColor = expressive.dotMatrixColor,
                spacing = 18.dp,
                dotRadius = 1.15.dp,
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 14.dp,
                bottom = contentPadding.calculateBottomPadding() + 124.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Cardfolio Top Header + Pill-in-Pill Segmented Switch ([Deck | Grid])
            item(key = "cardfolio_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.lists_header_title),
                            style = MaterialTheme.typography.displayMedium,
                            color = expressive.onDottedCanvas,
                        )
                        Text(
                            text = pluralStringResource(
                                R.plurals.titles_count,
                                uiState.filteredWatchlist.size,
                                uiState.filteredWatchlist.size,
                            ) + " · " + watchStatusLabel(uiState.listStatusFilter),
                            style = LoopaExpressiveText.MonoMetaLabel,
                            color = expressive.onDottedCanvas.copy(alpha = 0.68f),
                        )
                    }

                    PillInPillToggle(
                        leftLabel = stringResource(R.string.lists_toggle_deck),
                        rightLabel = stringResource(R.string.lists_toggle_grid),
                        leftSelected = !uiState.listsGridView,
                        onSelectLeft = { onSetGridView(false) },
                        onSelectRight = { onSetGridView(true) },
                        containerColor = Color(0xFF231F2E),
                        activePillColor = Color.White,
                        activeContentColor = Color(0xFF100A19),
                        inactiveContentColor = Color(0xFFBDB4CE),
                        leftTestTag = "lists_mode_deck",
                        rightTestTag = "lists_mode_grid",
                    )
                }
            }

            // Interactive Cardfolio Stacked Overlapping Wallet Deck (Acid Lime + Periwinkle + Sky)
            item(key = "stacked_wallet_deck") {
                StackedWalletDeck(
                    selectedStatus = uiState.listStatusFilter,
                    watchingCount = uiState.watchingCount,
                    upNextCount = uiState.planToWatchCount,
                    completedCount = uiState.completedCount,
                    onSelectStatus = onStatusFilterSelected,
                )
            }

            // Secondary Compact Status Pills (On Hold / Dropped)
            item(key = "secondary_status_chips") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(WatchStatus.ON_HOLD, WatchStatus.DROPPED).forEach { status ->
                        val selected = uiState.listStatusFilter == status
                        val count = uiState.catalog.count { it.watchStatus == status }
                        Surface(
                            onClick = { onStatusFilterSelected(status) },
                            shape = CircleShape,
                            color = if (selected) expressive.coralFabBg else Color(0xFF1F1A2B),
                            contentColor = if (selected) expressive.onCoralFab else expressive.onDottedCanvas,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 42.dp)
                                .testTag("list_tab_${status.name.lowercase()}"),
                        ) {
                            Text(
                                text = "${watchStatusLabel(status)} ($count)",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            // 2×2 Weight-Morphing Expressive Stats Tiles ("Feeding times" inspired!)
            item(key = "weight_morphing_stats") {
                val stats = uiState.stats
                val avgStr = if (stats.averageUserRating > 0.0) {
                    String.format(Locale.getDefault(), "%.1f", stats.averageUserRating)
                } else "—"

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.lists_stats_heading),
                        style = MaterialTheme.typography.titleMedium,
                        color = expressive.onDottedCanvas.copy(alpha = 0.85f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WeightMorphingStatTile(
                            value = "${stats.totalHoursLogged}H",
                            label = stringResource(R.string.lists_stat_hours),
                            active = activeStatTile == 0,
                            onClick = { activeStatTile = 0 },
                            modifier = Modifier.weight(1f),
                            testTagName = "stat_tile_hours",
                        )
                        WeightMorphingStatTile(
                            value = stats.activeTitles.toString().padStart(2, '0'),
                            label = stringResource(R.string.lists_stat_active),
                            active = activeStatTile == 1,
                            onClick = {
                                activeStatTile = 1
                                onStatusFilterSelected(WatchStatus.WATCHING)
                            },
                            modifier = Modifier.weight(1f),
                            testTagName = "stat_tile_active",
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WeightMorphingStatTile(
                            value = stats.totalEpisodesWatched.toString().padStart(2, '0'),
                            label = stringResource(R.string.lists_stat_episodes),
                            active = activeStatTile == 2,
                            onClick = { activeStatTile = 2 },
                            modifier = Modifier.weight(1f),
                            testTagName = "stat_tile_episodes",
                        )
                        WeightMorphingStatTile(
                            value = avgStr,
                            label = stringResource(R.string.lists_stat_avg_score),
                            active = activeStatTile == 3,
                            onClick = {
                                activeStatTile = 3
                                onStatusFilterSelected(WatchStatus.COMPLETED)
                            },
                            modifier = Modifier.weight(1f),
                            testTagName = "stat_tile_score",
                        )
                    }
                }
            }

            // Tracked Titles Heading (Cardfolio "Transactions" style)
            item(key = "tracked_heading") {
                Text(
                    text = stringResource(R.string.lists_recent_heading),
                    style = MaterialTheme.typography.headlineSmall,
                    color = expressive.onDottedCanvas,
                )
            }

            val items = uiState.filteredWatchlist
            if (items.isEmpty()) {
                item(key = "empty_watchlist") {
                    EmptyExpressiveCard(
                        title = stringResource(R.string.lists_empty_title),
                        subtitle = stringResource(R.string.lists_empty_subtitle),
                    )
                }
            } else if (uiState.listsGridView) {
                val pairs = items.chunked(2)
                itemsIndexed(pairs, key = { _, pair -> pair.joinToString("_") { it.id } }) { _, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { item ->
                            DarkDeckGridCard(
                                item = item,
                                onClick = { onMediaClick(item.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            } else {
                // Cardfolio Dark Segmented Grouped Media List
                itemsIndexed(items, key = { _, item -> item.id }) { idx, item ->
                    val shape = segmentedItemShape(idx, items.size)
                    Surface(
                        onClick = { onMediaClick(item.id) },
                        shape = shape,
                        color = Color(0xFF1A1624),
                        contentColor = expressive.onDottedCanvas,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("list_row_${item.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            LoopaPosterImage(
                                artworkKey = item.artworkKey,
                                remoteUrl = item.remotePosterUrl,
                                contentDescription = stringResource(R.string.cd_open_detail, item.title),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.size(60.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = expressive.onDottedCanvas,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (item.totalEpisodes > 0) {
                                        "${mediaTypeSingularLabel(item.mediaType)} · E${item.watchedEpisodes}/${item.totalEpisodes}"
                                    } else {
                                        "${mediaTypeSingularLabel(item.mediaType)} · ${item.releaseYear}"
                                    },
                                    style = LoopaExpressiveText.MonoMetaLabel,
                                    color = expressive.onDottedCanvas.copy(alpha = 0.65f),
                                )
                            }
                            if (item.watchStatus == WatchStatus.WATCHING && item.mediaType != MediaType.MOVIE) {
                                Surface(
                                    onClick = { onIncrementEpisode(item) },
                                    shape = CircleShape,
                                    color = expressive.deckHeroBg,
                                    contentColor = expressive.onDeckHero,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("list_plus_one_${item.id}"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.discover_plus_one_ep),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            } else {
                                Text(
                                    text = item.userRating?.let { "$it/10" } ?: "★ ${item.communityScore}",
                                    style = LoopaExpressiveText.MonoMetaValue,
                                    color = expressive.deckMidBg,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Cardfolio-Inspired Frosted Floating Bottom Pill CTA ("✳ Quick Log")
        Surface(
            onClick = onQuickLogClick,
            shape = CircleShape,
            color = expressive.frostedPillBg,
            contentColor = expressive.onFrostedPill,
            shadowElevation = 10.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding() + 22.dp)
                .defaultMinSize(minHeight = 52.dp)
                .testTag("lists_frosted_quick_log"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = expressive.deckHeroBg,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.lists_quick_log_cta),
                    style = MaterialTheme.typography.titleMedium,
                )
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DarkDeckGridCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF1A1624),
        contentColor = expressive.onDottedCanvas,
        modifier = modifier.testTag("list_grid_card_${item.id}"),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LoopaPosterImage(
                artworkKey = item.artworkKey,
                remoteUrl = item.remotePosterUrl,
                contentDescription = stringResource(R.string.cd_open_detail, item.title),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.84f),
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = expressive.onDottedCanvas,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (item.totalEpisodes > 0) "E${item.watchedEpisodes}/${item.totalEpisodes}" else "${item.releaseYear}",
                style = LoopaExpressiveText.MonoMetaLabel,
                color = expressive.deckHeroBg,
            )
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
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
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
