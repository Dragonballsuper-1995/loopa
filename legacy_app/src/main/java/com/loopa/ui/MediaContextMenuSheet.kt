package com.loopa.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaContextMenuSheet(
    movie: TmdbMovie,
    viewModel: MediaViewModel,
    onInspectDetails: () -> Unit,
    onSearchSimilar: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val savedItems by viewModel.savedMediaItems.collectAsState()
    val mediaTypeVal = if (movie.mediaType == "anime") "anime" else movie.mediaType ?: "movie"
    val dbEntry = remember(savedItems, movie.id, mediaTypeVal) {
        savedItems.find { it.id == movie.id && it.mediaType == mediaTypeVal }
    }

    val title = movie.title ?: movie.name ?: "Unknown"
    val date = movie.releaseDate ?: movie.firstAirDate ?: ""
    val year = date.take(4)
    val posterUrl = if (movie.mediaType == "anime") movie.posterPath else TmdbUrlHelper.posterUrl(movie.posterPath, "w342")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF14151B),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2C2C35))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Poster + Title + Metadata Badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF181920))
                    .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Poster
                Box(
                    modifier = Modifier
                        .size(width = 52.dp, height = 76.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF121318))
                        .border(1.5.dp, Color(0xFF2C2C35), RoundedCornerShape(10.dp))
                ) {
                    if (posterUrl != null) {
                        AsyncImage(
                            model = posterUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Info Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (catDotColor, catLabel) = when (mediaTypeVal) {
                            "tv" -> Color(0xFFDFFF5E) to "SERIES"
                            "anime" -> Color(0xFF7FD4FF) to "ANIME"
                            else -> Color(0xFFFF6A2B) to "MOVIE"
                        }
                        Box(Modifier.size(6.dp).clip(CircleShape).background(catDotColor))
                        Text(
                            text = catLabel,
                            color = catDotColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                        if (year.isNotBlank()) {
                            Text(
                                text = "· $year",
                                color = Color(0xFF8E8A82),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (movie.voteAverage != null && movie.voteAverage > 0) {
                            Text(
                                text = "· ★ ${String.format("%.1f", movie.voteAverage)}",
                                color = Color(0xFFDFFF5E),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Text(
                        text = title,
                        color = Color(0xFFF3F0E8),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Tactical Actions List
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF181920))
                    .border(2.dp, Color(0xFF2C2C35), RoundedCornerShape(16.dp))
            ) {
                // 1. Inspect Intel (Open Details)
                ContextMenuItem(
                    icon = Icons.Filled.Info,
                    iconColor = Color(0xFFFF6A2B),
                    title = "Inspect Intel",
                    subtitle = "View full dossier, synopsis & credits",
                    onClick = {
                        onDismiss()
                        onInspectDetails()
                    }
                )

                HorizontalDivider(thickness = 1.dp, color = Color(0xFF2C2C35))

                // 2. Watchlist Toggle
                if (dbEntry == null) {
                    ContextMenuItem(
                        icon = Icons.Filled.Add,
                        iconColor = Color(0xFFFF6A2B),
                        title = "Add to Watchlist",
                        subtitle = "Track in Watching list",
                        onClick = {
                            viewModel.addMediaItem(
                                id = movie.id,
                                title = title,
                                imageUrl = posterUrl,
                                date = date,
                                score = movie.voteAverage,
                                listName = "Watching",
                                mediaType = mediaTypeVal
                            )
                            Toast.makeText(context, "Added to Watchlist (Watching)", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    )
                } else {
                    val isWatched = dbEntry.listName.equals("Watched", ignoreCase = true)
                    if (!isWatched) {
                        ContextMenuItem(
                            icon = Icons.Filled.Check,
                            iconColor = Color(0xFFDFFF5E),
                            title = "Mark as Watched",
                            subtitle = "Completed viewing",
                            onClick = {
                                viewModel.updateMediaItem(dbEntry.copy(listName = "Watched"), oldItem = dbEntry)
                                Toast.makeText(context, "Marked as Watched", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                        )
                        HorizontalDivider(thickness = 1.dp, color = Color(0xFF2C2C35))
                    }
                    ContextMenuItem(
                        icon = Icons.Filled.Delete,
                        iconColor = Color(0xFFFF5252),
                        title = "Remove from Watchlist",
                        subtitle = "Delete from library",
                        onClick = {
                            viewModel.removeMediaItem(dbEntry.id, dbEntry.mediaType)
                            Toast.makeText(context, "Removed from Watchlist", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    )
                }

                HorizontalDivider(thickness = 1.dp, color = Color(0xFF2C2C35))

                // 3. Copy Share Info
                ContextMenuItem(
                    icon = Icons.Filled.Share,
                    iconColor = Color(0xFF7FD4FF),
                    title = "Copy Share Info",
                    subtitle = "Copy title & release to clipboard",
                    onClick = {
                        val shareText = "$title${if (year.isNotBlank()) " ($year)" else ""} - Watch on Loopa OS"
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Loopa Media", shareText))
                        Toast.makeText(context, "Copied title to clipboard", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                )

                HorizontalDivider(thickness = 1.dp, color = Color(0xFF2C2C35))

                // 4. Search Similar
                ContextMenuItem(
                    icon = Icons.Filled.Search,
                    iconColor = Color(0xFFDFFF5E),
                    title = "Search in Universe",
                    subtitle = "Find related titles & franchise",
                    onClick = {
                        onDismiss()
                        onSearchSimilar(title)
                    }
                )
            }
        }
    }
}

@Composable
private fun ContextMenuItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF121318))
                .border(1.dp, Color(0xFF2C2C35), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFFF3F0E8),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = Color(0xFF8E8A82),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
