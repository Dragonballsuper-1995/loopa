package com.loopa.ui.components

import android.graphics.PathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loopa.ui.theme.LocalReducedMotion
import com.loopa.ui.theme.SyneDisplayFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private const val TOTAL_SPLASH_MS = 2070f

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
private fun seg(t: Float, start: Float, end: Float): Float = clamp01((t - start) / (end - start))
private fun easeOutCubic(x: Float): Float = 1f - (1f - x).pow(3)
private fun easeInOutCubic(x: Float): Float =
    if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f

private fun easeOutBack(x: Float, s: Float = 1.70158f): Float {
    val t = x - 1f
    return 1f + t * t * ((s + 1f) * t + s)
}

/**
 * Unified Loopa v3.1 "Ribbon Draw" Start Splash Overlay (Android Compose).
 * Matches web `splash.js` timing (1650ms reveal + 420ms exit handoff) and
 * adapts to the active M3 Expressive Color World & Light/Dark theme.
 */
@Composable
fun LoopaSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    var elapsedMs by remember { mutableFloatStateOf(if (reducedMotion) 1500f else 0f) }
    val reducedExitAlpha = remember { Animatable(1f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            delay(450L)
            reducedExitAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
            onFinished()
        } else {
            val startFrame = withFrameMillis { it }
            while (true) {
                val now = withFrameMillis { it }
                val dt = (now - startFrame).toFloat()
                if (dt >= TOTAL_SPLASH_MS) {
                    onFinished()
                    break
                }
                elapsedMs = dt
            }
        }
    }

    val pBadge = if (reducedMotion) 1f else easeOutBack(seg(elapsedMs, 0f, 440f), 1.65f)
    val badgeAlpha = if (reducedMotion) 1f else clamp01(seg(elapsedMs, 0f, 180f))
    val badgeScale = if (reducedMotion) 1f else 0.58f + 0.42f * pBadge
    val ringGlow = if (reducedMotion) 0f else sin(seg(elapsedMs, 160f, 480f) * PI).toFloat() * 0.42f

    val pOuter = if (reducedMotion) 1f else easeInOutCubic(seg(elapsedMs, 120f, 780f))
    val pInner = if (reducedMotion) 1f else easeInOutCubic(seg(elapsedMs, 340f, 820f))

    val pPlay = if (reducedMotion) 1f else easeOutBack(seg(elapsedMs, 640f, 960f), 2.25f)
    val playAlpha = if (reducedMotion) 1f else clamp01(seg(elapsedMs, 640f, 760f))
    val playScale = if (reducedMotion) 1f else 0.12f + 0.88f * pPlay

    val pRecoil = if (reducedMotion) 0f else sin(seg(elapsedMs, 680f, 980f) * PI).toFloat()
    val badgeWrapScale = 1f + 0.032f * pRecoil

    val pWord = if (reducedMotion) 1f else easeOutCubic(seg(elapsedMs, 840f, 1340f))
    val wordAlpha = if (reducedMotion) 1f else clamp01(seg(elapsedMs, 860f, 1140f))

    val exitProgress = if (!reducedMotion && elapsedMs > 1650f) {
        easeOutCubic(seg(elapsedMs, 1650f, TOTAL_SPLASH_MS))
    } else {
        0f
    }

    val overlayAlpha = if (reducedMotion) reducedExitAlpha.value else (1f - exitProgress)
    val overlayScale = 1f + 0.065f * exitProgress

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("loopa_splash_overlay")
            .graphicsLayer {
                alpha = overlayAlpha
                scaleX = overlayScale
                scaleY = overlayScale
            }
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            RibbonDrawSplashBadge(
                size = 86.dp,
                badgeScale = badgeScale * badgeWrapScale,
                badgeAlpha = badgeAlpha,
                ringAlpha = 0.34f + ringGlow,
                pOuter = pOuter,
                pInner = pInner,
                playScale = playScale,
                playAlpha = playAlpha,
            )

            Spacer(modifier = Modifier.width((16f * pWord).dp))

            Box(
                modifier = Modifier
                    .width((134f * pWord).dp)
                    .clipToBounds()
                    .graphicsLayer {
                        alpha = wordAlpha
                        translationX = -8f * (1f - pWord)
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Loopa",
                    fontFamily = SyneDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 33.sp,
                    letterSpacing = (-0.8).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun RibbonDrawSplashBadge(
    size: Dp,
    badgeScale: Float,
    badgeAlpha: Float,
    ringAlpha: Float,
    pOuter: Float,
    pInner: Float,
    playScale: Float,
    playAlpha: Float,
) {
    val badgeBgColor = Color(0xFF260738)
    val outerLoopColor = Color(0xFFCA94FF)
    val innerLoopColor = Color(0xFFF5E9FF)
    val coralColor = Color(0xFFFF7878)

    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                alpha = badgeAlpha
                scaleX = badgeScale
                scaleY = badgeScale
            },
    ) {
        val badgeSize = minOf(this.size.width, this.size.height)
        val cornerPx = badgeSize * (12.5f / 40f)
        drawRoundRect(
            color = badgeBgColor,
            topLeft = Offset.Zero,
            size = Size(badgeSize, badgeSize),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
        )
        drawRoundRect(
            color = outerLoopColor.copy(alpha = ringAlpha.coerceIn(0f, 1f)),
            topLeft = Offset(1.dp.toPx() * 0.5f, 1.dp.toPx() * 0.5f),
            size = Size(badgeSize - 1.dp.toPx(), badgeSize - 1.dp.toPx()),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 1.dp.toPx()),
        )

        val s = badgeSize / 70f
        fun p(v: Float): Float = (v - 19f) * s

        val outerFull = Path().apply {
            moveTo(p(36f), p(41f))
            cubicTo(p(24f), p(41f), p(24f), p(67f), p(36f), p(67f))
            cubicTo(p(45f), p(67f), p(51f), p(58f), p(54f), p(54f))
            cubicTo(p(57f), p(50f), p(63f), p(41f), p(72f), p(41f))
            cubicTo(p(84f), p(41f), p(84f), p(67f), p(72f), p(67f))
        }
        val innerFull = Path().apply {
            moveTo(p(36f), p(41f))
            cubicTo(p(45f), p(41f), p(51f), p(50f), p(54f), p(54f))
            cubicTo(p(57f), p(58f), p(63f), p(67f), p(72f), p(67f))
        }

        if (pOuter > 0.002f) {
            val pmOuter = PathMeasure(outerFull.asAndroidPath(), false)
            val segOuter = android.graphics.Path()
            val lenO = pmOuter.length * pOuter
            pmOuter.getSegment(0f, lenO, segOuter, true)
            drawPath(
                path = segOuter.asComposePath(),
                color = outerLoopColor,
                style = Stroke(width = 9.5f * s, cap = StrokeCap.Round),
            )
            if (pOuter in 0.01f..0.99f) {
                val pos = FloatArray(2)
                pmOuter.getPosTan(lenO, pos, null)
                drawCircle(
                    color = outerLoopColor,
                    radius = 4.75f * s,
                    center = Offset(pos[0], pos[1]),
                )
            }
        }

        if (pInner > 0.002f) {
            val pmInner = PathMeasure(innerFull.asAndroidPath(), false)
            val segInner = android.graphics.Path()
            val lenI = pmInner.length * pInner
            pmInner.getSegment(0f, lenI, segInner, true)
            drawPath(
                path = segInner.asComposePath(),
                color = innerLoopColor,
                style = Stroke(width = 9.5f * s, cap = StrokeCap.Round),
            )
            if (pInner in 0.01f..0.99f) {
                val pos = FloatArray(2)
                pmInner.getPosTan(lenI, pos, null)
                drawCircle(
                    color = innerLoopColor,
                    radius = 4.75f * s,
                    center = Offset(pos[0], pos[1]),
                )
            }
        }

        if (playAlpha > 0.01f) {
            val cx = p(54f)
            val cy = p(54f)
            fun psx(v: Float): Float = cx + (p(v) - cx) * playScale
            fun psy(v: Float): Float = cy + (p(v) - cy) * playScale

            val triPath = Path().apply {
                moveTo(psx(51.07f), psy(50.55f))
                lineTo(psx(57.97f), psy(54f))
                lineTo(psx(51.07f), psy(57.45f))
                close()
            }
            drawPath(path = triPath, color = badgeBgColor.copy(alpha = playAlpha), style = Fill)
            drawPath(
                path = triPath,
                color = badgeBgColor.copy(alpha = playAlpha),
                style = Stroke(width = 7.54f * s * playScale, join = StrokeJoin.Round),
            )
            drawPath(path = triPath, color = coralColor.copy(alpha = playAlpha), style = Fill)
            drawPath(
                path = triPath,
                color = coralColor.copy(alpha = playAlpha),
                style = Stroke(width = 2.6f * s * playScale, join = StrokeJoin.Round),
            )
        }
    }
}
