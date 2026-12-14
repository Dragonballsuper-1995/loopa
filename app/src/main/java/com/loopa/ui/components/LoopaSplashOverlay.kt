package com.loopa.ui.components

import android.graphics.PathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loopa.ui.theme.LocalReducedMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.SyneDisplayFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TOTAL_SPLASH_MS = 3320f
private const val EXIT_START_MS = 2900f

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
private fun seg(t: Float, start: Float, end: Float): Float = clamp01((t - start) / (end - start))
private fun lerp(a: Float, b: Float, p: Float): Float = a + (b - a) * p
private fun easeOutCubic(x: Float): Float = 1f - (1f - x).pow(3)
private fun easeOutQuart(x: Float): Float = 1f - (1f - x).pow(4)
private fun easeOutQuint(x: Float): Float = 1f - (1f - x).pow(5)
private fun easeInOutCubic(x: Float): Float =
    if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f

private fun easeOutBack(x: Float, s: Float = 1.70158f): Float {
    val u = x - 1f
    return 1f + u * u * ((s + 1f) * u + s)
}

private fun jelly(tLocal: Float, dur: Float, amp: Float, freq: Float): Float {
    val p = seg(tLocal, 0f, dur)
    return if (p <= 0f || p >= 1f) 0f else exp(-4.6f * p) * sin(freq * p) * amp
}

private data class WordmarkMetrics(
    val lefts: FloatArray,
    val centers: FloatArray,
    val totalWidthPx: Float,
    val maxHeightPx: Float,
    val baselinePx: Float,
)

private data class LetterPose(
    val alpha: Float,
    val txPx: Float,
    val tyPx: Float,
    val rot: Float,
    val sx: Float,
    val sy: Float,
)

/**
 * Unified Loopa "Runaway Loop" Start Splash Overlay (Android Compose).
 * Uses Syne Bold (800 / ExtraBold) uppercase LOOPA lockup with identical choreography,
 * badge ribbon draw, specular sheen, and 3320ms pacing as web `splash.js`.
 */
@Composable
fun LoopaSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = LoopaThemeTokens.isDark
    var elapsedMs by remember { mutableFloatStateOf(if (reducedMotion) 2850f else 0f) }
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

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val letterChars = remember { listOf("L", "O", "O", "P", "A") }

    val badgeSize = 84.dp
    val badgeToWordGap = 14.dp
    val wordmarkFontSp = 25.sp
    val sc = 25f / 26f
    fun sdpPx(dpVal: Float): Float = with(density) { (dpVal * sc).dp.toPx() }

    val letterStyle = remember(onSurfaceColor) {
        TextStyle(
            fontFamily = SyneDisplayFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = wordmarkFontSp,
            lineHeight = wordmarkFontSp,
            letterSpacing = (-0.5).sp,
            color = onSurfaceColor,
        )
    }

    val layouts = remember(textMeasurer, letterStyle, density) {
        letterChars.map { ch -> textMeasurer.measure(ch, letterStyle) }
    }

    val letterGapPx = with(density) { 2.dp.toPx() }
    val badgeSizePx = with(density) { badgeSize.toPx() }
    val badgeGapPx = with(density) { badgeToWordGap.toPx() }
    val fontSizePx = with(density) { wordmarkFontSp.toPx() }

    val metrics = remember(layouts, density) {
        var cursor = 0f
        val lefts = FloatArray(5)
        val centers = FloatArray(5)
        var maxH = 0f
        var base = 0f
        layouts.forEachIndexed { idx, res ->
            val w = res.size.width.toFloat()
            lefts[idx] = cursor
            centers[idx] = cursor + w / 2f
            cursor += w + if (idx < 4) letterGapPx else 0f
            maxH = max(maxH, res.size.height.toFloat())
            base = max(base, res.getLineBaseline(0))
        }
        WordmarkMetrics(lefts, centers, cursor, maxH.coerceAtLeast(1f), base)
    }

    val capHeightPx = fontSizePx * 0.66f
    val capCenterY = metrics.baselinePx - capHeightPx * 0.5f
    val wordmarkYOffsetPx = (badgeSizePx * 0.5f - capCenterY).roundToInt()

    val origins = remember(metrics, capHeightPx) {
        val baseY = (metrics.baselinePx / metrics.maxHeightPx).coerceIn(0.45f, 0.95f)
        val centerY = ((metrics.baselinePx - capHeightPx * 0.5f) / metrics.maxHeightPx).coerceIn(0.25f, 0.75f)
        listOf(
            TransformOrigin(0.5f, baseY),
            TransformOrigin(0.5f, centerY),
            TransformOrigin(0.5f, centerY),
            TransformOrigin(0.5f, baseY),
            TransformOrigin(0.5f, baseY),
        )
    }

    // Badge Ribbon Draw (0..1180ms)
    val pBadge = if (reducedMotion) 1f else easeOutBack(seg(elapsedMs, 0f, 420f), 1.45f)
    val badgeRot = if (reducedMotion) 0f else -5.5f * (1f - easeOutQuart(seg(elapsedMs, 0f, 400f)))
    val badgeAlpha = if (reducedMotion) 1f else clamp01(seg(elapsedMs, 0f, 170f))
    val badgeScale = if (reducedMotion) 1f else 0.70f + 0.30f * pBadge

    val pOuter = if (reducedMotion) 1f else easeInOutCubic(seg(elapsedMs, 110f, 740f))
    val pInner = if (reducedMotion) 1f else easeInOutCubic(seg(elapsedMs, 330f, 820f))

    val pPlay = if (reducedMotion) 1f else easeOutBack(seg(elapsedMs, 650f, 970f), 2.2f)
    val playAlpha = if (reducedMotion) 1f else clamp01(seg(elapsedMs, 650f, 760f))
    val playScale = if (reducedMotion) 1f else 0.16f + 0.84f * pPlay

    val sheenProgress = if (!reducedMotion && elapsedMs in 740f..1180f) {
        easeInOutCubic(seg(elapsedMs, 740f, 1180f))
    } else {
        -1f
    }

    val pRecoil = if (reducedMotion) 0f else sin(seg(elapsedMs, 670f, 910f) * PI).toFloat() * 0.03f
    val badgeWrapScale = 1f + pRecoil

    // Lockup centering glide (780..1340ms)
    val pGlide = if (reducedMotion) 1f else easeOutQuint(seg(elapsedMs, 780f, 1340f))
    val glideShiftPx = -(badgeGapPx + metrics.totalWidthPx) / 2f

    // Runaway Loop letter poses
    val poses = if (reducedMotion) {
        List(5) { LetterPose(1f, 0f, 0f, 0f, 1f, 1f) }
    } else {
        val c = metrics.centers
        val startRollXPx = -(c[2] - sdpPx(4f))
        val footEndXPx = c[0] - c[2] + sdpPx(8f)
        val pBounceXPx = c[3] - c[2] - sdpPx(8f)

        val pL = easeOutBack(seg(elapsedMs, 780f, 1020f), 1.45f)
        val poseL = LetterPose(
            alpha = clamp01(seg(elapsedMs, 780f, 890f)),
            txPx = 0f,
            tyPx = sdpPx(10f) * (1f - pL),
            rot = 0f,
            sx = 1f,
            sy = 1f,
        )

        val peekAmt = easeOutCubic(seg(elapsedMs, 1080f, 1300f)) *
            (1f - easeOutCubic(seg(elapsedMs, 1780f, 1980f)))

        var o1Rot = 10f * peekAmt
        var o1Tx = sdpPx(2.0f) * peekAmt
        if (elapsedMs in 2460f..2740f) {
            val nudge = sin(seg(elapsedMs, 2460f, 2700f) * PI).toFloat()
            o1Rot += 6f * nudge
            o1Tx += sdpPx(2.2f) * nudge
        }
        val poseO1 = if (elapsedMs >= 835f) {
            val pO1 = easeOutBack(seg(elapsedMs, 835f, 1075f), 1.45f)
            LetterPose(
                alpha = clamp01(seg(elapsedMs, 835f, 945f)),
                txPx = o1Tx,
                tyPx = sdpPx(10f) * (1f - pO1),
                rot = o1Rot,
                sx = 1f,
                sy = 1f,
            )
        } else {
            LetterPose(0f, 0f, 0f, 0f, 1f, 1f)
        }

        val poseO2 = if (elapsedMs >= 1180f) {
            when {
                elapsedMs < 1520f -> {
                    val p = easeInOutCubic(seg(elapsedMs, 1180f, 1520f))
                    LetterPose(
                        alpha = clamp01(seg(elapsedMs, 1180f, 1260f)),
                        txPx = lerp(startRollXPx, footEndXPx, p),
                        tyPx = sdpPx(-3.2f),
                        rot = lerp(-360f, 0f, p),
                        sx = 1.08f,
                        sy = 0.93f,
                    )
                }
                elapsedMs < 1820f -> {
                    val p = seg(elapsedMs, 1520f, 1820f)
                    val st = sin(p * PI).toFloat() * 0.22f
                    LetterPose(
                        alpha = 1f,
                        txPx = lerp(footEndXPx, pBounceXPx, easeOutCubic(p)),
                        tyPx = lerp(sdpPx(-3.2f), sdpPx(-2f), p) - sdpPx(18f) * sin(p * PI).toFloat(),
                        rot = lerp(0f, 290f, p),
                        sx = 1f - st,
                        sy = 1f + st,
                    )
                }
                elapsedMs < 2120f -> {
                    val p = seg(elapsedMs, 1820f, 2120f)
                    val sq = jelly(elapsedMs - 1820f, 240f, 0.28f, 12f)
                    val sx = max(0.7f, 1f - sq)
                    LetterPose(
                        alpha = 1f,
                        txPx = lerp(pBounceXPx, 0f, easeOutQuart(p)),
                        tyPx = sdpPx(-7f) * sin(p * PI).toFloat(),
                        rot = lerp(290f, 380f, easeOutCubic(p)),
                        sx = sx,
                        sy = 1f / sx,
                    )
                }
                elapsedMs < 2300f -> {
                    val pSquat = seg(elapsedMs, 2210f, 2300f)
                    LetterPose(
                        alpha = 1f,
                        txPx = 0f,
                        tyPx = sdpPx(1.8f) * pSquat,
                        rot = 20f,
                        sx = 1f + 0.22f * pSquat,
                        sy = 1f - 0.18f * pSquat,
                    )
                }
                else -> {
                    val pHop = seg(elapsedMs, 2300f, 2540f)
                    val lsq = jelly(elapsedMs - 2510f, 320f, 0.26f, 14f)
                    val sx = max(0.75f, 1f + lsq)
                    LetterPose(
                        alpha = 1f,
                        txPx = 0f,
                        tyPx = sdpPx(-9.5f) * sin(pHop * PI).toFloat(),
                        rot = lerp(20f, 0f, easeOutBack(pHop, 1.8f)),
                        sx = sx,
                        sy = 1f / sx,
                    )
                }
            }
        } else {
            LetterPose(0f, 0f, 0f, 0f, 1f, 1f)
        }

        var pRot = -9f * peekAmt
        var pTx = sdpPx(-1.6f) * peekAmt
        var pSx = 1f
        var pSy = 1f
        if (elapsedMs >= 1800f) {
            val hit = jelly(elapsedMs - 1800f, 480f, 1f, 13f)
            pRot += hit * 11f
            pTx += max(0f, hit * sdpPx(3.5f))
            pSx = 1f - hit * 0.14f
            pSy = 1f + hit * 0.12f
        }
        val poseP = if (elapsedMs >= 890f) {
            val pP = easeOutBack(seg(elapsedMs, 890f, 1130f), 1.45f)
            LetterPose(
                alpha = clamp01(seg(elapsedMs, 890f, 1000f)),
                txPx = pTx,
                tyPx = sdpPx(10f) * (1f - pP),
                rot = pRot,
                sx = pSx,
                sy = pSy,
            )
        } else {
            LetterPose(0f, 0f, 0f, 0f, 1f, 1f)
        }

        val pA = easeOutBack(seg(elapsedMs, 945f, 1185f), 1.45f)
        val poseA = LetterPose(
            alpha = clamp01(seg(elapsedMs, 945f, 1055f)),
            txPx = 0f,
            tyPx = sdpPx(10f) * (1f - pA),
            rot = 0f,
            sx = 1f,
            sy = 1f,
        )

        listOf(poseL, poseO1, poseO2, poseP, poseA)
    }

    // Exit handoff (2900..3320ms)
    val exitProgress = if (!reducedMotion && elapsedMs > EXIT_START_MS) {
        easeOutCubic(seg(elapsedMs, EXIT_START_MS, TOTAL_SPLASH_MS))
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
        Box(
            modifier = Modifier
                .size(badgeSize)
                .graphicsLayer {
                    translationX = glideShiftPx * pGlide
                },
        ) {
            RibbonDrawSplashBadge(
                size = badgeSize,
                badgeScale = badgeScale * badgeWrapScale,
                badgeRotation = badgeRot,
                badgeAlpha = badgeAlpha,
                isDark = isDark,
                sheenProgress = sheenProgress,
                pOuter = pOuter,
                pInner = pInner,
                playScale = playScale,
                playAlpha = playAlpha,
            )

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset((badgeSizePx + badgeGapPx).roundToInt(), wordmarkYOffsetPx)
                    }
                    .size(
                        width = with(density) { metrics.totalWidthPx.toDp() },
                        height = with(density) { metrics.maxHeightPx.toDp() },
                    ),
            ) {
                letterChars.forEachIndexed { i, ch ->
                    val pose = poses[i]
                    if (pose.alpha > 0.002f) {
                        Text(
                            text = ch,
                            style = letterStyle,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .offset { IntOffset(metrics.lefts[i].roundToInt(), 0) }
                                .graphicsLayer {
                                    alpha = pose.alpha
                                    translationX = pose.txPx
                                    translationY = pose.tyPx
                                    rotationZ = pose.rot
                                    scaleX = pose.sx
                                    scaleY = pose.sy
                                    transformOrigin = origins[i]
                                },
                        )
                    }
                }

                if (!reducedMotion) {
                    val sparkProgress = seg(elapsedMs, 2480f, 2820f)
                    if (sparkProgress > 0f && sparkProgress < 1f) {
                        val s = sin(sparkProgress * PI).toFloat()
                        val sparkX = (metrics.centers[1] + metrics.centers[2]) * 0.5f
                        val sparkBaseY = metrics.baselinePx - capHeightPx - sdpPx(9f) - sdpPx(6f) * easeOutCubic(sparkProgress)
                        val sparkRadius = sdpPx(6f) * (0.4f + 0.85f * s)
                        val sparkRot = 70f * sparkProgress
                        val sparkColor = Color(0xFFFF7878).copy(alpha = s * 0.95f)

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = sparkRadius
                            val inner = r * 0.24f
                            val starPath = Path().apply {
                                moveTo(0f, -r)
                                lineTo(inner, -inner)
                                lineTo(r, 0f)
                                lineTo(inner, inner)
                                lineTo(0f, r)
                                lineTo(-inner, inner)
                                lineTo(-r, 0f)
                                lineTo(-inner, -inner)
                                close()
                            }
                            withTransform({
                                translate(left = sparkX, top = sparkBaseY)
                                rotate(degrees = sparkRot, pivot = Offset.Zero)
                            }) {
                                drawPath(path = starPath, color = sparkColor, style = Fill)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RibbonDrawSplashBadge(
    size: Dp,
    badgeScale: Float,
    badgeRotation: Float,
    badgeAlpha: Float,
    isDark: Boolean,
    sheenProgress: Float,
    pOuter: Float,
    pInner: Float,
    playScale: Float,
    playAlpha: Float,
) {
    val badgeBgColor = Color(0xFF260738)
    val outerLoopColor = Color(0xFFCA94FF)
    val innerLoopColor = Color(0xFFF5E9FF)
    val coralColor = Color(0xFFFF7878)
    val ringColor = if (isDark) {
        Color(0xFFCA94FF).copy(alpha = 0.34f)
    } else {
        Color(0xFF3A006E).copy(alpha = 0.22f)
    }

    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                alpha = badgeAlpha
                scaleX = badgeScale
                scaleY = badgeScale
                rotationZ = badgeRotation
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

        if (sheenProgress in 0f..1f) {
            val u = badgeSize / 40f
            val sheenAlpha = sin(sheenProgress * PI).toFloat() * 0.9f
            val sheenX = (-36f + 98f * sheenProgress) * u
            val sheenY = -10f * u
            val sheenW = 22f * u
            val sheenH = 62f * u
            val clipSquircle = Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(0f, 0f, badgeSize, badgeSize),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                    ),
                )
            }
            val sheenBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = 0f),
                    0.48f to innerLoopColor.copy(alpha = 0.30f * sheenAlpha),
                    1.0f to Color.White.copy(alpha = 0f),
                ),
                start = Offset(sheenX, sheenY),
                end = Offset(sheenX + sheenW, sheenY + sheenH),
            )
            clipPath(clipSquircle) {
                withTransform({
                    rotate(degrees = 24f, pivot = Offset(badgeSize * 0.5f, badgeSize * 0.5f))
                }) {
                    drawRect(
                        brush = sheenBrush,
                        topLeft = Offset(sheenX, sheenY),
                        size = Size(sheenW, sheenH),
                    )
                }
            }
        }

        drawRoundRect(
            color = ringColor,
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

        if (pOuter > 0.004f) {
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
                    color = outerLoopColor.copy(alpha = sin(pOuter * PI).toFloat() * 0.45f),
                    radius = 8.5f * s,
                    center = Offset(pos[0], pos[1]),
                )
            }
        }

        if (pInner > 0.004f) {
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
                    color = innerLoopColor.copy(alpha = sin(pInner * PI).toFloat() * 0.45f),
                    radius = 8.5f * s,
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
