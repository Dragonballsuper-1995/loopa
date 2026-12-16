package com.loopa.ui.theme

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val LoopaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/**
 * Playful Stair-Stepped Pixel-Arch Polygon inspired by the ODETTE media cover crop.
 */
val SteppedPixelArchShape: Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val step = 0.11f
    val pts = listOf(
        0.24f to 0f,
        0.76f to 0f,
        0.76f to step,
        0.88f to step,
        0.88f to step * 2.1f,
        1f to step * 2.1f,
        1f to (1f - step * 2.1f),
        0.88f to (1f - step * 2.1f),
        0.88f to (1f - step),
        0.76f to (1f - step),
        0.76f to 1f,
        0.24f to 1f,
        0.24f to (1f - step),
        0.12f to (1f - step),
        0.12f to (1f - step * 2.1f),
        0f to (1f - step * 2.1f),
        0f to step * 2.1f,
        0.12f to step * 2.1f,
        0.12f to step,
        0.24f to step,
    )
    moveTo(pts.first().first * w, pts.first().second * h)
    for (i in 1 until pts.size) {
        lineTo(pts[i].first * w, pts[i].second * h)
    }
    close()
}

/**
 * 14-point Starburst Medallion inspired by Cardfolio's Acid-Lime hero card emblem.
 */
fun starburstShape(points: Int = 14, innerRatio: Float = 0.56f): Shape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val outerR = minOf(cx, cy)
    val innerR = outerR * innerRatio
    val total = points * 2
    for (i in 0 until total) {
        val angle = (i * PI / points) - (PI / 2.0)
        val r = if (i % 2 == 0) outerR else innerR
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * Soft multi-lobe organic Scallop / Clover shape for badges, bubbles, and deck emblems.
 */
fun scallopShape(lobes: Int = 10, depth: Float = 0.08f): Shape = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val baseR = minOf(cx, cy) * (1f - depth)
    val steps = lobes * 18
    for (i in 0..steps) {
        val t = (i.toFloat() / steps) * (2f * PI.toFloat())
        val r = baseR + (baseR * depth * cos(lobes * t))
        val x = cx + r * cos(t)
        val y = cy + r * sin(t)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * Rounded 5-sided Pentagon emblem for Cardfolio's Ice-Sky completed deck card.
 */
val PentagonEmblemShape: Shape = scallopShape(lobes = 5, depth = 0.06f)

/**
 * Organic 4-lobe Clover emblem for Cardfolio's Periwinkle Up-Next deck card.
 */
val CloverEmblemShape: Shape = scallopShape(lobes = 4, depth = 0.16f)

/**
 * Segmented Grouped List item shape: large outer corners on first/last items, tight inner corners.
 */
fun segmentedItemShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

/**
 * Crisp micro-dot matrix canvas background inspired by the Obsidian FAB & Cardfolio screens.
 */
fun Modifier.microDotBackground(
    dotColor: Color,
    spacing: Dp = 18.dp,
    dotRadius: Dp = 1.15.dp,
): Modifier = drawBehind {
    val stepPx = spacing.toPx()
    val radiusPx = dotRadius.toPx()
    var y = stepPx * 0.5f
    while (y < size.height) {
        var x = stepPx * 0.5f
        while (x < size.width) {
            drawCircle(
                color = dotColor,
                radius = radiusPx,
                center = Offset(x, y),
            )
            x += stepPx
        }
        y += stepPx
    }
}

object LoopaMotion {
    fun <T> spatialBouncy(reducedMotion: Boolean): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    } else {
        spring(dampingRatio = 0.58f, stiffness = 420f)
    }

    fun <T> spatialQuick(reducedMotion: Boolean): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    } else {
        spring(dampingRatio = 0.72f, stiffness = 620f)
    }

    fun <T> effectsSnappy(reducedMotion: Boolean): SpringSpec<T> = if (reducedMotion) {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f)
    }

    fun primaryEnterTransition(reducedMotion: Boolean): EnterTransition = if (reducedMotion) {
        EnterTransition.None
    } else {
        fadeIn(animationSpec = tween(durationMillis = 180)) +
            scaleIn(
                initialScale = 0.955f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 440f),
            ) +
            slideInVertically(
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 440f),
            ) { (it * 0.025f).toInt().coerceIn(20, 52) }
    }

    fun primaryExitTransition(reducedMotion: Boolean): ExitTransition = if (reducedMotion) {
        ExitTransition.None
    } else {
        fadeOut(animationSpec = tween(durationMillis = 110)) +
            scaleOut(targetScale = 0.985f, animationSpec = tween(durationMillis = 110))
    }

    fun morphBoundsSpring(reducedMotion: Boolean): SpringSpec<Rect> = if (reducedMotion) {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 10_000f)
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    }

    fun secondaryEnterTransition(reducedMotion: Boolean): EnterTransition = if (reducedMotion) {
        EnterTransition.None
    } else {
        scaleIn(
            initialScale = 0.92f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) + fadeIn(animationSpec = tween(durationMillis = 220))
    }

    fun secondaryExitTransition(reducedMotion: Boolean): ExitTransition = if (reducedMotion) {
        ExitTransition.None
    } else {
        scaleOut(
            targetScale = 0.88f,
            animationSpec = tween(durationMillis = 220),
        ) + slideOutVertically(animationSpec = tween(durationMillis = 220)) { it / 14 } +
            fadeOut(animationSpec = tween(durationMillis = 200))
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@Composable
fun Modifier.loopaSharedBounds(key: String): Modifier = this
