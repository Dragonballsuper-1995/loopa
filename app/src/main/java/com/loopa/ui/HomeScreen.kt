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
import com.loopa.ui.theme.DmSans
import com.loopa.util.TmdbUrlHelper
import com.loopa.viewmodel.MediaUiState
import com.loopa.viewmodel.MediaViewModel

@Composable
fun HomeScreen(
    navController: androidx.navigation.NavController,
    viewModel: MediaViewModel,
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

    var activeDrawer by remember { mutableStateOf("watch") }
    val coroutineScope = rememberCoroutineScope()
    val now = remember { Calendar.getInstance() }
    val dateNumeral = remember { SimpleDateFormat("EEE d", Locale.getDefault()).format(now.time) }
    val timeNumeral = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now.time) }

    Box(modifier = Modifier.fillMaxSize().background(SlabInk)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            // ── Lumen Header & Status ────────────────────────────────────────
            item {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    // Top status row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$timeNumeral · loopa os",
                            color = SlabLime,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Cloud Synced",
                            color = SlabPaper.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    // Date Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = dateNumeral,
                                color = SlabPaper,
                                fontSize = 42.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-2).sp,
                                lineHeight = 42.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "22° Sunny · Universe Curated",
                                color = SlabPaper.copy(alpha = 0.6f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // User Pill
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1F1F24))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(16.dp))
                                .clickable { activeDrawer = "system" }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "GUEST",
                                color = SlabPaper,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // 58dp Paper Search Slab
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(SlabPaper)
                            .border(2.dp, SlabInk, RoundedCornerShape(22.dp))
                            .clickable { navController.navigate("search") }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = SlabInk,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Search the web & media...",
                                color = SlabInk.copy(alpha = 0.6f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                }
            }

            // ── 1. Orange Drawer: WATCH ───────────────────────────────────────
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(SlabOrange)
                        .border(2.dp, SlabInk, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                ) {
                    SlabDrawerHeader(
                        title = "WATCH",
                        subtitle = "MOVIES · SPOTLIGHT",
                        backgroundColor = SlabOrange,
                        isExpanded = activeDrawer == "watch",
                        onClick = { activeDrawer = "watch" }
                    )

                    AnimatedVisibility(visible = activeDrawer == "watch") {
                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                            // Spotlight Hero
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

                            // Trending Row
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

                            // Top 10 Today Row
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

                            // Popular Movies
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

                            // Top Rated Movies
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

                            // Upcoming Movies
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
                        }
                    }
                }
            }

            // ── 2. Lime Drawer: SERIES ─────────────────────────────────────────
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-16).dp)
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(SlabLime)
                        .border(2.dp, SlabInk, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                ) {
                    SlabDrawerHeader(
                        title = "SERIES",
                        subtitle = "TV SHOWS · AIRING",
                        backgroundColor = SlabLime,
                        isExpanded = activeDrawer == "series",
                        onClick = { activeDrawer = "series" }
                    )

                    AnimatedVisibility(visible = activeDrawer == "series") {
                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                            // Popular TV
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

                            // Top Rated TV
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

                            // Airing Today TV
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
                        }
                    }
                }
            }

            // ── 3. Sky Drawer: DISCOVER ────────────────────────────────────────
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-32).dp)
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(SlabSky)
                        .border(2.dp, SlabInk, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                ) {
                    SlabDrawerHeader(
                        title = "DISCOVER",
                        subtitle = "ANIME & AI RADAR",
                        backgroundColor = SlabSky,
                        isExpanded = activeDrawer == "discover",
                        onClick = { activeDrawer = "discover" }
                    )

                    AnimatedVisibility(visible = activeDrawer == "discover") {
                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                            // Top Anime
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

                            // Upcoming Anime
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

                            // AI Concierge Prompt Slab
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(SlabInk)
                                    .border(2.dp, SlabInk, RoundedCornerShape(22.dp))
                                    .padding(20.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "Loopa AI Radar",
                                        color = SlabLime,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Personalized intelligent radar across your universe",
                                        color = SlabPaper.copy(alpha = 0.7f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF24242A))
                                                .clickable { navController.navigate("ai") }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text("🚀 Interstellar Sci-Fi", color = SlabPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF24242A))
                                                .clickable { navController.navigate("ai") }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text("⚡ 90s Anime", color = SlabPaper, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── 4. Paper Drawer: SYSTEM ────────────────────────────────────────
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-48).dp)
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                        .background(SlabPaper)
                        .border(2.dp, SlabInk, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                ) {
                    SlabDrawerHeader(
                        title = "SYSTEM",
                        subtitle = "LIST & TOOLS",
                        backgroundColor = SlabPaper,
                        isExpanded = activeDrawer == "system",
                        onClick = { activeDrawer = "system" }
                    )

                    AnimatedVisibility(visible = activeDrawer == "system") {
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
                            // My Watchlist Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "My Watchlist",
                                        color = SlabInk,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "${savedItems.size} titles tracked",
                                        color = SlabInk.copy(alpha = 0.7f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(SlabInk)
                                        .clickable { navController.navigate("watchlist") }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "OPEN FULL LIST",
                                        color = SlabLime,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            // Saved items row or empty state
                            if (savedItems.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(SlabInk.copy(alpha = 0.05f))
                                        .border(2.dp, SlabInk.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Your watchlist is empty. Add titles from Watch or Series.",
                                        color = SlabInk.copy(alpha = 0.7f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(savedItems.take(10), key = { "saved_${it.id}" }) { item ->
                                        val tmdbEquiv = TmdbMovie(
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
                                        val posterImg = item.imageUrl?.let {
                                            if (it.startsWith("http")) it else TmdbUrlHelper.posterUrl(it, "w342")
                                        }
                                        HomePosterCard(
                                            title = item.title,
                                            imageUrl = posterImg,
                                            mediaType = item.mediaType,
                                            onClick = { activeTrackMovie = tmdbEquiv }
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(24.dp))

                            // Account & Cloud Info Box
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(SlabInk)
                                    .padding(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Loopa Cloud Account",
                                            color = SlabOrange,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "Active · Real-time sync",
                                            color = SlabPaper.copy(alpha = 0.7f),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SlabOrange)
                                            .clickable {
                                                coroutineScope.launch {
                                                    viewModel.syncData()
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "SYNC NOW",
                                            color = SlabInk,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(100.dp))
            }
        } // end LazyColumn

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
