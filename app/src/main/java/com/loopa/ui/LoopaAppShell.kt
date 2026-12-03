package com.loopa.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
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
import com.loopa.model.WatchStatus
import com.loopa.ui.components.ExpandableCoralPillFabOverlay
import com.loopa.ui.components.FabMenuAction
import com.loopa.ui.components.mediaTypeSingularLabel
import com.loopa.ui.screens.DiscoverScreen
import com.loopa.ui.screens.EmptyExpressiveCard
import com.loopa.ui.screens.MediaDetailScreen
import com.loopa.ui.screens.MyListsScreen
import com.loopa.ui.screens.SearchScreen
import com.loopa.ui.screens.SettingsScreen
import com.loopa.ui.theme.LocalAnimatedVisibilityScope
import com.loopa.ui.theme.LocalReducedMotion
import com.loopa.ui.theme.LocalSharedTransitionScope
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.viewmodel.LoopaUiEvent
import com.loopa.viewmodel.LoopaUiState
import com.loopa.viewmodel.LoopaViewModel
import kotlinx.coroutines.flow.collectLatest

const val ROUTE_DISCOVER = "discover"
const val ROUTE_SEARCH = "search"
const val ROUTE_MY_LISTS = "my_lists"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_DETAIL = "detail/{mediaId}"

private data class LoopaNavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val PrimaryDestinations = listOf(
    LoopaNavDestination(ROUTE_DISCOVER, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_discover"),
    LoopaNavDestination(ROUTE_SEARCH, R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    LoopaNavDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LoopaAppShell(
    viewModel: LoopaViewModel,
    modifier: Modifier = Modifier,
    initialRoute: String = ROUTE_DISCOVER,
    customUiState: LoopaUiState? = null,
) {
    val collectedState by viewModel.uiState.collectAsStateWithLifecycle()
    val uiState = customUiState ?: collectedState
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val expressive = LoopaThemeTokens.expressive

    var fabExpanded by remember { mutableStateOf(false) }
    var quickLogType by remember { mutableStateOf<MediaType?>(null) }
    var selectedCollectionId by rememberSaveable { mutableStateOf<String?>(null) }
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

    fun navigatePrimary(route: String) {
        fabExpanded = false
        if (route == ROUTE_DISCOVER && currentRoute == ROUTE_MY_LISTS) {
            navController.popBackStack(ROUTE_DISCOVER, inclusive = false)
            return
        }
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
        val isExpanded = maxWidth >= 840.dp
        val isMedium = maxWidth >= 600.dp && maxWidth < 840.dp
        val useRail = isMedium || isExpanded
        val showCoralFab = !isDetailRoute &&
            currentRoute != ROUTE_SETTINGS &&
            currentRoute != ROUTE_MY_LISTS &&
            currentRoute != ROUTE_DISCOVER &&
            currentRoute != ROUTE_SEARCH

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

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding(),
                    )
                },
                bottomBar = {
                    if (!useRail && !isDetailRoute) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route ||
                                    (dest.route == ROUTE_DISCOVER && currentRoute == ROUTE_MY_LISTS)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigatePrimary(dest.route) },
                                    modifier = Modifier.testTag(dest.testTag),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = expressive.onActivePill,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = expressive.activePillBg,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .navigationBarsPadding(),
                        ) {
                            Spacer(modifier = Modifier.size(16.dp))
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route ||
                                    (dest.route == ROUTE_DISCOVER && currentRoute == ROUTE_MY_LISTS)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigatePrimary(dest.route) },
                                    modifier = Modifier.testTag(dest.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                )
                            }
                        }
                    }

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
                                selectedTypeFilter = selectedTypeFilter,
                                selectedFavoritesOnly = selectedFavoritesOnly,
                                onOpenDetail = ::openMediaDetail,
                                onOpenSearch = { navigatePrimary(ROUTE_SEARCH) },
                                onOpenAccount = { navigatePrimary(ROUTE_SETTINGS) },
                                onOpenCollection = { collectionId ->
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
                                startDestination = initialRoute,
                            )
                        }
                    }

                    if (isExpanded) {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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

            if (showCoralFab || fabExpanded) {
                ExpandableCoralPillFabOverlay(
                    expanded = fabExpanded,
                    onExpandedChange = { fabExpanded = it },
                    actions = fabActions,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (!useRail && !isDetailRoute) 82.dp else 0.dp)
                        .navigationBarsPadding(),
                )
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
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LoopaNavHost(
    navController: NavHostController,
    uiState: LoopaUiState,
    viewModel: LoopaViewModel,
    innerPadding: PaddingValues,
    selectedCollectionId: String?,
    selectedTypeFilter: MediaType?,
    selectedFavoritesOnly: Boolean,
    onOpenDetail: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenCollection: (String) -> Unit,
    onClearScopeFilter: () -> Unit,
    onQuickLogClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    startDestination: String = ROUTE_DISCOVER,
) {
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { LoopaMotion.primaryEnterTransition(reducedMotion) },
        exitTransition = { LoopaMotion.primaryExitTransition(reducedMotion) },
        popEnterTransition = { LoopaMotion.primaryEnterTransition(reducedMotion) },
        popExitTransition = { LoopaMotion.primaryExitTransition(reducedMotion) },
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(ROUTE_DISCOVER) {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides sharedTransitionScope,
                LocalAnimatedVisibilityScope provides this,
            ) {
                DiscoverScreen(
                    uiState = uiState,
                    onOpenCollection = onOpenCollection,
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
            enterTransition = { LoopaMotion.secondaryEnterTransition(reducedMotion) },
            exitTransition = { LoopaMotion.secondaryExitTransition(reducedMotion) },
            popEnterTransition = { LoopaMotion.secondaryEnterTransition(reducedMotion) },
            popExitTransition = { LoopaMotion.secondaryExitTransition(reducedMotion) },
        ) {
            CompositionLocalProvider(
                LocalSharedTransitionScope provides sharedTransitionScope,
                LocalAnimatedVisibilityScope provides this,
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
            )
        }

        composable(
            route = ROUTE_DETAIL,
            enterTransition = { LoopaMotion.secondaryEnterTransition(reducedMotion) },
            exitTransition = { LoopaMotion.secondaryExitTransition(reducedMotion) },
            popEnterTransition = { LoopaMotion.secondaryEnterTransition(reducedMotion) },
            popExitTransition = { LoopaMotion.secondaryExitTransition(reducedMotion) },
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun DetailPaneHost(
    mediaId: String,
    uiState: LoopaUiState,
    viewModel: LoopaViewModel,
    showBackButton: Boolean,
    onBack: () -> Unit,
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
            viewModel.updateNotes(media.id, notes, context.getString(R.string.detail_save_notes))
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.quick_log_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_log_title_input"),
                )
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text(stringResource(R.string.quick_log_year_hint)) },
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
                            label = { Text(stringResource(R.string.quick_log_seasons_hint)) },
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
                            label = { Text(stringResource(R.string.quick_log_episodes_per_season_hint)) },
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
                shape = RoundedCornerShape(16.dp),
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
