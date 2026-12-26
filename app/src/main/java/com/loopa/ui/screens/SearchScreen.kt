package com.loopa.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.loopa.app.R
import com.loopa.model.CustomCollection
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.SearchMode
import com.loopa.model.WatchStatus
import com.loopa.ui.components.BoundsRef
import com.loopa.ui.components.ExpressiveMorphingPolygonLoader
import com.loopa.ui.components.LocalBentoMediaMenuController
import com.loopa.ui.components.themeCascadeWave
import com.loopa.ui.components.LoopaCollectionIcon
import com.loopa.ui.components.LoopaPosterImage
import com.loopa.ui.components.PillInPillToggle
import com.loopa.ui.components.WavyLinearProgressBar
import com.loopa.ui.components.mediaTypePluralLabel
import com.loopa.ui.components.mediaTypeSingularLabel
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.expressivePressBounce
import com.loopa.ui.theme.loopaSharedBounds
import com.loopa.viewmodel.LoopaUiState
import com.loopa.viewmodel.LoopaViewModel
import kotlinx.coroutines.delay

private enum class SearchBodyState {
    PERSONALIZED,
    VIBE_LOADING,
    VIBE_EMPTY,
    VIBE_RESULTS,
    FAST_LOADING,
    FAST_ERROR,
    FAST_EMPTY,
    FAST_RESULTS,
}

@Composable
fun SearchScreen(
    uiState: LoopaUiState,
    onQueryChange: (String) -> Unit,
    onModeChange: (SearchMode) -> Unit,
    onFilterChange: (MediaType?) -> Unit,
    onPerformFastSearch: (String, MediaType?) -> Unit,
    onSubmitAiPrompt: (String) -> Unit,
    onRefreshRecs: () -> Unit,
    onLikeRec: (String) -> Unit,
    onDislikeRec: (String) -> Unit,
    onAddToLibrary: (MediaItem, String?) -> Unit,
    onMediaClick: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val isAiMode = uiState.searchMode == SearchMode.AI_VIBE
    var localQueryState by remember {
        mutableStateOf(
            TextFieldValue(
                text = uiState.searchQuery,
                selection = TextRange(uiState.searchQuery.length),
            ),
        )
    }
    val inFlightQueries = remember { mutableStateListOf<String>() }
    val localQuery = localQueryState.text
    var likedTitles by remember { mutableStateOf(setOf<String>()) }
    var pendingCollectionPickMedia by remember { mutableStateOf<MediaItem?>(null) }
    var recsTimedOut by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isLoadingRecs) {
        if (uiState.isLoadingRecs) {
            recsTimedOut = false
            delay(10_000L)
            recsTimedOut = true
        } else {
            recsTimedOut = false
        }
    }

    val handleAddClick: (MediaItem) -> Unit = { media ->
        if (LoopaViewModel.hasUserCreatedCollections(uiState.customCollections)) {
            pendingCollectionPickMedia = media
        } else {
            val autoCollectionId = LoopaViewModel.resolveAutoCollectionId(
                mediaType = media.mediaType,
                collections = uiState.customCollections,
            )
            onAddToLibrary(media, autoCollectionId)
        }
    }

    // LOOPA-086: Ignore echoes of our own in-flight keystrokes so rapid typing never jumps
    // the cursor or overwrites newer characters; apply only genuine external state changes.
    LaunchedEffect(uiState.searchQuery) {
        val echoIdx = inFlightQueries.indexOf(uiState.searchQuery)
        if (echoIdx >= 0) {
            repeat(echoIdx + 1) { inFlightQueries.removeAt(0) }
        } else if (uiState.searchQuery != localQueryState.text) {
            inFlightQueries.clear()
            localQueryState = TextFieldValue(
                text = uiState.searchQuery,
                selection = TextRange(uiState.searchQuery.length),
            )
        }
    }

    // Trigger personalized recommendations on first composition
    LaunchedEffect(Unit) {
        if (uiState.personalizedRecs.isEmpty() && !uiState.isLoadingRecs) {
            onRefreshRecs()
        }
    }

    val catalogIds = remember(uiState.catalog) {
        uiState.catalog.filter { it.watchStatus != WatchStatus.NONE }.map { it.id }.toSet()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .background(MaterialTheme.colorScheme.surface)
            .testTag("search_lazy_column"),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 84.dp,
            bottom = contentPadding.calculateBottomPadding() + 108.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // ═══════════════════════════════════════════════════════════════════════
        // 1. HEADER
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "search_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.search_header_title),
                    style = MaterialTheme.typography.displayMedium.copy(lineBreak = LineBreak.Heading),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 2. PERSISTENT M3 SEARCH CAPSULE
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "vivid_search_capsule") {
            val vibeBarColor = lerp(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                expressive.vividInputBarBg,
                0.22f,
            )
            Surface(
                shape = CircleShape,
                color = if (isAiMode) vibeBarColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Visible Fast | AI Vibe mode cue pill inside Search capsule (LOOPA-055)
                    val modeCueInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = {
                            onModeChange(if (isAiMode) SearchMode.FAST else SearchMode.AI_VIBE)
                        },
                        interactionSource = modeCueInteraction,
                        shape = CircleShape,
                        color = if (isAiMode) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = if (isAiMode) expressive.onActivePill else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("search_bar_mode_icon"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (isAiMode) Icons.Default.AutoAwesome else Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (isAiMode) R.string.search_mode_ai_vibe else R.string.search_mode_fast,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (localQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(
                                            if (isAiMode) R.string.search_placeholder_ai else R.string.search_placeholder_fast,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                            lineHeightStyle = LineHeightStyle(
                                                alignment = LineHeightStyle.Alignment.Center,
                                                trim = LineHeightStyle.Trim.Both,
                                            ),
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                val searchFieldCd = stringResource(
                                    if (isAiMode) R.string.search_placeholder_ai else R.string.search_placeholder_fast,
                                )
                                BasicTextField(
                                    value = localQueryState,
                                    onValueChange = { updated ->
                                        val textChanged = updated.text != localQueryState.text
                                        localQueryState = updated
                                        if (textChanged) {
                                            if (inFlightQueries.size >= 64) {
                                                inFlightQueries.removeAt(0)
                                            }
                                            inFlightQueries.add(updated.text)
                                            onQueryChange(updated.text)
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        lineHeightStyle = LineHeightStyle(
                                            alignment = LineHeightStyle.Alignment.Center,
                                            trim = LineHeightStyle.Trim.Both,
                                        ),
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = {
                                            if (localQuery.isNotBlank()) {
                                                if (isAiMode) {
                                                    onSubmitAiPrompt(localQuery)
                                                } else {
                                                    onPerformFastSearch(localQuery, uiState.searchFilter)
                                                }
                                            }
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { contentDescription = searchFieldCd }
                                        .testTag("search_query_input"),
                                )
                            }

                            if (localQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        inFlightQueries.clear()
                                        inFlightQueries.add("")
                                        localQueryState = TextFieldValue("")
                                        onQueryChange("")
                                    },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("search_clear_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.search_clear),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (isAiMode) {
                        IconButton(
                            onClick = { onSubmitAiPrompt(localQuery) },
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

        // ═══════════════════════════════════════════════════════════════════════
        // 3. MEDIA TYPE FILTER STRIP
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "search_type_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val types: List<MediaType?> = listOf(null, MediaType.MOVIE, MediaType.TV, MediaType.ANIME)
                items(types, key = { it?.name ?: "ALL" }) { filter ->
                    val selected = uiState.searchFilter == filter
                    Surface(
                        onClick = {
                            if (!isAiMode && localQuery.isNotBlank() && localQuery.trim() != uiState.searchQuery.trim()) {
                                onPerformFastSearch(localQuery.trim(), filter)
                            } else {
                                onFilterChange(filter)
                            }
                        },
                        shape = CircleShape,
                        color = if (selected) expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (selected) expressive.onActivePill else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics {
                                this.selected = selected
                                this.role = Role.RadioButton
                            }
                            .testTag("search_filter_${filter?.name?.lowercase() ?: "all"}"),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mediaTypePluralLabel(filter).uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both,
                                    ),
                                ),
                            )
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 4. MOOD PROMPT CHIPS (2-ROW HORIZONTAL SCROLLABLE, BLANK QUERY ONLY)
        // ═══════════════════════════════════════════════════════════════════════
        if (uiState.suggestedVibes.isNotEmpty() && localQuery.isBlank()) {
            item(key = "ai_vibe_prompts") {
                val prompts = uiState.suggestedVibes.take(5)
                val row1 = prompts.filterIndexed { idx, _ -> idx % 2 == 0 }
                val row2 = prompts.filterIndexed { idx, _ -> idx % 2 == 1 }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.search_vibe_prompts_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                val fadeWidthPx = 28.dp.toPx()
                                if (size.width > fadeWidthPx) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Black, Color.Transparent),
                                            startX = size.width - fadeWidthPx,
                                            endX = size.width,
                                        ),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                            }
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        Column(
                            modifier = Modifier.padding(end = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(row1 to 0, row2 to 1).forEach { (rowItems, offset) ->
                                if (rowItems.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rowItems.forEachIndexed { localIdx, prompt ->
                                            val chipIdx = offset + localIdx * 2
                                            Surface(
                                                onClick = {
                                                    inFlightQueries.clear()
                                                    inFlightQueries.add(prompt)
                                                    localQueryState = TextFieldValue(
                                                        text = prompt,
                                                        selection = TextRange(prompt.length),
                                                    )
                                                    onSubmitAiPrompt(prompt)
                                                },
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("vibe_prompt_chip_$chipIdx"),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                    Text(
                                                        text = prompt,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        maxLines = 1,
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
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 5. VIRTUALIZED RESULTS BODY (PERSONALIZED / FAST / VIBE)
        // ═══════════════════════════════════════════════════════════════════════
        val showEmptyState = localQuery.isBlank() &&
            (!isAiMode || (uiState.aiMatches.isEmpty() && !uiState.isAiSearching))
        val bodyState = when {
            showEmptyState -> SearchBodyState.PERSONALIZED
            isAiMode && uiState.isAiSearching -> SearchBodyState.VIBE_LOADING
            isAiMode && uiState.aiMatches.isEmpty() -> SearchBodyState.VIBE_EMPTY
            isAiMode -> SearchBodyState.VIBE_RESULTS
            uiState.isSearchingFast -> SearchBodyState.FAST_LOADING
            uiState.searchError != null && uiState.liveSearchResults.isEmpty() -> SearchBodyState.FAST_ERROR
            uiState.liveSearchResults.isEmpty() -> SearchBodyState.FAST_EMPTY
            else -> SearchBodyState.FAST_RESULTS
        }

        when (bodyState) {
            SearchBodyState.PERSONALIZED -> {
                item(key = "search_recs_header", contentType = "search_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.search_personalized_title),
                                style = MaterialTheme.typography.headlineMedium.copy(lineBreak = LineBreak.Heading),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                text = stringResource(R.string.search_personalized_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            onClick = onRefreshRecs,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("search_refresh_recs_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = stringResource(R.string.search_refresh_recs),
                                )
                            }
                        }
                    }
                }

                if (uiState.isLoadingRecs && !recsTimedOut) {
                    items(count = 2, key = { "rec_shimmer_$it" }, contentType = { "shimmer_pair" }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PosterShimmerCard(modifier = Modifier.weight(1f))
                            PosterShimmerCard(modifier = Modifier.weight(1f))
                        }
                    }
                } else if (uiState.isLoadingRecs && recsTimedOut) {
                    item(key = "recs_timeout", contentType = "search_state") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recs_timeout_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Couldn't load recommendations",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "This is taking longer than expected. Tap to retry.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Button(
                                    onClick = {
                                        recsTimedOut = false
                                        onRefreshRecs()
                                    },
                                    shape = CircleShape,
                                ) {
                                    Text("Tap to retry")
                                }
                            }
                        }
                    }
                } else {
                    val liveRecs = uiState.personalizedRecs.filter {
                        uiState.searchFilter == null || it.mediaType == uiState.searchFilter
                    }
                    val filteredRecs = if (liveRecs.isNotEmpty()) {
                        liveRecs
                    } else {
                        uiState.catalog.filter {
                            uiState.searchFilter == null || it.mediaType == uiState.searchFilter
                        }.take(6)
                    }
                    if (filteredRecs.isEmpty()) {
                        item(key = "recs_empty", contentType = "search_state") {
                            EmptyExpressiveCard(
                                title = stringResource(R.string.search_personalized_title),
                                subtitle = stringResource(R.string.search_recs_empty),
                            )
                        }
                    } else {
                        val recPairs = filteredRecs.distinctBy { it.id }.chunked(2)
                        itemsIndexed(
                            items = recPairs,
                            key = { _, pair -> "rec_pair_" + pair.joinToString("_") { it.id } },
                            contentType = { _, _ -> "rec_poster_pair" },
                        ) { _, pair ->
                            Row(
                                modifier = Modifier
                                    .animateItem()
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { rec ->
                                    val isLiked = likedTitles.contains(rec.title)
                                    val inLibrary = rec.id in catalogIds
                                    PersonalizedRecPosterCard(
                                        item = rec,
                                        duotonePosters = uiState.duotonePosters,
                                        isLiked = isLiked,
                                        inLibrary = inLibrary,
                                        onClick = { onMediaClick(rec.id) },
                                        onLike = {
                                            likedTitles = likedTitles + rec.title
                                            onLikeRec(rec.title)
                                        },
                                        onDislike = { onDislikeRec(rec.title) },
                                        onAddToLibrary = { handleAddClick(rec) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            SearchBodyState.VIBE_LOADING,
            SearchBodyState.FAST_LOADING -> {
                item(key = "search_loading_header", contentType = "search_header") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveMorphingPolygonLoader(
                                size = 28.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(
                                    if (bodyState == SearchBodyState.VIBE_LOADING) {
                                        R.string.search_ai_thinking
                                    } else {
                                        R.string.search_loading_fast
                                    },
                                ),
                                style = LoopaExpressiveText.MonoMetaLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        WavyLinearProgressBar(
                            progress = 1f,
                            activeColor = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            height = 14.dp,
                            amplitudeDp = 3.0.dp,
                            wavelengthDp = 20.dp,
                            speedMs = 1250,
                            showThumb = false,
                        )
                    }
                }
                items(count = 2, key = { "search_shimmer_$it" }, contentType = { "shimmer_pair" }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PosterShimmerCard(modifier = Modifier.weight(1f))
                        PosterShimmerCard(modifier = Modifier.weight(1f))
                    }
                }
            }

            SearchBodyState.FAST_ERROR -> {
                item(key = "search_fast_error", contentType = "search_state") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_error_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.search_error_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = uiState.searchError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(
                                onClick = { onPerformFastSearch(localQuery, uiState.searchFilter) },
                                shape = CircleShape,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(stringResource(R.string.search_retry))
                            }
                        }
                    }
                }
            }

            SearchBodyState.FAST_EMPTY -> {
                item(key = "search_fast_empty", contentType = "search_state") {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_fast_empty_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.search_empty_title),
                                style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.search_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { onSubmitAiPrompt(localQuery) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("search_try_vibe_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.search_try_vibe_ai))
                            }
                        }
                    }
                }
            }

            SearchBodyState.VIBE_EMPTY -> {
                item(key = "search_vibe_empty", contentType = "search_state") {
                    EmptyExpressiveCard(
                        title = stringResource(R.string.search_empty_title),
                        subtitle = stringResource(R.string.search_empty_subtitle),
                    )
                }
            }

            SearchBodyState.FAST_RESULTS,
            SearchBodyState.VIBE_RESULTS -> {
                val isVibe = bodyState == SearchBodyState.VIBE_RESULTS
                val itemsList = (if (isVibe) {
                    uiState.aiMatches.map { it.media }
                } else {
                    uiState.liveSearchResults
                }).distinctBy { it.id }
                item(key = "search_results_count", contentType = "search_header") {
                    Text(
                        text = stringResource(
                            R.string.search_matches_count_format,
                            itemsList.size,
                            stringResource(if (isVibe) R.string.search_mode_tag_vibe else R.string.search_mode_tag_exact),
                        ),
                        style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val resultPairs = itemsList.chunked(2)
                itemsIndexed(
                    items = resultPairs,
                    key = { _, pair -> (if (isVibe) "vibe_pair_" else "fast_pair_") + pair.joinToString("_") { it.id } },
                    contentType = { _, _ -> "search_poster_pair" },
                ) { _, pair ->
                    Row(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { item ->
                            val inLibrary = item.id in catalogIds
                            FastSearchPosterCard(
                                item = item,
                                duotonePosters = uiState.duotonePosters,
                                inLibrary = inLibrary,
                                onClick = { onMediaClick(item.id) },
                                onAddToLibrary = { handleAddClick(item) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    pendingCollectionPickMedia?.let { targetMedia ->
        CollectionPickerDialog(
            mediaTitle = targetMedia.title,
            collections = uiState.customCollections,
            onSelectCollection = { collectionId ->
                onAddToLibrary(targetMedia, collectionId)
                pendingCollectionPickMedia = null
            },
            onLibraryOnly = {
                onAddToLibrary(targetMedia, null)
                pendingCollectionPickMedia = null
            },
            onDismiss = { pendingCollectionPickMedia = null },
        )
    }
}

@Composable
private fun CollectionPickerDialog(
    mediaTitle: String,
    collections: List<CustomCollection>,
    onSelectCollection: (String) -> Unit,
    onLibraryOnly: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.search_pick_collection_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.search_pick_collection_subtitle, mediaTitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    collections.forEach { collection ->
                        Surface(
                            onClick = { onSelectCollection(collection.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("collection_picker_option_${collection.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LoopaCollectionIcon(
                                    iconKey = collection.emoji,
                                    tint = MaterialTheme.colorScheme.primary,
                                    size = 20.dp,
                                )
                                Text(
                                    text = collection.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.titles_count,
                                        collection.mediaIds.size,
                                        collection.mediaIds.size,
                                    ),
                                    style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = onLibraryOnly,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("collection_picker_library_only"),
            ) {
                Text(stringResource(R.string.search_pick_collection_library_only))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("collection_picker_cancel"),
            ) {
                Text(stringResource(R.string.new_collection_cancel))
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PersonalizedRecPosterCard(
    item: MediaItem,
    duotonePosters: Boolean,
    isLiked: Boolean,
    inLibrary: Boolean,
    onClick: () -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onAddToLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val bentoMenu = LocalBentoMediaMenuController.current
    val haptic = LocalHapticFeedback.current
    val quickActionsLabel = stringResource(R.string.cd_quick_actions)
    val cardInteraction = remember { MutableInteractionSource() }
    val cardBoundsRef = remember { BoundsRef(Rect.Zero) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .loopaSharedBounds("media_${item.id}")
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
            .testTag("rec_card_${item.id}"),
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
                    shape = MaterialTheme.shapes.small,
                    duotoneTint = if (duotonePosters) expressive.duotoneTint else null,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = CircleShape,
                    color = expressive.activePillBg,
                    contentColor = expressive.onActivePill,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = mediaTypeSingularLabel(item.mediaType).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (item.communityScore.isFinite() && item.communityScore > 0.0) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xC70B0A10),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    ) {
                        Text(
                            text = "★ ${String.format(java.util.Locale.getDefault(), "%.1f", item.communityScore)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // Like / Dislike + Add row with >= 48dp touch targets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onLike,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("rec_like_${item.id}"),
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = stringResource(R.string.search_like_rec, item.title),
                        tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                IconButton(
                    onClick = onDislike,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("rec_dislike_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ThumbDown,
                        contentDescription = stringResource(R.string.search_dislike_rec, item.title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                AnimatedContent(
                    targetState = inLibrary,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.56f, stiffness = 460f)))
                            .togetherWith(fadeOut(tween(120)))
                    },
                    label = "rec_add_saved_morph_${item.id}",
                ) { saved ->
                    if (!saved) {
                        Surface(
                            onClick = onAddToLibrary,
                            shape = CircleShape,
                            color = expressive.activePillBg,
                            contentColor = expressive.onActivePill,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("rec_add_${item.id}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = stringResource(R.string.search_add_to_library),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = stringResource(R.string.search_in_library),
                                    modifier = Modifier.size(18.dp),
                                )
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
private fun FastSearchPosterCard(
    item: MediaItem,
    duotonePosters: Boolean,
    inLibrary: Boolean,
    onClick: () -> Unit,
    onAddToLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val bentoMenu = LocalBentoMediaMenuController.current
    val haptic = LocalHapticFeedback.current
    val quickActionsLabel = stringResource(R.string.cd_quick_actions)
    val cardInteraction = remember { MutableInteractionSource() }
    val cardBoundsRef = remember { BoundsRef(Rect.Zero) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .loopaSharedBounds("media_${item.id}")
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
            .testTag("search_result_${item.id}"),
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
                    shape = MaterialTheme.shapes.small,
                    duotoneTint = if (duotonePosters) expressive.duotoneTint else null,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = CircleShape,
                    color = expressive.activePillBg,
                    contentColor = expressive.onActivePill,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                ) {
                    Text(
                        text = mediaTypeSingularLabel(item.mediaType).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (item.communityScore.isFinite() && item.communityScore > 0.0) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xC70B0A10),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    ) {
                        Text(
                            text = "★ ${String.format(java.util.Locale.getDefault(), "%.1f", item.communityScore)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = "${item.releaseYear}",
                style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!inLibrary) {
                Surface(
                    onClick = onAddToLibrary,
                    shape = CircleShape,
                    color = expressive.activePillBg,
                    contentColor = expressive.onActivePill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("search_add_${item.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.search_add_to_library),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.search_in_library),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterShimmerCard(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "poster_shimmer")
    val alpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer_alpha",
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(16.dp))
                    .graphicsLayer { this.alpha = alpha }
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(16.dp)
                    .clip(CircleShape)
                    .graphicsLayer { this.alpha = alpha }
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(12.dp)
                    .clip(CircleShape)
                    .graphicsLayer { this.alpha = alpha }
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}
