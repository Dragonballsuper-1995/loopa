package com.loopa.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loopa.ui.theme.BigShouldersBlackFamily
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.PlayfairDisplayFamily
import com.loopa.ui.theme.SyneDisplayFamily
import com.loopa.ui.theme.expressivePressBounce
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Giant compressed forward-slanted editorial serif wordmark for featured spotlights and detail titles.
 */
@Composable
fun EditorialItalicWordmark(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 42.sp,
    maxLines: Int = 2,
) {
    Text(
        text = text.uppercase(),
        style = TextStyle(
            fontFamily = PlayfairDisplayFamily,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            fontSize = fontSize,
            lineHeight = (fontSize.value * 0.96f).sp,
            letterSpacing = (-1.2).sp,
            lineBreak = LineBreak.Heading,
        ),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.graphicsLayer {
            scaleX = 0.92f
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
        },
    )
}

/**
 * True hollow stroked chunky display typography for milestone headers.
 */
@Composable
fun HollowOutlinedWordmark(
    text: String,
    strokeColor: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 34.sp,
    strokeWidthPx: Float = 3.2f,
    maxLines: Int = 1,
) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = SyneDisplayFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = fontSize,
            lineHeight = (fontSize.value * 0.96f).sp,
            letterSpacing = (-0.5).sp,
            lineBreak = LineBreak.Heading,
            drawStyle = Stroke(
                width = strokeWidthPx,
                join = StrokeJoin.Round,
            ),
        ),
        color = strokeColor,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Animated sinusoidal wavy progress indicator for series/anime progress & AI Vibe loading bars.
 */
@Composable
fun WavyLinearProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.28f),
    height: Dp = 18.dp,
    amplitudeDp: Dp = 3.5.dp,
    wavelengthDp: Dp = 20.dp,
    speedMs: Int = 1650,
    showThumb: Boolean = true,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = LoopaMotion.spatialBouncy(),
        label = "wavy_linear_progress",
    )

    val infinite = rememberInfiniteTransition(label = "wavy_linear_phase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = speedMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy_phase",
    )

    val wavePath = remember { Path() }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val midY = size.height / 2f
        val strokePx = 3.dp.toPx()
        val thumbX = (size.width * animatedProgress).coerceIn(strokePx, (size.width - strokePx).coerceAtLeast(strokePx))

        if (animatedProgress < 0.995f) {
            drawLine(
                color = trackColor,
                start = Offset((thumbX + 6.dp.toPx()).coerceAtMost(size.width), midY),
                end = Offset(size.width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        if (thumbX > 4f) {
            val amplitude = amplitudeDp.toPx()
            val wavelength = wavelengthDp.toPx()
            wavePath.reset()
            var x = 0f
            while (x <= thumbX) {
                val y = midY + sin((x / wavelength) * 2f * PI.toFloat() - phase) * amplitude
                if (x == 0f) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                x += 2.5f
            }
            drawPath(
                path = wavePath,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        if (showThumb) {
            drawLine(
                color = activeColor,
                start = Offset(thumbX, 2.dp.toPx()),
                end = Offset(thumbX, size.height - 2.dp.toPx()),
                strokeWidth = 3.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Subtle living sinusoidal wavy accent divider matching Loopa's M3 Expressive motion language.
 */
@Composable
fun WavyAccentDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
    height: Dp = 10.dp,
    amplitudeDp: Dp = 2.4.dp,
    wavelengthDp: Dp = 24.dp,
    strokeWidthDp: Dp = 2.2.dp,
) {
    val infinite = rememberInfiniteTransition(label = "wavy_divider")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavy_divider_phase",
    )

    val dividerPath = remember { Path() }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val midY = size.height / 2f
        val ampPx = amplitudeDp.toPx()
        val wavePx = wavelengthDp.toPx()
        dividerPath.reset()
        var x = 0f
        while (x <= size.width) {
            val y = midY + sin((x / wavePx) * 2f * PI.toFloat() - phase) * ampPx
            if (x == 0f) dividerPath.moveTo(x, y) else dividerPath.lineTo(x, y)
            x += 3f
        }
        drawPath(
            path = dividerPath,
            color = color,
            style = Stroke(width = strokeWidthDp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * Playful slanted reaction sticker for celebratory milestones and vibe mode badges.
 */
@Composable
fun SlantedStickerBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = LoopaThemeTokens.expressive.stickerBg,
    contentColor: Color = LoopaThemeTokens.expressive.onSticker,
    rotationDegrees: Float = -6f,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        shadowElevation = 4.dp,
        modifier = modifier.rotate(rotationDegrees),
    ) {
        Text(
            text = text.uppercase(),
            style = TextStyle(
                fontFamily = BigShouldersBlackFamily,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                fontSize = 22.sp,
                letterSpacing = 1.2.sp,
            ),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

/**
 * Pill-in-Pill Segmented Toggle for dual-mode switches (Fast/AI Vibe, List/Grid, Yes/No)
 * with a bouncy sliding spring pill indicator and 48dp touch targets.
 */
@Composable
fun PillInPillToggle(
    leftLabel: String,
    rightLabel: String,
    leftSelected: Boolean,
    onSelectLeft: () -> Unit,
    onSelectRight: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    activePillColor: Color = MaterialTheme.colorScheme.primary,
    activeContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    inactiveContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    leftTestTag: String = "pill_toggle_left",
    rightTestTag: String = "pill_toggle_right",
) {
    val density = LocalDensity.current
    val activeIdx = if (leftSelected) 0 else 1
    val itemBounds = remember { mutableStateMapOf<Int, Triple<Float, Float, Float>>() }
    val indicatorX = remember { Animatable(0f) }
    val indicatorWidth = remember { Animatable(0f) }
    val indicatorHeight = remember { Animatable(0f) }
    var hasSnapped by remember { mutableStateOf(false) }
    val activeBounds = itemBounds[activeIdx]

    LaunchedEffect(activeIdx, activeBounds) {
        val (targetX, targetW, targetH) = activeBounds ?: return@LaunchedEffect
        if (!hasSnapped) {
            indicatorX.snapTo(targetX)
            indicatorWidth.snapTo(targetW)
            indicatorHeight.snapTo(targetH)
            hasSnapped = true
        } else {
            val slideSpring = spring<Float>(dampingRatio = 0.50f, stiffness = 430f)
            val widthSpring = spring<Float>(dampingRatio = 0.56f, stiffness = 460f)
            launch { indicatorX.animateTo(targetX, slideSpring) }
            launch { indicatorWidth.animateTo(targetW, widthSpring) }
            indicatorHeight.snapTo(targetH)
        }
    }

    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) {
        Box(
            modifier = Modifier.padding(4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (hasSnapped && indicatorWidth.value > 0f && indicatorHeight.value > 0f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(indicatorX.value.roundToInt(), 0) }
                        .width(with(density) { indicatorWidth.value.toDp() })
                        .height(with(density) { indicatorHeight.value.toDp() })
                        .clip(CircleShape)
                        .background(activePillColor),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                listOf(
                    Triple(leftLabel, leftSelected, onSelectLeft to leftTestTag),
                    Triple(rightLabel, !leftSelected, onSelectRight to rightTestTag),
                ).forEachIndexed { idx, (label, selected, pair) ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val fallbackBg = if (!hasSnapped && selected) activePillColor else Color.Transparent
                    val fg by animateColorAsState(
                        targetValue = if (selected) activeContentColor else inactiveContentColor,
                        animationSpec = LoopaMotion.effectsSnappy(),
                        label = "pill_toggle_fg",
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .onGloballyPositioned { coords ->
                                val next = Triple(
                                    coords.positionInParent().x,
                                    coords.size.width.toFloat(),
                                    coords.size.height.toFloat(),
                                )
                                if (itemBounds[idx] != next) {
                                    itemBounds[idx] = next
                                }
                            }
                            .expressivePressBounce(interactionSource, pressedScale = 0.94f)
                            .clip(CircleShape)
                            .background(fallbackBg)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.RadioButton,
                                onClick = pair.first,
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag(pair.second),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Expressive Morphing Polygon Loader smoothly oscillating between clover, bloom, and starburst.
 */
@Composable
fun ExpressiveMorphingPolygonLoader(
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    color: Color = LoopaThemeTokens.expressive.stageBg,
) {
    val infinite = rememberInfiniteTransition(label = "morph_loader")
    val morph by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "morph_depth",
    )
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "morph_rotation",
    )

    val polyPath = remember { Path() }
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = rotation },
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseR = minOf(cx, cy) * 0.78f
        val lobes = 8
        val depth = 0.10f + (0.20f * morph)
        polyPath.reset()
        val samples = 72
        for (i in 0..samples) {
            val t = (i.toFloat() / samples) * (2f * PI.toFloat())
            val r = baseR * (1f + depth * cos(lobes * t))
            val x = cx + r * cos(t)
            val y = cy + r * sin(t)
            if (i == 0) polyPath.moveTo(x, y) else polyPath.lineTo(x, y)
        }
        polyPath.close()
        drawPath(path = polyPath, color = color)
    }
}

/**
 * Unified Loopa M3 Expressive Brand Mark (Variant B: 9.5px tactile loop + 9.5px intersection play).
 * Adapts dynamically to the active Color World's stage and accent tokens.
 */
@Composable
fun LoopaBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    loopColor: Color = LoopaThemeTokens.expressive.onStage,
    cutoutColor: Color = LoopaThemeTokens.expressive.stageBg,
    accentColor: Color = LoopaThemeTokens.expressive.coralFabBg,
) {
    Canvas(modifier = modifier.size(size)) {
        val s = minOf(this.size.width, this.size.height) / 70f
        fun p(v: Float): Float = (v - 19f) * s

        val backPath = Path().apply {
            moveTo(p(36f), p(41f))
            cubicTo(p(24f), p(41f), p(24f), p(67f), p(36f), p(67f))
            cubicTo(p(45f), p(67f), p(51f), p(58f), p(54f), p(54f))
            cubicTo(p(57f), p(50f), p(63f), p(41f), p(72f), p(41f))
            cubicTo(p(84f), p(41f), p(84f), p(67f), p(72f), p(67f))
        }
        val frontPath = Path().apply {
            moveTo(p(36f), p(41f))
            cubicTo(p(45f), p(41f), p(51f), p(50f), p(54f), p(54f))
            cubicTo(p(57f), p(58f), p(63f), p(67f), p(72f), p(67f))
        }
        val triPath = Path().apply {
            moveTo(p(51.07f), p(50.55f))
            lineTo(p(57.97f), p(54f))
            lineTo(p(51.07f), p(57.45f))
            close()
        }

        drawPath(
            path = backPath,
            color = loopColor,
            style = Stroke(width = 9.5f * s, cap = StrokeCap.Round),
        )
        drawPath(
            path = frontPath,
            color = loopColor,
            style = Stroke(width = 9.5f * s, cap = StrokeCap.Round),
        )
        drawPath(path = triPath, color = cutoutColor, style = Fill)
        drawPath(
            path = triPath,
            color = cutoutColor,
            style = Stroke(width = 7.54f * s, join = StrokeJoin.Round),
        )
        drawPath(path = triPath, color = accentColor, style = Fill)
        drawPath(
            path = triPath,
            color = accentColor,
            style = Stroke(width = 2.6f * s, join = StrokeJoin.Round),
        )
    }
}
