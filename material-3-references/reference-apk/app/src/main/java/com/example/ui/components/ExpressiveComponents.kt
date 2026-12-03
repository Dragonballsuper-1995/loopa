package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BigShouldersBlackFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LoopaMotion
import com.example.ui.theme.LoopaThemeTokens
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SyneDisplayFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Giant compressed forward-slanted editorial serif wordmark inspired by ELENA & ELECTRIC SURGE.
 */
@Composable
fun EditorialItalicWordmark(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 52.sp,
    maxLines: Int = 1,
) {
    Text(
        text = text.uppercase(),
        style = TextStyle(
            fontFamily = PlayfairDisplayFamily,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            fontSize = fontSize,
            lineHeight = (fontSize.value * 0.94f).sp,
            letterSpacing = (-1.6).sp,
        ),
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.graphicsLayer {
            scaleX = 0.88f
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
        },
    )
}

/**
 * True hollow stroked chunky display typography inspired by Cardfolio's "Lime Rewards" & "Verde".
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
 * Interactive 12-Wave Organic Scalloped Circular Progress Ring inspired by the "Breathing"
 * aubergine screen in file-2eda62a3973207958e9a2e8cae850771.
 * Tapping the center squircle logs +1 episode with a snappy spring bounce!
 */
@Composable
fun WavyCircularBreathingRing(
    progress: Float,
    centerIcon: ImageVector,
    centerContentDescription: String,
    onCenterClick: () -> Unit,
    modifier: Modifier = Modifier,
    ringSize: Dp = 128.dp,
    waveColor: Color = LoopaThemeTokens.expressive.breathingWave,
    trackColor: Color = LoopaThemeTokens.expressive.breathingWaveTrack,
    centerBg: Color = LoopaThemeTokens.expressive.breathingWave.copy(alpha = 0.22f),
    centerIconTint: Color = LoopaThemeTokens.expressive.breathingWave,
    testTagName: String = "wavy_breathing_ring_button",
) {
    val reducedMotion = LocalReducedMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.06f, 1f),
        animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
        label = "breathing_ring_progress",
    )

    val phase = if (reducedMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "breathing_ring_phase")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI.toFloat()),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "breathing_phase_val",
        ).value
    }

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 9.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = (minOf(cx, cy) - strokePx * 1.15f)
            val amplitude = 4.6.dp.toPx()
            val waves = 12
            val totalSamples = 240

            fun buildWavyArc(endFraction: Float): Path {
                val path = Path()
                val sampleCount = (totalSamples * endFraction).toInt().coerceAtLeast(8)
                for (i in 0..sampleCount) {
                    val frac = i.toFloat() / totalSamples.toFloat()
                    val theta = (frac * 2f * PI.toFloat()) - (PI.toFloat() / 2f)
                    val r = baseR + amplitude * sin(waves * theta + phase)
                    val x = cx + r * cos(theta)
                    val y = cy + r * sin(theta)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                return path
            }

            // Full track ring
            drawPath(
                path = buildWavyArc(1f),
                color = trackColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Active progress wavy arc
            drawPath(
                path = buildWavyArc(animatedProgress),
                color = waveColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        // Tactile center squircle action button
        Surface(
            onClick = onCenterClick,
            shape = RoundedCornerShape(20.dp),
            color = centerBg,
            modifier = Modifier
                .size(56.dp)
                .testTag(testTagName),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = centerIcon,
                    contentDescription = centerContentDescription,
                    tint = centerIconTint,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

/**
 * Animated sinusoidal wavy progress indicator with a tall vertical scrubber thumb
 * inspired by ODETTE's royal cobalt media bar.
 */
@Composable
fun WavyLinearProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = Color.White,
    trackColor: Color = Color.White.copy(alpha = 0.28f),
    height: Dp = 20.dp,
) {
    val reducedMotion = LocalReducedMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = LoopaMotion.spatialQuick(reducedMotion),
        label = "wavy_linear_progress",
    )

    val phase = if (reducedMotion) {
        0f
    } else {
        val infinite = rememberInfiniteTransition(label = "wavy_linear_phase")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI.toFloat()),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavy_phase",
        ).value
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val midY = size.height / 2f
        val strokePx = 3.2.dp.toPx()
        val thumbX = (size.width * animatedProgress).coerceIn(strokePx, size.width - strokePx)

        // Straight unplayed track after thumb
        drawLine(
            color = trackColor,
            start = Offset(thumbX + 6.dp.toPx(), midY),
            end = Offset(size.width, midY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )

        // Sinusoidal animated wave up to thumb
        if (thumbX > 4f) {
            val amplitude = 4.2.dp.toPx()
            val wavelength = 22.dp.toPx()
            val path = Path()
            var x = 0f
            while (x <= thumbX) {
                val y = midY + sin((x / wavelength) * 2f * PI.toFloat() - phase) * amplitude
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += 2.5f
            }
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        // Tall vertical pill scrubber thumb (exact ODETTE & Orchid Sheet signature)
        drawLine(
            color = activeColor,
            start = Offset(thumbX, 2.dp.toPx()),
            end = Offset(thumbX, size.height - 2.dp.toPx()),
            strokeWidth = 3.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Thick Orchid-Mist scrub track with tall vertical royal-violet thumb from top-right of Screenshot 1.
 */
@Composable
fun OrchidScrubberBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = LoopaThemeTokens.expressive.scrubberTrack,
    trackColor: Color = LoopaThemeTokens.expressive.scrubberTrack.copy(alpha = 0.45f),
    thumbColor: Color = LoopaThemeTokens.expressive.scrubberThumb,
) {
    val reducedMotion = LocalReducedMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.02f, 1f),
        animationSpec = LoopaMotion.spatialQuick(reducedMotion),
        label = "orchid_scrubber_progress",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp),
    ) {
        val midY = size.height / 2f
        val trackThickness = 14.dp.toPx()
        val thumbX = (size.width * animatedProgress).coerceIn(10.dp.toPx(), size.width - 10.dp.toPx())
        val gap = 7.dp.toPx()

        // Left active thick pill segment
        if (thumbX - gap > 6f) {
            drawLine(
                color = activeColor,
                start = Offset(trackThickness / 2f, midY),
                end = Offset(thumbX - gap, midY),
                strokeWidth = trackThickness,
                cap = StrokeCap.Round,
            )
        }
        // Right remaining thick pill segment
        if (size.width - (thumbX + gap) > 6f) {
            drawLine(
                color = trackColor,
                start = Offset(thumbX + gap, midY),
                end = Offset(size.width - trackThickness / 2f, midY),
                strokeWidth = trackThickness,
                cap = StrokeCap.Round,
            )
        }
        // Tall vertical plum thumb
        drawLine(
            color = thumbColor,
            start = Offset(thumbX, 2.dp.toPx()),
            end = Offset(thumbX, size.height - 2.dp.toPx()),
            strokeWidth = 4.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Playful oversized slanted reaction sticker inspired by "NICE" in Music Night Out.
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
                fontSize = 24.sp,
                letterSpacing = 1.2.sp,
            ),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
    }
}

/**
 * Pill-in-Pill Segmented Toggle inspired by Cardfolio's top-right [Active | Lock] control.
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
    activePillColor: Color = Color.White,
    activeContentColor: Color = Color(0xFF100818),
    inactiveContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    leftTestTag: String = "pill_toggle_left",
    rightTestTag: String = "pill_toggle_right",
) {
    val reducedMotion = LocalReducedMotion.current
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = modifier.height(48.dp),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            listOf(
                Triple(leftLabel, leftSelected, onSelectLeft to leftTestTag),
                Triple(rightLabel, !leftSelected, onSelectRight to rightTestTag),
            ).forEach { (label, selected, pair) ->
                val bg by animateColorAsState(
                    targetValue = if (selected) activePillColor else Color.Transparent,
                    animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
                    label = "pill_toggle_bg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) activeContentColor else inactiveContentColor,
                    animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
                    label = "pill_toggle_fg",
                )
                val radius by animateDpAsState(
                    targetValue = if (selected) 24.dp else 14.dp,
                    animationSpec = LoopaMotion.spatialQuick(reducedMotion),
                    label = "pill_toggle_radius",
                )
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(radius))
                        .background(bg)
                        .clickable(role = Role.RadioButton, onClick = pair.first)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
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

/**
 * Expressive Morphing Polygon Loader smoothly oscillating between clover, bloom, and starburst.
 */
@Composable
fun ExpressiveMorphingPolygonLoader(
    modifier: Modifier = Modifier,
    size: Dp = 58.dp,
    color: Color = LoopaThemeTokens.expressive.stageBg,
) {
    val reducedMotion = LocalReducedMotion.current
    val infinite = rememberInfiniteTransition(label = "morph_loader")
    val morph by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (reducedMotion) 2400 else 1350, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "morph_depth",
    )
    val rotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (reducedMotion) 6000 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "morph_rotation",
    )

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val baseR = minOf(cx, cy) * 0.78f
        val lobes = 8
        val depth = 0.10f + (0.20f * morph)
        val rotRad = (rotation * PI / 180.0).toFloat()
        val path = Path()
        val samples = 120
        for (i in 0..samples) {
            val t = (i.toFloat() / samples) * (2f * PI.toFloat())
            val r = baseR * (1f + depth * cos(lobes * t))
            val x = cx + r * cos(t + rotRad)
            val y = cy + r * sin(t + rotRad)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path = path, color = color)
    }
}
