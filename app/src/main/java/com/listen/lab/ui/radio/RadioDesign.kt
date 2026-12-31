package com.listen.lab.ui.radio

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.ui.draw.drawBehind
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
import com.listen.lab.ui.components.backdropBlurOn
import com.listen.lab.ui.components.glass
import com.listen.lab.ui.components.systemAnimationsRemoved
import com.listen.lab.ui.theme.Text
import com.listen.lab.ui.theme.interfaceSettings
import kotlinx.coroutines.delay

/**
 * Motion and translucent glass tokens for the Radio section, following Apple's
 * fluid-interface principles: critically damped default springs (`damping 1.0`),
 * momentum springs (`damping 0.8`) on gesture releases, instant pointer-down
 * compression, multi-layer Liquid Glass with specular catchlights, and
 * non-vestibular fallbacks under reduced motion.
 */
@Composable
internal fun radioReducedMotion(): Boolean =
    interfaceSettings().reduceAnimation || systemAnimationsRemoved()

internal fun <T> radioSpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 1.0f, stiffness = 460f)

internal fun <T> radioMomentumSpring(): FiniteAnimationSpec<T> =
    spring(dampingRatio = 0.8f, stiffness = 560f)

internal fun <T> radioPlacementSpec(reduced: Boolean): FiniteAnimationSpec<T> =
    if (reduced) snap() else radioSpring()

/**
 * Scroll-linked backdrop drift for depth separation between floating glass cards
 * and ambient color fields; freezes cleanly when reduced motion is requested.
 */
internal fun LazyListState.radioParallaxOffset(reduced: Boolean): Float =
    if (reduced) 0f
    else ((firstVisibleItemIndex * 220f + firstVisibleItemScrollOffset).coerceAtMost(1400f)) * 0.16f

/**
 * Instant touch-down compression with velocity-preserving spring release so
 * controls respond from the very first frame of contact.
 */
@Composable
internal fun Modifier.radioTactilePress(
    onClick: () -> Unit,
    pressedScale: Float = 0.965f,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
): Modifier {
    val reduced = radioReducedMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduced) pressedScale else 1f,
        animationSpec = if (reduced) snap() else radioMomentumSpring(),
        label = "radioPress",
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
 * Specular top-lit glass rim that gives Radio cards crisp material edge
 * separation over the ambient backdrop.
 */
@Composable
internal fun Modifier.radioSpecularBorder(
    shape: Shape,
    highlighted: Boolean = false,
    width: Dp = 0.9.dp,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() <= 0.5f
    val brush = if (highlighted) {
        remember(dark, colors.primary) {
            Brush.linearGradient(
                listOf(
                    colors.primary.copy(alpha = if (dark) 0.85f else 0.72f),
                    Color.White.copy(alpha = if (dark) 0.24f else 0.55f),
                    colors.primary.copy(alpha = if (dark) 0.42f else 0.34f),
                ),
            )
        }
    } else {
        radioGlassRim(highlighted = false)
    }
    return this.border(BorderStroke(width, brush), shape)
}

/**
 * True Apple-style frosted glass surface container: pairs live Liquid Glass /
 * backdrop blur with calibrated transparency, specular upper catchlight sheen,
 * and bevel rim lighting.
 */
@Composable
internal fun RadioGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    touchResponse: Boolean = false,
    swell: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val blurActive = backdropBlurOn()
    val tint = radioGlassTint(highlighted = highlighted, translucent = blurActive)
    val sheenBrush = remember(dark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (dark) 0.09f else 0.22f),
            0.45f to Color.Transparent,
            0.82f to Color.Transparent,
            1f to Color.White.copy(alpha = if (dark) 0.05f else 0.12f),
        )
    }

    Box(
        modifier
            .glass(shape, tint = tint, touchResponse = touchResponse, swell = swell)
            .drawBehind { drawRect(sheenBrush) }
            .radioSpecularBorder(shape, highlighted = highlighted),
        content = content,
    )
}

/**
 * Subtle staggered spring entrance that gently materializes items once on entry
 * and stays settled when scrolling back, collapsing to instant under reduced motion.
 */
@Composable
internal fun RadioEntrance(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = radioReducedMotion()
    var visible by rememberSaveable { mutableStateOf(reduced) }
    LaunchedEffect(reduced) {
        if (reduced || visible) {
            visible = true
            return@LaunchedEffect
        }
        val staggerMs = (index.coerceIn(0, 8) * 32L)
        if (staggerMs > 0L) delay(staggerMs)
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reduced) snap() else radioSpring(),
        label = "radioEntrance",
    )
    val travelPx = with(LocalDensity.current) { 12.dp.toPx() }
    Box(
        modifier.graphicsLayer {
            alpha = progress.coerceIn(0f, 1f)
            if (!reduced) {
                translationY = (1f - progress) * travelPx
                val s = 0.965f + 0.035f * progress
                scaleX = s
                scaleY = s
            }
        },
    ) {
        content()
    }
}

/**
 * Tactile Apple-style glass pill filter chip with live Liquid Glass touch
 * glow when unselected, smooth color springs on selection, and instant press feedback.
 */
@Composable
internal fun RadioFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable (tint: Color) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val reduced = radioReducedMotion()
    val blurActive = backdropBlurOn()
    val dark = colors.surface.luminance() <= 0.5f
    val container by animateColorAsState(
        targetValue = if (selected) colors.primary else radioGlassTint(highlighted = false, translucent = blurActive),
        animationSpec = if (reduced) snap() else tween(200),
        label = "radioPillContainer",
    )
    val ink by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface,
        animationSpec = if (reduced) snap() else tween(180),
        label = "radioPillInk",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else Color.White.copy(alpha = if (dark) 0.24f else 0.72f),
        animationSpec = if (reduced) snap() else tween(180),
        label = "radioPillBorder",
    )
    Row(
        modifier
            .heightIn(min = 38.dp)
            .glass(CircleShape, tint = container, touchResponse = true, swell = true)
            .radioTactilePress(onClick = onClick, pressedScale = 0.945f, shape = CircleShape)
            .border(0.85.dp, borderColor, CircleShape)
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

/**
 * Calm live beacon dot that gently breathes when active and collapses to a
 * steady dot under reduced motion.
 */
@Composable
internal fun LivePulseDot(
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val reduced = radioReducedMotion()
    val pulse = if (reduced) 1f else {
        val transition = rememberInfiniteTransition(label = "liveBeacon")
        val value by transition.animateFloat(
            initialValue = 0.42f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "liveBeaconAlpha",
        )
        value
    }
    val scale = if (reduced) 1f else 0.9f + 0.16f * pulse
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                alpha = pulse
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(color),
    )
}
