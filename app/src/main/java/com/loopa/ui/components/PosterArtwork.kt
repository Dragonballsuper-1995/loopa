package com.loopa.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.loopa.app.R
import com.loopa.ui.theme.LoopaThemeTokens

/**
 * Editorial 2:3 poster image component supporting:
 * - Custom expressive clipping shapes
 * - Optional monochrome duotone editorial wash via [duotoneTint]
 * - Coil remote hydration with a clean icon fallback by default ([showFallbackTitleText] = false)
 *   or an optional centered title fallback when [showFallbackTitleText] = true
 */
@Composable
fun LoopaPosterImage(
    remoteUrl: String?,
    title: String,
    contentDescription: String = title,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    duotoneTint: Color? = null,
    showFallbackTitleText: Boolean = false,
    compactFallback: Boolean = false,
) {
    val cleanUrl = remoteUrl?.trim()?.takeIf { it.isNotEmpty() }
    var loadFailed by remember(cleanUrl) { mutableStateOf(false) }

    val grayscaleFilter = remember(duotoneTint) {
        if (duotoneTint != null) {
            val contrast = 1.08f
            val translate = (-0.5f * contrast + 0.5f) * 255f
            val satMatrix = ColorMatrix().apply {
                setToSaturation(0.18f)
            }
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
            satMatrix.timesAssign(contrastMatrix)
            ColorFilter.colorMatrix(satMatrix)
        } else null
    }

    val showFallbackTitle = cleanUrl == null || loadFailed

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (!showFallbackTitle) {
            val duotoneModifier = if (duotoneTint != null) {
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            color = duotoneTint.copy(alpha = 0.42f),
                            blendMode = BlendMode.Multiply,
                        )
                    }
            } else {
                Modifier.fillMaxSize()
            }
            AsyncImage(
                model = cleanUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = grayscaleFilter,
                onError = { loadFailed = true },
                modifier = duotoneModifier,
            )
        } else if (showFallbackTitleText) {
            val displayTitle = title.ifBlank { contentDescription }.ifBlank { "Untitled" }
            val titleStyle = if (compactFallback) {
                MaterialTheme.typography.labelSmall
            } else {
                MaterialTheme.typography.labelLarge
            }
            Text(
                text = displayTitle,
                style = titleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_ms_movie_filter),
                contentDescription = contentDescription.ifBlank { null },
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

/**
 * Convenience overload for URL + boolean duotone flag, resolving the active Color World's duotone tint.
 */
@Composable
fun LoopaPosterImage(
    url: String?,
    duotone: Boolean,
    modifier: Modifier = Modifier,
    title: String = "",
    contentDescription: String = title,
    shape: Shape = RoundedCornerShape(18.dp),
    showFallbackTitleText: Boolean = false,
) {
    val tint = if (duotone) LoopaThemeTokens.expressive.duotoneTint else null
    LoopaPosterImage(
        remoteUrl = url,
        title = title,
        contentDescription = contentDescription,
        modifier = modifier,
        shape = shape,
        duotoneTint = tint,
        showFallbackTitleText = showFallbackTitleText,
    )
}
