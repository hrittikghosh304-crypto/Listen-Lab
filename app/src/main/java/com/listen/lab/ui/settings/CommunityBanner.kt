package com.listen.lab.ui.settings

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.listen.lab.ui.components.FocusRing
import com.listen.lab.ui.components.rememberHaptics
import com.listen.lab.ui.components.systemAnimationsRemoved
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.AppShapes
import com.listen.lab.ui.theme.Icon
import com.listen.lab.ui.theme.Text
import com.listen.lab.ui.theme.interfaceSettings

/**
 * Apple-design Telegram community banner for the About page: translucent frosted
 * Telegram gradient, specular top-lit border, instant pointer-down squash with
 * spring release, and synchronous haptic feedback.
 */
@Composable
internal fun CommunityBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val reduced = interfaceSettings().reduceAnimation || systemAnimationsRemoved()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.97f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.82f, stiffness = 520f),
        label = "telegramBannerPress",
    )
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val bannerShape = RoundedCornerShape(20.dp)
    val fillBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFF2AABEE), Color(0xFF1F93CE)),
        )
    }
    val sheenBrush = remember {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
        )
    }
    val rimBrush = remember(dark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.14f)),
        )
    }

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(bannerShape)
            .background(fillBrush)
            .background(sheenBrush)
            .border(BorderStroke(0.8.dp, rimBrush), bannerShape)
            .clickable(
                interactionSource = interaction,
                indication = FocusRing(bannerShape),
                onClickLabel = "Join the Telegram",
                onClick = {
                    haptics.tick()
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, com.listen.lab.ui.components.Support.TELEGRAM.toUri()),
                        )
                    }
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.20f))
                .border(0.75.dp, Color.White.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(telegramLogo, null, Modifier.size(20.dp), tint = Color.White)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                "Join the Telegram",
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.2).sp),
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                "Updates, feedback & listener community",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
            )
        }
        Icon(
            ImageVector.vectorResource(AppIcons.KeyboardArrowRight),
            null,
            Modifier.size(20.dp),
            tint = Color.White.copy(alpha = 0.9f),
        )
    }
}

internal val TELEGRAM_BLUE = Color(0xFF229ED9)
internal val DISCORD_BLURPLE = Color(0xFF5865F2)

internal val telegramLogo: ImageVector by lazy {
    ImageVector.Builder(name = "Telegram", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply {
            addPath(
                pathData = PathParser().parsePathString(TELEGRAM_PATH).toNodes(),
                fill = SolidColor(Color.White),
            )
        }
        .build()
}

private const val TELEGRAM_PATH =
    "M20.665 3.717l-17.73 6.837c-1.21.486-1.203 1.161-.222 1.462l4.552 1.42 10.532-6.645c.498-.303.953-.14.579.192l-8.533 7.701h-.002l.002.001-.314 4.692c.46 0 .663-.211.921-.46l2.211-2.15 4.599 3.397c.848.467 1.457.227 1.668-.785l3.019-14.228c.309-1.239-.473-1.8-1.282-1.434z"

internal val discordLogo: ImageVector by lazy {
    ImageVector.Builder(name = "Discord", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply {
            addPath(
                pathData = PathParser().parsePathString(DISCORD_PATH).toNodes(),
                fill = SolidColor(Color.White),
            )
        }
        .build()
}

private const val DISCORD_PATH =
    "M20.317 4.3698a19.7913 19.7913 0 0 0-4.8851-1.5152.0741.0741 0 0 0-.0785.0371c-.211.3753-.4447.8648-.6083 1.2495-1.8447-.2762-3.68-.2762-5.4868 0-.1636-.3933-.4058-.8742-.6177-1.2495a.077.077 0 0 0-.0785-.037 19.7363 19.7363 0 0 0-4.8852 1.515.0699.0699 0 0 0-.0321.0277C.5334 9.0458-.319 13.5799.0992 18.0578a.0824.0824 0 0 0 .0312.0561c2.0528 1.5076 4.0413 2.4228 5.9929 3.0294a.0777.0777 0 0 0 .0842-.0276c.4616-.6304.8731-1.2952 1.226-1.9942a.076.076 0 0 0-.0416-.1057c-.6528-.2476-1.2743-.5495-1.8722-.8923a.077.077 0 0 1-.0076-.1277c.1258-.0943.2517-.1923.3718-.2914a.0743.0743 0 0 1 .0776-.0105c3.9278 1.7933 8.18 1.7933 12.0614 0a.0739.0739 0 0 1 .0785.0095c.1202.099.246.1981.3728.2924a.077.077 0 0 1-.0066.1276 12.2986 12.2986 0 0 1-1.873.8914.0766.0766 0 0 0-.0407.1067c.3604.698.7719 1.3628 1.225 1.9932a.076.076 0 0 0 .0842.0286c1.961-.6067 3.9495-1.5219 6.0023-3.0294a.077.077 0 0 0 .0313-.0552c.5004-5.177-.8382-9.6739-3.5485-13.6604a.061.061 0 0 0-.0312-.0286zM8.02 15.3312c-1.1825 0-2.1569-1.0857-2.1569-2.419 0-1.3332.9555-2.4189 2.157-2.4189 1.2108 0 2.1757 1.0952 2.1568 2.419 0 1.3332-.9555 2.4189-2.1569 2.4189zm7.9748 0c-1.1825 0-2.1569-1.0857-2.1569-2.419 0-1.3332.9554-2.4189 2.1569-2.4189 1.2108 0 2.1757 1.0952 2.1568 2.419 0 1.3332-.946 2.4189-2.1568 2.4189Z"

internal val githubLogo: ImageVector by lazy {
    ImageVector.Builder(name = "GitHub", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply {
            addPath(
                pathData = PathParser().parsePathString(GITHUB_PATH).toNodes(),
                fill = SolidColor(Color.White),
            )
        }
        .build()
}

private const val GITHUB_PATH =
    "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12"
