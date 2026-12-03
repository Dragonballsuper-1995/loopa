package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.WatchStatus
import com.example.ui.components.EditorialItalicWordmark
import com.example.ui.components.LoopaPosterImage
import com.example.ui.components.SlantedStickerBadge
import com.example.ui.components.WavyCircularBreathingRing
import com.example.ui.components.WavyLinearProgressBar
import com.example.ui.components.mediaTypePluralLabel
import com.example.ui.components.mediaTypeSingularLabel
import com.example.ui.components.watchStatusLabel
import com.example.ui.theme.LoopaExpressiveText
import com.example.ui.theme.LoopaThemeTokens
import com.example.ui.theme.SteppedPixelArchShape
import com.example.viewmodel.LoopaUiState
import kotlinx.coroutines.delay

@Composable
fun DiscoverScreen(
    uiState: LoopaUiState,
    onFilterSelected: (MediaType?) -> Unit,
    onToggleDuotone: () -> Unit,
    onMediaClick: (String) -> Unit,
    onStatusSelected: (MediaItem, WatchStatus) -> Unit,
    onIncrementEpisode: (MediaItem) -> Unit,
    onOpenAiSearch: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    var activeRingIndex by remember { mutableIntStateOf(0) }
    var showLoggedSticker by remember { mutableStateOf(false) }

    LaunchedEffect(showLoggedSticker) {
        if (showLoggedSticker) {
            delay(1500)
            showLoggedSticker = false
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 104.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // ═══════════════════════════════════════════════════════════════════════
        // 1. FULL-BLEED ELECTRIC LAVENDER EDITORIAL STAGE (ELENA North Star)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "elena_editorial_stage") {
            val spotlight = uiState.spotlightItem
            Surface(
                shape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp),
                color = expressive.stageBg,
                contentColor = expressive.onStage,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Top Editorial Chrome Row (Brand + Tonight's Pick Pill + Duotone Switch)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = expressive.onStage,
                            )
                            Surface(
                                shape = CircleShape,
                                color = expressive.stageSubtle,
                                contentColor = expressive.onStage,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.discover_featured_badge),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }

                        // Playful Duotone vs Vivid Color Toggle Pill
                        Surface(
                            onClick = onToggleDuotone,
                            shape = CircleShape,
                            color = expressive.inactivePillBg,
                            contentColor = expressive.onInactivePill,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("discover_duotone_toggle"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ColorLens,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (uiState.duotonePosters) R.string.discover_duotone_on
                                        else R.string.discover_duotone_off,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }

                    // Crisp Pure-White vs Deep Royal Plum Pill Bar (THURS / FRI / SAT / SUN style!)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val filters: List<MediaType?> = listOf(null, MediaType.MOVIE, MediaType.TV, MediaType.ANIME)
                        items(filters, key = { it?.name ?: "ALL" }) { filter ->
                            val selected = uiState.discoverFilter == filter
                            Surface(
                                onClick = { onFilterSelected(filter) },
                                shape = CircleShape,
                                color = if (selected) expressive.activePillBg else expressive.inactivePillBg,
                                contentColor = if (selected) expressive.onActivePill else expressive.onInactivePill,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("discover_filter_${filter?.name?.lowercase() ?: "all"}"),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = mediaTypePluralLabel(filter).uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        letterSpacing = 0.8.sp,
                                    )
                                }
                            }
                        }
                    }

                    if (spotlight != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            // Edge-to-Edge Giant Compressed Italic Editorial Wordmark (ELENA!)
                            EditorialItalicWordmark(
                                text = spotlight.title,
                                color = expressive.onStage,
                                fontSize = if (spotlight.title.length > 16) 44.sp else 56.sp,
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) { onMediaClick(spotlight.id) }
                                    .testTag("discover_spotlight_card"),
                            )

                            // Duotone Editorial Photo Frame
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                                    .clickable(role = Role.Button) { onMediaClick(spotlight.id) },
                            ) {
                                LoopaPosterImage(
                                    artworkKey = spotlight.artworkKey,
                                    remoteUrl = spotlight.remoteBackdropUrl ?: spotlight.remotePosterUrl,
                                    contentDescription = stringResource(R.string.cd_open_detail, spotlight.title),
                                    shape = RoundedCornerShape(24.dp),
                                    duotoneTint = if (uiState.duotonePosters) expressive.duotoneTint else null,
                                    modifier = Modifier.fillMaxSize(),
                                )

                                // Floating Status Pill tucked in bottom-end of artwork
                                val tracked = spotlight.watchStatus != WatchStatus.NONE
                                Surface(
                                    onClick = {
                                        val target = if (tracked) WatchStatus.COMPLETED else WatchStatus.WATCHING
                                        onStatusSelected(spotlight, target)
                                    },
                                    shape = CircleShape,
                                    color = expressive.activePillBg,
                                    contentColor = expressive.onActivePill,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("spotlight_quick_status"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (tracked) Icons.Default.Check else Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = watchStatusLabel(spotlight.watchStatus),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }

                            // 2-Column Technical JetBrains Mono Metadata Grid (ELENA exact bottom layout!)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MonoMetaCell(
                                        label = stringResource(R.string.discover_meta_creator),
                                        value = "${spotlight.creator} ↗",
                                        inkColor = expressive.onStage,
                                    )
                                    MonoMetaCell(
                                        label = stringResource(R.string.discover_meta_release),
                                        value = "${spotlight.releaseYear} · ${stringResource(R.string.discover_runtime_format, spotlight.runtimeMinutes)}",
                                        inkColor = expressive.onStage,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MonoMetaCell(
                                        label = stringResource(R.string.discover_meta_format),
                                        value = "${mediaTypeSingularLabel(spotlight.mediaType)} · ★ ${spotlight.communityScore}",
                                        inkColor = expressive.onStage,
                                    )
                                    MonoMetaCell(
                                        label = stringResource(R.string.discover_meta_match),
                                        value = "${spotlight.aiMatchPercent}% ${stringResource(R.string.discover_match_label)}",
                                        inkColor = expressive.onStage,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 2. VELVET AUBERGINE "BREATHING" INTERACTIVE WAVY EPISODE RING
        // ═══════════════════════════════════════════════════════════════════════
        val activeWatching = uiState.continueWatching
        if (activeWatching.isNotEmpty()) {
            item(key = "breathing_now_watching_ring") {
                val safeIndex = activeRingIndex % activeWatching.size
                val currentShow = activeWatching[safeIndex]

                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = expressive.breathingBg,
                    contentColor = expressive.onBreathing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            // Live 12-Wave Breathing Circular Episode Ring — Tap center to log +1 Ep!
                            WavyCircularBreathingRing(
                                progress = currentShow.progressFraction,
                                centerIcon = Icons.Default.PlayArrow,
                                centerContentDescription = stringResource(R.string.discover_plus_one_ep),
                                onCenterClick = {
                                    onIncrementEpisode(currentShow)
                                    showLoggedSticker = true
                                },
                                ringSize = 124.dp,
                                testTagName = "continue_plus_one_${currentShow.id}",
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.discover_continue_watching).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = expressive.breathingWave,
                                )
                                Text(
                                    text = currentShow.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = expressive.onBreathing,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { onMediaClick(currentShow.id) },
                                )
                                Text(
                                    text = if (currentShow.totalEpisodes > 0) {
                                        stringResource(
                                            R.string.discover_ep_progress_format,
                                            currentShow.currentSeasonNumber,
                                            currentShow.watchedEpisodes,
                                            currentShow.totalEpisodes,
                                        )
                                    } else {
                                        stringResource(R.string.discover_runtime_format, currentShow.runtimeMinutes)
                                    },
                                    style = LoopaExpressiveText.MonoMetaValue,
                                    color = expressive.breathingWave,
                                )
                                Text(
                                    text = stringResource(R.string.discover_ring_tap_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = expressive.onBreathing.copy(alpha = 0.7f),
                                )

                                if (activeWatching.size > 1) {
                                    Surface(
                                        onClick = { activeRingIndex = (safeIndex + 1) % activeWatching.size },
                                        shape = CircleShape,
                                        color = expressive.breathingWaveTrack,
                                        contentColor = expressive.onBreathing,
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .defaultMinSize(minHeight = 40.dp)
                                            .testTag("breathing_ring_next_show"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SkipNext,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "${stringResource(R.string.discover_ring_next_show)} (${safeIndex + 1}/${activeWatching.size})",
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Celebratory Slanted Sticker on +1 Ep tap!
                        AnimatedVisibility(
                            visible = showLoggedSticker,
                            enter = fadeIn() + scaleIn(initialScale = 0.6f),
                            exit = fadeOut() + scaleOut(targetScale = 0.8f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(14.dp),
                        ) {
                            SlantedStickerBadge(
                                text = stringResource(R.string.discover_sticker_logged),
                                containerColor = expressive.deckHeroBg,
                                contentColor = expressive.onDeckHero,
                                rotationDegrees = 7f,
                            )
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 3. ODETTE ROYAL COBALT + CORAL STEPPED PIXEL-ARCH AI PICKS RAIL
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "odette_ai_picks") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.discover_ai_picks),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.discover_ai_picks_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        onClick = onOpenAiSearch,
                        shape = CircleShape,
                        color = expressive.cobaltCardBg,
                        contentColor = expressive.onCobaltCard,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("discover_open_ai_vibe"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.search_mode_ai_vibe),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(uiState.aiRecommendations, key = { it.id }) { item ->
                        OdetteSteppedArchCard(
                            item = item,
                            onClick = { onMediaClick(item.id) },
                        )
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 4. TRENDING EDITORIAL MOSAIC
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "trending_header") {
            Text(
                text = stringResource(R.string.discover_trending),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }

        val rows = uiState.filteredDiscoverCatalog.chunked(2)
        items(rows, key = { chunk -> chunk.joinToString("_") { it.id } }) { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                pair.forEach { item ->
                    EditorialTrendingTile(
                        item = item,
                        duotone = uiState.duotonePosters,
                        onClick = { onMediaClick(item.id) },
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

@Composable
private fun MonoMetaCell(
    label: String,
    value: String,
    inkColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = LoopaExpressiveText.MonoMetaLabel,
            color = inkColor.copy(alpha = 0.72f),
            maxLines = 1,
        )
        Text(
            text = value,
            style = LoopaExpressiveText.MonoMetaValue,
            color = inkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Vibrant Royal Cobalt + Coral card inspired directly by ODETTE in Screenshot 2:
 * Wide Coral Syne headline + Stepped Pixel-Arch poster crop + Animated white wavy progress bar!
 */
@Composable
private fun OdetteSteppedArchCard(
    item: MediaItem,
    onClick: () -> Unit,
) {
    val expressive = LoopaThemeTokens.expressive

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(30.dp),
        color = expressive.cobaltCardBg,
        contentColor = expressive.onCobaltCard,
        shadowElevation = 4.dp,
        modifier = Modifier
            .width(278.dp)
            .testTag("ai_pick_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Wide Extended Coral Display Title (ODETTE style!)
            Text(
                text = item.title.uppercase(),
                style = LoopaExpressiveText.WideCobaltTitle,
                color = expressive.cobaltAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Iconic Stepped Pixel-Arch Poster Crop!
                LoopaPosterImage(
                    artworkKey = item.artworkKey,
                    remoteUrl = item.remotePosterUrl,
                    contentDescription = stringResource(R.string.cd_open_detail, item.title),
                    shape = SteppedPixelArchShape,
                    modifier = Modifier.size(106.dp),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Chunky Coral Pill Action Chip
                    Surface(
                        shape = CircleShape,
                        color = expressive.cobaltAccent,
                        contentColor = Color(0xFF1F0300),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "${item.aiMatchPercent}% VIBE",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    // Animated White Wavy Squiggly Progress Line
                    WavyLinearProgressBar(
                        progress = (item.aiMatchPercent / 100f).coerceIn(0.3f, 0.98f),
                        activeColor = expressive.onCobaltCard,
                        trackColor = expressive.onCobaltCard.copy(alpha = 0.28f),
                        height = 18.dp,
                    )

                    Text(
                        text = "${item.releaseYear} | ${mediaTypeSingularLabel(item.mediaType).uppercase()}",
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = expressive.onCobaltCard.copy(alpha = 0.85f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialTrendingTile(
    item: MediaItem,
    duotone: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.testTag("trending_tile_${item.id}"),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.86f),
            ) {
                LoopaPosterImage(
                    artworkKey = item.artworkKey,
                    remoteUrl = item.remotePosterUrl,
                    contentDescription = stringResource(R.string.cd_open_detail, item.title),
                    shape = RoundedCornerShape(20.dp),
                    duotoneTint = if (duotone && item.accentTintIndex % 2 == 0) expressive.duotoneTint else null,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = CircleShape,
                    color = expressive.activePillBg,
                    contentColor = expressive.onActivePill,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                ) {
                    Text(
                        text = mediaTypeSingularLabel(item.mediaType).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${item.releaseYear}",
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                            text = "${item.communityScore}",
                            style = LoopaExpressiveText.MonoMetaValue,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
