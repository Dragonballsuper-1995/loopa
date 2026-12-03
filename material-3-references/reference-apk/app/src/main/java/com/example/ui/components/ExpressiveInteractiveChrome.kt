package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.MediaItem
import com.example.model.WatchStatus
import com.example.ui.theme.CloverEmblemShape
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.LoopaExpressiveText
import com.example.ui.theme.LoopaMotion
import com.example.ui.theme.LoopaThemeTokens
import com.example.ui.theme.PentagonEmblemShape
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.SyneDisplayFamily
import com.example.ui.theme.microDotBackground
import com.example.ui.theme.scallopShape
import com.example.ui.theme.starburstShape

data class FabMenuAction(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Signature top-left file-2eda62a3973207958e9a2e8cae850771 Coral Pill FAB Menu:
 * Expands over a full-screen micro-dotted Obsidian scrim, springing out stacked Candy-Coral pills
 * above a circular Coral close button.
 */
@Composable
fun ExpandableCoralPillFabOverlay(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<FabMenuAction>,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    val expressive = LoopaThemeTokens.expressive
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
        label = "coral_fab_rot",
    )
    val fabCorner by animateDpAsState(
        targetValue = if (expanded) 30.dp else 20.dp,
        animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
        label = "coral_fab_corner",
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Full-screen micro-dotted obsidian backdrop when expanded
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(expressive.dottedCanvasBg.copy(alpha = 0.92f))
                    .microDotBackground(
                        dotColor = expressive.dotMatrixColor,
                        spacing = 18.dp,
                        dotRadius = 1.25.dp,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onExpandedChange(false) },
                    ),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + slideInVertically(
                    animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
                    initialOffsetY = { it / 2 },
                ) + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + slideOutVertically { it / 3 } + scaleOut(targetScale = 0.85f),
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    actions.forEach { action ->
                        Surface(
                            onClick = {
                                onExpandedChange(false)
                                action.onClick()
                            },
                            shape = CircleShape,
                            color = expressive.coralFabBg,
                            contentColor = expressive.onCoralFab,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag(action.testTag),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Primary Squircle <-> Circular Coral Toggle FAB
            Surface(
                onClick = { onExpandedChange(!expanded) },
                shape = RoundedCornerShape(fabCorner),
                color = expressive.coralFabBg,
                contentColor = expressive.onCoralFab,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(60.dp)
                    .testTag("expressive_fab_toggle"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.Close else Icons.Default.Add,
                        contentDescription = stringResource(
                            if (expanded) R.string.fab_close_menu else R.string.fab_quick_actions,
                        ),
                        modifier = Modifier
                            .size(26.dp)
                            .rotate(if (expanded) 0f else rotation),
                    )
                }
            }
        }
    }
}

/**
 * Detached Luminous Lavender Floating Toolbar with an Embedded Deep Royal Plum Split Button
 * directly modeled after the top-center component in file-2eda62a3973207958e9a2e8cae850771.
 */
@Composable
fun FloatingLavenderToolbarWithSplitButton(
    currentStatus: WatchStatus,
    onStatusSelected: (WatchStatus) -> Unit,
    onSyncPing: () -> Unit,
    onNotesClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    var menuExpanded by remember { mutableStateOf(false) }

    val primaryActionStatus = when (currentStatus) {
        WatchStatus.NONE -> WatchStatus.WATCHING
        WatchStatus.WATCHING -> WatchStatus.COMPLETED
        else -> currentStatus
    }

    Surface(
        shape = CircleShape,
        color = expressive.toolbarBg,
        contentColor = expressive.onToolbar,
        shadowElevation = 12.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            IconButton(
                onClick = onSyncPing,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("detail_toolbar_sync"),
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = stringResource(R.string.detail_toolbar_sync),
                    tint = expressive.onToolbar,
                )
            }
            IconButton(
                onClick = onNotesClick,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("detail_toolbar_notes"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = stringResource(R.string.detail_toolbar_notes),
                    tint = expressive.onToolbar,
                )
            }
            IconButton(
                onClick = onShareClick,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("detail_toolbar_share"),
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = stringResource(R.string.detail_toolbar_share),
                    tint = expressive.onToolbar,
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Embedded Deep Royal Plum Split Button inside the Lavender Capsule!
            Box {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { onStatusSelected(primaryActionStatus) },
                        shape = RoundedCornerShape(
                            topStart = 24.dp,
                            bottomStart = 24.dp,
                            topEnd = 6.dp,
                            bottomEnd = 6.dp,
                        ),
                        color = expressive.splitButtonBg,
                        contentColor = expressive.onSplitButton,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("detail_split_primary"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (currentStatus == WatchStatus.NONE) Icons.Default.Add else Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = watchStatusLabel(currentStatus),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        }
                    }

                    Surface(
                        onClick = { menuExpanded = true },
                        shape = RoundedCornerShape(
                            topStart = 6.dp,
                            bottomStart = 6.dp,
                            topEnd = 24.dp,
                            bottomEnd = 24.dp,
                        ),
                        color = expressive.splitButtonBg,
                        contentColor = expressive.onSplitButton,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("detail_split_dropdown"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.detail_split_more_statuses),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    listOf(
                        WatchStatus.WATCHING,
                        WatchStatus.PLAN_TO_WATCH,
                        WatchStatus.COMPLETED,
                        WatchStatus.ON_HOLD,
                        WatchStatus.DROPPED,
                        WatchStatus.NONE,
                    ).forEach { status ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (status == WatchStatus.NONE) {
                                        stringResource(R.string.status_remove)
                                    } else {
                                        watchStatusLabel(status)
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (status == currentStatus) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onStatusSelected(status)
                            },
                        )
                    }
                }
            }
        }
    }
}

data class DeckCategorySpec(
    val status: WatchStatus,
    val title: String,
    val count: Int,
    val bgColor: Color,
    val inkColor: Color,
    val emblemShape: Shape,
    val testTag: String,
)

/**
 * Interactive Stacked Overlapping Wallet Deck inspired by Cardfolio (Lime Rewards / Aquacoin / Royal Preferred).
 * Tapping any card spring-promotes it to the expanded Hero card with hollow outlined Syne typography
 * and filters the watchlist below!
 */
@Composable
fun StackedWalletDeck(
    selectedStatus: WatchStatus,
    watchingCount: Int,
    upNextCount: Int,
    completedCount: Int,
    onSelectStatus: (WatchStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val reducedMotion = LocalReducedMotion.current
    val starburst = remember { starburstShape(points = 14, innerRatio = 0.56f) }

    val allDecks = listOf(
        DeckCategorySpec(
            status = WatchStatus.WATCHING,
            title = stringResource(R.string.status_watching),
            count = watchingCount,
            bgColor = expressive.deckHeroBg,
            inkColor = expressive.onDeckHero,
            emblemShape = starburst,
            testTag = "deck_card_watching",
        ),
        DeckCategorySpec(
            status = WatchStatus.PLAN_TO_WATCH,
            title = stringResource(R.string.status_plan_to_watch),
            count = upNextCount,
            bgColor = expressive.deckMidBg,
            inkColor = expressive.onDeckMid,
            emblemShape = CloverEmblemShape,
            testTag = "deck_card_up_next",
        ),
        DeckCategorySpec(
            status = WatchStatus.COMPLETED,
            title = stringResource(R.string.status_completed),
            count = completedCount,
            bgColor = expressive.deckLowBg,
            inkColor = expressive.onDeckLow,
            emblemShape = PentagonEmblemShape,
            testTag = "deck_card_completed",
        ),
    )

    val activeDeck = allDecks.firstOrNull { it.status == selectedStatus } ?: allDecks.first()
    val secondaryDecks = allDecks.filter { it.status != activeDeck.status }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Active Promoted Hero Card (Cardfolio Acid-Lime style with 14-pt Starburst & Hollow Outlined Type!)
        Surface(
            onClick = { onSelectStatus(activeDeck.status) },
            shape = RoundedCornerShape(30.dp),
            color = activeDeck.bgColor,
            contentColor = activeDeck.inkColor,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(activeDeck.testTag),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Iconic geometric medallion emblem
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(activeDeck.inkColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(activeDeck.emblemShape)
                                .background(activeDeck.bgColor),
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "••• ${activeDeck.count.toString().padStart(2, '0')}",
                            style = LoopaExpressiveText.MonoMetaValue,
                            color = activeDeck.inkColor,
                        )
                        Text(
                            text = stringResource(R.string.lists_deck_tap_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = activeDeck.inkColor.copy(alpha = 0.65f),
                        )
                    }
                }

                // True Hollow Outlined Chunky Display Typography (Lime Rewards / Verde signature!)
                HollowOutlinedWordmark(
                    text = activeDeck.title.uppercase(),
                    strokeColor = activeDeck.inkColor,
                    fontSize = 36.sp,
                    strokeWidthPx = 3.4f,
                )
            }
        }

        // Stacked Secondary Pill Cards (Aquacoin / Royal Preferred style)
        secondaryDecks.forEachIndexed { idx, card ->
            val cardScale by animateFloatAsState(
                targetValue = 1f,
                animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
                label = "deck_secondary_scale",
            )
            Surface(
                onClick = { onSelectStatus(card.status) },
                shape = CircleShape,
                color = card.bgColor,
                contentColor = card.inkColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 58.dp)
                    .scale(cardScale)
                    .testTag(card.testTag),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(card.emblemShape)
                                .background(card.inkColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(card.bgColor),
                            )
                        }
                        Text(
                            text = card.title,
                            style = if (idx == 0) {
                                MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = SyneDisplayFamily,
                                    fontWeight = FontWeight.Bold,
                                )
                            } else {
                                MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            color = card.inkColor,
                            maxLines = 1,
                        )
                    }

                    Text(
                        text = "••• ${card.count.toString().padStart(2, '0')}",
                        style = LoopaExpressiveText.MonoMetaValue,
                        color = card.inkColor.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

/**
 * Interactive Weight-Morphing Stat Tile inspired by "Feeding times" in Screenshot 3:
 * Active tile explodes into vivid primary fill + Heavy Black Big Shoulders Display tall numerals;
 * Inactive tiles relax into soft tonal fill + Hairline Ultra-Thin tall numerals!
 */
@Composable
fun WeightMorphingStatTile(
    value: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagName: String = "stat_tile",
) {
    val expressive = LoopaThemeTokens.expressive
    val reducedMotion = LocalReducedMotion.current

    val bgColor by animateColorAsState(
        targetValue = if (active) expressive.statActiveBg else expressive.statInactiveBg,
        animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
        label = "stat_tile_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) expressive.onStatActive else expressive.onStatInactive,
        animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
        label = "stat_tile_fg",
    )
    val corner by animateDpAsState(
        targetValue = if (active) 28.dp else 20.dp,
        animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
        label = "stat_tile_corner",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(corner),
        color = bgColor,
        contentColor = contentColor,
        modifier = modifier
            .defaultMinSize(minHeight = 114.dp)
            .testTag(testTagName),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = value,
                style = if (active) LoopaExpressiveText.TallNumeralBold else LoopaExpressiveText.TallNumeralThin,
                color = contentColor,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                ),
                color = contentColor.copy(alpha = if (active) 0.9f else 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Playful varied-size Poster Bubble Cluster inspired by "Music night out" in Screenshot 2.
 * Tap any orbiting circular/scalloped poster bubble to jump straight into its detail page!
 */
@Composable
fun PosterBubbleCluster(
    items: List<MediaItem>,
    onMediaClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val expressive = LoopaThemeTokens.expressive
    val display = items.take(6)
    if (display.isEmpty()) return

    val sizes = listOf(58.dp, 46.dp, 72.dp, 50.dp, 62.dp, 44.dp)
    val offsetsY = listOf(10.dp, (-10).dp, 0.dp, 16.dp, (-6).dp, 8.dp)
    val scallop8 = remember { scallopShape(lobes = 8, depth = 0.09f) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        display.forEachIndexed { index, item ->
            val bubbleSize = sizes[index % sizes.size]
            val yOffset = offsetsY[index % offsetsY.size]
            val bubbleShape: Shape = if (index == 2) scallop8 else CircleShape
            val ringColor = when (index % 3) {
                0 -> expressive.deckHeroBg
                1 -> expressive.coralFabBg
                else -> expressive.toolbarBg
            }

            Box(
                modifier = Modifier
                    .offset(x = ((-6) * index).dp, y = yOffset)
                    .zIndex(if (index == 2) 3f else 1f)
                    .size(bubbleSize)
                    .clip(bubbleShape)
                    .border(2.5.dp, ringColor, bubbleShape)
                    .clickable(
                        role = Role.Button,
                        onClick = { onMediaClick(item.id) },
                    )
                    .testTag("search_bubble_${item.id}"),
            ) {
                LoopaPosterImage(
                    artworkKey = item.artworkKey,
                    remoteUrl = item.remotePosterUrl,
                    contentDescription = stringResource(R.string.cd_open_detail, item.title),
                    shape = bubbleShape,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
