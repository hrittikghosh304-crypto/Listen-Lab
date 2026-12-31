package com.listen.lab.ui.search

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.delay

/**
 * Shared Apple-design motion, tactile feedback, and specular material tokens
 * for the Search screen and its discovery board.
 */
@Composable
fun searchReducedMotion(): Boolean =
    interfaceSettings().reduceAnimation || systemAnimationsRemoved()

fun <T> searchSpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 1.0f, stiffness = 460f)

fun <T> searchMomentumSpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.8f, stiffness = 560f)

fun <T> searchPlacementSpec(reduced: Boolean): FiniteAnimationSpec<T> =
    if (reduced) snap() else searchSpring()

/**
 * Instant pointer-down compression with velocity-preserving spring release so
 * cards, rows, and pills feel responsive from the first frame of contact.
 */
@Composable
fun Modifier.searchTactilePress(
    onClick: () -> Unit,
    pressedScale: Float = 0.965f,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
): Modifier {
    val reduced = searchReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) pressedScale else 1f,
        animationSpec = if (reduced) snap() else searchMomentumSpring(),
        label = "searchPress",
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
 * Specular top-lit glass rim that gives Search cards and pills clean edge
 * hierarchy without heavy opaque outlines.
 */
@Composable
fun Modifier.searchSpecularBorder(
    shape: Shape,
    highlighted: Boolean = false,
    width: Dp = 0.85.dp,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val brush = remember(dark, highlighted, colors.primary, colors.outlineVariant) {
        if (highlighted) {
            Brush.linearGradient(
                listOf(
                    colors.primary.copy(alpha = if (dark) 0.80f else 0.70f),
                    Color.White.copy(alpha = if (dark) 0.24f else 0.65f),
                    colors.primary.copy(alpha = if (dark) 0.36f else 0.30f),
                ),
            )
        } else {
            Brush.linearGradient(
                listOf(
                    if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.92f),
                    colors.outlineVariant.copy(alpha = if (dark) 0.48f else 0.60f),
                ),
            )
        }
    }
    return this.border(BorderStroke(width, brush), shape)
}

/**
 * Subtle staggered critically-damped entrance for initial discovery tiles,
 * collapsing immediately under reduced motion.
 */
@Composable
fun SearchEntrance(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = searchReducedMotion()
    var visible by rememberSaveable(index, reduced) { mutableStateOf(reduced || index >= 8) }
    LaunchedEffect(reduced) {
        if (reduced || visible) {
            visible = true
            return@LaunchedEffect
        }
        val staggerMs = (index.coerceIn(0, 7) * 24L)
        if (staggerMs > 0L) delay(staggerMs)
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reduced) snap() else searchSpring(),
        label = "searchEntrance",
    )
    val travelPx = with(LocalDensity.current) { 10.dp.toPx() }
    Box(
        modifier.graphicsLayer {
            alpha = progress.coerceIn(0f, 1f)
            if (!reduced) {
                translationY = (1f - progress) * travelPx
                val s = 0.97f + 0.03f * progress
                scaleX = s
                scaleY = s
            }
        },
    ) {
        content()
    }
}

/**
 * Tactile pill filter chip with smooth spring color transition and instant press feedback.
 */
@Composable
fun SearchGlassPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable (tint: Color) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val reduced = searchReducedMotion()
    val dark = colors.background.luminance() < 0.5f
    val container by animateColorAsState(
        targetValue = if (selected) colors.primary else if (dark) colors.surfaceContainer else colors.surfaceContainerLowest,
        animationSpec = if (reduced) snap() else tween(180),
        label = "searchPillBg",
    )
    val ink by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface,
        animationSpec = if (reduced) snap() else tween(180),
        label = "searchPillInk",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outlineVariant.copy(alpha = if (dark) 0.5f else 0.78f),
        animationSpec = if (reduced) snap() else tween(180),
        label = "searchPillBorder",
    )
    Row(
        modifier
            .heightIn(min = 38.dp)
            .searchTactilePress(onClick = onClick, pressedScale = 0.945f, shape = CircleShape)
            .background(container, CircleShape)
            .border(0.8.dp, borderColor, CircleShape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .padding(
                start = if (leading != null) 12.dp else 16.dp,
                end = 16.dp,
                top = 7.dp,
                bottom = 7.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            leading(if (selected) colors.onPrimary else colors.onSurfaceVariant)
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
