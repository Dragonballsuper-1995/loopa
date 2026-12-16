package com.loopa.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchStatus
import com.loopa.ui.theme.JetBrainsMonoFamily
import com.loopa.ui.theme.LocalReducedMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.SyneDisplayFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Coordinates the Staggered Card Cascade wave whenever the theme mode or Color World changes.
 */
@Stable
class ThemeCascadeController(
    private val scope: CoroutineScope,
) {
    var cascadeTick by mutableIntStateOf(0)
        private set
    var toggleOrigin by mutableStateOf(Offset.Zero)
        private set

    fun trigger(
        origin: Offset = toggleOrigin,
        reducedMotion: Boolean = false,
        onApplyTheme: () -> Unit,
    ) {
        if (reducedMotion) {
            onApplyTheme()
            return
        }
        if (origin != Offset.Zero) {
            toggleOrigin = origin
        }
        cascadeTick += 1
        scope.launch {
            delay(150L)
            onApplyTheme()
        }
    }
}

val LocalThemeCascadeController = compositionLocalOf<ThemeCascadeController?> { null }

@Composable
fun rememberThemeCascadeController(): ThemeCascadeController {
    val scope = rememberCoroutineScope()
    return remember(scope) { ThemeCascadeController(scope) }
}

private val WebsiteSpringEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/**
 * Matches the website's `bounceFloatingIslands()` squish -> spring overshoot -> settle motion
 * on floating islands and the bottom navigation pill during primary tab switches.
 */
@Composable
fun Modifier.tabIslandBounce(
    bounceTick: Int,
    delayMs: Long = 0L,
    compressOffsetDp: Float = 3f,
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    var lastHandledTick by remember { mutableIntStateOf(bounceTick) }
    val scale = remember { Animatable(1f) }
    val offsetY = remember { Animatable(0f) }

    LaunchedEffect(bounceTick, reducedMotion) {
        if (reducedMotion || bounceTick == lastHandledTick) {
            lastHandledTick = bounceTick
            if (reducedMotion) {
                scale.snapTo(1f)
                offsetY.snapTo(0f)
            }
            return@LaunchedEffect
        }
        lastHandledTick = bounceTick
        if (delayMs > 0L) delay(delayMs)

        // Phase 1: Crisp squish & dip
        val compressScale = launch {
            scale.animateTo(0.94f, tween(durationMillis = 80, easing = FastOutLinearInEasing))
        }
        val compressY = launch {
            offsetY.animateTo(compressOffsetDp, tween(durationMillis = 80, easing = FastOutLinearInEasing))
        }
        compressScale.join()
        compressY.join()

        // Phase 2: Overshoot pop past resting scale/height (matches cubic-bezier(0.34, 1.56, 0.64, 1) @ 0.55)
        val popScale = launch {
            scale.animateTo(1.035f, tween(durationMillis = 150, easing = WebsiteSpringEasing))
        }
        val popY = launch {
            offsetY.animateTo(-2f, tween(durationMillis = 150, easing = WebsiteSpringEasing))
        }
        popScale.join()
        popY.join()

        // Phase 3: Elastic spring settle back to rest
        launch {
            scale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 500f))
        }
        launch {
            offsetY.animateTo(0f, spring(dampingRatio = 0.52f, stiffness = 500f))
        }
    }

    return this.graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        translationY = offsetY.value.dp.toPx()
    }
}

/**
 * Compresses and springs a surface back in a radial wave timed by distance from [ThemeCascadeController.toggleOrigin].
 */
@Composable
fun Modifier.themeCascadeWave(): Modifier {
    val controller = LocalThemeCascadeController.current ?: return this
    val reducedMotion = LocalReducedMotion.current
    var center = remember { Offset.Zero }
    var lastHandledTick by remember { mutableIntStateOf(controller.cascadeTick) }
    val scale = remember { Animatable(1f) }
    val offsetY = remember { Animatable(0f) }
    val alphaAnim = remember { Animatable(1f) }

    LaunchedEffect(controller.cascadeTick) {
        if (reducedMotion || controller.cascadeTick == lastHandledTick) {
            lastHandledTick = controller.cascadeTick
            return@LaunchedEffect
        }
        lastHandledTick = controller.cascadeTick
        val dist = hypot(center.x - controller.toggleOrigin.x, center.y - controller.toggleOrigin.y)
        delay((dist * 0.22f).toLong().coerceAtMost(260L))
        launch {
            scale.animateTo(0.93f, tween(120, easing = FastOutLinearInEasing))
            scale.animateTo(1.018f, tween(140, easing = WebsiteSpringEasing))
            scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 480f))
        }
        launch {
            offsetY.animateTo(6f, tween(120, easing = FastOutLinearInEasing))
            offsetY.animateTo(-2f, tween(140, easing = WebsiteSpringEasing))
            offsetY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 480f))
        }
        launch {
            alphaAnim.animateTo(0.72f, tween(120))
            alphaAnim.animateTo(1f, tween(200))
        }
    }

    return this
        .onGloballyPositioned { center = it.boundsInRoot().center }
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            translationY = offsetY.value.dp.toPx()
            alpha = alphaAnim.value
        }
}

/**
 * State holder for the bordered Bento long-press action menu (no blur, left/right placement).
 */
@Stable
class BentoMediaMenuController {
    var activeItem by mutableStateOf<MediaItem?>(null)
        private set
    var anchorBounds by mutableStateOf(Rect.Zero)
        private set

    fun open(item: MediaItem, bounds: Rect) {
        activeItem = item
        anchorBounds = bounds
    }

    fun dismiss() {
        activeItem = null
    }
}

val LocalBentoMediaMenuController = compositionLocalOf<BentoMediaMenuController?> { null }

private data class BentoActionItem(
    val label: String,
    val icon: ImageVector,
    val isHero: Boolean = false,
    val isDanger: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
fun BentoMediaMenuOverlay(
    item: MediaItem,
    anchorBounds: Rect,
    rootSize: Size,
    inLibrary: Boolean,
    hasCustomCollections: Boolean,
    onIncrementEpisode: (MediaItem) -> Unit,
    onToggleWatched: (MediaItem) -> Unit,
    onQuickRate: (MediaItem, Int) -> Unit,
    onCycleOrAddCollection: (MediaItem) -> Unit,
    onOpenDetail: (String) -> Unit,
    onRemoveFromLibrary: (MediaItem) -> Unit,
    onAddToLibrary: (MediaItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val expressive = LoopaThemeTokens.expressive
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val openAnim = remember { Animatable(0f) }

    LaunchedEffect(item.id) {
        openAnim.snapTo(0f)
        openAnim.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }

    val isWatched = item.watchStatus == WatchStatus.COMPLETED
    val canIncrementEp = inLibrary && item.mediaType != MediaType.MOVIE && item.totalEpisodes > 0 && !isWatched && item.watchedEpisodes < item.totalEpisodes
    val nextRate = item.userRating?.let { if (it >= 10) 1 else it + 1 } ?: 1
    val ratingLabel = item.userRating?.let { "Rate ($it→$nextRate)" } ?: "Set Rate ★1"
    val scoreText = item.userRating?.let { "★ $it/10" } ?: "★ ${String.format(Locale.US, "%.1f", item.communityScore)}"

    val actions = listOf(
        BentoActionItem(
            label = if (canIncrementEp) "+1 Ep (${item.watchedEpisodes}/${item.totalEpisodes})" else if (isWatched) "Mark Unwatched" else "Mark Watched",
            icon = if (canIncrementEp) Icons.Rounded.AddCircle else Icons.Rounded.TaskAlt,
            isHero = true,
            onClick = {
                if (canIncrementEp) onIncrementEpisode(item) else onToggleWatched(item)
            },
        ),
        BentoActionItem(
            label = ratingLabel,
            icon = Icons.Rounded.Star,
            onClick = { onQuickRate(item, nextRate) },
        ),
        BentoActionItem(
            label = if (hasCustomCollections) "Collection" else "Add to List",
            icon = Icons.Rounded.FolderOpen,
            onClick = { onCycleOrAddCollection(item) },
        ),
        BentoActionItem(
            label = if (isWatched) "To Watching" else "Complete",
            icon = if (isWatched) Icons.Rounded.Replay else Icons.Rounded.CheckCircle,
            onClick = { onToggleWatched(item) },
        ),
        BentoActionItem(
            label = "View Details",
            icon = Icons.Rounded.Info,
            onClick = { onOpenDetail(item.id) },
        ),
        BentoActionItem(
            label = if (inLibrary) "Remove" else "Add Library",
            icon = if (inLibrary) Icons.Rounded.Delete else Icons.Rounded.Add,
            isDanger = inLibrary,
            onClick = {
                if (inLibrary) onRemoveFromLibrary(item) else onAddToLibrary(item)
            },
        ),
    )

    val menuWidthDp = 248.dp
    val menuWidthPx = with(density) { menuWidthDp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val padPx = with(density) { 12.dp.toPx() }
    val placeRight = anchorBounds == Rect.Zero || anchorBounds.center.x < (rootSize.width / 2f)

    val xPx = if (anchorBounds != Rect.Zero && rootSize.width > 0f) {
        if (placeRight) {
            (anchorBounds.right + gapPx).coerceAtMost((rootSize.width - menuWidthPx - padPx).coerceAtLeast(padPx))
        } else {
            (anchorBounds.left - menuWidthPx - gapPx).coerceAtLeast(padPx)
        }
    } else {
        padPx
    }
    val yPx = if (anchorBounds != Rect.Zero && rootSize.height > 0f) {
        anchorBounds.top.coerceIn(padPx, (rootSize.height - with(density) { 310.dp.toPx() }).coerceAtLeast(padPx))
    } else {
        padPx * 6
    }
    val slidePx = with(density) { 16.dp.toPx() } * (1f - openAnim.value) * (if (placeRight) -1f else 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(60f)
            .background(Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = scheme.surfaceContainerLow,
            border = BorderStroke(2.dp, scheme.outlineVariant),
            shadowElevation = 14.dp,
            modifier = Modifier
                .offset { IntOffset((xPx + slidePx).roundToInt(), yPx.roundToInt()) }
                .width(menuWidthDp)
                .graphicsLayer {
                    alpha = openAnim.value
                    scaleX = 0.94f + 0.06f * openAnim.value
                    scaleY = 0.94f + 0.06f * openAnim.value
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.title,
                        fontFamily = SyneDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = scoreText,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        color = scheme.onSurfaceVariant,
                    )
                }

                actions.chunked(2).forEach { pair ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        pair.forEach { act ->
                            Surface(
                                onClick = {
                                    act.onClick()
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = when {
                                    act.isHero -> expressive.stageBg
                                    act.isDanger -> expressive.coralFabBg
                                    else -> scheme.surfaceContainer
                                },
                                contentColor = when {
                                    act.isHero -> expressive.onStage
                                    act.isDanger -> expressive.onCoralFab
                                    else -> scheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(act.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = act.label,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
