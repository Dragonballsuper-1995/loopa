package com.loopa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.loopa.network.NetworkModule
import io.github.jan.supabase.auth.auth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.loopa.ui.theme.SlabInk
import com.loopa.ui.theme.SlabLime
import com.loopa.ui.theme.SlabLilac
import com.loopa.ui.theme.SlabOrange
import com.loopa.ui.theme.SlabPaper
import com.loopa.ui.theme.SlabSky
import com.loopa.ui.theme.SlabMutedInk
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.loopa.ui.components.LoopTrackDialog
import com.loopa.db.MediaItemEntity
import com.loopa.model.TmdbMovie
import com.loopa.model.ChatMessage
import com.loopa.model.AiRecommendationResult
import com.loopa.ui.theme.DmSans
import com.loopa.util.TmdbUrlHelper
import com.loopa.viewmodel.MediaUiState
import com.loopa.viewmodel.MediaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: androidx.navigation.NavController,
    viewModel: MediaViewModel,
    initialView: String = "discover",
    isGuestMode: Boolean = false,
    onLogout: (() -> Unit)? = null,
    onSeeAllCategory: ((SeeAllCategory) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val top10Today by viewModel.top10Today.collectAsState()
    val popularMovies by viewModel.popularMovies.collectAsState()
    val popularTv by viewModel.popularTv.collectAsState()
    val topAnime by viewModel.topAnime.collectAsState()
    val topRatedMovies by viewModel.topRatedMovies.collectAsState()
    val upcomingMovies by viewModel.upcomingMovies.collectAsState()
    val topRatedTv by viewModel.topRatedTv.collectAsState()
    val airingTodayTv by viewModel.airingTodayTv.collectAsState()
    val upcomingAnime by viewModel.upcomingAnime.collectAsState()
    val savedItems by viewModel.savedMediaItems.collectAsState()

    val topAnimeMapped = remember(topAnime) {
        topAnime.take(10).map { anime ->
            val imageUrl = anime.images?.jpg?.largeImageUrl ?: anime.images?.jpg?.imageUrl
            TmdbMovie(
                id = anime.malId,
                title = anime.title,
                name = anime.title,
                posterPath = imageUrl,
                backdropPath = imageUrl,
                releaseDate = "",
                firstAirDate = "",
                voteAverage = anime.score,
                overview = anime.synopsis ?: "",
                mediaType = "anime",
                genreIds = null,
                popularity = null
            )
        }
    }

    val upcomingAnimeMapped = remember(upcomingAnime) {
        upcomingAnime.take(10).map { anime ->
            val imageUrl = anime.images?.jpg?.largeImageUrl ?: anime.images?.jpg?.imageUrl
            TmdbMovie(
                id = anime.malId,
                title = anime.title,
                name = anime.title,
                posterPath = imageUrl,
                backdropPath = imageUrl,
                releaseDate = "",
                firstAirDate = "",
                voteAverage = anime.score,
                overview = anime.synopsis ?: "",
                mediaType = "anime",
                genreIds = null,
                popularity = null
            )
        }
    }

    var activeTrackMovie by remember { mutableStateOf<TmdbMovie?>(null) }
    var hoverMovie by remember { mutableStateOf<TmdbMovie?>(null) }
    var internalSeeAllCategory by remember { mutableStateOf<SeeAllCategory?>(null) }

    val handleSeeAll = { category: SeeAllCategory ->
        if (onSeeAllCategory != null) {
            onSeeAllCategory(category)
        } else {
            internalSeeAllCategory = category
        }
    }


    if (onSeeAllCategory == null && internalSeeAllCategory != null) {
        SeeAllScreen(
            category = internalSeeAllCategory!!,
            onBack = { internalSeeAllCategory = null },
            viewModel = viewModel
        )
        return
    }

    var selectedView by remember {
        mutableStateOf(
            when (initialView) {
                "movies", "series" -> "discover"
                "my_lists" -> "watchlist"
                "ai_recs" -> "ai"
                else -> initialView
            }
        )
    }
    var discoverCategory by remember {
        mutableIntStateOf(
            when (initialView) {
                "movies" -> 1
                "series" -> 2
                else -> 0
            }
        )
    }
    LaunchedEffect(initialView) {
        when (initialView) {
            "movies" -> {
                selectedView = "discover"
                discoverCategory = 1
            }
            "series" -> {
                selectedView = "discover"
                discoverCategory = 2
            }
            "my_lists" -> selectedView = "watchlist"
            "ai_recs" -> selectedView = "ai"
            else -> selectedView = initialView
        }
    }
    var showAccountSheet by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    // Watchlist state
    var watchlistTab by remember { mutableIntStateOf(0) }
    var watchlistQuery by remember { mutableStateOf("") }
    val watchlistTabs = listOf("All", "Movies", "TV Shows", "Anime")
    val filteredWatchlistItems = remember(savedItems, watchlistTab, watchlistQuery) {
        savedItems.filter { item ->
            val matchesTab = when (watchlistTab) {
                1 -> item.mediaType.equals("movie", ignoreCase = true)
                2 -> item.mediaType.equals("tv", ignoreCase = true)
                3 -> item.mediaType.equals("anime", ignoreCase = true)
                else -> true
            }
            val matchesQuery = if (watchlistQuery.isBlank()) true else {
                item.title.contains(watchlistQuery, ignoreCase = true)
            }
            matchesTab && matchesQuery
        }
    }

    // AI Radar state
    val chatHistory by viewModel.chatHistory.collectAsState()
    val isLoadingAiRecs by viewModel.isLoadingAiRecs.collectAsState()
    var aiInputText by remember { mutableStateOf("") }
    LaunchedEffect(selectedView) {
        if (selectedView == "ai") {
            viewModel.fetchAiRecommendations()
        }
    }

    // Data Portability launchers
    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingExportData by remember { mutableStateOf<String?>(null) }
    
    val createJsonFileLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri: android.net.Uri? ->
        if (uri != null && pendingExportData != null) {
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(pendingExportData!!.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.showToast("Watchlist JSON saved to device!")
                } catch (e: Exception) {
                    viewModel.showToast("Save failed: ${e.message}")
                } finally {
                    pendingExportData = null
                }
            }
        }
    }

    val createCsvFileLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: android.net.Uri? ->
        if (uri != null && pendingExportData != null) {
            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(pendingExportData!!.toByteArray(Charsets.UTF_8))
                    }
                    viewModel.showToast("Watchlist CSV saved to device!")
                } catch (e: Exception) {
                    viewModel.showToast("Save failed: ${e.message}")
                } finally {
                    pendingExportData = null
                }
            }
        }
    }

    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val inputStream = context.contentResolver.openInputStream(uri)
                    val content = inputStream?.bufferedReader()?.use { it.readText() } ?: ""
                    if (content.isNotEmpty()) {
                        viewModel.importWatchlistData(
                            content = content,
                            fileName = uri.lastPathSegment,
                            onProgress = { cur, tot, title -> },
                            onComplete = { summary ->
                                viewModel.showToast("Imported ${summary.imported} of ${summary.total} titles")
                            }
                        )
                    }
                } catch (e: Exception) {
                    viewModel.showToast("Import error: ${e.message}")
                }
            }
        }
    }

    val now = remember { Calendar.getInstance() }
    val dateNumeral = remember { SimpleDateFormat("EEE d", Locale.getDefault()).format(now.time) }

    val currentUser = remember {
        try {
            NetworkModule.supabase.auth.currentUserOrNull()
        } catch (_: Exception) {
            null
        }
    }
    val userName = remember(currentUser, isGuestMode) {
        if (isGuestMode || currentUser == null) "GUEST"
        else {
            val email = currentUser.email ?: ""
            if (email.contains("@")) {
                email.substringBefore("@").uppercase().take(12)
            } else if (email.isNotEmpty()) {
                email.uppercase().take(12)
            } else {
                "USER"
            }
        }
    }
    val userEmail = remember(currentUser, isGuestMode) {
        if (isGuestMode || currentUser == null) "guest@loopa.local"
        else currentUser.email ?: "Cloud Synced Account"
    }

    // Search view states
    var searchQuery by remember { mutableStateOf("") }
    var searchCategoryFilter by remember { mutableIntStateOf(0) } // 0: All, 1: Movies, 2: TV Shows, 3: Anime
    val searchState by viewModel.searchState.collectAsState()

    val searchFilteredList = remember(searchState, searchCategoryFilter) {
        when (val s = searchState) {
            is MediaUiState.Success -> {
                s.trending.filter { movie ->
                    when (searchCategoryFilter) {
                        1 -> movie.mediaType == "movie"
                        2 -> movie.mediaType == "tv"
                        3 -> movie.mediaType == "anime" || movie.genreIds?.contains(16) == true
                        else -> true
                    }
                }
            }
            else -> emptyList()
        }
    }
    val searchChunkedList = remember(searchFilteredList) {
        searchFilteredList.chunked(2)
    }

    Box(modifier = Modifier.fillMaxSize().background(SlabInk)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 110.dp)
        ) {
            // ── Lumen Header & Status (Status Bars Safe Padding) ─────────────
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)
                ) {
                    // Top status row (No fake clock overlapping Android system bar)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(SlabLime)
                            )
                            Text(
                                text = "LOOPA MEDIA OS",
                                color = SlabLime,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                letterSpacing = 1.sp
                            )
                        }
                        Text(
                            text = if (isGuestMode) "GUEST LOCAL" else "CLOUD SYNCED",
                            color = SlabPaper.copy(alpha = 0.65f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // Date Header & User Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = dateNumeral.uppercase(),
                                color = SlabPaper,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-1.5).sp,
                                lineHeight = 38.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Universe Curated · 0% Blur",
                                color = SlabMutedInk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // User Pill (Displays real logged-in username: e.g. SECONDARY0)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1F1F24))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(16.dp))
                                .clickable { showAccountSheet = true }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isGuestMode) SlabMutedInk else SlabLime)
                                )
                                Text(
                                    text = userName,
                                    color = SlabPaper,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }

            // ── View 1: DISCOVER (Unified Discover, Movies & Series) ─────────
            if (selectedView == "discover") {
                // Category Filter Pills
                item {
                    val categories = listOf("All", "Movies", "Series", "Anime")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        itemsIndexed(categories) { index, cat ->
                            val isSelected = discoverCategory == index
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isSelected) SlabOrange else Color(0xFF1F1F24))
                                    .border(
                                        width = 2.dp,
                                        color = if (isSelected) SlabInk else Color(0xFF2C2C35),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { discoverCategory = index }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = cat,
                                    color = if (isSelected) SlabInk else SlabPaper,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                }

                // Spotlight Hero
                if (discoverCategory == 0 || discoverCategory == 1) {
                    item {
                        val heroItems = remember(uiState) {
                            when (val s = uiState) {
                                is MediaUiState.Success -> s.trending.filter { it.backdropPath != null || it.posterPath != null }.take(5)
                                else -> emptyList()
                            }
                        }
                        if (heroItems.isNotEmpty()) {
                            HeroCarousel(
                                heroItems = heroItems,
                                viewModel = viewModel,
                                onActiveTrackMovieChange = { activeTrackMovie = it },
                                onHoverMovieChange = { hoverMovie = it }
                            )
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }

                // Trending Row
                if (discoverCategory == 0 || discoverCategory == 1) {
                    item {
                        LoopSectionHeader(
                            title = "Trending Now",
                            highlightPrefix = "Trending",
                            showDivider = false,
                            onSeeAll = {
                                val state = uiState
                                if (state is MediaUiState.Success && state.trending.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Trending", state.trending))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        when (val state = uiState) {
                            is MediaUiState.Loading -> LoadingRow()
                            is MediaUiState.Success -> {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(state.trending.take(10), key = { "trending_${it.id}_${it.mediaType}" }) { movie ->
                                        val imageUrl = TmdbUrlHelper.posterUrl(movie.posterPath, "w342")
                                        HomePosterCard(
                                            title = movie.title ?: movie.name ?: "Unknown",
                                            imageUrl = imageUrl,
                                            mediaType = movie.mediaType ?: "movie",
                                            onClick = { activeTrackMovie = movie },
                                            onLongPress = { hoverMovie = movie },
                                            onRelease = { hoverMovie = null }
                                        )
                                    }
                                }
                            }
                            is MediaUiState.Error -> ErrorRow("Failed to load trending items")
                            else -> {}
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Top 10 Today Row
                if (discoverCategory == 0 || discoverCategory == 1) {
                    item {
                        LoopSectionHeader(
                            title = "Top 10 Today",
                            highlightPrefix = "Top 10",
                            showDivider = false,
                            onSeeAll = {
                                if (top10Today.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Top 10 Today", top10Today))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (top10Today.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                itemsIndexed(top10Today, key = { index, movie -> "top10_${movie.id}_$index" }) { index, movie ->
                                    val imageUrl = TmdbUrlHelper.posterUrl(movie.posterPath, "w342")
                                    Top10PosterCard(
                                        rank = index + 1,
                                        title = movie.title ?: movie.name ?: "Unknown",
                                        imageUrl = imageUrl,
                                        mediaType = movie.mediaType ?: "movie",
                                        onClick = { activeTrackMovie = movie },
                                        onLongPress = { hoverMovie = movie },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Popular Movies
                if (discoverCategory == 0 || discoverCategory == 1) {
                    item {
                        LoopSectionHeader(
                            title = "Popular Movies",
                            highlightPrefix = "Popular",
                            showDivider = false,
                            onSeeAll = {
                                if (popularMovies.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Popular Movies", popularMovies))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (popularMovies.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(popularMovies.take(10), key = { "pop_mov_${it.id}" }) { movie ->
                                    val imageUrl = TmdbUrlHelper.posterUrl(movie.posterPath, "w342")
                                    HomePosterCard(
                                        title = movie.title ?: "Unknown",
                                        imageUrl = imageUrl,
                                        mediaType = "movie",
                                        onClick = { activeTrackMovie = movie },
                                        onLongPress = { hoverMovie = movie },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Popular TV Shows
                if (discoverCategory == 0 || discoverCategory == 2) {
                    item {
                        LoopSectionHeader(
                            title = "Popular TV Shows",
                            highlightPrefix = "Popular",
                            showDivider = false,
                            onSeeAll = {
                                if (popularTv.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Popular TV", popularTv))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (popularTv.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(popularTv.take(10), key = { "pop_tv_${it.id}" }) { tv ->
                                    val imageUrl = TmdbUrlHelper.posterUrl(tv.posterPath, "w342")
                                    HomePosterCard(
                                        title = tv.name ?: tv.title ?: "Unknown",
                                        imageUrl = imageUrl,
                                        mediaType = "tv",
                                        onClick = { activeTrackMovie = tv },
                                        onLongPress = { hoverMovie = tv },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Top Anime Row
                if (discoverCategory == 0 || discoverCategory == 3) {
                    item {
                        LoopSectionHeader(
                            title = "Top Anime",
                            highlightPrefix = "Top",
                            showDivider = false,
                            onSeeAll = {
                                if (topAnime.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Top Anime", mapAnimeListToTmdb(topAnime)))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (topAnime.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(topAnimeMapped, key = { "anime_${it.id}" }) { tmdbEquivalent ->
                                    HomePosterCard(
                                        title = tmdbEquivalent.title ?: "",
                                        imageUrl = tmdbEquivalent.posterPath,
                                        mediaType = "anime",
                                        onClick = { activeTrackMovie = tmdbEquivalent },
                                        onLongPress = { hoverMovie = tmdbEquivalent },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Top Rated Movies
                if (discoverCategory == 0 || discoverCategory == 1) {
                    item {
                        LoopSectionHeader(
                            title = "Top Rated Movies",
                            highlightPrefix = "Top Rated",
                            showDivider = false,
                            onSeeAll = {
                                if (topRatedMovies.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Top Rated Movies", topRatedMovies))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (topRatedMovies.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(topRatedMovies.take(10), key = { "top_mov_${it.id}" }) { movie ->
                                    val imageUrl = TmdbUrlHelper.posterUrl(movie.posterPath, "w342")
                                    HomePosterCard(
                                        title = movie.title ?: "Unknown",
                                        imageUrl = imageUrl,
                                        mediaType = "movie",
                                        onClick = { activeTrackMovie = movie },
                                        onLongPress = { hoverMovie = movie },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Top Rated TV
                if (discoverCategory == 0 || discoverCategory == 2) {
                    item {
                        LoopSectionHeader(
                            title = "Top Rated TV",
                            highlightPrefix = "Top Rated",
                            showDivider = false,
                            onSeeAll = {
                                if (topRatedTv.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Top Rated TV", topRatedTv))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (topRatedTv.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(topRatedTv.take(10), key = { "top_tv_${it.id}" }) { tv ->
                                    val imageUrl = TmdbUrlHelper.posterUrl(tv.posterPath, "w342")
                                    HomePosterCard(
                                        title = tv.name ?: tv.title ?: "Unknown",
                                        imageUrl = imageUrl,
                                        mediaType = "tv",
                                        onClick = { activeTrackMovie = tv },
                                        onLongPress = { hoverMovie = tv },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Upcoming Movies
                if (discoverCategory == 0 || discoverCategory == 1) {
                    item {
                        LoopSectionHeader(
                            title = "Upcoming Movies",
                            highlightPrefix = "Upcoming",
                            showDivider = false,
                            onSeeAll = {
                                if (upcomingMovies.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Upcoming Movies", upcomingMovies))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (upcomingMovies.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(upcomingMovies.take(10), key = { "up_mov_${it.id}" }) { movie ->
                                    val imageUrl = TmdbUrlHelper.posterUrl(movie.posterPath, "w342")
                                    HomePosterCard(
                                        title = movie.title ?: "Unknown",
                                        imageUrl = imageUrl,
                                        mediaType = "movie",
                                        onClick = { activeTrackMovie = movie },
                                        onLongPress = { hoverMovie = movie },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Airing Today TV
                if (discoverCategory == 0 || discoverCategory == 2) {
                    item {
                        LoopSectionHeader(
                            title = "Airing Today TV",
                            highlightPrefix = "Airing Today",
                            showDivider = false,
                            onSeeAll = {
                                if (airingTodayTv.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Airing Today TV", airingTodayTv))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (airingTodayTv.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(airingTodayTv.take(10), key = { "air_tv_${it.id}" }) { tv ->
                                    val imageUrl = TmdbUrlHelper.posterUrl(tv.posterPath, "w342")
                                    HomePosterCard(
                                        title = tv.name ?: tv.title ?: "Unknown",
                                        imageUrl = imageUrl,
                                        mediaType = "tv",
                                        onClick = { activeTrackMovie = tv },
                                        onLongPress = { hoverMovie = tv },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Upcoming Anime
                if (discoverCategory == 0 || discoverCategory == 3) {
                    item {
                        LoopSectionHeader(
                            title = "Upcoming Anime",
                            highlightPrefix = "Upcoming",
                            showDivider = false,
                            onSeeAll = {
                                if (upcomingAnime.isNotEmpty()) {
                                    handleSeeAll(SeeAllCategory("Upcoming Anime", mapAnimeListToTmdb(upcomingAnime)))
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        if (upcomingAnime.isEmpty()) {
                            LoadingRow()
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(upcomingAnimeMapped, key = { "up_anime_${it.id}" }) { tmdbEquivalent ->
                                    HomePosterCard(
                                        title = tmdbEquivalent.title ?: "",
                                        imageUrl = tmdbEquivalent.posterPath,
                                        mediaType = "anime",
                                        onClick = { activeTrackMovie = tmdbEquivalent },
                                        onLongPress = { hoverMovie = tmdbEquivalent },
                                        onRelease = { hoverMovie = null }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }

            // ── View 2: SEARCH (Dedicated First-Class View) ──────────────────
            if (selectedView == "search") {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(
                            text = "SEARCH UNIVERSE",
                            color = SlabSky,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "Find films, television series & anime across the universe",
                            color = SlabPaper.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(14.dp))

                        // 58dp Paper Search Slab
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(SlabPaper)
                                .border(2.dp, SlabInk, RoundedCornerShape(22.dp))
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search",
                                    tint = SlabInk,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        viewModel.search(it)
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = SlabInk,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    cursorBrush = SolidColor(SlabInk),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { innerTextField ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search movies, series, anime...",
                                                color = SlabInk.copy(alpha = 0.55f),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        innerTextField()
                                    }
                                )
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = "Clear",
                                        tint = SlabInk,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clickable {
                                                searchQuery = ""
                                                viewModel.search("")
                                            }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Search Category Filter Pills
                        val searchFilterTabs = listOf("All", "Movies", "TV Shows", "Anime")
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            itemsIndexed(searchFilterTabs) { idx, tab ->
                                val isSelected = searchCategoryFilter == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSelected) SlabSky else Color(0xFF1F1F24))
                                        .border(
                                            width = 2.dp,
                                            color = if (isSelected) SlabInk else Color(0xFF2C2C35),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clickable { searchCategoryFilter = idx }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = tab,
                                        color = if (isSelected) SlabInk else SlabPaper,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Quick Mood / Genre Discovery Tags
                        val moodTags = listOf(
                            "🚀 Sci-Fi",
                            "⚡ Cyberpunk",
                            "🕵️ Noir",
                            "⚔️ Anime Action",
                            "🧠 Mindbenders",
                            "🍿 Adrenaline"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            items(moodTags) { tag ->
                                val cleanQuery = tag.substringAfter(" ")
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF1F1F24))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(14.dp))
                                        .clickable {
                                            searchQuery = cleanQuery
                                            viewModel.search(cleanQuery)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(text = tag, color = SlabPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                }

                // Search Results or Empty State
                if (searchQuery.isBlank()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF1F1F24))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(22.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(SlabSky),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = null, tint = SlabInk, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "TYPE TO SEARCH THE UNIVERSE",
                                    color = SlabPaper,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Enter any keyword above or tap a mood tag to browse movies, TV series, or anime.",
                                    color = SlabMutedInk,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    when (val s = searchState) {
                        is MediaUiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = SlabSky, modifier = Modifier.size(32.dp))
                                }
                            }
                        }
                        is MediaUiState.Error -> {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Error searching: ${s.message}", color = Color(0xFFFF5A5A), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        is MediaUiState.Success -> {
                            if (searchFilteredList.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "NO MATCHES FOUND FOR \"$searchQuery\"",
                                            color = SlabMutedInk,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            } else {
                                items(searchChunkedList) { pair ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { movie ->
                                            val imageUrl = TmdbUrlHelper.posterUrl(movie.posterPath, "w342")
                                            Box(modifier = Modifier.weight(1f)) {
                                                HomePosterCard(
                                                    title = movie.title ?: movie.name ?: "Unknown",
                                                    imageUrl = imageUrl,
                                                    mediaType = movie.mediaType ?: "movie",
                                                    onClick = { activeTrackMovie = movie },
                                                    onLongPress = { hoverMovie = movie },
                                                    onRelease = { hoverMovie = null }
                                                )
                                            }
                                        }
                                        if (pair.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                        else -> {}
                    }
                }
            }

            // ── View 3: WATCHLIST (First-Class Lumen Screen) ──────────────────
            if (selectedView == "watchlist") {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        // Watchlist Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "MY WATCHLIST",
                                    color = SlabPaper,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.5).sp
                                )
                                Text(
                                    text = "${filteredWatchlistItems.size} TITLES TRACKED",
                                    color = SlabLime,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Filter Pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            watchlistTabs.forEachIndexed { index, tabName ->
                                val isActive = watchlistTab == index
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isActive) SlabLime else Color(0xFF1F1F24))
                                        .border(
                                            2.dp,
                                            if (isActive) SlabInk else Color(0xFF2C2C35),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { watchlistTab = index }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = tabName,
                                        color = if (isActive) SlabInk else SlabPaper,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Filter search slab
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1F1F24))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = SlabMutedInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                androidx.compose.foundation.text.BasicTextField(
                                    value = watchlistQuery,
                                    onValueChange = { watchlistQuery = it },
                                    singleLine = true,
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        color = SlabPaper,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { innerTextField ->
                                        if (watchlistQuery.isEmpty()) {
                                            Text(
                                                "Filter tracked titles...",
                                                color = SlabMutedInk,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        innerTextField()
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                }

                if (filteredWatchlistItems.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF1F1F24))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(22.dp))
                                .padding(vertical = 40.dp, horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (savedItems.isEmpty()) "Your watchlist is empty" else "No matching titles found",
                                    color = SlabPaper,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Add movies and TV shows from Discover to track progress",
                                    color = SlabMutedInk,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(14.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SlabOrange)
                                        .border(1.5.dp, SlabInk, RoundedCornerShape(14.dp))
                                        .clickable { selectedView = "discover" }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "EXPLORE DISCOVER",
                                        color = SlabInk,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Full 2-column Grid of Physical Media Ticket Cards
                    items(filteredWatchlistItems.chunked(2), key = { pair -> "wl_row_${pair.first().id}_${pair.first().mediaType}" }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { item ->
                                val tmdbEquiv = remember(item) {
                                    TmdbMovie(
                                        id = item.id,
                                        title = item.title,
                                        name = item.title,
                                        posterPath = item.imageUrl,
                                        backdropPath = item.imageUrl,
                                        releaseDate = item.date ?: "",
                                        firstAirDate = "",
                                        voteAverage = item.score,
                                        overview = "",
                                        mediaType = item.mediaType,
                                        genreIds = null,
                                        popularity = null
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    LumenWatchlistCard(
                                        item = item,
                                        onClick = { activeTrackMovie = tmdbEquiv }
                                    )
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // ── View 5: AI RADAR (First-Class Lumen Concierge) ───────────────
            if (selectedView == "ai") {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "LOOPA AI RADAR",
                                    color = SlabLilac,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.5).sp
                                )
                                Text(
                                    text = "Deep neural engine recommendations tailored to you",
                                    color = SlabPaper.copy(alpha = 0.75f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1F1F24))
                                    .border(1.5.dp, Color(0xFF2C2C35), CircleShape)
                                    .clickable { viewModel.clearAiChat() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "New Chat", tint = SlabPaper, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Mood prompt chips
                        val prompts = listOf(
                            "🚀 Sci-Fi Odyssey",
                            "⚡ 90s Cyberpunk",
                            "🕵️ Nordic Noir",
                            "🌌 Mindbenders",
                            "⏱️ Quick Thrillers"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            items(prompts) { p ->
                                val cleanPrompt = when (p) {
                                    "🚀 Sci-Fi Odyssey" -> "Recommend mind-bending cosmic sci-fi movies like Interstellar and Arrival"
                                    "⚡ 90s Cyberpunk" -> "Suggest gritty, acclaimed 90s anime thrillers with legendary animation"
                                    "🕵️ Nordic Noir" -> "Gritty atmospheric Nordic noir crime shows with deep mysteries"
                                    "🌌 Mindbenders" -> "Clever psychological thrillers with shocking third-act plot twists"
                                    else -> "Fast-paced adrenaline action movies that clock in under 100 minutes"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF1F1F24))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(14.dp))
                                        .clickable { viewModel.sendAiChatMessage(cleanPrompt) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(text = p, color = SlabPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                }

                // Chat Log Messages
                if (chatHistory.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color(0xFF1F1F24))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(22.dp))
                                .padding(20.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(SlabLilac),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = SlabInk, modifier = Modifier.size(14.dp))
                                }
                                Text("LOOPA AI", color = SlabLilac, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Hello! Tap any prompt above or type what you're in the mood for. I'll discover the best matching movies, TV series, or anime for your taste.",
                                color = SlabPaper,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    items(chatHistory) { msg ->
                        LumenChatMessageItem(
                            message = msg,
                            onMovieClick = { movie -> activeTrackMovie = movie },
                            viewModel = viewModel
                        )
                    }
                }

                if (isLoadingAiRecs) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF19191E))
                                .border(1.5.dp, SlabLime, RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(color = SlabLime, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("Loopa neural engine is curating recommendations...", color = SlabLime, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // AI Chat Input Bar
                item {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1F1F24))
                            .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.foundation.text.BasicTextField(
                                value = aiInputText,
                                onValueChange = { aiInputText = it },
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    color = SlabPaper,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.weight(1f),
                                decorationBox = { innerTextField ->
                                    if (aiInputText.isEmpty()) {
                                        Text(
                                            "e.g. 'I want a scary sci-fi movie like Alien'",
                                            color = SlabMutedInk,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    innerTextField()
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SlabLilac)
                                    .clickable {
                                        if (aiInputText.isNotBlank()) {
                                            viewModel.sendAiChatMessage(aiInputText.trim())
                                            aiInputText = ""
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = "Send", tint = SlabInk, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        } // end LazyColumn

        // ── Floating Tactile Slab Dock ──────────────────────────────────────
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF19191E))
                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(32.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val navItems = listOf(
                    Triple("discover", "Discover", Icons.Filled.Explore),
                    Triple("search", "Search", Icons.Filled.Search),
                    Triple("watchlist", "Watchlist", Icons.Filled.Bookmark),
                    Triple("ai", "AI Radar", Icons.Filled.AutoAwesome)
                )
                navItems.forEach { (key, label, icon) ->
                    val isActive = selectedView == key
                    val activeColor = when (key) {
                        "discover" -> SlabOrange
                        "search" -> SlabSky
                        "watchlist" -> SlabPaper
                        else -> SlabLilac
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isActive) activeColor else Color.Transparent)
                            .border(
                                width = if (isActive) 1.5.dp else 0.dp,
                                color = if (isActive) SlabInk else Color.Transparent,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { selectedView = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isActive) SlabInk else SlabMutedInk,
                                modifier = Modifier.size(16.dp)
                            )
                            if (isActive) {
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = label,
                                    color = SlabInk,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── Track Dialog ───────────────────────────────────────────────────
        // Pause/resume hero carousel based on dialog state
        LaunchedEffect(activeTrackMovie) {
            viewModel.setDetailOpen(activeTrackMovie != null)
        }

        // ── Unified Media Detail Sheet ──────────────────────────────────────
        activeTrackMovie?.let { movie ->
            MediaDetailSheet(
                initialMovie = movie,
                viewModel = viewModel,
                onDismiss = {
                    activeTrackMovie = null
                    hoverMovie = null
                }
            )
        }

        // ── Tactile Account & Data Portability Sheet ────────────────────────
        if (showAccountSheet) {
            ModalBottomSheet(
                onDismissRequest = { showAccountSheet = false },
                containerColor = Color(0xFF19191E),
                scrimColor = Color.Black.copy(alpha = 0.7f),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 8.dp)
                            .width(42.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF33333E))
                    )
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 10.dp)
                        .padding(bottom = 36.dp)
                ) {
                    // User Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(SlabOrange)
                                .border(2.dp, SlabInk, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Account",
                                tint = SlabInk,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = userName,
                                    color = SlabPaper,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isGuestMode) Color(0xFF2C2C35) else SlabLime)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isGuestMode) "OFFLINE" else "CLOUD SYNCED",
                                        color = if (isGuestMode) SlabPaper else SlabInk,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            Text(
                                text = userEmail,
                                color = SlabMutedInk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    // Sync & Sign Out Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(SlabOrange)
                                .border(2.dp, SlabInk, RoundedCornerShape(16.dp))
                                .clickable {
                                    coroutineScope.launch {
                                        viewModel.syncData()
                                        viewModel.showToast("Cloud Sync Complete")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = SlabInk, modifier = Modifier.size(16.dp))
                                Text("SYNC NOW", color = SlabInk, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF141414))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(16.dp))
                                .clickable {
                                    showAccountSheet = false
                                    onLogout?.invoke()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isGuestMode) "SIGN IN / JOIN" else "SIGN OUT",
                                color = if (isGuestMode) SlabLime else Color(0xFFFF5A5A),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    // Data Portability Slab
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF141414))
                            .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(22.dp))
                            .padding(18.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("DATA PORTABILITY", color = SlabLime, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                    Text("Export or restore your watchlist library", color = SlabMutedInk, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Icon(Icons.Filled.FileDownload, contentDescription = null, tint = SlabLime, modifier = Modifier.size(20.dp))
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Export JSON
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF1F1F24))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                        .clickable {
                                            coroutineScope.launch {
                                                pendingExportData = viewModel.getWatchlistExportJSON()
                                                createJsonFileLauncher.launch("loopa_watchlist_${System.currentTimeMillis()}.json")
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("JSON", color = SlabPaper, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }

                                // Export CSV
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF1F1F24))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                        .clickable {
                                            coroutineScope.launch {
                                                pendingExportData = viewModel.getWatchlistExportCSV()
                                                createCsvFileLauncher.launch("loopa_watchlist_${System.currentTimeMillis()}.csv")
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("CSV", color = SlabPaper, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }

                                // Import
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF1F1F24))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                        .clickable {
                                            importLauncher.launch("*/*")
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("IMPORT", color = SlabLime, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LumenWatchlistCard(
    item: MediaItemEntity,
    onClick: () -> Unit
) {
    val posterImg = item.imageUrl?.let {
        if (it.startsWith("http")) it else TmdbUrlHelper.posterUrl(it, "w342")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF141414))
            .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(20.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .background(Color(0xFF19191E))
        ) {
            if (posterImg != null) {
                AsyncImage(
                    model = posterImg,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top Badges Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if ((item.score ?: 0.0) > 0.0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.8f))
                            .border(1.dp, SlabOrange, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = SlabOrange, modifier = Modifier.size(9.dp))
                            Text(String.format(Locale.US, "%.1f", item.score ?: 0.0), color = SlabPaper, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                } else {
                    Spacer(Modifier.size(1.dp))
                }

                val (badgeBg, badgeText, badgeColor) = when (item.listName) {
                    "Watched" -> Triple(SlabLime, "WATCHED", SlabInk)
                    "Watching" -> Triple(SlabOrange, "WATCHING", SlabInk)
                    else -> Triple(Color(0xFF2C2C35), item.listName.uppercase(), SlabPaper)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(badgeText, color = badgeColor, fontSize = 8.sp, fontWeight = FontWeight.Black)
                }
            }

            // Bottom Type Tag
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.75f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = item.mediaType.uppercase(),
                    color = SlabPaper,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        // Title text slab
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = item.title,
                color = SlabPaper,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val dateStr = item.date ?: ""
            if (dateStr.isNotEmpty()) {
                Text(
                    text = dateStr.take(4),
                    color = SlabMutedInk,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun LumenChatMessageItem(
    message: com.loopa.model.ChatMessage,
    onMovieClick: (TmdbMovie) -> Unit,
    viewModel: MediaViewModel
) {
    val isUser = message.role == "user"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (!isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(SlabLilac),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = SlabInk, modifier = Modifier.size(11.dp))
                }
                Text("LOOPA AI", color = SlabLilac, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }

        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (isUser) Color(0xFF141414) else Color(0xFF1F1F24))
                .border(
                    2.dp,
                    if (isUser) SlabOrange else Color(0xFF2C2C35),
                    RoundedCornerShape(18.dp)
                )
                .padding(14.dp)
        ) {
            Text(
                text = message.text,
                color = SlabPaper,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Recommendations
        if (message.recommendations.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(message.recommendations) { rec ->
                    val tmdbEquiv = TmdbMovie(
                        id = rec.title.hashCode(),
                        title = rec.title,
                        name = rec.title,
                        posterPath = rec.imageUrl,
                        backdropPath = rec.imageUrl,
                        releaseDate = rec.releaseYear ?: "",
                        firstAirDate = "",
                        voteAverage = 8.5,
                        overview = rec.reasoning ?: "",
                        mediaType = rec.mediaType,
                        genreIds = null,
                        popularity = null
                    )
                    Column(
                        modifier = Modifier
                            .width(180.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF1F1F24))
                            .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(18.dp))
                            .padding(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF141414))
                                .clickable { onMovieClick(tmdbEquiv) }
                        ) {
                            if (!rec.imageUrl.isNullOrEmpty()) {
                                AsyncImage(
                                    model = rec.imageUrl,
                                    contentDescription = rec.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = rec.title,
                            color = SlabPaper,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${rec.releaseYear ?: ""} · ${rec.mediaType.uppercase()}",
                            color = SlabMutedInk,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (!rec.reasoning.isNullOrEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF141414))
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = rec.reasoning,
                                    color = SlabPaper.copy(alpha = 0.8f),
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun mapAnimeListToTmdb(animeList: List<com.loopa.model.JikanAnime>): List<TmdbMovie> {
    return animeList.map { anime ->
        val imageUrl = anime.images?.jpg?.largeImageUrl ?: anime.images?.jpg?.imageUrl
        TmdbMovie(
            id = anime.malId,
            title = anime.title,
            name = anime.title,
            posterPath = imageUrl,
            backdropPath = imageUrl,
            releaseDate = "",
            firstAirDate = "",
            voteAverage = anime.score,
            overview = anime.synopsis ?: "",
            mediaType = "anime",
            genreIds = null,
            popularity = null
        )
    }
}

// ── HeroCarousel Composable ──────────────────────────────────────────────────
@Composable
fun HeroCarousel(
    heroItems: List<TmdbMovie>,
    viewModel: MediaViewModel,
    onActiveTrackMovieChange: (TmdbMovie) -> Unit,
    onHoverMovieChange: (TmdbMovie?) -> Unit
) {
    // Collect here so only HeroCarousel recomposes when detail sheet opens/closes,
    // not the entire HomeScreen LazyColumn.
    val isDetailOpen by viewModel.isDetailOpen.collectAsState()
    var currentHeroIndex by remember { mutableIntStateOf(0) }

    if (heroItems.isNotEmpty()) {
        LaunchedEffect(heroItems, isDetailOpen) {
            while (true) {
                kotlinx.coroutines.delay(5000)
                // Don't advance carousel while a detail dialog is open
                if (!isDetailOpen) {
                    currentHeroIndex = (currentHeroIndex + 1) % heroItems.size
                }
            }
        }
    }

    val heroItem = heroItems.getOrNull(currentHeroIndex)

    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(540.dp)  // Cinematic Hero Height
            .background(Loopa.Surface)
            .pointerInput(heroItems) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragOffsetX < -50f && heroItems.isNotEmpty()) {
                            currentHeroIndex = (currentHeroIndex + 1) % heroItems.size
                        } else if (dragOffsetX > 50f && heroItems.isNotEmpty()) {
                            currentHeroIndex = (currentHeroIndex - 1 + heroItems.size) % heroItems.size
                        }
                        dragOffsetX = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragOffsetX += dragAmount
                    }
                )
            }
    ) {
        androidx.compose.animation.Crossfade(
            targetState = heroItem,
            animationSpec = androidx.compose.animation.core.tween(1000),
            label = "hero_carousel_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { item ->
            if (item != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val imageUrl = (item.backdropPath ?: item.posterPath)?.let {
                        TmdbUrlHelper.backdropUrl(it, "w780")
                    }
                    if (imageUrl != null) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            alpha = 0.85f
                        )
                    }

                    // Multi-zone cinematic gradient
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Loopa.Base.copy(alpha = 0.40f),
                                        0.18f to Color.Transparent,
                                        0.50f to Color.Transparent,
                                        0.76f to Loopa.Base.copy(alpha = 0.70f),
                                        1.00f to Loopa.Base
                                    )
                                )
                            )
                    )

                    // Left-side vignette for text contrast
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Loopa.Base.copy(alpha = 0.78f),
                                        0.48f to Color.Transparent
                                    )
                                )
                            )
                    )

                    // Content overlay — bottom-aligned, left-padded
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 20.dp, end = 40.dp, bottom = 24.dp, top = 70.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        // Metadata row — ★ Rating · Year · Type · 4K UHD · DOLBY
                        val year = (item.releaseDate ?: item.firstAirDate)?.take(4)
                        val mediaType = (item.mediaType ?: if (item.name != null) "TV" else "MOVIE").uppercase()
                        val rating = item.voteAverage?.takeIf { it > 0.0 }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            if (rating != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(Loopa.PillShape)
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .border(1.dp, Loopa.Gold.copy(alpha = 0.4f), Loopa.PillShape)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = Loopa.Gold,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = String.format("%.1f", rating),
                                            color = Loopa.Gold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            if (!year.isNullOrBlank()) {
                                Text(year, color = Loopa.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            if (mediaType.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(mediaType, color = Loopa.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text("4K UHD", color = Color.White.copy(alpha = 0.9f), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, Loopa.Cyan.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text("DOLBY", color = Loopa.Cyan, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        // Hero Title — 44sp ExtraBold, tight tracking
                        Text(
                            text = item.title ?: item.name ?: "Loopa",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 44.sp,
                            color = Loopa.TextPrimary,
                            lineHeight = 48.sp,
                            letterSpacing = (-1.5).sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Synopsis Overview Snippet
                        if (!item.overview.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.overview,
                                color = Loopa.TextSecondary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        // Dual CTA: Primary Track + Ghost More Info
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LoopButton(
                                text = "Track This",
                                onClick = { onActiveTrackMovieChange(item) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            LoopButton(
                                text = "More Info",
                                isSecondary = true,
                                onClick = { onActiveTrackMovieChange(item) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Info,
                                        contentDescription = null,
                                        tint = Loopa.TextPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        // Carousel pagination dots
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            heroItems.indices.forEach { i ->
                                val isActive = i == currentHeroIndex
                                Box(
                                    Modifier
                                        .height(6.dp)
                                        .width(if (isActive) 26.dp else 6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (isActive) Loopa.Amber
                                            else Loopa.TextMuted.copy(alpha = 0.4f)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Small helper composables ──────────────────────────────────────────────────

@Composable
fun LoadingRow() {
    Box(modifier = Modifier.fillMaxWidth().height(195.dp), contentAlignment = Alignment.Center) {
        Text("Loading…", color = Loopa.TextMuted, fontSize = 13.sp)
    }
}

@Composable
fun ErrorRow(msg: String) {
    Box(modifier = Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
        Text(msg, color = Loopa.Error, fontSize = 13.sp)
    }
}

@Composable
fun HomePosterCard(
    title: String,
    imageUrl: String?,
    mediaType: String,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    onRelease: (() -> Unit)? = null
) {
    LoopPosterCard(
        title = title,
        imageUrl = imageUrl,
        mediaType = mediaType,
        onClick = onClick,
        onLongPress = onLongPress,
        onRelease = onRelease,
        modifier = Modifier.width(130.dp)
    )
}

// Top 10 Poster Card with giant monumental rank number & Cineby ribbon
@Composable
fun Top10PosterCard(
    rank: Int,
    title: String,
    imageUrl: String?,
    mediaType: String,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    onRelease: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier.width(172.dp)
    ) {
        // Monumental Slab Rank Numeral (Lumen Grotesque Style)
        val rankColor = if (rank <= 3) Loopa.Amber else Loopa.Raised
        Text(
            text = rank.toString(),
            fontSize = 124.sp,
            fontWeight = FontWeight.ExtraBold,
            color = rankColor,
            lineHeight = 95.sp,
            letterSpacing = (-8).sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-8).dp, y = 14.dp)
        )

        // Poster Card with Slab Top Rank Ribbon
        Box(
            modifier = Modifier
                .padding(start = 44.dp)
                .zIndex(1f)
        ) {
            HomePosterCard(
                title = title,
                imageUrl = imageUrl,
                mediaType = mediaType,
                onClick = onClick,
                onLongPress = onLongPress,
                onRelease = onRelease
            )

            // Solid Slab TOP Rank Ribbon
            val ribbonText = if (rank < 10) "TOP 0$rank" else "TOP $rank"
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(topStart = 22.dp, bottomEnd = 12.dp))
                    .background(if (rank <= 3) Loopa.Amber else Loopa.Surface)
                    .border(
                        2.dp,
                        Loopa.BorderStrong,
                        RoundedCornerShape(topStart = 22.dp, bottomEnd = 12.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = ribbonText,
                    color = if (rank <= 3) Color.White else Loopa.TextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun SlabDrawerHeader(
    title: String,
    subtitle: String,
    backgroundColor: Color,
    isExpanded: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(top = 12.dp, bottom = 14.dp, start = 20.dp, end = 20.dp)
    ) {
        // Slab Grab Bar Pill
        Box(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(SlabInk.copy(alpha = 0.25f))
        )

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = title,
                    color = SlabInk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = subtitle,
                    color = SlabInk.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }

            // Pill Badge indicating expansion state
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isExpanded) SlabInk else SlabInk.copy(alpha = 0.08f))
                    .border(1.5.dp, SlabInk, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isExpanded) "EXPANDED" else "TAP TO OPEN",
                    color = if (isExpanded) backgroundColor else SlabInk,
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}
