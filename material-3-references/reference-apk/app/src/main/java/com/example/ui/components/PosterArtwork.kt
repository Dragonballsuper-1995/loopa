package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ArtworkKey

@DrawableRes
fun artworkDrawableRes(key: ArtworkKey): Int = when (key) {
    ArtworkKey.HERO_SYNTHWAVE -> R.drawable.img_hero_synthwave_1795425577899
    ArtworkKey.POSTER_ANIME -> R.drawable.img_poster_anime_1795425579313
    ArtworkKey.POSTER_THRILLER -> R.drawable.img_poster_thriller_1795425577421
    ArtworkKey.POSTER_ODYSSEY -> R.drawable.img_poster_odyssey_1795425576584
}

/**
 * Editorial poster image component supporting:
 * - Custom expressive clipping shapes (Stepped Pixel-Arch, Scallop, Circle, Rounded)
 * - Optional ELENA-style monochrome duotone editorial wash via [duotoneTint]
 * - Automatic Coil remote hydration when backend poster URLs are wired
 */
@Composable
fun LoopaPosterImage(
    artworkKey: ArtworkKey,
    contentDescription: String,
    modifier: Modifier = Modifier,
    remoteUrl: String? = null,
    shape: Shape = RoundedCornerShape(22.dp),
    duotoneTint: Color? = null,
) {
    val drawableRes = artworkDrawableRes(artworkKey)
    val grayscaleFilter = remember(duotoneTint) {
        if (duotoneTint != null) {
            val matrix = ColorMatrix().apply {
                setToSaturation(0.18f)
            }
            ColorFilter.colorMatrix(matrix)
        } else null
    }

    Box(modifier = modifier.clip(shape)) {
        if (!remoteUrl.isNullOrBlank()) {
            AsyncImage(
                model = remoteUrl,
                placeholder = painterResource(drawableRes),
                error = painterResource(drawableRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = grayscaleFilter,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Image(
                painter = painterResource(drawableRes),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = grayscaleFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Apply rich editorial duotone multiply/screen glaze matching ELENA's violet photo frame
        if (duotoneTint != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(duotoneTint.copy(alpha = 0.42f)),
            )
        }
    }
}
