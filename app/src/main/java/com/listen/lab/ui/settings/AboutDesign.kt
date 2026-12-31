package com.listen.lab.ui.settings

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listen.lab.ui.components.FocusRing
import com.listen.lab.ui.components.rememberHaptics
import com.listen.lab.ui.components.systemAnimationsRemoved
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.Icon
import com.listen.lab.ui.theme.Text
import com.listen.lab.ui.theme.interfaceSettings
import com.listen.lab.ui.theme.tabular
import kotlinx.coroutines.delay

/**
 * Staggered critically-damped entrance for About section groups, collapsing cleanly under reduced motion.
 */
@Composable
internal fun AboutEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    var visible by rememberSaveable(index, reduced) { mutableStateOf(reduced) }
    LaunchedEffect(reduced) {
        if (reduced || visible) {
            visible = true
            return@LaunchedEffect
        }
        val stagger = (index.coerceIn(0, 8) * 26L)
        if (stagger > 0L) delay(stagger)
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 1.0f, stiffness = 440f),
        label = "aboutEntrance",
    )
    val travelPx = with(LocalDensity.current) { 10.dp.toPx() }
    Box(
        modifier.graphicsLayer {
            alpha = progress
            if (!reduced) {
                translationY = (1f - progress) * travelPx
                val sc = 0.98f + 0.02f * progress
                scaleX = sc
                scaleY = sc
            }
        },
    ) {
        content()
    }
}

/**
 * Clean Apple section eyebrow with restrained optical tracking.
 */
@Composable
internal fun AboutSectionLabel(title: String, modifier: Modifier = Modifier) {
    Text(
        com.listen.lab.ui.theme.tr(title).uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.9.sp),
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 8.dp),
    )
}

/**
 * Quiet Apple grouped surface: crisp hairline rim, clean foreground separation,
 * no muddy grey drop shadows or visual clutter.
 */
@Composable
internal fun AboutGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    paddingHorizontal: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val bg = if (dark) colors.surfaceContainer else colors.surfaceContainerLowest
    val rim = remember(dark, colors.outlineVariant) {
        Brush.verticalGradient(
            listOf(
                if (dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f),
                colors.outlineVariant.copy(alpha = if (dark) 0.34f else 0.42f),
            ),
        )
    }

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = paddingHorizontal)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(0.75.dp, rim), shape),
        content = content,
    )
}

/**
 * Clean centered Apple-style app identity header at the top of the About page.
 */
@Composable
internal fun AboutAppHeroCard(versionName: String) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val iconShape = RoundedCornerShape(18.dp)
    val badgeBg = remember(colors.primary, colors.tertiary) {
        Brush.linearGradient(listOf(colors.primary, colors.tertiary.copy(alpha = 0.9f)))
    }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(60.dp)
                .clip(iconShape)
                .background(badgeBg)
                .border(0.85.dp, Color.White.copy(alpha = 0.35f), iconShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ImageVector.vectorResource(AppIcons.MusicNote), null, Modifier.size(30.dp), tint = Color.White)
        }
        Text(
            "Listen Lab",
            style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = (-0.5).sp),
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
        )
        Box(
            Modifier
                .clip(CircleShape)
                .background(if (dark) colors.surfaceContainer else colors.surfaceContainerLow)
                .border(0.7.dp, colors.outlineVariant.copy(alpha = 0.45f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                "Version $versionName · Open Source",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.1.sp),
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * Seamless Apple-design three-segment action bar inside a single frosted glass card:
 * no nested boxes, cohesive translucent icon discs, adjacent hairline dividers that fade
 * smoothly during press, instant spring compression, and synchronous haptics.
 */
@Composable
internal fun AboutCommunityDock(
    onTelegram: () -> Unit,
    onStar: () -> Unit,
    onSupport: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    var pressedCell by remember { mutableIntStateOf(-1) }
    val divider01Alpha by animateFloatAsState(
        targetValue = if (pressedCell == 0 || pressedCell == 1) 0f else 1f,
        animationSpec = if (reduced) snap() else tween(140),
        label = "dockDiv01",
    )
    val divider12Alpha by animateFloatAsState(
        targetValue = if (pressedCell == 1 || pressedCell == 2) 0f else 1f,
        animationSpec = if (reduced) snap() else tween(140),
        label = "dockDiv12",
    )
    val dividerColor = colors.outlineVariant.copy(alpha = 0.36f)

    AboutGlassCard(shape = RoundedCornerShape(22.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CommunityDockCell(
                title = "Telegram",
                subtitle = "Community",
                icon = telegramLogo,
                accent = TELEGRAM_BLUE,
                onPressChanged = { pressedCell = if (it) 0 else if (pressedCell == 0) -1 else pressedCell },
                onClick = onTelegram,
                modifier = Modifier.weight(1f),
            )
            VerticalDivider(
                Modifier
                    .height(34.dp)
                    .graphicsLayer { alpha = divider01Alpha },
                thickness = 0.75.dp,
                color = dividerColor,
            )
            CommunityDockCell(
                title = "Star",
                subtitle = "GitHub",
                icon = ImageVector.vectorResource(AppIcons.Star),
                accent = colors.onSurface,
                onPressChanged = { pressedCell = if (it) 1 else if (pressedCell == 1) -1 else pressedCell },
                onClick = onStar,
                modifier = Modifier.weight(1f),
            )
            VerticalDivider(
                Modifier
                    .height(34.dp)
                    .graphicsLayer { alpha = divider12Alpha },
                thickness = 0.75.dp,
                color = dividerColor,
            )
            CommunityDockCell(
                title = "Support",
                subtitle = "₹10 · ₹50+",
                icon = ImageVector.vectorResource(AppIcons.Favorite),
                accent = colors.primary,
                onPressChanged = { pressedCell = if (it) 2 else if (pressedCell == 2) -1 else pressedCell },
                onClick = onSupport,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CommunityDockCell(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onPressChanged: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    LaunchedEffect(pressed) { onPressChanged(pressed) }

    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.93f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.78f, stiffness = 560f),
        label = "communityDockCellScale",
    )
    val pressBg by animateColorAsState(
        targetValue = if (pressed) colors.onSurface.copy(alpha = if (dark) 0.08f else 0.05f) else Color.Transparent,
        animationSpec = if (reduced) snap() else tween(120),
        label = "communityDockCellBg",
    )
    val cellShape = RoundedCornerShape(16.dp)
    val discBg = accent.copy(alpha = if (dark) 0.16f else 0.10f)
    val discRim = accent.copy(alpha = if (dark) 0.28f else 0.18f)

    Column(
        modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(cellShape)
            .background(pressBg)
            .clickable(
                interactionSource = interaction,
                indication = FocusRing(cellShape),
                onClickLabel = "$title · $subtitle",
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(discBg)
                .border(0.75.dp, discRim, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = accent)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                com.listen.lab.ui.theme.tr(title),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = (-0.15).sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                com.listen.lab.ui.theme.tr(subtitle),
                style = MaterialTheme.typography.labelSmall.tabular,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Symmetrical Apple-style action tile for equal-height two-column rows (paired with `IntrinsicSize.Max`).
 */
@Composable
internal fun AboutActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightAccent: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.96f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.82f, stiffness = 540f),
        label = "aboutTileScale",
    )
    val shape = RoundedCornerShape(20.dp)
    val bg = when {
        highlightAccent -> colors.primaryContainer.copy(alpha = if (dark) 0.45f else 0.55f)
        dark -> colors.surfaceContainer
        else -> colors.surfaceContainerLowest
    }
    val rim = remember(dark, highlightAccent, colors.primary, colors.outlineVariant) {
        Brush.verticalGradient(
            listOf(
                if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.95f),
                (if (highlightAccent) colors.primary else colors.outlineVariant).copy(alpha = if (dark) 0.36f else 0.45f),
            ),
        )
    }
    val iconBg = if (highlightAccent) colors.primary else colors.onSurface.copy(alpha = if (dark) 0.10f else 0.06f)
    val iconTint = if (highlightAccent) colors.onPrimary else colors.onSurface

    Column(
        modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .border(BorderStroke(0.75.dp, rim), shape)
            .clickable(
                interactionSource = interaction,
                indication = FocusRing(shape),
                onClickLabel = title,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, Modifier.size(18.dp), tint = iconTint)
            }
            Icon(
                ImageVector.vectorResource(AppIcons.KeyboardArrowRight),
                null,
                Modifier.size(18.dp),
                tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
        Column(
            Modifier.padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                com.listen.lab.ui.theme.tr(title),
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.2).sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                com.listen.lab.ui.theme.tr(subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Quiet tonal icon circle matching Apple's monochrome/primary hierarchy.
 */
@Composable
internal fun AboutTonalIcon(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    containerTint: Color = MaterialTheme.colorScheme.onSurface.copy(
        alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.10f else 0.06f,
    ),
) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(containerTint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = tint)
    }
}

/**
 * Clean interactive Apple settings row with pointer-down squash, optional trailing pill, and chevron.
 */
@Composable
internal fun AboutActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    badge: String? = null,
    accentIcon: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.985f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.85f, stiffness = 580f),
        label = "aboutRowScale",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = FocusRing(RoundedCornerShape(0.dp)),
                onClickLabel = title,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AboutTonalIcon(
            icon = icon,
            tint = if (accentIcon) colors.primary else colors.onSurface,
            containerTint = if (accentIcon) colors.primary.copy(alpha = if (dark) 0.18f else 0.11f)
            else colors.onSurface.copy(alpha = if (dark) 0.10f else 0.06f),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                com.listen.lab.ui.theme.tr(title),
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.2).sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badge != null) {
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(if (dark) colors.surfaceContainerHigh else colors.surfaceContainerLow)
                    .border(0.7.dp, colors.outlineVariant.copy(alpha = 0.4f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        Icon(
            ImageVector.vectorResource(AppIcons.KeyboardArrowRight),
            null,
            Modifier.size(18.dp),
            tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
        )
    }
}

/**
 * Clean toggle row matching the quiet monochrome/primary palette and smooth spring/haptic response.
 */
@Composable
internal fun AboutToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    val haptics = rememberHaptics()
    val iconTint by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.onSurfaceVariant,
        animationSpec = if (reduced) snap() else tween(200),
        label = "aboutToggleTint",
    )
    val circleBg by animateColorAsState(
        targetValue = if (checked) colors.primary.copy(alpha = if (dark) 0.20f else 0.12f)
        else colors.onSurface.copy(alpha = if (dark) 0.08f else 0.05f),
        animationSpec = if (reduced) snap() else tween(200),
        label = "aboutToggleCircle",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = title) {
                haptics.tick()
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AboutTonalIcon(icon = icon, tint = iconTint, containerTint = circleBg)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                com.listen.lab.ui.theme.tr(title),
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.2).sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                com.listen.lab.ui.theme.tr(subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(4.dp))
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                haptics.tick()
                onCheckedChange(next)
            },
        )
    }
}

@Composable
internal fun AboutRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
        thickness = 0.75.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}
