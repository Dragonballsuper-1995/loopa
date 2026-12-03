package com.example.ui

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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Explore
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.R
import com.example.model.MediaType
import com.example.model.SearchMode
import com.example.model.WatchStatus
import com.example.ui.components.ExpandableCoralPillFabOverlay
import com.example.ui.components.FabMenuAction
import com.example.ui.components.mediaTypeSingularLabel
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EmptyExpressiveCard
import com.example.ui.screens.MediaDetailScreen
import com.example.ui.screens.MyListsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LoopaThemeTokens
import com.example.viewmodel.LoopaUiEvent
import com.example.viewmodel.LoopaUiState
import com.example.viewmodel.LoopaViewModel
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
    LoopaNavDestination(ROUTE_DISCOVER, R.string.nav_discover, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_discover"),
    LoopaNavDestination(ROUTE_SEARCH, R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search, "nav_search"),
    LoopaNavDestination(ROUTE_MY_LISTS, R.string.nav_my_lists, Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks, "nav_my_lists"),
    LoopaNavDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"),
)

@Composable
fun LoopaAppShell(
    viewModel: LoopaViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val expressive = LoopaThemeTokens.expressive

    var fabExpanded by remember { mutableStateOf(false) }
    var quickLogType by remember { mutableStateOf<MediaType?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is LoopaUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DISCOVER
    val isDetailRoute = currentRoute.startsWith("detail/")

    fun navigatePrimary(route: String) {
        fabExpanded = false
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
        FabMenuAction(
            label = stringResource(R.string.fab_ask_ai_vibe),
            icon = Icons.Default.AutoAwesome,
            testTag = "fab_ask_ai_vibe",
            onClick = {
                viewModel.setSearchMode(SearchMode.AI_VIBE)
                navigatePrimary(ROUTE_SEARCH)
            },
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
        val showCoralFab = !isDetailRoute && currentRoute != ROUTE_SETTINGS && currentRoute != ROUTE_MY_LISTS

        fun openMediaDetail(mediaId: String) {
            fabExpanded = false
            viewModel.selectMedia(mediaId)
            if (!isExpanded) {
                navController.navigate("detail/$mediaId")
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
                        val isDarkDeckTab = currentRoute == ROUTE_MY_LISTS
                        NavigationBar(
                            containerColor = if (isDarkDeckTab) expressive.dottedCanvasBg else MaterialTheme.colorScheme.surfaceContainer,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            PrimaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigatePrimary(dest.route) },
                                    modifier = Modifier.testTag(dest.testTag),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = expressive.onActivePill,
                                        selectedTextColor = if (isDarkDeckTab) expressive.deckHeroBg else MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = expressive.activePillBg,
                                        unselectedIconColor = if (isDarkDeckTab) expressive.onDottedCanvas.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = if (isDarkDeckTab) expressive.onDottedCanvas.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                val selected = currentRoute == dest.route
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

                    // Primary Content Pane (each screen owns its own edge-to-edge statusBarsPadding!)
                    Box(
                        modifier = Modifier
                            .weight(if (isExpanded) 1.05f else 1f)
                            .fillMaxHeight(),
                    ) {
                        LoopaNavHost(
                            navController = navController,
                            uiState = uiState,
                            viewModel = viewModel,
                            innerPadding = innerPadding,
                            onOpenDetail = ::openMediaDetail,
                            onOpenAiSearch = {
                                viewModel.setSearchMode(SearchMode.AI_VIBE)
                                navigatePrimary(ROUTE_SEARCH)
                            },
                            onQuickLogClick = { fabExpanded = true },
                        )
                    }

                    // Canonical Expanded Split-Pane Detail View (Tablets / ChromeOS / Unfolded)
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

            // Full-Screen Micro-Dotted Obsidian Coral Pill FAB Menu Overlay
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

    // Quick Log Media Dialog triggered from Coral Pill FAB Menu
    quickLogType?.let { targetType ->
        QuickLogDialog(
            mediaType = targetType,
            onDismiss = { quickLogType = null },
            onSave = { title, year, totalEps ->
                val statusLabel = context.getString(R.string.status_watching)
                val toast = context.getString(R.string.quick_log_added_toast, title, statusLabel)
                viewModel.addQuickLog(
                    title = title,
                    mediaType = targetType,
                    year = year,
                    totalEpisodes = totalEps,
                    status = WatchStatus.WATCHING,
                    toastText = toast,
                )
                quickLogType = null
            },
        )
    }
}

@Composable
private fun LoopaNavHost(
    navController: NavHostController,
    uiState: LoopaUiState,
    viewModel: LoopaViewModel,
    innerPadding: PaddingValues,
    onOpenDetail: (String) -> Unit,
    onOpenAiSearch: () -> Unit,
    onQuickLogClick: () -> Unit,
) {
    val context = LocalContext.current

    NavHost(
        navController = navController,
        startDestination = ROUTE_DISCOVER,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(ROUTE_DISCOVER) {
            DiscoverScreen(
                uiState = uiState,
                onFilterSelected = viewModel::setDiscoverFilter,
                onToggleDuotone = viewModel::toggleDuotonePosters,
                onMediaClick = onOpenDetail,
                onStatusSelected = { media, status ->
                    val statusText = statusNameForContext(context, status)
                    val msg = context.getString(R.string.detail_status_updated, media.title, statusText)
                    viewModel.updateWatchStatus(media.id, status, msg)
                },
                onIncrementEpisode = { media ->
                    viewModel.incrementEpisode(media.id) { epNum, title ->
                        context.getString(R.string.detail_episode_logged, epNum, title)
                    }
                },
                onOpenAiSearch = onOpenAiSearch,
                contentPadding = innerPadding,
            )
        }

        composable(ROUTE_SEARCH) {
            SearchScreen(
                uiState = uiState,
                onQueryChange = viewModel::updateSearchQuery,
                onModeChange = viewModel::setSearchMode,
                onFilterChange = viewModel::setSearchFilter,
                onSubmitAiPrompt = viewModel::triggerAiVibeSearch,
                onMediaClick = onOpenDetail,
                contentPadding = innerPadding,
            )
        }

        composable(ROUTE_MY_LISTS) {
            MyListsScreen(
                uiState = uiState,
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

        composable(ROUTE_SETTINGS) {
            SettingsScreen(
                uiState = uiState,
                onThemeModeChange = viewModel::setThemeMode,
                onDynamicColorChange = viewModel::setDynamicColor,
                onPaletteChange = viewModel::setPalette,
                onReducedMotionChange = viewModel::setReducedMotion,
                onOfflineSimulationChange = viewModel::setOfflineSimulation,
                onFlushSync = {
                    viewModel.flushSyncQueue { synced ->
                        context.getString(R.string.settings_sync_complete, synced)
                    }
                },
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

        composable(ROUTE_DETAIL) { entry ->
            val mediaId = entry.arguments?.getString("mediaId").orEmpty()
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

@Composable
private fun DetailPaneHost(
    mediaId: String,
    uiState: LoopaUiState,
    viewModel: LoopaViewModel,
    showBackButton: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val media = uiState.catalog.firstOrNull { it.id == mediaId } ?: return

    MediaDetailScreen(
        media = media,
        duotonePosters = uiState.duotonePosters,
        showBackButton = showBackButton,
        onBack = onBack,
        onToggleDuotone = viewModel::toggleDuotonePosters,
        onStatusSelected = { status ->
            val statusText = statusNameForContext(context, status)
            val msg = context.getString(R.string.detail_status_updated, media.title, statusText)
            viewModel.updateWatchStatus(media.id, status, msg)
        },
        onIncrementEpisode = {
            viewModel.incrementEpisode(media.id) { epNum, title ->
                context.getString(R.string.detail_episode_logged, epNum, title)
            }
        },
        onDecrementEpisode = {
            viewModel.decrementEpisode(media.id) { epNum, title ->
                context.getString(R.string.detail_episode_rewound, epNum, title)
            }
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
        onSaveNotes = { notes ->
            viewModel.updateNotes(media.id, notes, context.getString(R.string.detail_save_notes))
        },
        onSyncPing = {
            viewModel.flushSyncQueue { synced ->
                context.getString(R.string.settings_sync_complete, synced)
            }
        },
        onShareClick = {
            viewModel.emitMessage(context.getString(R.string.detail_share_copied, media.title))
        },
    )
}

@Composable
private fun QuickLogDialog(
    mediaType: MediaType,
    onDismiss: () -> Unit,
    onSave: (title: String, year: Int, totalEpisodes: Int) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("2025") }
    var episodesText by remember { mutableStateOf(if (mediaType == MediaType.ANIME) "12" else "8") }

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
                    OutlinedTextField(
                        value = episodesText,
                        onValueChange = { episodesText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text(stringResource(R.string.quick_log_episodes_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title.trim(),
                        yearText.toIntOrNull() ?: 2025,
                        episodesText.toIntOrNull() ?: 12,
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

private fun statusNameForContext(context: android.content.Context, status: WatchStatus): String =
    when (status) {
        WatchStatus.WATCHING -> context.getString(R.string.status_watching)
        WatchStatus.PLAN_TO_WATCH -> context.getString(R.string.status_plan_to_watch)
        WatchStatus.COMPLETED -> context.getString(R.string.status_completed)
        WatchStatus.ON_HOLD -> context.getString(R.string.status_on_hold)
        WatchStatus.DROPPED -> context.getString(R.string.status_dropped)
        WatchStatus.NONE -> context.getString(R.string.status_none)
    }
