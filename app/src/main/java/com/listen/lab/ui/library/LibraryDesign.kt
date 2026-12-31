package com.listen.lab.ui.library

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.listen.lab.ui.components.FocusRing
import com.listen.lab.ui.components.systemAnimationsRemoved
import com.listen.lab.ui.theme.interfaceSettings
import kotlinx.coroutines.delay

/**
 * Motion and layered surface tokens for Library, aligned with Apple's fluid-interface
 * principles: critically damped default springs (`damping 1.0`), momentum springs
 * (`damping 0.8`) on press releases, instant touch-down feedback, specular catchlights,
 * and calm non-vestibular fallbacks under reduced motion.
 */
@Composable
internal fun libraryReducedMotion(): Boolean =
    interfaceSettings().reduceAnimation || systemAnimationsRemoved()

internal fun <T> librarySpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 1.0f, stiffness = 460f)

internal fun <T> libraryMomentumSpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.8f, stiffness = 560f)

internal fun <T> libraryPlacementSpec(reduced: Boolean): FiniteAnimationSpec<T> =
    if (reduced) snap() else librarySpring()

/**
 * Instant touch-down compression with momentum-spring release so tiles and pills
 * respond physically from the first frame of contact.
 */
@Composable
internal fun Modifier.libraryTactilePress(
    onClick: () -> Unit,
    pressedScale: Float = 0.965f,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
): Modifier {
    val reduced = libraryReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) pressedScale else 1f,
        animationSpec = if (reduced) snap() else libraryMomentumSpring(),
        label = "libraryPress",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .semantics { role = Role.Button }
        .clickable(
            interactionSource = interaction,
            indication = FocusRing(shape),
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Top-lit specular glass rim that separates cards cleanly against light and dark
 * backgrounds without heavy opaque outlines.
 */
@Composable
internal fun Modifier.librarySpecularBorder(
    shape: Shape,
    highlighted: Boolean = false,
    width: Dp = 0.8.dp,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val brush = remember(dark, highlighted, colors.primary, colors.outlineVariant) {
        if (highlighted) {
            Brush.linearGradient(
                listOf(
                    colors.primary.copy(alpha = if (dark) 0.78f else 0.68f),
                    Color.White.copy(alpha = if (dark) 0.22f else 0.6f),
                    colors.primary.copy(alpha = if (dark) 0.36f else 0.30f),
                ),
            )
        } else {
            Brush.linearGradient(
                listOf(
                    if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.92f),
                    colors.outlineVariant.copy(alpha = if (dark) 0.48f else 0.55f),
                ),
            )
        }
    }
    return this.border(BorderStroke(width, brush), shape)
}

/**
 * Subtle layered elevation with soft ambient shadow (in light mode), surface fill,
 * upper specular sheen, and specular edge rim.
 */
@Composable
internal fun Modifier.libraryCardSurface(
    shape: Shape,
    containerColor: Color,
    elevation: Dp = 4.dp,
    highlighted: Boolean = false,
): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val sheenBrush = remember(dark) {
        val topSheen = if (dark) 0.055f else 0.32f
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = topSheen),
            0.45f to Color.Transparent,
        )
    }
    return this
        .shadow(
            elevation = if (dark) 0.dp else elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.10f),
            spotColor = Color.Black.copy(alpha = 0.10f),
        )
        .clip(shape)
        .background(containerColor)
        .drawBehind { drawRect(sheenBrush) }
        .librarySpecularBorder(shape, highlighted = highlighted)
}

/**
 * Staggered critically-damped spring entrance for Library grids and shelves, playing
 * once cleanly per visit and collapsing immediately when reduced motion is enabled.
 */
@Composable
internal fun LibraryEntrance(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = libraryReducedMotion()
    var visible by rememberSaveable { mutableStateOf(reduced) }
    LaunchedEffect(reduced) {
        if (reduced || visible) {
            visible = true
            return@LaunchedEffect
        }
        val staggerMs = (index.coerceIn(0, 6) * 26L)
        if (staggerMs > 0L) delay(staggerMs)
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reduced) snap() else librarySpring(),
        label = "libraryEntrance",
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
