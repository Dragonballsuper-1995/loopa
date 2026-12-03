package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiSearchMatch
import com.example.model.MediaItem
import com.example.model.MediaType
import com.example.model.SearchMode
import com.example.ui.components.ExpressiveMorphingPolygonLoader
import com.example.ui.components.LoopaPosterImage
import com.example.ui.components.PillInPillToggle
import com.example.ui.components.PosterBubbleCluster
import com.example.ui.components.SlantedStickerBadge
import com.example.ui.components.mediaTypePluralLabel
import com.example.ui.components.mediaTypeSingularLabel
import com.example.ui.theme.LoopaExpressiveText
import com.example.ui.theme.LoopaThemeTokens
import com.example.ui.theme.segmentedItemShape
import com.example.viewmodel.LoopaUiState

@Composable
fun SearchScreen(
    uiState: LoopaUiState,
    onQueryChange: (String) -> Unit,
    onModeChange: (SearchMode) -> Unit,
    onFilterChange: (MediaType?) -> Unit,
    onSubmitAiPrompt: (String) -> Unit,
    onMediaClick: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val isAiMode = uiState.searchMode == SearchMode.AI_VIBE

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 104.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header + Music Night Out Playful Poster Bubble Cluster!
        item(key = "search_bubble_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.search_header_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (isAiMode) {
                            SlantedStickerBadge(
                                text = stringResource(R.string.search_vibe_sticker),
                                containerColor = expressive.stickerBg,
                                contentColor = expressive.onSticker,
                                rotationDegrees = -7f,
                            )
                        }
                    }

                    PillInPillToggle(
                        leftLabel = stringResource(R.string.search_mode_fast),
                        rightLabel = stringResource(R.string.search_mode_ai_vibe),
                        leftSelected = !isAiMode,
                        onSelectLeft = { onModeChange(SearchMode.FAST) },
                        onSelectRight = { onModeChange(SearchMode.AI_VIBE) },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        activePillColor = expressive.activePillBg,
                        activeContentColor = expressive.onActivePill,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        leftTestTag = "search_mode_fast",
                        rightTestTag = "search_mode_ai_vibe",
                    )
                }

                // Playful Orbiting Poster Bubble Cluster (Music night out inspired!)
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PosterBubbleCluster(
                            items = uiState.catalog,
                            onMediaClick = onMediaClick,
                        )
                        Text(
                            text = stringResource(R.string.search_bubble_caption),
                            style = LoopaExpressiveText.MonoMetaLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Vivid Floating Pill Search Capsule with Crisp White Inner Pill Input (Music Night Out bar!)
        item(key = "vivid_search_capsule") {
            Surface(
                shape = CircleShape,
                color = if (isAiMode) expressive.vividInputBarBg else expressive.stageBg,
                contentColor = if (isAiMode) expressive.onVividInputBar else expressive.onStage,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = { onModeChange(if (isAiMode) SearchMode.FAST else SearchMode.AI_VIBE) },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("search_bar_mode_icon"),
                    ) {
                        Icon(
                            imageVector = if (isAiMode) Icons.Default.AutoAwesome else Icons.Default.Search,
                            contentDescription = stringResource(
                                if (isAiMode) R.string.search_mode_ai_vibe else R.string.search_mode_fast,
                            ),
                        )
                    }

                    // Crisp Pure White Inner Pill Text Input
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (uiState.searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(
                                            if (isAiMode) R.string.search_placeholder_ai
                                            else R.string.search_placeholder_fast,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF6B627A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = onQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color(0xFF140A1E)),
                                    cursorBrush = SolidColor(expressive.activePillBg),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { if (isAiMode) onSubmitAiPrompt(uiState.searchQuery) },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("search_query_input"),
                                )
                            }

                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onQueryChange("") },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("search_clear_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.search_clear),
                                        tint = Color(0xFF140A1E),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (isAiMode) {
                        IconButton(
                            onClick = { onSubmitAiPrompt(uiState.searchQuery) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("search_ai_submit"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.search_action_submit),
                            )
                        }
                    }
                }
            }
        }

        // High-Contrast Media Type Pill Filter Strip
        item(key = "search_type_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val types: List<MediaType?> = listOf(null, MediaType.MOVIE, MediaType.TV, MediaType.ANIME)
                items(types, key = { it?.name ?: "ALL" }) { filter ->
                    val selected = uiState.searchFilter == filter
                    Surface(
                        onClick = { onFilterChange(filter) },
                        shape = CircleShape,
                        color = if (selected) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (selected) expressive.onActivePill else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("search_filter_${filter?.name?.lowercase() ?: "all"}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mediaTypePluralLabel(filter).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }

        // AI Vibe Suggested Mood Prompt Pills
        if (isAiMode) {
            item(key = "ai_vibe_prompts") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.search_vibe_prompts_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(uiState.suggestedVibes, key = { idx, _ -> "vibe_$idx" }) { idx, prompt ->
                            val chipBg = when (idx % 3) {
                                0 -> expressive.deckHeroBg
                                1 -> expressive.deckMidBg
                                else -> expressive.coralFabBg
                            }
                            val chipFg = when (idx % 3) {
                                0 -> expressive.onDeckHero
                                1 -> expressive.onDeckMid
                                else -> expressive.onCoralFab
                            }
                            Surface(
                                onClick = { onSubmitAiPrompt(prompt) },
                                shape = CircleShape,
                                color = chipBg,
                                contentColor = chipFg,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 46.dp)
                                    .testTag("vibe_prompt_chip_$idx"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expressive Morphing Polygon Loader State
        if (isAiMode && uiState.isAiSearching) {
            item(key = "ai_loading") {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = expressive.breathingBg,
                    contentColor = expressive.onBreathing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ExpressiveMorphingPolygonLoader(
                            size = 68.dp,
                            color = expressive.deckHeroBg,
                        )
                        Text(
                            text = stringResource(R.string.search_ai_thinking),
                            style = MaterialTheme.typography.titleMedium,
                            color = expressive.onBreathing,
                        )
                    }
                }
            }
        } else if (isAiMode) {
            val matches = uiState.aiMatches.ifEmpty {
                uiState.fastSearchResults.sortedByDescending { it.aiMatchPercent }.map {
                    AiSearchMatch(it, it.aiMatchPercent, it.aiReasoning)
                }
            }
            item(key = "ai_count") {
                Text(
                    text = stringResource(R.string.search_results_count, matches.size),
                    style = LoopaExpressiveText.MonoMetaLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(matches, key = { _, m -> "ai_${m.media.id}" }) { idx, match ->
                val shape = segmentedItemShape(idx, matches.size)
                Surface(
                    onClick = { onMediaClick(match.media.id) },
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_result_${match.media.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LoopaPosterImage(
                            artworkKey = match.media.artworkKey,
                            remoteUrl = match.media.remotePosterUrl,
                            contentDescription = stringResource(R.string.cd_open_detail, match.media.title),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.size(width = 76.dp, height = 102.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = match.media.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = expressive.deckHeroBg,
                                    contentColor = expressive.onDeckHero,
                                ) {
                                    Text(
                                        text = "${match.matchPercent}%",
                                        style = LoopaExpressiveText.MonoMetaValue,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            Text(
                                text = "${stringResource(R.string.search_ai_reasoning_prefix)} ${match.reasoning}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        } else {
            val fastResults = uiState.fastSearchResults
            if (fastResults.isEmpty()) {
                item(key = "fast_empty") {
                    EmptyExpressiveCard(
                        title = stringResource(R.string.search_empty_title),
                        subtitle = stringResource(R.string.search_empty_subtitle),
                    )
                }
            } else {
                item(key = "fast_count") {
                    Text(
                        text = stringResource(R.string.search_results_count, fastResults.size),
                        style = LoopaExpressiveText.MonoMetaLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                itemsIndexed(fastResults, key = { _, item -> "fast_${item.id}" }) { idx, item ->
                    FastEditorialResultRow(
                        item = item,
                        shape = segmentedItemShape(idx, fastResults.size),
                        onClick = { onMediaClick(item.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FastEditorialResultRow(
    item: MediaItem,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_result_${item.id}"),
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
                modifier = Modifier.size(64.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${mediaTypeSingularLabel(item.mediaType)} · ${item.releaseYear} · ${item.creator}",
                    style = LoopaExpressiveText.MonoMetaLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "★ ${item.communityScore}",
                style = LoopaExpressiveText.MonoMetaValue,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
