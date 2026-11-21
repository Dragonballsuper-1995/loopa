package com.loopa.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.loopa.model.TmdbMovie
import com.loopa.util.TmdbUrlHelper
import com.loopa.viewmodel.MediaViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailSheet(
    initialMovie: TmdbMovie,
    viewModel: MediaViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    // ── History Stack Navigation for Smooth Back Transition ─────────────────
    val history = remember { mutableStateListOf<TmdbMovie>() }

    LaunchedEffect(initialMovie) {
        if (history.isEmpty()) {
            history.add(initialMovie)
        }
    }

    // Intercept back button if user navigated into "More Like This"
    BackHandler(enabled = history.size > 1) {
        history.removeAt(history.lastIndex)
    }

    val currentMovie = history.lastOrNull() ?: initialMovie

    val savedItems by viewModel.savedMediaItems.collectAsState()
    val mediaTypeVal = if (currentMovie.mediaType == "anime") "anime" else currentMovie.mediaType ?: "movie"
    val dbEntry = remember(savedItems, currentMovie.id, mediaTypeVal) {
        savedItems.find { it.id == currentMovie.id && it.mediaType == mediaTypeVal }
    }

    LaunchedEffect(currentMovie.id) {
        viewModel.fetchSimilarItems(currentMovie.id, currentMovie.mediaType)
    }
    val similarItems by viewModel.similarItems.collectAsState()

    var genres by remember(currentMovie.id) { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(currentMovie.id, mediaTypeVal) {
        genres = viewModel.fetchGenres(currentMovie.id, mediaTypeVal)
    }

    var castMembers by remember(currentMovie.id) { mutableStateOf<List<com.loopa.model.TmdbCast>>(emptyList()) }
    LaunchedEffect(currentMovie.id, mediaTypeVal) {
        castMembers = viewModel.fetchCredits(currentMovie.id, mediaTypeVal)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF121318),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2C2C35))
            )
        }
    ) {
        Crossfade(
            targetState = currentMovie,
            animationSpec = tween(300),
            label = "detail_modal_crossfade"
        ) { movie ->
            val title = movie.title ?: movie.name ?: "Unknown"
            val date = movie.releaseDate ?: movie.firstAirDate ?: ""
            val year = date.take(4)
            val backdropUrl = (movie.backdropPath ?: movie.posterPath)?.let {
                TmdbUrlHelper.backdropUrl(it, "w780")
            }
            val posterUrl = if (movie.mediaType == "anime") movie.posterPath else movie.posterPath?.let {
                TmdbUrlHelper.posterUrl(it, "w500")
            }

            val categoryColor = when (mediaTypeVal) {
                "tv" -> Color(0xFFDFFF5E)
                "anime" -> Color(0xFF7FD4FF)
                else -> Color(0xFFFF6A2B)
            }
            val categoryLabel = when (mediaTypeVal) {
                "tv" -> "SERIES"
                "anime" -> "ANIME"
                else -> "MOVIE"
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.93f)
            ) {
                // ── 1. Tactical OS Top Bar ──────────────────────────────────
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF181920))
                            .border(width = 1.dp, color = Color(0xFF2C2C35))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (history.size > 1) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF121318))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(8.dp))
                                        .clickable { history.removeAt(history.lastIndex) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color(0xFFF3F0E8),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF6A2B))
                            )

                            Text(
                                text = "LOOPA // INTEL",
                                color = Color(0xFFF3F0E8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.5.sp
                            )

                            Text(
                                text = "#${movie.id}",
                                color = Color(0xFF8E8A82),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFDFFF5E).copy(alpha = 0.12f))
                                    .border(1.dp, Color(0xFFDFFF5E).copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "● LIVE SIGNAL",
                                    color = Color(0xFFDFFF5E),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1F1F24))
                                    .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(8.dp))
                                    .clickable { onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close",
                                    tint = Color(0xFFF3F0E8),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                // ── 2. Tactical Hero Banner with Backdrop & Poster Inset ─────
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF181920))
                            .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(22.dp))
                    ) {
                        Column {
                            // Backdrop Image
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            ) {
                                if (backdropUrl != null) {
                                    AsyncImage(
                                        model = backdropUrl,
                                        contentDescription = title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        alpha = 0.45f
                                    )
                                } else {
                                    Box(Modifier.fillMaxSize().background(Color(0xFF121318)))
                                }

                                // Dark bottom fade to blend with card body
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colorStops = arrayOf(
                                                    0.0f to Color.Transparent,
                                                    0.5f to Color(0xFF181920).copy(alpha = 0.6f),
                                                    1.0f to Color(0xFF181920)
                                                )
                                            )
                                        )
                                )
                            }

                            // Poster Inset + Info + Actions
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = (-60).dp)
                                    .padding(horizontal = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    // High-Contrast Poster Card
                                    Box(
                                        modifier = Modifier
                                            .size(width = 86.dp, height = 126.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color(0xFF121318))
                                            .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(14.dp))
                                    ) {
                                        if (posterUrl != null) {
                                            AsyncImage(
                                                model = posterUrl,
                                                contentDescription = title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }

                                        // Category Beacon Badge on Poster
                                        Box(
                                            modifier = Modifier
                                                .padding(5.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFF121318).copy(alpha = 0.92f))
                                                .border(1.dp, Color(0xFF2C2C35), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = categoryLabel,
                                                color = categoryColor,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Black,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }

                                    // Right Header Info: Metadata Tags
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        // Badges row
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (movie.voteAverage != null && movie.voteAverage > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0xFF121318))
                                                        .border(1.dp, Color(0xFFDFFF5E).copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Star,
                                                            null,
                                                            tint = Color(0xFFDFFF5E),
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                        Text(
                                                            text = String.format(Locale.US, "%.1f", movie.voteAverage),
                                                            color = Color(0xFFDFFF5E),
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Black
                                                        )
                                                    }
                                                }
                                            }

                                            if (year.isNotBlank()) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0xFF121318))
                                                        .border(1.dp, Color(0xFF2C2C35), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = year,
                                                        color = Color(0xFFC9C5BC),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                }
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFF121318))
                                                    .border(1.dp, Color(0xFF2C2C35), RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            ) {
                                                Text("4K UHD", color = Color(0xFFF3F0E8), fontSize = 9.sp, fontWeight = FontWeight.Black)
                                            }
                                        }

                                        // Title
                                        Text(
                                            text = title,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 20.sp,
                                            color = Color(0xFFF3F0E8),
                                            lineHeight = 24.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))

                                // Tactical Action Buttons Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (dbEntry == null) {
                                        // + Add to Watchlist (Primary Tactical Button)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(0xFFFF6A2B))
                                                .border(2.dp, Color(0xFF121318), RoundedCornerShape(14.dp))
                                                .clickable {
                                                    viewModel.addMediaItem(
                                                        id = movie.id,
                                                        title = title,
                                                        imageUrl = posterUrl ?: backdropUrl,
                                                        date = date,
                                                        score = movie.voteAverage,
                                                        listName = "Watching",
                                                        mediaType = mediaTypeVal
                                                    )
                                                    Toast.makeText(context, "Added to Watchlist (Watching)", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.Add,
                                                    contentDescription = null,
                                                    tint = Color(0xFF121318),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "ADD TO WATCHLIST",
                                                    color = Color(0xFF121318),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Black,
                                                    letterSpacing = 0.5.sp
                                                )
                                            }
                                        }
                                    } else {
                                        val isWatching = dbEntry.listName.equals("Watching", ignoreCase = true)
                                        val isWatched = dbEntry.listName.equals("Watched", ignoreCase = true)

                                        // Watching Toggle
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isWatching) Color(0xFFFF6A2B) else Color(0xFF121318))
                                                .border(2.dp, if (isWatching) Color(0xFFFF6A2B) else Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                                .clickable {
                                                    if (!isWatching) {
                                                        viewModel.updateMediaItem(dbEntry.copy(listName = "Watching"), oldItem = dbEntry)
                                                    }
                                                }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "WATCHING",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isWatching) Color(0xFF121318) else Color(0xFF8E8A82)
                                            )
                                        }

                                        // Watched Toggle
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isWatched) Color(0xFFDFFF5E) else Color(0xFF121318))
                                                .border(2.dp, if (isWatched) Color(0xFFDFFF5E) else Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                                .clickable {
                                                    if (!isWatched) {
                                                        viewModel.updateMediaItem(dbEntry.copy(listName = "Watched"), oldItem = dbEntry)
                                                    }
                                                }
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "WATCHED",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (isWatched) Color(0xFF121318) else Color(0xFF8E8A82)
                                            )
                                        }

                                        // Delete from Watchlist
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFF121318))
                                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                                .clickable {
                                                    viewModel.removeMediaItem(dbEntry.id, dbEntry.mediaType)
                                                    Toast.makeText(context, "Removed from Watchlist", Toast.LENGTH_SHORT).show()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Remove",
                                                tint = Color(0xFFFF5252),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    // Share Button
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF121318))
                                            .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                            .clickable {
                                                val shareText = "$title${if (year.isNotBlank()) " ($year)" else ""} - Watch on Loopa OS"
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                clipboard.setPrimaryClip(ClipData.newPlainText("Loopa Media", shareText))
                                                Toast.makeText(context, "Copied title to clipboard", Toast.LENGTH_SHORT).show()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Share,
                                            contentDescription = "Share",
                                            tint = Color(0xFF7FD4FF),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 3. Bento Grid: Synopsis + Specs + Cast ───────────────────
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Bento Card 1: Synopsis & Genres
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF181920))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(20.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF6A2B)))
                                    Text(
                                        text = "SYNOPSIS // OVERVIEW",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFFF6A2B),
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 0.5.sp
                                    )
                                }

                                if (genres.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        genres.take(2).forEach { genre ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFF121318))
                                                    .border(1.dp, Color(0xFF2C2C35), RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = genre,
                                                    fontSize = 9.sp,
                                                    color = Color(0xFFC9C5BC),
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = if (!movie.overview.isNullOrBlank()) movie.overview else "No synopsis overview logged for this signal feed.",
                                color = Color(0xFFC9C5BC),
                                lineHeight = 20.sp,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        // Bento Card 2: 4-Cell Hardware Specs HUD Matrix
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF181920))
                                .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(20.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFDFFF5E)))
                                Text(
                                    text = "SPECS // HARDWARE HUD",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFDFFF5E),
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Cell 1: Video
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF121318))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column {
                                        Text("VIDEO SPEC", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color(0xFF8E8A82), fontFamily = FontFamily.Monospace)
                                        Spacer(Modifier.height(3.dp))
                                        Text("4K UHD HDR", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFFF3F0E8))
                                    }
                                }

                                // Cell 2: Audio
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF121318))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column {
                                        Text("AUDIO SPEC", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color(0xFF8E8A82), fontFamily = FontFamily.Monospace)
                                        Spacer(Modifier.height(3.dp))
                                        Text("DOLBY ATMOS", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFF7FD4FF))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Cell 3: Aspect
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF121318))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column {
                                        Text("ASPECT RATIO", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color(0xFF8E8A82), fontFamily = FontFamily.Monospace)
                                        Spacer(Modifier.height(3.dp))
                                        Text("2.39:1 SCOPE", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFFF3F0E8))
                                    }
                                }

                                // Cell 4: Feed
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF121318))
                                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Column {
                                        Text("SIGNAL FEED", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color(0xFF8E8A82), fontFamily = FontFamily.Monospace)
                                        Spacer(Modifier.height(3.dp))
                                        Text("DIRECT TMDB", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFFDFFF5E))
                                    }
                                }
                            }
                        }

                        // Bento Card 3: Ensemble Cast & Key Roles (Squircle Slabs)
                        if (castMembers.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF181920))
                                    .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFC8B8FF)))
                                        Text(
                                            text = "ENSEMBLE // KEY ROLES",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFC8B8FF),
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                    Text(
                                        text = "VERIFIED CREDITS",
                                        color = Color(0xFF8E8A82),
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(castMembers.take(12)) { cast ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.width(64.dp)
                                        ) {
                                            val profileUrl = cast.profilePath?.let {
                                                TmdbUrlHelper.posterUrl(it, "w185")
                                            }
                                            // Squircle Actor Slab (Lumen-OS signature)
                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color(0xFF121318))
                                                    .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (profileUrl != null) {
                                                    AsyncImage(
                                                        model = profileUrl,
                                                        contentDescription = cast.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Text(
                                                        text = cast.name.take(1),
                                                        color = Color(0xFF8E8A82),
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(5.dp))
                                            Text(
                                                text = cast.name,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFF3F0E8),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!cast.character.isNullOrBlank()) {
                                                Text(
                                                    text = cast.character,
                                                    fontSize = 8.sp,
                                                    color = Color(0xFF8E8A82),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bento Card 4: Personal Intel & Rating Terminal (When In Watchlist)
                        if (dbEntry != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF181920))
                                    .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                var currentRating by remember(dbEntry.userRating) {
                                    mutableIntStateOf(dbEntry.userRating ?: 0)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFDFFF5E)))
                                        Text(
                                            text = "PERSONAL INTEL // RATING",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            color = Color(0xFFDFFF5E),
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 0.5.sp
                                        )
                                    }

                                    // 5 Interactive Stars
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        for (i in 1..5) {
                                            val starScore = i * 2
                                            val isActive = currentRating >= starScore - 1
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = "Rating $starScore",
                                                tint = if (isActive) Color(0xFFDFFF5E) else Color(0xFF2C2C35),
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clickable {
                                                        val newRating = if (currentRating == starScore) 0 else starScore
                                                        currentRating = newRating
                                                        viewModel.updateMediaItem(dbEntry.copy(userRating = if (newRating > 0) newRating else null))
                                                    }
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(thickness = 1.dp, color = Color(0xFF2C2C35))

                                // Personal Notes
                                var notesText by remember(dbEntry.personalNotes) {
                                    mutableStateOf(dbEntry.personalNotes ?: "")
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "TERMINAL NOTES",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFF8E8A82),
                                            fontFamily = FontFamily.Monospace
                                        )

                                        if (notesText != (dbEntry.personalNotes ?: "")) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFFFF6A2B))
                                                    .clickable {
                                                        viewModel.updateMediaItem(dbEntry.copy(personalNotes = notesText.trim()))
                                                        Toast.makeText(context, "Saved Notes", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = "COMMIT",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF121318),
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = notesText,
                                        onValueChange = { notesText = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = {
                                            Text(
                                                "Write tactical notes, review thoughts, timestamp markers...",
                                                color = Color(0xFF8E8A82),
                                                fontSize = 11.sp
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = Color(0xFF121318),
                                            unfocusedContainerColor = Color(0xFF121318),
                                            focusedBorderColor = Color(0xFFFF6A2B),
                                            unfocusedBorderColor = Color(0xFF2C2C35),
                                            focusedTextColor = Color(0xFFF3F0E8),
                                            unfocusedTextColor = Color(0xFFF3F0E8),
                                            cursorColor = Color(0xFFFF6A2B)
                                        ),
                                        minLines = 2,
                                        maxLines = 4
                                    )
                                }
                            }
                        }

                        // Bento Card 5: More Like This (Related Signals)
                        if (similarItems.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF181920))
                                    .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF6A2B)))
                                        Text(
                                            text = "RELATED SIGNALS // MORE LIKE THIS",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            color = Color(0xFFFF6A2B),
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                    Text(
                                        text = "${similarItems.size} SIGNALS",
                                        color = Color(0xFF8E8A82),
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(similarItems.take(8)) { simMovie ->
                                        val simImg = simMovie.posterPath?.let {
                                            TmdbUrlHelper.posterUrl(it, "w342")
                                        }
                                        HomePosterCard(
                                            title = simMovie.title ?: simMovie.name ?: "Unknown",
                                            imageUrl = simImg,
                                            mediaType = simMovie.mediaType ?: "movie",
                                            onClick = {
                                                history.add(simMovie)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(30.dp))
                    }
                }
            }
        }
    }
}
