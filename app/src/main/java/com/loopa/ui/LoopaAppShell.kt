package com.loopa.ui

import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import com.loopa.ui.theme.PlusJakartaSansFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.loopa.app.R
import com.loopa.model.MediaType
import com.loopa.model.ThemeMode
import com.loopa.model.WatchStatus
import com.loopa.util.PendingWatchCheckIn
import com.loopa.util.WatchProviderHelper
import com.loopa.ui.components.BentoMediaMenuController
import com.loopa.ui.components.BentoMediaMenuOverlay
import com.loopa.ui.components.ExpandableCoralPillFabOverlay
import com.loopa.ui.components.FabMenuAction
import android.os.Build
import com.loopa.ui.components.LocalBentoMediaMenuController
import com.loopa.ui.components.LocalThemeCascadeController
import com.loopa.ui.components.LoopaBrandMark
import com.loopa.ui.components.mediaTypeSingularLabel
import com.loopa.ui.components.rememberThemeCascadeController
import com.loopa.ui.components.tabIslandBounce
import com.loopa.ui.components.themeCascadeWave
import com.loopa.ui.screens.DiscoverScreen
import com.loopa.ui.screens.EmptyExpressiveCard
import com.loopa.ui.screens.MediaDetailScreen
import com.loopa.ui.screens.MyListsScreen
import com.loopa.ui.screens.SearchScreen
import com.loopa.ui.screens.SettingsScreen
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.loopa.ui.theme.LocalAnimatedVisibilityScope
import com.loopa.ui.theme.LocalSharedTransitionScope
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.SyneDisplayFamily
import com.loopa.ui.theme.expressivePressBounce
import com.loopa.viewmodel.LoopaUiEvent
import com.loopa.viewmodel.LoopaUiState
import com.loopa.viewmodel.LoopaViewModel
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

const val ROUTE_DISCOVER = "discover"
const val ROUTE_SEARCH = "search"
const val ROUTE_MY_LISTS = "my_lists"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_DETAIL = "detail/{mediaId}"

private data class LoopaNavDestination(
    val route: String,
    val labelRes: Int,
    @DrawableRes val iconRes: Int,
    val testTag: String,
)

private val PrimaryDestinations = listOf(
    LoopaNavDestination(ROUTE_DISCOVER, R.string.nav_home, R.drawable.ic_ms_home, "nav_discover"),
    LoopaNavDestination(ROUTE_SEARCH, R.string.nav_search, R.drawable.ic_ms_search, "nav_search"),
    LoopaNavDestination(ROUTE_SETTINGS, R.string.nav_settings, R.drawable.ic_ms_settings, "nav_settings"),
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LoopaAppShell(
    viewModel: LoopaViewModel,
    modifier: Modifier = Modifier,
    initialRoute: String = ROUTE_DISCOVER,
    customUiState: LoopaUiState? = null,
) {
    val uiState = customUiState ?: viewModel.uiState.collectAsStateWithLifecycle().value
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val expressive = LoopaThemeTokens.expressive

    var fabExpanded by remember { mutableStateOf(false) }
    var quickLogType by remember { mutableStateOf<MediaType?>(null) }
    var activeReturnCheckIn by remember { mutableStateOf<PendingWatchCheckIn?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestPendingCheckIn by androidx.compose.runtime.rememberUpdatedState(uiState.pendingWatchCheckIn)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val pending = latestPendingCheckIn
                if (pending != null) {
                    val elapsed = System.currentTimeMillis() - pending.launchedAtMillis
                    if (elapsed in 3_000L..86_400_000L) {
                        activeReturnCheckIn = pending
                    } else if (elapsed > 86_400_000L) {
                        viewModel.clearPendingWatchCheckIn()
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var selectedCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
    var collectionMorphOrigin by remember { mutableStateOf(TransformOrigin.Center) }
    var selectedTypeFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFavoritesOnly by rememberSaveable { mutableStateOf(false) }
    val selectedTypeFilter = selectedTypeFilterName?.let { name ->
        runCatching { MediaType.valueOf(name) }.getOrNull()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is LoopaUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: initialRoute
    val isDetailRoute = currentRoute.startsWith("detail")
    val currentPrimaryTabRoute = if (currentRoute == ROUTE_MY_LISTS) ROUTE_DISCOVER else currentRoute

    var tabBounceTick by remember { mutableIntStateOf(0) }
    var lastPrimaryTabRoute by remember { mutableStateOf(currentPrimaryTabRoute) }

    LaunchedEffect(currentPrimaryTabRoute) {
        if (!currentPrimaryTabRoute.startsWith("detail") && currentPrimaryTabRoute != lastPrimaryTabRoute) {
            lastPrimaryTabRoute = currentPrimaryTabRoute
            tabBounceTick += 1
        }
    }

    fun navigatePrimary(route: String) {
        fabExpanded = false
        if (route == ROUTE_DISCOVER && currentRoute == ROUTE_MY_LISTS) {
            tabBounceTick += 1
            navController.popBackStack(ROUTE_DISCOVER, inclusive = false)
            return
        }
        lastPrimaryTabRoute = route
        tabBounceTick += 1
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val fabActions = listOf(
        FabMenuAction(
            label = stringResource(R.string.fab_log_movie),
            icon = Icons.Default.Movie,
            testTag = "fab_log_movie",
            onClick = { quickLogType = MediaType.MOVIE },
        ),
        FabMenuAction(
            label = stringResource(R.string.fab_log_series),
            icon = Icons.Default.LiveTv,
            testTag = "fab_log_series",
            onClick = { quickLogType = MediaType.TV },
        ),
        FabMenuAction(
            label = stringResource(R.string.fab_log_anime),
            icon = Icons.Default.SmartDisplay,
            testTag = "fab_log_anime",
            onClick = { quickLogType = MediaType.ANIME },
        ),
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val rootMaxWidth = maxWidth
        val isExpanded = rootMaxWidth >= 840.dp
        val isMedium = rootMaxWidth >= 600.dp && rootMaxWidth < 840.dp
        val useTopNavLayout = isMedium || isExpanded
        val showCoralFab = currentRoute == ROUTE_DISCOVER

        fun openMediaDetail(mediaId: String) {
            fabExpanded = false
            val target = uiState.findMediaById(mediaId)
            if (target != null) {
                viewModel.fetchAndSelectMediaDetails(target)
            } else {
                viewModel.selectMedia(mediaId)
            }
            if (!isExpanded) {
                val encodedId = Uri.encode(mediaId)
                navController.navigate("detail/$encodedId") {
                    launchSingleTop = true
                }
            }
        }

        val isDarkTheme = LoopaThemeTokens.isDark
        val hazeState = rememberHazeState()
        val cascadeController = rememberThemeCascadeController()
        val bentoMenuController = remember { BentoMediaMenuController() }
        var rootSize by remember { mutableStateOf(Size.Zero) }
        var pendingBentoCollectionMedia by remember { mutableStateOf<com.loopa.model.MediaItem?>(null) }

        CompositionLocalProvider(
            LocalThemeCascadeController provides cascadeController,
            LocalBentoMediaMenuController provides bentoMenuController,
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    rootSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                },
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
                containerColor = MaterialTheme.colorScheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(if (isExpanded) 1.05f else 1f)
                            .fillMaxHeight(),
                    ) {
                        @OptIn(ExperimentalSharedTransitionApi::class)
                        SharedTransitionLayout {
                            LoopaNavHost(
                                navController = navController,
                                uiState = uiState,
                                viewModel = viewModel,
                                innerPadding = innerPadding,
                                selectedCollectionId = selectedCollectionId,
                                collectionMorphOrigin = collectionMorphOrigin,
                                selectedTypeFilter = selectedTypeFilter,
                                selectedFavoritesOnly = selectedFavoritesOnly,
                                onOpenDetail = ::openMediaDetail,
                                onOpenSearch = { navigatePrimary(ROUTE_SEARCH) },
                                onOpenAccount = { navigatePrimary(ROUTE_SETTINGS) },
                                onOpenCollection = { collectionId, origin ->
                                    collectionMorphOrigin = origin
                                    selectedCollectionId = collectionId
                                    selectedTypeFilterName = null
                                    selectedFavoritesOnly = false
                                    navController.navigate(ROUTE_MY_LISTS) {
                                        launchSingleTop = true
                                    }
                                },
                                onClearScopeFilter = {
                                    selectedCollectionId = null
                                    selectedTypeFilterName = null
                                    selectedFavoritesOnly = false
                                },
                                onQuickLogClick = { fabExpanded = true },
                                sharedTransitionScope = this,
                                bentoMenuOpen = bentoMenuController.activeItem != null,
                                fabExpanded = fabExpanded,
                                startDestination = initialRoute,
                            )
                        }
                    }

                    if (isExpanded) {
                        VerticalDivider(
                            modifier = Modifier
                                .statusBarsPadding()
                                .padding(top = 68.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            val paneMedia = uiState.selectedMedia ?: uiState.spotlightItem
                            if (paneMedia != null) {
                                DetailPaneHost(
                                    mediaId = paneMedia.id,
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    showBackButton = false,
                                    onBack = {},
                                    topHeaderOffset = 72.dp,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EmptyExpressiveCard(
                                        title = stringResource(R.string.app_name),
                                        subtitle = stringResource(R.string.lists_select_prompt),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isDetailRoute) {
                // Subtle top fade scrim behind split floating islands so scrolled text doesn't peek sharply (LOOPA-048)
                val scrimBase = MaterialTheme.colorScheme.surface
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 80.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to scrimBase.copy(alpha = 0.94f),
                                0.58f to scrimBase.copy(alpha = 0.72f),
                                1.0f to Color.Transparent,
                            ),
                        ),
                )
                SplitFloatingTopIslands(
                    isExpandedLayout = useTopNavLayout,
                    isDarkTheme = isDarkTheme,
                    hazeState = hazeState,
                    authEmail = uiState.authEmail,
                    destinations = PrimaryDestinations,
                    currentRoute = currentRoute,
                    tabBounceTick = tabBounceTick,
                    onBrandClick = { navigatePrimary(ROUTE_DISCOVER) },
                    onNavigate = ::navigatePrimary,
                    onToggleTheme = {
                        viewModel.setThemeMode(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                    },
                    onAccountClick = { navigatePrimary(ROUTE_SETTINGS) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }

            if (!useTopNavLayout && !isDetailRoute) {
                SplitFloatingNavPill(
                    destinations = PrimaryDestinations,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    hazeState = hazeState,
                    onNavigate = ::navigatePrimary,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp)
                        .tabIslandBounce(bounceTick = tabBounceTick, delayMs = 32L, compressOffsetDp = 4f)
                        .themeCascadeWave(),
                )
            }

            if (showCoralFab || fabExpanded) {
                ExpandableCoralPillFabOverlay(
                    expanded = fabExpanded,
                    onExpandedChange = { fabExpanded = it },
                    actions = fabActions,
                    controlsBottomPadding = if (!useTopNavLayout && !isDetailRoute) 82.dp else 0.dp,
                    controlsEndPadding = if (isExpanded && !isDetailRoute) rootMaxWidth * (1f / 2.05f) else 0.dp,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Drawn above floating nav pill and coral FAB so feedback toasts are never obscured
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .navigationBarsPadding()
                    .padding(
                        bottom = if (!useTopNavLayout && !isDetailRoute) 92.dp else 16.dp,
                        end = if (showCoralFab) 76.dp else 0.dp,
                    ),
            )

            bentoMenuController.activeItem?.let { menuItem ->
                val inLibrary = uiState.catalog.any { it.id == menuItem.id }
                BentoMediaMenuOverlay(
                    item = menuItem,
                    anchorBounds = bentoMenuController.anchorBounds,
                    rootSize = rootSize,
                    inLibrary = inLibrary,
                    hasCustomCollections = uiState.customCollections.isNotEmpty(),
                    onIncrementEpisode = { media ->
                        viewModel.incrementEpisode(media.id) { epNum, title ->
                            context.getString(R.string.detail_episode_logged, epNum, title)
                        }
                    },
                    onToggleWatched = { media ->
                        val nextStatus = if (media.watchStatus == WatchStatus.COMPLETED) {
                            if (media.watchedEpisodes > 0) WatchStatus.WATCHING else WatchStatus.PLAN_TO_WATCH
                        } else {
                            WatchStatus.COMPLETED
                        }
                        val msg = if (nextStatus == WatchStatus.COMPLETED) {
                            "Marked \"${media.title}\" as Watched"
                        } else {
                            "Moved \"${media.title}\" to Watching"
                        }
                        viewModel.updateWatchStatus(media.id, nextStatus, msg)
                    },
                    onQuickRate = { media, nextRating ->
                        viewModel.updateRating(media.id, nextRating)
                        viewModel.emitMessage("Rated \"${media.title}\" ★ $nextRating/10")
                    },
                    onCycleOrAddCollection = { media ->
                        if (uiState.customCollections.isNotEmpty()) {
                            pendingBentoCollectionMedia = media
                        } else {
                            viewModel.addFromSearch(media)
                        }
                    },
                    onOpenDetail = ::openMediaDetail,
                    onRemoveFromLibrary = { media ->
                        viewModel.removeMediaFromLibrary(media.id, "Removed \"${media.title}\"")
                    },
                    onAddToLibrary = { media ->
                        viewModel.addFromSearch(media)
                    },
                    onDismiss = bentoMenuController::dismiss,
                )
            }

            pendingBentoCollectionMedia?.let { target ->
                AlertDialog(
                    onDismissRequest = { pendingBentoCollectionMedia = null },
                    shape = RoundedCornerShape(28.dp),
                    title = {
                        Text(
                            text = stringResource(R.string.search_pick_collection_subtitle, target.title),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.customCollections.forEach { col ->
                                val contains = target.id in col.mediaIds
                                Surface(
                                    onClick = {
                                        if (uiState.catalog.none { it.id == target.id }) {
                                            viewModel.addFromSearch(target, selectedCollectionId = col.id)
                                        } else {
                                            viewModel.toggleMediaInCollection(col.id, target.id)
                                        }
                                        viewModel.emitMessage(
                                            if (contains) "Removed from ${col.name}" else "Added to ${col.name}",
                                        )
                                        pendingBentoCollectionMedia = null
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (contains) LoopaThemeTokens.expressive.activePillBg else MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = if (contains) LoopaThemeTokens.expressive.onActivePill else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = if (contains) "✓ ${col.name}" else col.name,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { pendingBentoCollectionMedia = null }) {
                            Text(stringResource(R.string.new_collection_cancel))
                        }
                    },
                )
            }
        }
        }
    }

    quickLogType?.let { targetType ->
        QuickLogDialog(
            mediaType = targetType,
            onDismiss = { quickLogType = null },
            onSave = { title, year, seasonsCount, episodesPerSeason, watched ->
                val status = if (watched) WatchStatus.COMPLETED else WatchStatus.NONE
                val totalEps = if (targetType == MediaType.MOVIE) 0 else seasonsCount * episodesPerSeason
                val toast = context.getString(
                    if (watched) R.string.quick_log_added_watched else R.string.quick_log_added_library,
                    title,
                )
                viewModel.addQuickLog(
                    title = title,
                    mediaType = targetType,
                    year = year,
                    totalEpisodes = totalEps,
                    status = status,
                    toastText = toast,
                    seasonsCount = seasonsCount,
                    episodesPerSeason = episodesPerSeason,
                )
                quickLogType = null
            },
        )
    }

    activeReturnCheckIn?.let { checkIn ->
        val isEpisode = checkIn.mediaType != MediaType.MOVIE &&
            checkIn.seasonNumber != null &&
            checkIn.episodeNumber != null
        val promptMessage = if (isEpisode) {
            stringResource(
                R.string.return_track_dialog_message_episode,
                checkIn.title,
                checkIn.seasonNumber ?: 1,
                checkIn.episodeNumber ?: 1,
                checkIn.providerName,
            )
        } else {
            stringResource(
                R.string.return_track_dialog_message_movie,
                checkIn.title,
                checkIn.providerName,
            )
        }
        AlertDialog(
            onDismissRequest = {
                activeReturnCheckIn = null
                viewModel.clearPendingWatchCheckIn()
            },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = stringResource(R.string.return_track_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = promptMessage,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val movieMsg = context.getString(R.string.return_track_marked_movie, checkIn.title)
                        val epMsg = context.getString(
                            R.string.return_track_marked_episode,
                            checkIn.title,
                            checkIn.seasonNumber ?: 1,
                            checkIn.episodeNumber ?: 1,
                        )
                        viewModel.confirmPendingWatchCheckIn(movieMessage = movieMsg, episodeMessage = epMsg)
                        activeReturnCheckIn = null
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("return_track_mark_watched"),
                ) {
                    Text(stringResource(R.string.return_track_mark_watched))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        activeReturnCheckIn = null
                        viewModel.clearPendingWatchCheckIn()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("return_track_not_yet"),
                ) {
                    Text(stringResource(R.string.return_track_not_yet))
                }
            },
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LoopaNavHost(
    navController: NavHostController,
    uiState: LoopaUiState,
    viewModel: LoopaViewModel,
    innerPadding: PaddingValues,
    selectedCollectionId: String?,
    collectionMorphOrigin: TransformOrigin,
    selectedTypeFilter: MediaType?,
    selectedFavoritesOnly: Boolean,
    onOpenDetail: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenCollection: (String, TransformOrigin) -> Unit,
    onClearScopeFilter: () -> Unit,
    onQuickLogClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    bentoMenuOpen: Boolean = false,
    fabExpanded: Boolean = false,
    startDestination: String = ROUTE_DISCOVER,
) {
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { LoopaMotion.primaryEnterTransition() },
        exitTransition = { LoopaMotion.primaryExitTransition() },
        popEnterTransition = { LoopaMotion.primaryEnterTransition() },
        popExitTransition = { LoopaMotion.primaryExitTransition() },
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(ROUTE_DISCOVER) {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides sharedTransitionScope,
                LocalAnimatedVisibilityScope provides this,
            ) {
                DiscoverScreen(
                    uiState = uiState,
                    onOpenCollection = { colId -> onOpenCollection(colId, TransformOrigin.Center) },
                    onOpenCollectionWithOrigin = onOpenCollection,
                    onCreateCollection = { name, emoji, accent ->
                        viewModel.createCollection(name, emoji, accent)
                    },
                    onOpenSearch = onOpenSearch,
                    onOpenAccount = onOpenAccount,
                    contentPadding = innerPadding,
                )
            }
        }

        composable(ROUTE_SEARCH) {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides sharedTransitionScope,
                LocalAnimatedVisibilityScope provides this,
            ) {
                SearchScreen(
                    uiState = uiState,
                    onQueryChange = viewModel::updateSearchQuery,
                    onModeChange = viewModel::setSearchMode,
                    onFilterChange = viewModel::setSearchFilter,
                    onPerformFastSearch = viewModel::performFastSearch,
                    onSubmitAiPrompt = viewModel::triggerAiVibeSearch,
                    onRefreshRecs = { viewModel.refreshPersonalizedRecommendations() },
                    onLikeRec = viewModel::likeRecommendation,
                    onDislikeRec = viewModel::dislikeRecommendation,
                    onAddToLibrary = { media, collectionId ->
                        viewModel.addExternalMediaToLibrary(media, WatchStatus.PLAN_TO_WATCH, collectionId)
                    },
                    onMediaClick = onOpenDetail,
                    contentPadding = innerPadding,
                )
            }
        }

        composable(
            route = ROUTE_MY_LISTS,
            enterTransition = { LoopaMotion.collectionEnterTransition(collectionMorphOrigin) },
            exitTransition = { LoopaMotion.collectionExitTransition(collectionMorphOrigin) },
            popEnterTransition = { fadeIn(tween(durationMillis = 140)) },
            popExitTransition = { LoopaMotion.collectionExitTransition(collectionMorphOrigin) },
        ) {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides sharedTransitionScope,
                LocalAnimatedVisibilityScope provides this,
            ) {
                LoopaPredictiveBackContainer(
                    enabled = navController.previousBackStackEntry != null && !bentoMenuOpen && !fabExpanded,
                    onBack = { navController.popBackStack() },
                ) {
                    MyListsScreen(
                        uiState = uiState,
                        selectedCollectionId = selectedCollectionId,
                        selectedTypeFilter = selectedTypeFilter,
                        selectedFavoritesOnly = selectedFavoritesOnly,
                        showBackButton = navController.previousBackStackEntry != null,
                        onBack = { navController.popBackStack() },
                        onClearScopeFilter = onClearScopeFilter,
                        onDeleteCollection = { colId ->
                            viewModel.deleteCollection(colId)
                            onClearScopeFilter()
                            navController.popBackStack()
                        },
                        onStatusFilterSelected = viewModel::setListStatusFilter,
                        onSetGridView = viewModel::setListsGridView,
                        onMediaClick = onOpenDetail,
                        onIncrementEpisode = { media ->
                            viewModel.incrementEpisode(media.id) { epNum, title ->
                                context.getString(R.string.detail_episode_logged, epNum, title)
                            }
                        },
                        onQuickLogClick = onQuickLogClick,
                        contentPadding = innerPadding,
                    )
                }
            }
        }

        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                onSignIn = viewModel::signIn,
                onSignUp = viewModel::signUp,
                onSignOut = viewModel::signOut,
                onSyncNow = viewModel::syncNow,
                onThemeModeChange = viewModel::setThemeMode,
                onDynamicColorChange = viewModel::setDynamicColor,
                onToggleDuotone = viewModel::toggleDuotonePosters,
                onPaletteChange = viewModel::setPalette,
                onBuildJsonExport = viewModel::buildJsonExport,
                onBuildCsvExport = viewModel::buildCsvExport,
                onImportRawPayload = { raw ->
                    viewModel.importFromPayload(raw) { count, format ->
                        context.getString(R.string.settings_import_success, count, format)
                    }
                },
                onStatusMessage = viewModel::emitMessage,
                contentPadding = innerPadding,
                connectedAccounts = uiState.connectedAccounts,
                syncingTrackerProviders = uiState.syncingTrackerProviders,
                onConnectTrackerToken = viewModel::connectTrackerWithToken,
                onPrepareTrackerOAuthUrl = viewModel::prepareTrackerOAuthUrl,
                onSyncTracker = viewModel::syncTrackerProvider,
                onDisconnectTracker = { provider ->
                    viewModel.disconnectTrackerProvider(
                        provider = provider,
                        feedbackMessage = context.getString(R.string.settings_tracker_disconnected_toast, provider.displayName),
                    )
                },
                onBuildWebhookEndpoints = viewModel::buildWebhookEndpoints,
            )
        }

        composable(
            route = ROUTE_DETAIL,
            enterTransition = { LoopaMotion.secondaryEnterTransition() },
            exitTransition = { LoopaMotion.secondaryExitTransition() },
            popEnterTransition = { LoopaMotion.primaryEnterTransition() },
            popExitTransition = { LoopaMotion.secondaryExitTransition() },
            arguments = listOf(
                navArgument("mediaId") {
                    defaultValue = "mov_blade_runner_2049"
                },
            ),
        ) { entry ->
            val rawId = entry.arguments?.getString("mediaId").orEmpty()
            val mediaId = if (rawId.isBlank() || rawId == "{mediaId}") {
                uiState.selectedMediaId
                    ?: uiState.externalPreviewMedia?.id
                    ?: uiState.catalog.firstOrNull()?.id
                    ?: "mov_blade_runner_2049"
            } else {
                runCatching { Uri.decode(rawId) }.getOrDefault(rawId)
            }
            CompositionLocalProvider(
                LocalSharedTransitionScope provides sharedTransitionScope,
                LocalAnimatedVisibilityScope provides this,
            ) {
                LoopaPredictiveBackContainer(
                    enabled = navController.previousBackStackEntry != null && !bentoMenuOpen && !fabExpanded,
                    onBack = { navController.popBackStack() },
                ) {
                    DetailPaneHost(
                        mediaId = mediaId,
                        uiState = uiState,
                        viewModel = viewModel,
                        showBackButton = true,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

/**
 * Smooth Android 14+ predictive-back scale-down & rounded-card preview container.
 * Disabled while Bento context menu or coral FAB is open so their BackHandlers keep priority.
 */
@Composable
private fun LoopaPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }

    PredictiveBackHandler(enabled = enabled) { backEvents ->
        try {
            backEvents.collect { event ->
                swipeEdge = event.swipeEdge
                progress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            onBack()
        } catch (_: CancellationException) {
            progress.animateTo(0f, LoopaMotion.spatialQuick())
        }
    }

    val p = progress.value
    val direction = if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (p > 0.001f) {
                    val scale = 1f - 0.085f * p
                    scaleX = scale
                    scaleY = scale
                    translationX = 18.dp.toPx() * p * direction
                    shape = RoundedCornerShape((28f * p).dp)
                    clip = true
                }
            },
    ) {
        content()
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun DetailPaneHost(
    mediaId: String,
    uiState: LoopaUiState,
    viewModel: LoopaViewModel,
    showBackButton: Boolean,
    onBack: () -> Unit,
    topHeaderOffset: Dp = 0.dp,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current
    val media = uiState.findMediaById(mediaId)
        ?: uiState.externalPreviewMedia
        ?: uiState.catalog.firstOrNull { it.id == mediaId }
    if (media == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (showBackButton) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                EmptyExpressiveCard(
                    title = stringResource(R.string.app_name),
                    subtitle = stringResource(R.string.lists_select_prompt),
                )
            }
        }
        return
    }

    LaunchedEffect(media.id) {
        viewModel.fetchWatchProviders(media)
    }

    MediaDetailScreen(
        media = media,
        customCollections = uiState.customCollections,
        showBackButton = showBackButton,
        onBack = onBack,
        onStatusSelected = { status ->
            val msg = if (status == WatchStatus.COMPLETED) {
                context.getString(R.string.detail_watched_updated_yes, media.title)
            } else {
                context.getString(R.string.detail_watched_updated_no, media.title)
            }
            viewModel.updateWatchStatus(media.id, status, msg)
        },
        onToggleEpisode = { seasonNum, epNum ->
            viewModel.toggleEpisodeWatched(media.id, seasonNum, epNum)
        },
        onMarkSeasonWatched = { seasonNum ->
            val msg = context.getString(R.string.detail_season_completed, seasonNum, media.title)
            viewModel.markSeasonWatched(media.id, seasonNum, msg)
        },
        onRatingSelected = { rating ->
            viewModel.updateRating(media.id, rating)
        },
        onToggleMediaInCollection = { collectionId, targetMediaId ->
            val inCatalog = uiState.catalog.any { it.id == targetMediaId }
            if (!inCatalog) {
                viewModel.addExternalMediaToLibrary(media, WatchStatus.PLAN_TO_WATCH, collectionId)
            } else {
                viewModel.toggleMediaInCollection(collectionId, targetMediaId)
            }
        },
        onCreateAndAddCollection = { name ->
            viewModel.createCollectionAndAddMedia(name = name, media = media)
        },
        onUpdateWatchedDate = viewModel::updateWatchedDate,
        onSaveNotes = { notes ->
            viewModel.updateNotes(media.id, notes, context.getString(R.string.detail_note_saved))
        },
        onSyncPing = {
            viewModel.flushSyncQueue { synced ->
                context.getString(R.string.settings_sync_complete, synced)
            }
        },
        isInLibrary = uiState.catalog.any { it.id == media.id },
        onRemoveFromLibrary = {
            viewModel.removeMediaFromLibrary(
                mediaId = media.id,
                feedbackMessage = context.getString(R.string.detail_removed_toast, media.title),
            )
            if (showBackButton) {
                onBack()
            }
        },
        topHeaderOffset = topHeaderOffset,
        watchProvidersResponse = uiState.watchProvidersByMediaId[media.id],
        isWatchProvidersLoading = uiState.watchProvidersLoadingMediaId == media.id,
        isWatchProvidersFallback = media.id in uiState.watchProvidersFallbackMediaIds,
        onLaunchWatchProvider = { provider ->
            val result = WatchProviderHelper.launchProvider(
                context = context,
                provider = provider,
                media = media,
            )
            if (result.launched) {
                viewModel.recordPendingWatchCheckIn(result.pendingCheckIn)
            } else {
                viewModel.emitMessage("Could not open ${provider.name}")
            }
        },
    )
}

@Composable
private fun QuickLogDialog(
    mediaType: MediaType,
    onDismiss: () -> Unit,
    onSave: (title: String, year: Int, seasonsCount: Int, episodesPerSeason: Int, watched: Boolean) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("2025") }
    var seasonsText by remember { mutableStateOf("1") }
    var episodesPerSeasonText by remember {
        mutableStateOf(if (mediaType == MediaType.ANIME) "12" else "8")
    }
    var watched by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = stringResource(R.string.quick_log_title, mediaTypeSingularLabel(mediaType)),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val titleHintRes = when (mediaType) {
                    MediaType.MOVIE -> R.string.quick_log_title_hint_movie
                    MediaType.TV -> R.string.quick_log_title_hint_series
                    MediaType.ANIME -> R.string.quick_log_title_hint_anime
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            text = stringResource(titleHintRes),
                            fontFamily = PlusJakartaSansFamily,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_log_title_input"),
                )
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = {
                        Text(
                            text = stringResource(R.string.quick_log_year_hint),
                            fontFamily = PlusJakartaSansFamily,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (mediaType != MediaType.MOVIE) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = seasonsText,
                            onValueChange = { seasonsText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = {
                                Text(
                                    text = stringResource(R.string.quick_log_seasons_hint),
                                    fontFamily = PlusJakartaSansFamily,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_log_seasons_input"),
                        )
                        OutlinedTextField(
                            value = episodesPerSeasonText,
                            onValueChange = { episodesPerSeasonText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = {
                                Text(
                                    text = stringResource(R.string.quick_log_episodes_per_season_hint),
                                    fontFamily = PlusJakartaSansFamily,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_log_episodes_input"),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.quick_log_watched_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Switch(
                        checked = watched,
                        onCheckedChange = { watched = it },
                        modifier = Modifier.testTag("quick_log_watched_switch"),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeSeasons = if (mediaType == MediaType.MOVIE) 1 else (seasonsText.toIntOrNull() ?: 1).coerceIn(1, 50)
                    val safeEpsPerSeason = if (mediaType == MediaType.MOVIE) {
                        0
                    } else {
                        (episodesPerSeasonText.toIntOrNull() ?: if (mediaType == MediaType.ANIME) 12 else 8).coerceIn(1, 200)
                    }
                    onSave(
                        title.trim(),
                        yearText.toIntOrNull() ?: 2025,
                        safeSeasons,
                        safeEpsPerSeason,
                        watched,
                    )
                },
                enabled = title.isNotBlank(),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("quick_log_confirm"),
            ) {
                Text(stringResource(R.string.quick_log_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(stringResource(R.string.quick_log_cancel))
            }
        },
    )
}

@Composable
private fun rememberLoopaGlassStyle(isDarkTheme: Boolean): HazeBlurStyle {
    val baseColor = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val tintColor = baseColor.copy(alpha = if (isDarkTheme) 0.42f else 0.50f)
    val fallbackColor = baseColor.copy(alpha = if (isDarkTheme) 0.86f else 0.90f)
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return remember(baseColor, tintColor, fallbackColor, blurSupported) {
        HazeBlurStyle {
            blurEnabled(blurSupported)
            blurRadius(12.dp)
            noiseFactor(0.04f)
            backgroundColor(baseColor)
            colorEffects(listOf(HazeColorEffect.tint(tintColor)))
            fallbackColorEffect(HazeColorEffect.tint(fallbackColor))
        }
    }
}

@Composable
private fun SplitFloatingTopIslands(
    isExpandedLayout: Boolean,
    isDarkTheme: Boolean,
    hazeState: HazeState,
    authEmail: String?,
    destinations: List<LoopaNavDestination>,
    currentRoute: String,
    tabBounceTick: Int,
    onBrandClick: () -> Unit,
    onNavigate: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onAccountClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val glassStyle = rememberLoopaGlassStyle(isDarkTheme)
    val glassBorder = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkTheme) 0.45f else 0.55f),
    )
    val signedInUsername = remember(authEmail) {
        authEmail?.trim()?.takeIf { it.isNotEmpty() }?.substringBefore("@")
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Island: LOOPA Brand
        val brandInteraction = remember { MutableInteractionSource() }
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            border = glassBorder,
            shadowElevation = 0.dp,
            modifier = Modifier
                .tabIslandBounce(bounceTick = tabBounceTick, delayMs = 0L, compressOffsetDp = 3f)
                .themeCascadeWave()
                .expressivePressBounce(brandInteraction, pressedScale = 0.94f)
                .height(48.dp)
                .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .hazeBlur(input = HazeInput.Backdrop(hazeState), style = glassStyle)
                .clickable(
                    interactionSource = brandInteraction,
                    indication = null,
                    onClick = onBrandClick,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 6.dp, end = 16.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(expressive.stageBg),
                    contentAlignment = Alignment.Center,
                ) {
                    LoopaBrandMark(
                        size = 21.dp,
                        loopColor = expressive.onStage,
                        cutoutColor = expressive.stageBg,
                        accentColor = expressive.coralFabBg,
                    )
                }
                Text(
                    text = stringResource(R.string.app_name).uppercase(),
                    style = TextStyle(
                        fontFamily = SyneDisplayFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        lineHeight = 18.sp,
                        letterSpacing = (-0.36).sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }

        // Center Island on expanded/tablet layouts
        if (isExpandedLayout) {
            SplitFloatingNavPill(
                destinations = destinations,
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                hazeState = hazeState,
                onNavigate = onNavigate,
                modifier = Modifier
                    .tabIslandBounce(bounceTick = tabBounceTick, delayMs = 24L, compressOffsetDp = 3f)
                    .themeCascadeWave(),
            )
        }

        // Right Island: Theme Toggle + Account Pill
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            border = glassBorder,
            shadowElevation = 0.dp,
            modifier = Modifier
                .tabIslandBounce(
                    bounceTick = tabBounceTick,
                    delayMs = if (isExpandedLayout) 48L else 24L,
                    compressOffsetDp = 3f,
                )
                .themeCascadeWave()
                .height(48.dp)
                .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .hazeBlur(input = HazeInput.Backdrop(hazeState), style = glassStyle),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                val cascadeController = LocalThemeCascadeController.current
                val toggleOriginRef = remember { com.loopa.ui.components.BoundsRef(Offset.Zero) }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .onGloballyPositioned { toggleOriginRef.value = it.boundsInRoot().center }
                        .clickable {
                            if (cascadeController != null) {
                                cascadeController.trigger(toggleOriginRef.value) {
                                    onToggleTheme()
                                }
                            } else {
                                onToggleTheme()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(
                                if (isDarkTheme) R.drawable.ic_ms_light_mode else R.drawable.ic_ms_dark_mode,
                            ),
                            contentDescription = stringResource(
                                if (isDarkTheme) R.string.cd_switch_to_light else R.string.cd_switch_to_dark,
                            ),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                val accountBg = if (signedInUsername != null) {
                    expressive.activePillBg
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                }
                val accountFg = if (signedInUsername != null) {
                    expressive.onActivePill
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onAccountClick)
                        .testTag("discover_account_toggle"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(CircleShape)
                            .background(accountBg)
                            .then(
                                if (signedInUsername != null) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                        shape = CircleShape,
                                    )
                                },
                            )
                            .padding(start = 10.dp, end = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (signedInUsername != null) {
                                    R.drawable.ic_ms_account_circle
                                } else {
                                    R.drawable.ic_ms_login
                                },
                            ),
                            contentDescription = null,
                            tint = accountFg,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = signedInUsername ?: stringResource(R.string.settings_account_sign_in),
                            style = MaterialTheme.typography.labelLarge.copy(
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                            ),
                            color = accountFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 110.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitFloatingNavPill(
    destinations: List<LoopaNavDestination>,
    currentRoute: String,
    isDarkTheme: Boolean,
    hazeState: HazeState,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val glassStyle = rememberLoopaGlassStyle(isDarkTheme)
    val glassBorder = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDarkTheme) 0.45f else 0.55f),
    )

    val activeRoute = if (currentRoute == ROUTE_MY_LISTS) ROUTE_DISCOVER else currentRoute
    val indicatorColor = expressive.activePillBg
    val tabBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val indicatorX = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    var hasSnappedIndicator by remember { mutableStateOf(false) }
    val activeBounds = tabBounds[activeRoute]

    LaunchedEffect(activeRoute, activeBounds) {
        val (targetX, targetW) = activeBounds ?: return@LaunchedEffect
        if (!hasSnappedIndicator) {
            indicatorX.snapTo(targetX)
            indicatorWidth.snapTo(targetW)
            hasSnappedIndicator = true
        } else {
            val slideSpring = spring<Float>(dampingRatio = 0.50f, stiffness = 420f)
            val widthSpring = spring<Float>(dampingRatio = 0.56f, stiffness = 440f)
            launch { indicatorX.animateTo(targetX, slideSpring) }
            launch { indicatorWidth.animateTo(targetW, widthSpring) }
        }
    }

    Surface(
        modifier = modifier
            .height(50.dp)
            .shadow(elevation = 10.dp, shape = CircleShape, clip = false)
            .clip(CircleShape)
            .hazeBlur(input = HazeInput.Backdrop(hazeState), style = glassStyle),
        shape = CircleShape,
        color = Color.Transparent,
        border = glassBorder,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 5.dp)
                .drawBehind {
                    if (hasSnappedIndicator && indicatorWidth.value > 0f) {
                        val insetV = 5.dp.toPx()
                        val pillHeight = (size.height - 2f * insetV).coerceAtLeast(0f)
                        val cornerRadius = pillHeight / 2f
                        drawRoundRect(
                            color = indicatorColor,
                            topLeft = Offset(indicatorX.value, insetV),
                            size = Size(indicatorWidth.value, pillHeight),
                            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                        )
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier.fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                destinations.forEach { dest ->
                    val selected = activeRoute == dest.route
                    val showFallbackPill = !hasSnappedIndicator && selected
                    val tabInteraction = remember { MutableInteractionSource() }
                    val tabFg by animateColorAsState(
                        targetValue = if (selected) expressive.onActivePill else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(durationMillis = 160),
                        label = "nav_tab_fg_${dest.route}",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = LoopaMotion.spatialBouncy(),
                        label = "nav_tab_icon_scale_${dest.route}",
                    )
                    val iconRotation = remember { Animatable(0f) }
                    LaunchedEffect(selected) {
                        if (selected) {
                            iconRotation.snapTo(-10f)
                            iconRotation.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 460f))
                        } else {
                            iconRotation.snapTo(0f)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                val nextBounds = coords.positionInParent().x to coords.size.width.toFloat()
                                if (tabBounds[dest.route] != nextBounds) {
                                    tabBounds[dest.route] = nextBounds
                                }
                            }
                            .expressivePressBounce(tabInteraction, pressedScale = 0.93f)
                            .drawBehind {
                                if (showFallbackPill) {
                                    val insetV = 5.dp.toPx()
                                    val pillHeight = (size.height - 2f * insetV).coerceAtLeast(0f)
                                    val cornerRadius = pillHeight / 2f
                                    drawRoundRect(
                                        color = indicatorColor,
                                        topLeft = Offset(0f, insetV),
                                        size = Size(size.width, pillHeight),
                                        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                                    )
                                }
                            }
                            .clip(CircleShape)
                            .selectable(
                                selected = selected,
                                interactionSource = tabInteraction,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onNavigate(dest.route) },
                            )
                            .padding(horizontal = 14.dp)
                            .testTag(dest.testTag),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(dest.iconRes),
                            contentDescription = null,
                            tint = tabFg,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                    rotationZ = iconRotation.value
                                },
                        )
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelLarge,
                            color = tabFg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
