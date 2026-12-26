package com.loopa.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.selected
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.loopa.app.R
import com.loopa.model.MediaItem
import com.loopa.model.MediaType
import com.loopa.model.WatchStatus
import com.loopa.ui.theme.JetBrainsMonoFamily
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.SyneDisplayFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
    private var cascadeJob: Job? = null

    fun trigger(
        origin: Offset = toggleOrigin,
        onApplyTheme: () -> Unit,
    ) {
        if (origin != Offset.Zero) {
            toggleOrigin = origin
        }
        cascadeTick += 1
        cascadeJob?.cancel()
        cascadeJob = scope.launch {
            delay(160L)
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

/**
 * Matches the website's `bounceFloatingIslands()` squish -> spring overshoot -> settle motion
 * on floating islands and the bottom navigation pill during primary tab switches.
 */
@Composable
fun Modifier.tabIslandBounce(
    bounceTick: Int,
    delayMs: Long = 0L,
    compressOffsetDp: Float = 3.5f,
): Modifier {
    var lastHandledTick by remember { mutableIntStateOf(bounceTick) }
    val scale = remember { Animatable(1f) }
    val offsetY = remember { Animatable(0f) }

    LaunchedEffect(bounceTick) {
        if (bounceTick == lastHandledTick) return@LaunchedEffect
        lastHandledTick = bounceTick
        if (delayMs > 0L) delay(delayMs)

        // Phase 1: Crisp squish & dip
        val compressScale = launch {
            scale.animateTo(0.93f, tween(durationMillis = 72, easing = FastOutLinearInEasing))
        }
        val compressY = launch {
            offsetY.animateTo(compressOffsetDp, tween(durationMillis = 72, easing = FastOutLinearInEasing))
        }
        compressScale.join()
        compressY.join()

        // Phase 2: Continuous elastic spring overshoot & settle (matches website 420ms --spring-bouncy)
        launch {
            scale.animateTo(1f, spring(dampingRatio = 0.44f, stiffness = 420f))
        }
        launch {
            offsetY.animateTo(0f, spring(dampingRatio = 0.44f, stiffness = 420f))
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
    var center = remember { Offset.Zero }
    var lastHandledTick by remember { mutableIntStateOf(controller.cascadeTick) }
    val scale = remember { Animatable(1f) }
    val offsetY = remember { Animatable(0f) }
    val alphaAnim = remember { Animatable(1f) }

    LaunchedEffect(controller.cascadeTick) {
        if (controller.cascadeTick == lastHandledTick) return@LaunchedEffect
        lastHandledTick = controller.cascadeTick
        val dist = hypot(center.x - controller.toggleOrigin.x, center.y - controller.toggleOrigin.y)
        delay((dist * 0.28f).toLong().coerceAtMost(260L))
        launch {
            scale.animateTo(0.93f, tween(115, easing = FastOutLinearInEasing))
            scale.animateTo(1.022f, tween(135, easing = LoopaMotion.WebsiteSpringEasing))
            scale.animateTo(1f, spring(dampingRatio = 0.50f, stiffness = 440f))
        }
        launch {
            offsetY.animateTo(6f, tween(115, easing = FastOutLinearInEasing))
            offsetY.animateTo(-2.5f, tween(135, easing = LoopaMotion.WebsiteSpringEasing))
            offsetY.animateTo(0f, spring(dampingRatio = 0.50f, stiffness = 440f))
        }
        launch {
            alphaAnim.animateTo(0.72f, tween(115))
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
 * Plain non-observable reference holder for caching layout bounds/origins
 * inside `onGloballyPositioned` without triggering recomposition on scroll (LOOPA-041).
 */
class BoundsRef<T>(var value: T)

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
    var isClosing by remember(item.id) { mutableStateOf(false) }

    val triggerDismiss: () -> Unit = {
        if (!isClosing) {
            isClosing = true
        }
    }

    LaunchedEffect(item.id, isClosing) {
        if (isClosing) {
            openAnim.animateTo(0f, tween(durationMillis = 140, easing = LoopaMotion.WebsiteCollapseEasing))
            onDismiss()
        } else {
            openAnim.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = 440f))
        }
    }

    val isWatched = item.watchStatus == WatchStatus.COMPLETED
    val canIncrementEp = inLibrary && item.mediaType != MediaType.MOVIE && item.totalEpisodes > 0 && !isWatched && item.watchedEpisodes < item.totalEpisodes
    val scoreText = item.userRating?.let { "★ $it/10" } ?: if (item.communityScore.isFinite() && item.communityScore > 0.0) {
        "★ ${String.format(Locale.getDefault(), "%.1f", item.communityScore)}"
    } else {
        "—"
    }
    val dismissLabel = stringResource(R.string.cd_dismiss_menu)

    // Deduplicated Bento actions (LOOPA-049): no redundant "Complete" alongside "Mark Watched"
    val actions = listOf(
        BentoActionItem(
            label = if (canIncrementEp) {
                stringResource(R.string.bento_plus_one_ep, item.watchedEpisodes, item.totalEpisodes)
            } else if (isWatched) {
                stringResource(R.string.bento_mark_unwatched)
            } else {
                stringResource(R.string.bento_mark_watched)
            },
            icon = if (canIncrementEp) Icons.Rounded.AddCircle else Icons.Rounded.TaskAlt,
            isHero = true,
            onClick = {
                if (canIncrementEp) onIncrementEpisode(item) else onToggleWatched(item)
            },
        ),
        BentoActionItem(
            label = if (hasCustomCollections) {
                stringResource(R.string.bento_collection)
            } else {
                stringResource(R.string.bento_add_to_list)
            },
            icon = Icons.Rounded.FolderOpen,
            onClick = { onCycleOrAddCollection(item) },
        ),
        BentoActionItem(
            label = stringResource(R.string.bento_view_details),
            icon = Icons.Rounded.Info,
            onClick = { onOpenDetail(item.id) },
        ),
        BentoActionItem(
            label = if (inLibrary) {
                stringResource(R.string.bento_remove)
            } else {
                stringResource(R.string.bento_add_library)
            },
            icon = if (inLibrary) Icons.Rounded.Delete else Icons.Rounded.Add,
            isDanger = inLibrary,
            onClick = {
                if (inLibrary) onRemoveFromLibrary(item) else onAddToLibrary(item)
            },
        ),
    )

    val menuWidthDp = 280.dp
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

    BackHandler(enabled = true, onBack = triggerDismiss)

    Dialog(
        onDismissRequest = triggerDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(60f)
                .background(Color.Black.copy(alpha = 0.28f * openAnim.value))
                .semantics { contentDescription = dismissLabel }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = triggerDismiss,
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
                    .semantics { isTraversalGroup = true }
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

                // Inline 1-tap quick-rate row (replaces awkward 10-press stepper — LOOPA-049)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(R.string.bento_quick_rate_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(5, 7, 8, 9, 10).forEach { r ->
                            val isActiveRate = item.userRating == r
                            Surface(
                                onClick = {
                                    onQuickRate(item, r)
                                    triggerDismiss()
                                },
                                shape = CircleShape,
                                color = if (isActiveRate) expressive.activePillBg else scheme.surfaceContainer,
                                contentColor = if (isActiveRate) expressive.onActivePill else scheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .semantics { selected = isActiveRate },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$r",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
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
                                    triggerDismiss()
                                },
                                shape = MaterialTheme.shapes.small,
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
}
