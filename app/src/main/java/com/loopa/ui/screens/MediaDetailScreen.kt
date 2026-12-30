package com.loopa.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.core.view.WindowCompat
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.loopa.app.R
import com.loopa.model.CastMember
import com.loopa.model.CustomCollection
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchProvider
import com.loopa.model.WatchProvidersResponse
import com.loopa.model.WatchStatus
import com.loopa.util.WatchProviderHelper
import com.loopa.ui.components.EditorialItalicWordmark
import com.loopa.ui.components.LoopaCollectionIcon
import com.loopa.ui.components.PillInPillToggle
import com.loopa.ui.components.WavyLinearProgressBar
import com.loopa.ui.components.mediaTypeSingularLabel
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.expressivePressBounce
import com.loopa.ui.theme.loopaSharedBounds
import com.loopa.ui.theme.segmentedItemShape
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MediaDetailScreen(
    media: MediaItem,
    customCollections: List<CustomCollection>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onStatusSelected: (WatchStatus) -> Unit,
    onToggleEpisode: (seasonNumber: Int, episodeNumber: Int) -> Unit,
    onMarkSeasonWatched: (seasonNumber: Int) -> Unit,
    onRatingSelected: (Int?) -> Unit,
    onToggleMediaInCollection: (collectionId: String, mediaId: String) -> Unit,
    onUpdateWatchedDate: (mediaId: String, watchedDateMillis: Long?) -> Unit,
    onSaveNotes: (String) -> Unit,
    onSyncPing: () -> Unit,
    modifier: Modifier = Modifier,
    isInLibrary: Boolean = true,
    onRemoveFromLibrary: () -> Unit = {},
    onCreateAndAddCollection: (name: String) -> Unit = {},
    topHeaderOffset: Dp = 0.dp,
    watchProvidersResponse: WatchProvidersResponse? = null,
    isWatchProvidersLoading: Boolean = false,
    isWatchProvidersFallback: Boolean = false,
    onLaunchWatchProvider: (WatchProvider) -> Unit = {},
) {
    val expressive = LoopaThemeTokens.expressive

    val rawProviderNames = remember { setOf("tmdb", "anilist", "jikan", "kitsu", "mal") }
    val safeTitle = media.title.ifBlank { "Untitled" }
    val safeCreator = media.creator.trim().takeIf {
        it.isNotEmpty() && it.lowercase() !in rawProviderNames
    } ?: "Unknown"
    val safeSynopsis = media.synopsis.ifBlank { "No synopsis available." }
    val safeSeasons = media.seasons
    val isWatched = media.watchStatus == WatchStatus.COMPLETED
    val includedCollectionsCount = remember(customCollections, media.id) {
        customCollections.count { media.id in it.mediaIds }
    }

    var selectedSeasonIndex by remember(media.id) { mutableIntStateOf(0) }
    var showAllEpisodes by remember(media.id, selectedSeasonIndex) { mutableStateOf(false) }
    var notesDraft by remember(media.id, media.personalNotes) { mutableStateOf(media.personalNotes) }
    var notesSavedFlash by remember(media.id) { mutableStateOf(false) }
    LaunchedEffect(notesSavedFlash) {
        if (notesSavedFlash) {
            delay(1500L)
            notesSavedFlash = false
        }
    }
    var sliderDraft by remember(media.id, media.userRating) {
        mutableFloatStateOf((media.userRating ?: 5).toFloat())
    }
    var lastHapticRating by remember(media.id) {
        mutableIntStateOf(media.userRating ?: 5)
    }
    val haptic = LocalHapticFeedback.current
    var showDatePicker by remember { mutableStateOf(false) }
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }
    var showCollectionPickerDialog by remember { mutableStateOf(false) }
    var showNewCollectionInline by remember { mutableStateOf(false) }
    var newCollectionDraft by remember { mutableStateOf("") }
    var backdropError by remember(media.remoteBackdropUrl) { mutableStateOf(false) }
    val hasBackdrop = !media.remoteBackdropUrl.isNullOrBlank() && !backdropError
    val surfaceColor = MaterialTheme.colorScheme.surface
    val isDarkTheme = LoopaThemeTokens.isDark
    val lazyListState = rememberLazyListState()
    val statusBarThresholdPx = with(LocalDensity.current) { 140.dp.roundToPx() }
    val isHeroUnderStatusBar by remember(statusBarThresholdPx) {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 &&
                lazyListState.firstVisibleItemScrollOffset < statusBarThresholdPx
        }
    }
    val useLightStatusBarIcons = when {
        isDarkTheme -> false
        !isHeroUnderStatusBar -> true
        hasBackdrop -> false
        else -> lerp(surfaceColor, expressive.stageBg, 0.78f).luminance() > 0.4f
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, isDarkTheme, useLightStatusBarIcons) {
            val window = view.context.findActivity()?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = useLightStatusBarIcons
            controller.isAppearanceLightNavigationBars = !isDarkTheme
        }
        DisposableEffect(view, isDarkTheme) {
            val window = view.context.findActivity()?.window
            onDispose {
                val controller = window?.let { WindowCompat.getInsetsController(it, view) }
                if (controller != null) {
                    controller.isAppearanceLightStatusBars = !isDarkTheme
                    controller.isAppearanceLightNavigationBars = !isDarkTheme
                }
            }
        }
    }

    val statusBarScrimAlpha by animateFloatAsState(
        targetValue = if (isHeroUnderStatusBar) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "detail_status_bar_scrim_alpha",
    )
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val statusBarScrimHeight = statusBarTop + 36.dp
    val statusBarScrimStop = if (statusBarScrimHeight > 0.dp) {
        (statusBarTop / statusBarScrimHeight).coerceIn(0f, 0.85f)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .loopaSharedBounds("media_${media.id}")
            .fillMaxSize()
            .background(surfaceColor),
    ) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .navigationBarsPadding()
                .testTag("detail_lazy_column"),
            contentPadding = PaddingValues(bottom = 40.dp),
        ) {
        // ═══════════════════════════════════════════════════════════════════════
        // 1. SEAMLESS BACKDROP HERO (No Poster, Fades Cleanly Into Surface)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "detail_media_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 290.dp),
            ) {
                if (hasBackdrop) {
                    AsyncImage(
                        model = media.remoteBackdropUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onError = { backdropError = true },
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to expressive.stageBg.copy(alpha = 0.38f),
                                    0.36f to expressive.stageBg.copy(alpha = 0.62f),
                                    0.68f to surfaceColor.copy(alpha = 0.94f),
                                    0.86f to surfaceColor.copy(alpha = 0.98f),
                                    1.0f to surfaceColor,
                                ),
                            ),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to expressive.stageBg.copy(alpha = 0.78f),
                                    0.52f to surfaceColor.copy(alpha = 0.94f),
                                    1.0f to surfaceColor,
                                ),
                            ),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            top = 14.dp + topHeaderOffset,
                            bottom = 14.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Top Nav + Sync Action (no Share or Duotone toggle)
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
                                val backInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = onBack,
                                    interactionSource = backInteraction,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .expressivePressBounce(backInteraction, pressedScale = 0.90f)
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
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                onClick = onSyncPing,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("detail_toolbar_sync"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = stringResource(R.string.detail_toolbar_sync),
                                    )
                                }
                            }
                            if (isInLibrary) {
                                Surface(
                                    onClick = { showRemoveConfirmDialog = true },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("detail_remove_button"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = stringResource(R.string.detail_remove_from_library),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(if (hasBackdrop) 42.dp else 18.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        EditorialItalicWordmark(
                            text = safeTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = if (safeTitle.length > 18) 30.sp else 36.sp,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { heading() },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DetailMonoCell(
                                label = stringResource(
                                    if (media.mediaType == MediaType.ANIME) R.string.detail_meta_studio
                                    else R.string.discover_meta_creator,
                                ),
                                value = safeCreator,
                                inkColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            DetailMonoCell(
                                label = stringResource(R.string.discover_meta_release),
                                value = if (media.runtimeMinutes > 0) {
                                    "${media.releaseYear} · ${media.runtimeMinutes}m"
                                } else {
                                    "${media.releaseYear}"
                                },
                                inkColor = MaterialTheme.colorScheme.onSurface,
                            )
                            DetailMonoCell(
                                label = stringResource(R.string.detail_meta_rating),
                                value = if (media.communityScore.isFinite() && media.communityScore > 0.0) {
                                    "★ ${String.format(Locale.getDefault(), "%.1f", media.communityScore)}"
                                } else {
                                    "★ —"
                                },
                                inkColor = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        val addListInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { showCollectionPickerDialog = true },
                            interactionSource = addListInteraction,
                            shape = CircleShape,
                            color = expressive.activePillBg,
                            contentColor = expressive.onActivePill,
                            modifier = Modifier
                                .expressivePressBounce(addListInteraction, pressedScale = 0.94f)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("detail_add_collection_btn"),
                        ) {
                            AnimatedContent(
                                targetState = includedCollectionsCount,
                                transitionSpec = {
                                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.90f, animationSpec = LoopaMotion.spatialQuick()))
                                        .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.92f))
                                },
                                label = "detail_add_collection_morph",
                            ) { count ->
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (count == 0) Icons.Default.Add else Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = if (count > 0) {
                                            stringResource(
                                                R.string.detail_add_to_list_count,
                                                count,
                                                stringResource(
                                                    if (count == 1) R.string.detail_list_singular
                                                    else R.string.detail_list_plural,
                                                ),
                                            )
                                        } else {
                                            stringResource(R.string.bento_add_to_list)
                                        },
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

        // ═══════════════════════════════════════════════════════════════════════
        // 2. SINGLE WATCHED (YES / NO) TOGGLE
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "detail_watched_toggle") {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_watched_heading),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = stringResource(
                                if (isWatched) R.string.detail_watched_status_yes
                                else R.string.detail_watched_status_no,
                            ),
                            style = LoopaExpressiveText.MonoMetaLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    PillInPillToggle(
                        leftLabel = stringResource(R.string.detail_watched_yes),
                        rightLabel = stringResource(R.string.detail_watched_no),
                        leftSelected = isWatched,
                        onSelectLeft = {
                            if (!isWatched) onStatusSelected(WatchStatus.COMPLETED)
                        },
                        onSelectRight = {
                            if (isWatched) onStatusSelected(WatchStatus.NONE)
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        activePillColor = expressive.activePillBg,
                        activeContentColor = expressive.onActivePill,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        leftTestTag = "detail_watched_yes",
                        rightTestTag = "detail_watched_no",
                    )
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 2B. WHERE TO WATCH (Streaming Providers + Regional Search Fallback)
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "detail_where_to_watch") {
            val resolvedRegion = watchProvidersResponse?.region?.takeIf { it.isNotBlank() }
                ?: WatchProviderHelper.detectRegion()
            val showFallbackLabel = isWatchProvidersFallback || watchProvidersResponse == null
            val displayEntries = remember(watchProvidersResponse, safeTitle, resolvedRegion, showFallbackLabel) {
                buildWhereToWatchEntries(
                    response = watchProvidersResponse,
                    title = safeTitle,
                    region = resolvedRegion,
                    isFallback = showFallbackLabel,
                )
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp)
                    .testTag("detail_where_to_watch_section"),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.detail_where_to_watch_title),
                            style = LoopaExpressiveText.MonoMetaLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { heading() },
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_where_to_watch_region, resolvedRegion),
                                style = LoopaExpressiveText.MonoMetaLabel,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    if (isWatchProvidersLoading && watchProvidersResponse == null) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = stringResource(R.string.detail_where_to_watch_loading),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        if (showFallbackLabel) {
                            Text(
                                text = stringResource(R.string.detail_where_to_watch_fallback_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                        }

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            displayEntries.forEach { entry ->
                                val chipLabel = if (showFallbackLabel) {
                                    stringResource(R.string.detail_where_to_watch_search_on, entry.provider.name)
                                } else {
                                    entry.provider.name
                                }
                                val tierLabel = when {
                                    showFallbackLabel -> null
                                    entry.tier == "flatrate" -> stringResource(R.string.detail_where_to_watch_type_stream)
                                    entry.tier == "free" -> stringResource(R.string.detail_where_to_watch_type_free)
                                    entry.tier == "rent" -> stringResource(R.string.detail_where_to_watch_type_rent)
                                    entry.tier == "buy" -> stringResource(R.string.detail_where_to_watch_type_buy)
                                    else -> null
                                }
                                val chipInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { onLaunchWatchProvider(entry.provider) },
                                    interactionSource = chipInteraction,
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (entry.tier == "flatrate" && !showFallbackLabel) {
                                        expressive.activePillBg
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    contentColor = if (entry.tier == "flatrate" && !showFallbackLabel) {
                                        expressive.onActivePill
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier
                                        .expressivePressBounce(chipInteraction, pressedScale = 0.94f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("watch_provider_${entry.provider.name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        var logoError by remember(entry.provider.logoUrl) { mutableStateOf(false) }
                                        if (!entry.provider.logoUrl.isNullOrBlank() && !logoError) {
                                            AsyncImage(
                                                model = entry.provider.logoUrl,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                onError = { logoError = true },
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(RoundedCornerShape(6.dp)),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = chipLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (tierLabel != null) {
                                                Text(
                                                    text = tierLabel.uppercase(Locale.ROOT),
                                                    style = LoopaExpressiveText.MonoMetaLabel.copy(fontSize = 10.sp),
                                                    color = if (entry.tier == "flatrate" && !showFallbackLabel) {
                                                        expressive.onActivePill.copy(alpha = 0.78f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!showFallbackLabel) {
                            Text(
                                text = stringResource(R.string.detail_where_to_watch_attribution),
                                style = LoopaExpressiveText.MonoMetaLabel.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                modifier = Modifier.padding(horizontal = 18.dp),
                            )
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 3. 1–10 RATING SLIDER
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "detail_star_rating") {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    var isDraggingSlider by remember(media.id) { mutableStateOf(false) }
                    val displayedRating = if (isDraggingSlider) {
                        sliderDraft.roundToInt().coerceIn(1, 10)
                    } else {
                        media.userRating
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.detail_your_rating),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AnimatedContent(
                                targetState = displayedRating,
                                transitionSpec = {
                                    (fadeIn(tween(120)) + scaleIn(initialScale = 0.86f, animationSpec = LoopaMotion.spatialQuick()))
                                        .togetherWith(fadeOut(tween(90)) + scaleOut(targetScale = 0.92f))
                                },
                                label = "detail_rating_value_pop",
                            ) { ratingVal ->
                                Text(
                                    text = ratingVal?.let { "★ $it / 10" } ?: stringResource(R.string.detail_unrated),
                                    style = LoopaExpressiveText.MonoMetaValue,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (media.userRating != null) {
                                Surface(
                                    onClick = {
                                        isDraggingSlider = false
                                        sliderDraft = 5f
                                        onRatingSelected(null)
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("detail_rating_clear"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.detail_diary_clear_date),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val ratingCd = stringResource(R.string.detail_your_rating)
                    val ratingState = displayedRating?.let {
                        stringResource(R.string.cd_rating_state, it)
                    } ?: stringResource(R.string.cd_rating_unrated)
                    val commitRating: (Int) -> Unit = { rating ->
                        isDraggingSlider = false
                        val snapped = rating.coerceIn(1, 10)
                        sliderDraft = snapped.toFloat()
                        if (media.userRating != snapped) {
                            onRatingSelected(snapped)
                        }
                    }
                    val isRated = media.userRating != null || isDraggingSlider
                    Slider(
                        value = sliderDraft,
                        onValueChange = { raw ->
                            isDraggingSlider = true
                            val snapped = raw.roundToInt().coerceIn(1, 10)
                            if (snapped != lastHapticRating) {
                                lastHapticRating = snapped
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            sliderDraft = snapped.toFloat()
                        },
                        onValueChangeFinished = {
                            commitRating(sliderDraft.roundToInt())
                        },
                        valueRange = 1f..10f,
                        steps = 8,
                        colors = SliderDefaults.colors(
                            thumbColor = if (isRated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            activeTrackColor = if (isRated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                contentDescription = ratingCd
                                stateDescription = ratingState
                                setProgress { targetValue ->
                                    if (!targetValue.isFinite()) return@setProgress false
                                    val snapped = targetValue.roundToInt().coerceIn(1, 10)
                                    val changed = media.userRating != snapped || sliderDraft.roundToInt() != snapped
                                    if (changed) {
                                        commitRating(snapped)
                                    }
                                    changed
                                }
                            }
                            .testTag("detail_rating_slider"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "1",
                            style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(4f),
                        )
                        Text(
                            text = "5",
                            style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "10",
                            style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(5f),
                        )
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 4. SYNOPSIS & GENRES
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "detail_synopsis_genres") {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = expressive.orchidSheetBg,
                contentColor = expressive.onOrchidSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail_synopsis).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = expressive.onOrchidSheet.copy(alpha = 0.65f),
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = safeSynopsis,
                        style = LoopaExpressiveText.EditorialSynopsis,
                        color = expressive.onOrchidSheet,
                    )
                    val tags = (media.genres + media.vibeTags)
                        .flatMap { raw -> raw.split(",") }
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && it.lowercase(Locale.ROOT) !in rawProviderNames }
                        .distinctBy { it.lowercase(Locale.ROOT) }
                        .take(6)
                    if (tags.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(
                                items = tags,
                                key = { _, tag -> "tag_$tag" },
                                contentType = { _, _ -> "detail_tag" },
                            ) { idx, tag ->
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
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 5. SEASON TABS + EPISODE CHECKLIST (TV / ANIME, guarded for empty seasons)
        // ═══════════════════════════════════════════════════════════════════════
        if (media.mediaType != MediaType.MOVIE) {
            if (safeSeasons.isEmpty()) {
                item(key = "detail_episodes_empty") {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.detail_episodes_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.detail_episodes_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                val safeSeasonIdx = selectedSeasonIndex.coerceIn(0, safeSeasons.lastIndex)
                val activeSeason = safeSeasons[safeSeasonIdx]

                item(key = "detail_episodes_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.detail_episodes_title),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() },
                                )
                                AnimatedContent(
                                    targetState = media.watchedEpisodes,
                                    transitionSpec = {
                                        (slideInVertically(tween(180, easing = LoopaMotion.WebsiteSnappyEasing)) { it / 2 } + fadeIn(tween(160)))
                                            .togetherWith(slideOutVertically(tween(140, easing = LoopaMotion.WebsiteCollapseEasing)) { -it / 2 } + fadeOut(tween(120)))
                                    },
                                    label = "detail_ep_progress_roll",
                                ) { watchedEp ->
                                    Text(
                                        text = stringResource(
                                            R.string.detail_progress_summary,
                                            watchedEp,
                                            media.totalEpisodes,
                                        ),
                                        style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (activeSeason.episodes.isNotEmpty()) {
                                val markSeasonInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { onMarkSeasonWatched(activeSeason.seasonNumber) },
                                    interactionSource = markSeasonInteraction,
                                    shape = CircleShape,
                                    color = expressive.activePillBg,
                                    contentColor = expressive.onActivePill,
                                    modifier = Modifier
                                        .expressivePressBounce(markSeasonInteraction, pressedScale = 0.93f)
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("detail_mark_season_watched"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DoneAll,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.detail_mark_season),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }

                        WavyLinearProgressBar(
                            progress = media.progressFraction,
                            activeColor = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            height = 16.dp,
                            amplitudeDp = 3.2.dp,
                            wavelengthDp = 22.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )

                        ScrollableTabRow(
                            selectedTabIndex = safeSeasonIdx,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            edgePadding = 20.dp,
                        ) {
                            safeSeasons.forEachIndexed { idx, season ->
                                Tab(
                                    selected = idx == safeSeasonIdx,
                                    onClick = { selectedSeasonIndex = idx },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("detail_season_${season.seasonNumber}"),
                                    text = {
                                        Text(
                                            text = "${stringResource(R.string.detail_season_label, season.seasonNumber)} (${season.watchedCount}/${season.episodes.size})",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }

                if (activeSeason.episodes.isEmpty()) {
                    item(key = "detail_season_episodes_empty_${activeSeason.seasonNumber}") {
                        Box(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                            EmptyExpressiveCard(
                                title = stringResource(R.string.detail_season_label, activeSeason.seasonNumber),
                                subtitle = stringResource(R.string.detail_episodes_empty),
                            )
                        }
                    }
                } else {
                    val totalSeasonEps = activeSeason.episodes.size
                    val visibleEpisodes = if (showAllEpisodes || totalSeasonEps <= 5) {
                        activeSeason.episodes
                    } else {
                        activeSeason.episodes.take(5)
                    }
                    itemsIndexed(
                        items = visibleEpisodes,
                        key = { _, ep -> "ep_s${activeSeason.seasonNumber}_e${ep.episodeNumber}_${ep.id}" },
                        contentType = { _, _ -> "episode_row" },
                    ) { idx, ep ->
                        val shape = segmentedItemShape(idx, visibleEpisodes.size)
                        val epTitle = ep.title.ifBlank { "Episode ${ep.episodeNumber}" }
                        val topSpacing = if (idx == 0) 20.dp else 4.dp
                        Surface(
                            shape = shape,
                            color = if (ep.watched) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = topSpacing)
                                .defaultMinSize(minHeight = 56.dp)
                                .clip(shape)
                                .toggleable(
                                    value = ep.watched,
                                    role = Role.Checkbox,
                                    onValueChange = { onToggleEpisode(ep.seasonNumber, ep.episodeNumber) },
                                )
                                .testTag("episode_row_${ep.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Checkbox(
                                    checked = ep.watched,
                                    onCheckedChange = null,
                                    modifier = Modifier.size(48.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.detail_episode_code, ep.episodeNumber)} · $epTitle",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (ep.synopsis.isNotBlank()) {
                                        Text(
                                            text = ep.synopsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (ep.runtimeMinutes > 0) {
                                    Text(
                                        text = "${ep.runtimeMinutes}m",
                                        style = LoopaExpressiveText.MonoMetaLabel.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    if (totalSeasonEps > 5) {
                        item(key = "detail_episodes_expand_toggle_${activeSeason.seasonNumber}") {
                            Surface(
                                onClick = { showAllEpisodes = !showAllEpisodes },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 20.dp, top = 20.dp)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("detail_episodes_expand_toggle"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (showAllEpisodes) {
                                            stringResource(R.string.detail_show_less)
                                        } else {
                                            stringResource(R.string.detail_show_all_episodes, totalSeasonEps)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = if (showAllEpisodes) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 6. DIARY WATCHED DATE & PERSONAL NOTES
        // ═══════════════════════════════════════════════════════════════════════
        item(key = "detail_diary_and_notes") {
            val formattedDate = remember(media.watchedDateMillis) {
                media.watchedDateMillis?.let { millis ->
                    runCatching { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis)) }.getOrNull()
                }
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail_diary_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (formattedDate != null) {
                                    stringResource(R.string.detail_diary_logged_on, formattedDate)
                                } else {
                                    stringResource(R.string.detail_diary_not_logged)
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (media.watchedDateMillis != null) {
                                TextButton(
                                    onClick = { onUpdateWatchedDate(media.id, null) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(stringResource(R.string.detail_diary_clear_date))
                                }
                            }
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                shape = CircleShape,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("detail_pick_date_button"),
                            ) {
                                Text(stringResource(R.string.detail_diary_pick_date))
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.detail_notes_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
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
                        onClick = {
                            onSaveNotes(notesDraft)
                            notesSavedFlash = true
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.End)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("detail_save_notes_button"),
                    ) {
                        AnimatedContent(
                            targetState = notesSavedFlash,
                            transitionSpec = {
                                (fadeIn(tween(160)) + scaleIn(initialScale = 0.88f, animationSpec = LoopaMotion.spatialQuick()))
                                    .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.90f))
                            },
                            label = "detail_save_notes_morph",
                        ) { saved ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (saved) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(stringResource(R.string.detail_saved_short))
                                } else {
                                    Text(stringResource(R.string.detail_save_notes))
                                }
                            }
                        }
                    }
                }
            }
        }

        // ═══════════════════════════════════════════════════════════════════════
        // 7. CAST HORIZONTAL STRIP AT BOTTOM
        // ═══════════════════════════════════════════════════════════════════════
        if (media.cast.isNotEmpty()) {
            item(key = "detail_cast_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp)
                        .testTag("detail_cast_section"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.detail_cast_heading),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .semantics { heading() },
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val uniqueCast = media.cast.distinctBy { "${it.name}|${it.character}" }
                        itemsIndexed(
                            items = uniqueCast,
                            key = { _, c -> "cast_${c.name}_${c.character}" },
                            contentType = { _, _ -> "detail_cast" },
                        ) { _, member ->
                            DetailCastCard(member = member)
                        }
                    }
                }
            }
        }
        }

        // Top status-bar fade scrim once scrolled off the hero so content never collides with clock/icons
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusBarScrimHeight)
                .graphicsLayer { alpha = statusBarScrimAlpha }
                .background(
                    Brush.verticalGradient(
                        0.0f to surfaceColor,
                        statusBarScrimStop to surfaceColor.copy(alpha = 0.96f),
                        ((statusBarScrimStop + 1f) * 0.5f) to surfaceColor.copy(alpha = 0.58f),
                        1.0f to Color.Transparent,
                    ),
                ),
        )
    }

    if (showCollectionPickerDialog) {
        AlertDialog(
            onDismissRequest = { showCollectionPickerDialog = false },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = stringResource(R.string.detail_collections_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = { showNewCollectionInline = !showNewCollectionInline },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("detail_new_collection_toggle"),
                    ) {
                        Text(
                            if (showNewCollectionInline) stringResource(R.string.detail_hide_new)
                            else stringResource(R.string.discover_new_collection),
                        )
                    }

                    AnimatedVisibility(
                        visible = showNewCollectionInline,
                        enter = fadeIn(tween(180)) + expandVertically(LoopaMotion.spatialQuick()),
                        exit = fadeOut(tween(120)) + shrinkVertically(tween(140)),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (newCollectionDraft.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.detail_collection_name_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    val newColFieldCd = stringResource(R.string.new_collection_name_hint)
                                    BasicTextField(
                                        value = newCollectionDraft,
                                        onValueChange = { newCollectionDraft = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .semantics { contentDescription = newColFieldCd }
                                            .testTag("detail_new_collection_input"),
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    val clean = newCollectionDraft.trim()
                                    if (clean.isNotEmpty()) {
                                        onCreateAndAddCollection(clean)
                                        newCollectionDraft = ""
                                        showNewCollectionInline = false
                                    }
                                },
                                enabled = newCollectionDraft.isNotBlank(),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("detail_new_collection_confirm"),
                            ) {
                                Text(stringResource(R.string.detail_create_and_add))
                            }
                        }
                    }

                    if (customCollections.isEmpty()) {
                        Text(
                            text = stringResource(R.string.detail_collections_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        customCollections.forEach { collection ->
                            val isIncluded = media.id in collection.mediaIds
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isIncluded) {
                                    expressive.activePillBg.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .toggleable(
                                        value = isIncluded,
                                        role = Role.Checkbox,
                                        onValueChange = { onToggleMediaInCollection(collection.id, media.id) },
                                    )
                                    .testTag("detail_collection_row_${collection.id}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Checkbox(
                                        checked = isIncluded,
                                        onCheckedChange = null,
                                    )
                                    LoopaCollectionIcon(
                                        iconKey = collection.emoji,
                                        tint = MaterialTheme.colorScheme.primary,
                                        size = 20.dp,
                                    )
                                    Text(
                                        text = collection.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showCollectionPickerDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.detail_done))
                }
            },
        )
    }

    if (showRemoveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = stringResource(R.string.detail_remove_confirm_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.detail_remove_confirm_message, safeTitle),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveConfirmDialog = false
                        onRemoveFromLibrary()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("detail_remove_confirm_button"),
                ) {
                    Text(stringResource(R.string.detail_remove_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRemoveConfirmDialog = false },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("detail_remove_cancel_button"),
                ) {
                    Text(stringResource(R.string.new_collection_cancel))
                }
            },
        )
    }

    if (showDatePicker) {
        val safeInitialMillis = media.watchedDateMillis
            ?.takeIf { it in 0L..4102444800000L }
            ?: System.currentTimeMillis()
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = safeInitialMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateWatchedDate(media.id, datePickerState.selectedDateMillis)
                        showDatePicker = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.detail_diary_pick_date))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(stringResource(R.string.new_collection_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private data class WhereToWatchEntry(
    val provider: WatchProvider,
    val tier: String,
)

private fun buildWhereToWatchEntries(
    response: WatchProvidersResponse?,
    title: String,
    region: String,
    isFallback: Boolean,
): List<WhereToWatchEntry> {
    if (isFallback || response == null || !response.hasAnyProvider) {
        return WatchProviderHelper.fallbackSearchProviders(title, region).map {
            WhereToWatchEntry(provider = it, tier = "search")
        }
    }
    val seen = mutableSetOf<String>()
    val ordered = mutableListOf<WhereToWatchEntry>()
    fun append(list: List<WatchProvider>?, tier: String) {
        list.orEmpty().forEach { provider ->
            val key = provider.name.trim().lowercase(Locale.ROOT)
            if (key.isNotEmpty() && seen.add(key)) {
                ordered += WhereToWatchEntry(provider = provider, tier = tier)
            }
        }
    }
    append(response.flatrate, "flatrate")
    append(response.free, "free")
    append(response.rent, "rent")
    append(response.buy, "buy")
    return ordered.take(12)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun DetailMonoCell(
    label: String,
    value: String,
    inkColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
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

@Composable
private fun DetailCastCard(member: CastMember) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(124.dp)
            .heightIn(min = 192.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            var photoError by remember(member.profileUrl) { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (!member.profileUrl.isNullOrBlank() && !photoError) {
                    AsyncImage(
                        model = member.profileUrl,
                        contentDescription = member.name,
                        contentScale = ContentScale.Crop,
                        onError = { photoError = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val initials = member.name
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercaseChar().toString() }
                        .ifEmpty { "?" }
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = member.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (member.character.isNotBlank()) {
                Text(
                    text = member.character,
                    style = LoopaExpressiveText.MonoMetaLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
