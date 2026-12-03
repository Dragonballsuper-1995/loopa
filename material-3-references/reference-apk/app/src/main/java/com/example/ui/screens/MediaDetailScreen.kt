package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.ui.components.FloatingLavenderToolbarWithSplitButton
import com.example.ui.components.LoopaPosterImage
import com.example.ui.components.OrchidScrubberBar
import com.example.ui.components.mediaTypeSingularLabel
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LoopaExpressiveText
import com.example.ui.theme.LoopaMotion
import com.example.ui.theme.LoopaThemeTokens
import com.example.ui.theme.segmentedItemShape
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaDetailScreen(
    media: MediaItem,
    duotonePosters: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onToggleDuotone: () -> Unit,
    onStatusSelected: (WatchStatus) -> Unit,
    onIncrementEpisode: () -> Unit,
    onDecrementEpisode: () -> Unit,
    onToggleEpisode: (seasonNumber: Int, episodeNumber: Int) -> Unit,
    onMarkSeasonWatched: (seasonNumber: Int) -> Unit,
    onRatingSelected: (Int?) -> Unit,
    onSaveNotes: (String) -> Unit,
    onSyncPing: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var selectedSeasonIndex by remember(media.id) { mutableIntStateOf(0) }
    var notesDraft by remember(media.id, media.personalNotes) { mutableStateOf(media.personalNotes) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 136.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // ═══════════════════════════════════════════════════════════════════════
            // 1. ELENA ELECTRIC LAVENDER EDITORIAL HERO HEADER
            // ═══════════════════════════════════════════════════════════════════════
            item(key = "detail_elena_hero") {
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
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Top Back + Format Pill + Duotone Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (showBackButton) {
                                    Surface(
                                        onClick = onBack,
                                        shape = CircleShape,
                                        color = expressive.inactivePillBg,
                                        contentColor = expressive.onInactivePill,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("detail_back_button"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = stringResource(R.string.cd_nav_back),
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = expressive.activePillBg,
                                    contentColor = expressive.onActivePill,
                                ) {
                                    Text(
                                        text = "${mediaTypeSingularLabel(media.mediaType).uppercase()} · ${media.releaseYear}",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }

                            Surface(
                                onClick = onToggleDuotone,
                                shape = CircleShape,
                                color = expressive.inactivePillBg,
                                contentColor = expressive.onInactivePill,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("detail_duotone_toggle"),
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
                                            if (duotonePosters) R.string.discover_duotone_on
                                            else R.string.discover_duotone_off,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }

                        // Giant Compressed Italic Editorial Wordmark (ELENA / ELECTRIC SURGE!)
                        EditorialItalicWordmark(
                            text = media.title,
                            color = expressive.onStage,
                            fontSize = if (media.title.length > 16) 40.sp else 52.sp,
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // Framed Duotone Artwork
                        LoopaPosterImage(
                            artworkKey = media.artworkKey,
                            remoteUrl = media.remoteBackdropUrl ?: media.remotePosterUrl,
                            contentDescription = media.title,
                            shape = RoundedCornerShape(24.dp),
                            duotoneTint = if (duotonePosters) expressive.duotoneTint else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(224.dp),
                        )

                        // 2-Column Technical JetBrains Mono Metadata Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DetailMonoCell(
                                    label = stringResource(R.string.discover_meta_creator),
                                    value = "${media.creator} ↗",
                                    inkColor = expressive.onStage,
                                )
                                DetailMonoCell(
                                    label = stringResource(R.string.discover_meta_release),
                                    value = "${media.releaseYear} · ${stringResource(R.string.discover_runtime_format, media.runtimeMinutes)}",
                                    inkColor = expressive.onStage,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DetailMonoCell(
                                    label = stringResource(R.string.discover_meta_format),
                                    value = "★ ${media.communityScore} · ${media.genres.firstOrNull().orEmpty()}",
                                    inkColor = expressive.onStage,
                                )
                                DetailMonoCell(
                                    label = stringResource(R.string.discover_meta_match),
                                    value = "${media.aiMatchPercent}% ${stringResource(R.string.discover_match_label)}",
                                    inkColor = expressive.onStage,
                                )
                            }
                        }
                    }
                }
            }

            // ═══════════════════════════════════════════════════════════════════════
            // 2. ORCHID MIST EDITORIAL SHEET & SQUIRCLE PROGRESS SCRUBBER
            //    (Exact top-right of file-2eda62a3973207958e9a2e8cae850771!)
            // ═══════════════════════════════════════════════════════════════════════
            item(key = "orchid_scrubber_sheet") {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = expressive.orchidSheetBg,
                    contentColor = expressive.onOrchidSheet,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_synopsis).uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = expressive.onOrchidSheet.copy(alpha = 0.6f),
                        )
                        Text(
                            text = media.synopsis,
                            style = LoopaExpressiveText.EditorialSynopsis,
                            color = expressive.onOrchidSheet,
                        )

                        // Thick Lilac Scrubber Bar + Tall Vertical Plum Thumb
                        OrchidScrubberBar(progress = media.progressFraction)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (media.totalEpisodes > 0) {
                                    "S%02d · E%02d | %02d".format(
                                        media.currentSeasonNumber,
                                        media.watchedEpisodes,
                                        media.totalEpisodes,
                                    )
                                } else {
                                    "${media.runtimeMinutes} MIN · ${media.watchStatus.name}"
                                },
                                style = LoopaExpressiveText.MonoMetaValue,
                                color = expressive.onOrchidSheet.copy(alpha = 0.8f),
                            )

                            // Tactile Rewind Circle + Chunky 72dp Royal Violet Squircle Play/+1 Ep!
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Surface(
                                    onClick = onDecrementEpisode,
                                    shape = CircleShape,
                                    color = expressive.scrubberTrack,
                                    contentColor = expressive.onOrchidSheet,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .testTag("detail_rewind_ep_btn"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Replay,
                                            contentDescription = stringResource(R.string.detail_rewind_ep),
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }

                                Surface(
                                    onClick = onIncrementEpisode,
                                    shape = RoundedCornerShape(24.dp),
                                    color = expressive.royalSquircleBg,
                                    contentColor = expressive.onRoyalSquircle,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .testTag("detail_advance_ep_btn"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (media.mediaType == MediaType.MOVIE && media.watchStatus == WatchStatus.COMPLETED) {
                                                Icons.Default.Check
                                            } else {
                                                Icons.Default.PlayArrow
                                            },
                                            contentDescription = stringResource(R.string.detail_advance_ep),
                                            modifier = Modifier.size(32.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ═══════════════════════════════════════════════════════════════════════
            // 3. 1–10 SHAPE-MORPHING RATING STRIP
            // ═══════════════════════════════════════════════════════════════════════
            item(key = "detail_rating_strip") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_your_rating),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = media.userRating?.let { "$it / 10" } ?: stringResource(R.string.detail_unrated),
                                style = LoopaExpressiveText.MonoMetaValue,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items((1..10).toList(), key = { it }) { score ->
                                val selected = media.userRating == score
                                val corner by animateDpAsState(
                                    targetValue = if (selected) 14.dp else 24.dp,
                                    animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
                                    label = "rate_corner_$score",
                                )
                                val bg by animateColorAsState(
                                    targetValue = if (selected) expressive.deckHeroBg else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
                                    label = "rate_bg_$score",
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) expressive.onDeckHero else MaterialTheme.colorScheme.onSurface,
                                    animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
                                    label = "rate_fg_$score",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(corner))
                                        .background(bg)
                                        .clickable(role = Role.RadioButton) {
                                            onRatingSelected(if (selected) null else score)
                                        }
                                        .testTag("detail_rate_$score"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "$score",
                                        style = LoopaExpressiveText.MonoMetaValue,
                                        color = fg,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ═══════════════════════════════════════════════════════════════════════
            // 4. VIBE DNA CHIPS
            // ═══════════════════════════════════════════════════════════════════════
            if (media.vibeTags.isNotEmpty()) {
                item(key = "detail_vibe_dna") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_ai_vibe_tags),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            media.vibeTags.forEachIndexed { idx, tag ->
                                val bg = when (idx % 3) {
                                    0 -> expressive.deckHeroBg
                                    1 -> expressive.deckMidBg
                                    else -> expressive.deckLowBg
                                }
                                val fg = when (idx % 3) {
                                    0 -> expressive.onDeckHero
                                    1 -> expressive.onDeckMid
                                    else -> expressive.onDeckLow
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = bg,
                                    contentColor = fg,
                                ) {
                                    Text(
                                        text = tag.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ═══════════════════════════════════════════════════════════════════════
            // 5. SEGMENTED GROUPED EPISODE CHECKLIST
            // ═══════════════════════════════════════════════════════════════════════
            if (media.seasons.isNotEmpty()) {
                val safeSeasonIdx = selectedSeasonIndex.coerceIn(0, media.seasons.lastIndex)
                val activeSeason = media.seasons[safeSeasonIdx]

                item(key = "detail_episodes_header") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_episodes_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                onClick = { onMarkSeasonWatched(activeSeason.seasonNumber) },
                                shape = CircleShape,
                                color = expressive.activePillBg,
                                contentColor = expressive.onActivePill,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("detail_mark_season_watched"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DoneAll,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.detail_mark_season),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }

                        if (media.seasons.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(media.seasons, key = { _, s -> s.seasonNumber }) { idx, s ->
                                    val selected = idx == safeSeasonIdx
                                    Surface(
                                        onClick = { selectedSeasonIndex = idx },
                                        shape = CircleShape,
                                        color = if (selected) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = if (selected) expressive.onActivePill else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 42.dp)
                                            .testTag("detail_season_${s.seasonNumber}"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.detail_season_label, s.seasonNumber),
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                itemsIndexed(activeSeason.episodes, key = { _, ep -> ep.id }) { idx, ep ->
                    val shape = segmentedItemShape(idx, activeSeason.episodes.size)
                    Surface(
                        onClick = { onToggleEpisode(ep.seasonNumber, ep.episodeNumber) },
                        shape = shape,
                        color = if (ep.watched) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("episode_row_${ep.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(if (ep.watched) 12.dp else 20.dp))
                                    .background(
                                        if (ep.watched) expressive.royalSquircleBg
                                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (ep.watched) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = expressive.onRoyalSquircle,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.detail_episode_code, ep.episodeNumber),
                                        style = LoopaExpressiveText.MonoMetaLabel,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ep.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = ep.synopsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${ep.runtimeMinutes}m",
                                style = LoopaExpressiveText.MonoMetaLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // ═══════════════════════════════════════════════════════════════════════
            // 6. PERSONAL NOTES
            // ═══════════════════════════════════════════════════════════════════════
            item(key = "detail_notes_section") {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_notes_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = notesDraft,
                            onValueChange = { notesDraft = it },
                            placeholder = { Text(stringResource(R.string.detail_notes_placeholder)) },
                            shape = RoundedCornerShape(18.dp),
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_notes_input"),
                        )
                        Button(
                            onClick = { onSaveNotes(notesDraft) },
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.End)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("detail_save_notes_button"),
                        ) {
                            Text(stringResource(R.string.detail_save_notes))
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // FLOATING ELECTRIC LAVENDER TOOLBAR WITH EMBEDDED ROYAL PLUM SPLIT BUTTON
        // (Exact top-center signature from file-2eda62a3973207958e9a2e8cae850771!)
        // ═══════════════════════════════════════════════════════════════════════
        FloatingLavenderToolbarWithSplitButton(
            currentStatus = media.watchStatus,
            onStatusSelected = onStatusSelected,
            onSyncPing = onSyncPing,
            onNotesClick = {
                scope.launch {
                    val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    listState.animateScrollToItem(lastIdx)
                }
            },
            onShareClick = onShareClick,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp, start = 16.dp, end = 16.dp),
        )
    }
}

@Composable
private fun DetailMonoCell(
    label: String,
    value: String,
    inkColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = LoopaExpressiveText.MonoMetaLabel,
            color = inkColor.copy(alpha = 0.72f),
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
