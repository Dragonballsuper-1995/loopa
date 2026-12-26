package com.loopa.ui.theme

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    /** Matches website `--spring-bouncy: cubic-bezier(0.34, 1.56, 0.64, 1)`. */
    val WebsiteSpringEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

    /** Matches website `--spring-quick: cubic-bezier(0.22, 1.24, 0.36, 1)`. */
    val WebsiteQuickEasing = CubicBezierEasing(0.22f, 1.24f, 0.36f, 1f)

    /** Matches website `--ease-snappy: cubic-bezier(0.2, 0, 0, 1)`. */
    val WebsiteSnappyEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Matches website `morphEmerge` / `detailModalIn` curve. */
    val WebsiteEmergeEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    /** Matches website `morphCollapse` curve. */
    val WebsiteCollapseEasing = CubicBezierEasing(0.32f, 0f, 0.67f, 0f)

    /** Primary bouncy spring physics for pills, cards, FAB, islands, and indicators. */
    fun <T> spatialBouncy(): SpringSpec<T> =
        spring(dampingRatio = 0.50f, stiffness = 380f)

    /** Quick playful spring for micro-interactions and press feedback. */
    fun <T> spatialQuick(): SpringSpec<T> =
        spring(dampingRatio = 0.62f, stiffness = 540f)

    /** Snappy non-overshooting spring for color/alpha transitions. */
    fun <T> effectsSnappy(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f)

    /** Matches website `@keyframes primarySwitch` (~320ms bouncy cross-transition). */
    fun primaryEnterTransition(): EnterTransition =
        fadeIn(animationSpec = tween(durationMillis = 200, easing = WebsiteSnappyEasing)) +
            scaleIn(
                initialScale = 0.945f,
                animationSpec = spring(dampingRatio = 0.54f, stiffness = 410f),
            ) +
            slideInVertically(
                animationSpec = spring(dampingRatio = 0.54f, stiffness = 410f),
            ) { (it * 0.028f).toInt().coerceIn(22, 56) }

    fun primaryExitTransition(): ExitTransition =
        fadeOut(animationSpec = tween(durationMillis = 120, easing = WebsiteCollapseEasing)) +
            scaleOut(targetScale = 0.98f, animationSpec = tween(durationMillis = 120))

    fun morphBoundsSpring(): SpringSpec<Rect> =
        spring(dampingRatio = 0.58f, stiffness = 360f)

    /**
     * Matches website `morph-emerge` collection opening animation anchored at the tapped card's
     * normalized viewport center (`TransformOrigin` clamped to 0.1..0.9).
     */
    fun collectionEnterTransition(origin: TransformOrigin): EnterTransition =
        scaleIn(
            initialScale = 0.80f,
            transformOrigin = origin,
            animationSpec = spring(dampingRatio = 0.58f, stiffness = 400f),
        ) + fadeIn(animationSpec = tween(durationMillis = 220, easing = WebsiteEmergeEasing))

    /**
     * Matches website `morph-collapse` collection closing animation shrinking cleanly back into
     * the originating collection card's bounds. Keeps the exiting surface solid while shrinking
     * so underlying Discover text does not briefly ghost behind collapsing cards (LOOPA-069).
     */
    fun collectionExitTransition(origin: TransformOrigin): ExitTransition =
        scaleOut(
            targetScale = 0.86f,
            transformOrigin = origin,
            animationSpec = tween(durationMillis = 190, easing = WebsiteCollapseEasing),
        ) + fadeOut(
            animationSpec = tween(
                durationMillis = 65,
                delayMillis = 120,
                easing = WebsiteCollapseEasing,
            ),
        )

    /** Bouncy spring entrance for secondary detail destinations (matching `detailModalIn`). */
    fun secondaryEnterTransition(): EnterTransition =
        scaleIn(
            initialScale = 0.90f,
            animationSpec = spring(dampingRatio = 0.58f, stiffness = 410f),
        ) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.60f, stiffness = 410f),
        ) { (it * 0.032f).toInt().coerceIn(24, 60) } +
            fadeIn(animationSpec = tween(durationMillis = 210, easing = WebsiteEmergeEasing))

    fun secondaryExitTransition(): ExitTransition =
        scaleOut(
            targetScale = 0.90f,
            animationSpec = tween(durationMillis = 190, easing = WebsiteCollapseEasing),
        ) + slideOutVertically(animationSpec = tween(durationMillis = 190, easing = WebsiteCollapseEasing)) { it / 16 } +
            fadeOut(animationSpec = tween(durationMillis = 180, easing = WebsiteCollapseEasing))

    /** Computes normalized viewport origin matching Website's `captureMorphOrigin(el)`. */
    fun computeMorphOrigin(cardCenter: Offset, rootWidth: Float, rootHeight: Float): TransformOrigin {
        if (rootWidth <= 1f || rootHeight <= 1f || cardCenter == Offset.Zero) {
            return TransformOrigin.Center
        }
        val cx = (cardCenter.x / rootWidth).coerceIn(0.10f, 0.90f)
        val cy = (cardCenter.y / rootHeight).coerceIn(0.10f, 0.90f)
        return TransformOrigin(cx, cy)
    }
}

/**
 * Tactile compositor-only press squish & spring overshoot rebound for cards, pills, and buttons.
 */
@Composable
fun Modifier.expressivePressBounce(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.945f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = if (isPressed) {
            tween(durationMillis = 75, easing = LoopaMotion.WebsiteSnappyEasing)
        } else {
            spring(dampingRatio = 0.44f, stiffness = 460f)
        },
        label = "expressive_press_scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Staggered spring entrance matching Loopa's lively card cascade when a view or collection opens.
 */
@Composable
fun Modifier.loopaStaggeredEntrance(
    index: Int,
    triggerKey: Any? = Unit,
    baseDelayMs: Long = 36L,
    maxIndex: Int = 8,
    offsetYDp: Float = 20f,
    initialScale: Float = 0.92f,
): Modifier {
    val alpha = remember(triggerKey) { Animatable(0f) }
    val scale = remember(triggerKey) { Animatable(initialScale) }
    val translateY = remember(triggerKey) { Animatable(offsetYDp) }
    val cappedIndex = index.coerceIn(0, maxIndex)

    LaunchedEffect(triggerKey, cappedIndex) {
        alpha.snapTo(0f)
        scale.snapTo(initialScale)
        translateY.snapTo(offsetYDp)
        val delayMs = cappedIndex * baseDelayMs
        if (delayMs > 0L) delay(delayMs)
        launch { alpha.animateTo(1f, tween(durationMillis = 200, easing = LoopaMotion.WebsiteEmergeEasing)) }
        launch { scale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 410f)) }
        launch { translateY.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 410f)) }
    }

    return this.graphicsLayer {
        this.alpha = alpha.value
        scaleX = scale.value
        scaleY = scale.value
        translationY = translateY.value.dp.toPx()
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.loopaSharedBounds(key: String): Modifier {
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    if (sharedScope == null || animatedScope == null) return this
    return with(sharedScope) {
        this@loopaSharedBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedScope,
            boundsTransform = { _, _ -> LoopaMotion.morphBoundsSpring() },
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(24.dp)),
        )
    }
}
