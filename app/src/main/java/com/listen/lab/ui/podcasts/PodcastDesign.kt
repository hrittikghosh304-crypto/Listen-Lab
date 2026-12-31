package com.listen.lab.ui.podcasts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.listen.lab.ui.components.FocusRing
import com.listen.lab.ui.components.systemAnimationsRemoved
import com.listen.lab.ui.theme.Text
import com.listen.lab.ui.theme.interfaceSettings

/**
 * Motion and material tokens for the Podcasts section, following Apple's
 * fluid-interface principles: critically damped default springs, slight
 * momentum bounce on gesture releases, instant pointer-down feedback,
 * specular glass edges, and non-vestibular fallbacks under reduced motion.
 */
@Composable
internal fun podcastReducedMotion(): Boolean =
    interfaceSettings().reduceAnimation || systemAnimationsRemoved()

internal fun <T> podcastSpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 1.0f, stiffness = 460f)

internal fun <T> podcastMomentumSpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.8f, stiffness = 560f)

internal fun <T> podcastStateSpec(reduced: Boolean): FiniteAnimationSpec<T> =
    if (reduced) tween(160) else podcastSpring()

internal fun <T> podcastPlacementSpec(reduced: Boolean): FiniteAnimationSpec<T> =
    if (reduced) snap() else podcastSpring()

/**
 * Spotify-style square artwork shapes: 1:1 covers with crisp, minimal corner
 * rounding scaled gently by cover size rather than pill or heavy card radii.
 */
internal val PodcastArtChipShape: Shape = RoundedCornerShape(4.dp)
internal val PodcastArtThumbShape: Shape = RoundedCornerShape(6.dp)
internal val PodcastArtCoverShape: Shape = RoundedCornerShape(8.dp)

/**
 * Instant touch-down compression with spring release, keeping input
 * responsive from the first frame of contact.
 */
@Composable
internal fun Modifier.tactilePress(
    onClick: () -> Unit,
    pressedScale: Float = 0.965f,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
): Modifier {
    val reduced = podcastReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) pressedScale else 1f,
        animationSpec = if (reduced) snap() else podcastMomentumSpring(),
        label = "podcastPress",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .clickable(
            interactionSource = interaction,
            indication = FocusRing(shape),
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Specular top-lit border that gives surfaces crisp physical thickness
 * without heavy opaque outlines.
 */
@Composable
internal fun Modifier.specularBorder(
    shape: Shape,
    highlighted: Boolean = false,
    width: Dp = 0.75.dp,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val brush = remember(dark, highlighted, colors.primary, colors.outlineVariant) {
        if (highlighted) {
            Brush.verticalGradient(
                listOf(
                    colors.primary.copy(alpha = if (dark) 0.75f else 0.65f),
                    colors.primary.copy(alpha = if (dark) 0.35f else 0.28f),
                ),
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f),
                    colors.outlineVariant.copy(alpha = if (dark) 0.5f else 0.75f),
                ),
            )
        }
    }
    return this.border(BorderStroke(width, brush), shape)
}

/**
 * Tactile pill chip with smooth animated selection state and instant press response.
 */
@Composable
internal fun PodcastFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val reduced = podcastReducedMotion()
    val dark = colors.background.luminance() < 0.5f
    val container by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.surfaceContainerLow,
        animationSpec = if (reduced) snap() else tween(180),
        label = "pillContainer",
    )
    val ink by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface,
        animationSpec = if (reduced) snap() else tween(180),
        label = "pillInk",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outlineVariant.copy(alpha = if (dark) 0.55f else 0.8f),
        animationSpec = if (reduced) snap() else tween(180),
        label = "pillBorder",
    )
    Row(
        modifier
            .heightIn(min = 38.dp)
            .tactilePress(onClick = onClick, pressedScale = 0.95f, shape = CircleShape)
            .background(container, CircleShape)
            .border(0.75.dp, borderColor, CircleShape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .padding(
                start = if (leading != null) 10.dp else 15.dp,
                end = 15.dp,
                top = 7.dp,
                bottom = 7.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(7.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
