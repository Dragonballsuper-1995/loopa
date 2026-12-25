package com.loopa.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.loopa.app.R
import com.loopa.ui.theme.JetBrainsMonoFamily
import com.loopa.ui.theme.LocalReducedMotion
import com.loopa.ui.theme.LoopaExpressiveText
import com.loopa.ui.theme.LoopaMotion
import com.loopa.ui.theme.LoopaThemeTokens
import com.loopa.ui.theme.microDotBackground

data class FabMenuAction(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit,
)

/**
 * Expandable Candy-Coral Pill FAB Menu over a micro-dotted obsidian backdrop.
 * Animates only compositor properties (alpha, scale, rotation, translation).
 */
@Composable
fun ExpandableCoralPillFabOverlay(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: List<FabMenuAction>,
    modifier: Modifier = Modifier,
    controlsBottomPadding: Dp = 0.dp,
) {
    val reducedMotion = LocalReducedMotion.current
    val expressive = LoopaThemeTokens.expressive
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
        label = "coral_fab_rot",
    )

    Box(modifier = modifier.fillMaxSize()) {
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
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 18.dp + controlsBottomPadding),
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

            Surface(
                onClick = { onExpandedChange(!expanded) },
                shape = RoundedCornerShape(22.dp),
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
                            .graphicsLayer {
                                rotationZ = if (expanded) 0f else rotation
                            },
                    )
                }
            }
        }
    }
}

/**
 * Interactive Weight-Morphing Stat Tile for the 2x2 Watch Rhythm Bento Grid.
 * Uses compositor-only scale & color animations with tabular numerals (`tnum`).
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
        targetValue = if (active) expressive.statActiveBg else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
        label = "stat_tile_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) expressive.onStatActive else MaterialTheme.colorScheme.onSurface,
        animationSpec = LoopaMotion.effectsSnappy(reducedMotion),
        label = "stat_tile_fg",
    )
    val scale by animateFloatAsState(
        targetValue = if (active && !reducedMotion) 1.02f else 1f,
        animationSpec = LoopaMotion.spatialBouncy(reducedMotion),
        label = "stat_tile_scale",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = bgColor,
        contentColor = contentColor,
        modifier = modifier
            .defaultMinSize(minHeight = 112.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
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
