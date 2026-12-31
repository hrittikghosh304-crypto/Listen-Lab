package com.listen.lab.ui.radio

import com.listen.lab.ui.theme.AppShapes

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.listen.lab.data.MusicRepository
import com.listen.lab.data.RadioMixes
import com.listen.lab.data.account.AccountStore
import com.listen.lab.data.model.CARD_ART_PX
import com.listen.lab.data.model.ROW_ART_PX
import com.listen.lab.data.model.ShelfItem
import com.listen.lab.data.model.artworkAt
import com.listen.lab.data.settings.AppSettings
import com.listen.lab.ui.cardMenu
import com.listen.lab.ui.components.Artwork
import com.listen.lab.ui.components.CardMenu
import com.listen.lab.ui.components.CollectionContextMenu
import com.listen.lab.ui.components.ErrorState
import com.listen.lab.ui.components.LocalBackdrop
import com.listen.lab.ui.components.LocalHazeState
import com.listen.lab.ui.components.MarkRefreshBox
import com.listen.lab.ui.components.MenuAnchor
import com.listen.lab.ui.components.MessageState
import com.listen.lab.ui.components.PageHeader
import com.listen.lab.ui.components.SongContextMenu
import com.listen.lab.ui.components.backdropBlurOn
import com.listen.lab.ui.components.glass
import com.listen.lab.ui.components.menuAnchor
import com.listen.lab.ui.components.menuClickable
import com.listen.lab.ui.components.rememberHaptics
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.Icon
import com.listen.lab.ui.theme.Text
import com.listen.lab.ui.theme.rememberArtworkPalette
import com.listen.lab.ui.type
import kotlinx.coroutines.CancellationException

/**
 * The Radio tab: YouTube Music's mixes made for the account. The big
 * ones (Supermix, Discover, New Release, Replay, Archive, and Liked Music) are tiles washed
 * in their covers' colours; the numbered "My Mix" cards run large in a row of their own;
 * each mood follows with its Supermix and numbered mixes. Live stations are at the foot.
 */
@Composable
fun RadioMixesScreen(
    contentPadding: PaddingValues,
    onItemClick: (ShelfItem) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenStations: () -> Unit,
    onSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val signedIn by AccountStore.signedIn.collectAsState()
    var page by remember { mutableStateOf(MusicRepository.cachedMixes()?.let(RadioMixes::arrange)) }
    var failed by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(signedIn, attempt) {
        if (!signedIn) return@LaunchedEffect
        failed = false
        if (attempt > 0 && page != null) refreshing = true
        try {
            page = RadioMixes.arrange(MusicRepository.mixedForYou(fresh = attempt > 0))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            com.listen.lab.data.DebugLog.w("Radio", "mixed for you failed", e)
            if (page == null) failed = true
        } finally {
            refreshing = false
        }
    }
    MarkRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { attempt++ },
        modifier = Modifier.fillMaxSize(),
    ) {
        RadioMixesPage(contentPadding, page, signedIn, failed, { attempt++ }, onItemClick, onOpenLiked, onOpenStations, onSignIn, onOpenSettings)
    }
}

/** The page itself, from what [RadioMixesScreen] has read: null while it's still coming. */
@Composable
internal fun RadioMixesPage(
    contentPadding: PaddingValues,
    page: RadioMixes.Page?,
    signedIn: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    onOpenLiked: () -> Unit,
    onOpenStations: () -> Unit,
    onSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val list = rememberLazyListState()
    val reduced = radioReducedMotion()
    LaunchedEffect(list) {
        com.listen.lab.ui.TabEvents.reselected.collect { if (it == RADIO_ROUTE) list.animateScrollToItem(0) }
    }
    // Only the account in the tab pill: no buttons of the page's own.
    val pill = com.listen.lab.ui.components.rememberTabPill()
    RadioGlassBackdrop(
        parallaxOffset = { list.radioParallaxOffset(reduced) },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val side = 16.dp
            val gap = 12.dp
            val tileWidth = (maxWidth - side * 2 - gap * 2) / 3
            val bigWidth = (maxWidth - side * 2) * 0.62f
            LazyColumn(state = list, contentPadding = contentPadding, modifier = Modifier.fillMaxSize().testTag("radio-mixes")) {
                item(key = "header") {
                    PageHeader(com.listen.lab.ui.theme.tr("Radio"), actions = { com.listen.lab.ui.components.TabPillSlot(pill, onOpenSettings, buttons = 0) })
                }
                val shown = page
                item(key = "tiles") {
                    val tiles: List<@Composable (Modifier) -> Unit> = buildList {
                        when {
                            shown != null -> shown.tiles.forEachIndexed { i, mix ->
                                add { m ->
                                    RadioEntrance(index = i) {
                                        MixTile(mix.title, mix.thumbnailUrl, null, { onItemClick(mix) }, m)
                                    }
                                }
                            }
                            // Still on its way: the tiles' places, so the page doesn't jump when they land.
                            signedIn && !failed -> repeat(5) { add { m -> TilePlaceholder(m) } }
                        }
                        add { m ->
                            RadioEntrance(index = shown?.tiles?.size ?: 5) {
                                MixTile(com.listen.lab.ui.theme.tr("Liked Music"), null, LIKED_COLORS, onOpenLiked, m)
                            }
                        }
                    }
                    Column(Modifier.padding(horizontal = side).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
                        tiles.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { it(Modifier.width(tileWidth)) }
                            }
                        }
                    }
                }
                when {
                    !signedIn -> item(key = "signin") {
                        RadioGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = side, vertical = 20.dp),
                        ) {
                            MessageState(
                                icon = ImageVector.vectorResource(AppIcons.Radio),
                                title = "Your mixes come from YouTube Music",
                                message = "Sign in to see your Supermix, Discover Mix, Replay Mix and a mix for each mood.",
                                action = { Button(onClick = onSignIn) { Text("Sign in") } },
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                    failed -> item(key = "error") {
                        RadioGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = side, vertical = 20.dp),
                        ) {
                            ErrorState("YouTube Music didn't send your mixes just now.", onRetry = onRetry, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                    shown != null -> {
                        if (shown.yours.isNotEmpty()) {
                            item(key = "yours-title") { RowTitle(com.listen.lab.ui.theme.tr("Your Mixes")) }
                            item(key = "yours") {
                                LazyRow(contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(gap)) {
                                    items(shown.yours, key = { it.browseId ?: it.title }) { mix -> BigMixCard(mix, bigWidth) { onItemClick(mix) } }
                                }
                            }
                        }
                        val genreRows = shown.moods + shown.others
                        items(genreRows.size, key = { idx -> "genre-list-$idx-${genreRows[idx].title}" }) { idx ->
                            Box(Modifier.animateItem(placementSpec = radioPlacementSpec(reduced))) {
                                GenreListSection(
                                    row = genreRows[idx],
                                    onItemClick = onItemClick,
                                    modifier = Modifier.padding(top = 18.dp),
                                )
                            }
                        }
                    }
                }
                item(key = "stations") { StationsRow(onOpenStations, Modifier.padding(top = 20.dp, bottom = 16.dp)) }
            }
        }
    }
}

/**
 * Ambient luminous green-and-frost backdrop for the Radio screens so foreground cards and
 * pills using [Modifier.glass] refract real layered lime-and-frost gradients cleanly.
 */
@Composable
internal fun RadioGlassBackdrop(
    modifier: Modifier = Modifier,
    parallaxOffset: () -> Float = { 0f },
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val backdrop = rememberLayerBackdrop()
    val haze = rememberHazeState()
    val ui = com.listen.lab.ui.theme.interfaceSettings()
    val sampled = com.listen.lab.ui.components.backdropBlurSupported && !ui.reduceBlur

    val primaryGlow = scheme.primary.copy(alpha = if (dark) 0.34f else 0.22f)
    val softLimeGlow = scheme.primaryContainer.copy(alpha = if (dark) 0.28f else 0.54f)
    val lowerGreenGlow = lerp(scheme.primary, scheme.tertiary, 0.35f).copy(alpha = if (dark) 0.22f else 0.18f)
    val orbPrimary = remember(primaryGlow) { Brush.radialGradient(listOf(primaryGlow, Color.Transparent)) }
    val orbLime = remember(softLimeGlow) { Brush.radialGradient(listOf(softLimeGlow, Color.Transparent)) }
    val orbLower = remember(lowerGreenGlow) { Brush.radialGradient(listOf(lowerGreenGlow, Color.Transparent)) }

    Box(modifier.fillMaxSize()) {
        // Translate pre-built radial gradient layers via graphicsLayer so scrolling causes zero Brush/shader allocations.
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds()
                .layerBackdrop(backdrop)
                .hazeSource(haze)
                .background(scheme.background),
        ) {
            Box(
                Modifier
                    .size(520.dp)
                    .offset(x = (-180).dp, y = (-180).dp)
                    .graphicsLayer { translationY = -parallaxOffset() * 0.65f }
                    .background(orbPrimary),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(560.dp)
                    .offset(x = 200.dp, y = 40.dp)
                    .graphicsLayer { translationY = -parallaxOffset() * 0.4f }
                    .background(orbLime),
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .size(600.dp)
                    .offset(x = (-140).dp, y = 160.dp)
                    .graphicsLayer { translationY = -parallaxOffset() * 0.85f }
                    .background(orbLower),
            )
        }
        CompositionLocalProvider(
            LocalBackdrop provides backdrop.takeIf { sampled },
            LocalHazeState provides haze.takeIf { !ui.reduceBlur },
        ) {
            content()
        }
    }
}

/**
 * Frosted glass film calibrated for Radio: translucent when dynamic blur /
 * Liquid Glass is active so refracted fields glow through, and solid-frosted when blur is reduced.
 */
@Composable
internal fun radioGlassTint(highlighted: Boolean = false, translucent: Boolean = false): Color {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    if (translucent) {
        return when {
            highlighted && dark -> lerp(scheme.primaryContainer, scheme.primary, 0.42f).copy(alpha = 0.28f)
            highlighted -> lerp(Color.White, scheme.primary, 0.22f).copy(alpha = 0.38f)
            dark -> lerp(scheme.surfaceContainerHigh, scheme.primary, 0.08f).copy(alpha = 0.20f)
            else -> lerp(Color.White, scheme.primary, 0.06f).copy(alpha = 0.32f)
        }
    }
    return when {
        highlighted && dark -> lerp(scheme.primaryContainer, scheme.primary, 0.38f).copy(alpha = 0.62f)
        highlighted -> lerp(Color.White, scheme.primary, 0.16f).copy(alpha = 0.84f)
        dark -> lerp(scheme.surfaceContainerHigh, scheme.primary, 0.06f).copy(alpha = 0.62f)
        else -> lerp(Color.White, scheme.primary, 0.04f).copy(alpha = 0.78f)
    }
}

/** Diagonal specular bevel border with subtle Lime Green catchlights on frosted glass cards. */
@Composable
internal fun radioGlassRim(highlighted: Boolean = false): Brush {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    return remember(dark, highlighted, scheme.primary) {
        val lead = lerp(Color.White, scheme.primary, if (highlighted) 0.28f else 0.12f)
        val trail = lerp(Color.White, scheme.primary, if (highlighted) 0.85f else 0.35f)
        Brush.linearGradient(
            0f to lead.copy(alpha = if (dark) 0.58f else 0.90f),
            0.48f to Color.White.copy(alpha = if (dark) 0.16f else 0.38f),
            1f to trail.copy(alpha = if (dark) 0.44f else 0.62f),
        )
    }
}

/** The route of the Radio tab. */
const val RADIO_ROUTE = "mixes"

/** Liked Music's tile: no cover of its own, so a violet that warms to pink. */
private val LIKED_COLORS = listOf(Color(0xFF8A5CD6), Color(0xFFD45AA8))

@Composable
private fun RowTitle(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 12.dp),
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A square of tinted glass: the cover's two main colours from corner to corner under a soft
 * specular sheen, a beveled glass rim, the mix's wave in the middle and its name on a frosted strip.
 */
@Composable
private fun MixTile(label: String, artUrl: String?, colors: List<Color>?, onClick: () -> Unit, modifier: Modifier) {
    val palette = colors ?: rememberArtworkPalette(artUrl?.artworkAt(160))
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val haptics = rememberHaptics()
    val a = palette.getOrNull(0) ?: scheme.surfaceContainerHighest
    val b = palette.getOrNull(1) ?: palette.getOrNull(0) ?: scheme.surfaceContainerHigh
    val shape = RoundedCornerShape(14.dp)
    val bodyBrush = remember(a, b) {
        Brush.linearGradient(listOf(lerp(a, Color.White, 0.14f), lerp(a, b, 0.5f), lerp(b, Color.Black, 0.34f)))
    }
    val glowBrush = remember { Brush.radialGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Transparent), radius = 380f) }
    val sheenBrush = remember { Brush.verticalGradient(0f to Color.White.copy(alpha = 0.2f), 0.42f to Color.Transparent) }
    val rim = remember {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.62f),
            0.48f to Color.White.copy(alpha = 0.16f),
            1f to Color.White.copy(alpha = 0.36f),
        )
    }
    Box(
        modifier
            .aspectRatio(1f)
            .shadow(
                elevation = if (dark) 0.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.14f),
            )
            .radioTactilePress(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                pressedScale = 0.945f,
                shape = shape,
            )
            .background(bodyBrush)
            .background(glowBrush)
            .background(sheenBrush)
            .border(BorderStroke(1.dp, rim), shape),
    ) {
        // The ListenLab mark (the launcher icon's, whose shape fills the middle half of its square).
        Icon(
            androidx.compose.ui.res.painterResource(com.listen.lab.R.drawable.ic_launcher_monochrome), null,
            Modifier.align(Alignment.Center).padding(bottom = 18.dp).size(86.dp),
            tint = Color.White,
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f))))
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = (-0.1).sp),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TilePlaceholder(modifier: Modifier) {
    val shape = RoundedCornerShape(14.dp)
    val reduced = radioReducedMotion()
    val alpha = if (reduced) 0.7f else {
        val pulse = rememberInfiniteTransition(label = "tilePlaceholder")
        val value by pulse.animateFloat(
            initialValue = 0.55f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "tilePlaceholderAlpha",
        )
        value
    }
    RadioGlassSurface(
        shape = shape,
        modifier = modifier
            .aspectRatio(1f)
            .graphicsLayer { this.alpha = alpha },
    ) {}
}

/** A "My Mix" Liquid Glass card: inset artwork with a floating glass play badge over a tinted glass body. */
@Composable
private fun BigMixCard(mix: ShelfItem, width: Dp, onClick: () -> Unit) {
    val palette = rememberArtworkPalette(mix.thumbnailUrl?.artworkAt(160))
    val scheme = MaterialTheme.colorScheme
    val tone = palette.getOrNull(0) ?: scheme.surfaceContainerHighest
    val shape = RoundedCornerShape(6.dp)
    val cardTint = lerp(tone, Color.Black, 0.56f).copy(alpha = 0.88f)
    Column(
        Modifier
            .width(width)
            .glass(shape, tint = cardTint, touchResponse = false, swell = false)
            .border(BorderStroke(1.dp, radioGlassRim()), shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp)) {
            Artwork(
                mix.thumbnailUrl.artworkAt(CARD_ART_PX),
                Modifier.fillMaxWidth().aspectRatio(1f),
                RoundedCornerShape(6.dp),
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(BorderStroke(0.75.dp, Color.White.copy(alpha = 0.48f)), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    ImageVector.vectorResource(AppIcons.PlayArrow),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color.White,
                )
            }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                mix.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                mix.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = lerp(tone, Color.White, 0.65f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(42.dp),
            )
        }
    }
}

/** Live stations, the Live Radio directory entry card at the foot of the Radio tab. */
@Composable
private fun StationsRow(onClick: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(20.dp)
    RadioGlassSurface(
        shape = shape,
        highlighted = true,
        touchResponse = true,
        swell = true,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(
                elevation = if (dark) 0.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.14f),
            )
            .radioTactilePress(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                pressedScale = 0.97f,
                shape = shape,
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            scheme.primary.copy(alpha = if (dark) 0.18f else 0.11f),
                            Color.Transparent,
                        ),
                        center = Offset.Zero,
                        radius = 520f,
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(scheme.primary, lerp(scheme.primary, scheme.tertiary, 0.25f)),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(ImageVector.vectorResource(AppIcons.Radio), null, Modifier.size(22.dp), tint = scheme.onPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LivePulseDot(color = scheme.primary, size = 7.dp)
                    Text(
                        "LIVE RADIO",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                }
                Text(
                    "Live radio stations",
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = (-0.2).sp),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Stations near you, by country and by genre",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(ImageVector.vectorResource(AppIcons.KeyboardArrowRight), null, Modifier.size(20.dp), tint = scheme.onPrimaryContainer)
            }
        }
    }
}

/**
 * Apple-style grouped translucent card layout for mood & genre sections below Your Mixes:
 * displays an optical-tracked header with a mix count pill and houses the mixes inside a
 * single frosted glass card with inset separators and instant tactile press response.
 */
@Composable
private fun GenreListSection(
    row: RadioMixes.Row,
    onItemClick: (ShelfItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val cardShape = RoundedCornerShape(18.dp)
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 2.dp, end = 2.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                row.title,
                style = MaterialTheme.typography.titleLarge.copy(letterSpacing = (-0.3).sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${row.items.size}",
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(scheme.primaryContainer.copy(alpha = 0.85f))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
        RadioGlassSurface(
            shape = cardShape,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (dark) 0.dp else 4.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = 0.1f),
                    spotColor = Color.Black.copy(alpha = 0.1f),
                ),
        ) {
            Column(Modifier.fillMaxWidth()) {
                row.items.forEachIndexed { index, mix ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 80.dp, end = 14.dp),
                            thickness = 0.6.dp,
                            color = scheme.outlineVariant.copy(alpha = 0.45f),
                        )
                    }
                    GenreMixLineRow(mix = mix, onClick = { onItemClick(mix) })
                }
            }
        }
    }
}

@Composable
private fun GenreMixLineRow(mix: ShelfItem, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val menu = mix.cardMenu()
    val anchor = remember { MenuAnchor() }
    val view = LocalView.current
    val haptics = rememberHaptics()
    var contextOpen by remember { mutableStateOf(false) }
    val at = anchor.rect
    if (contextOpen && at != null && menu != null) {
        val preview: @Composable () -> Unit = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(scheme.surfaceContainerHigh)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Artwork(mix.thumbnailUrl.artworkAt(ROW_ART_PX), Modifier.size(48.dp), RoundedCornerShape(8.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(mix.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (mix.subtitle.isNotBlank()) {
                        Text(mix.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        when (menu) {
            is CardMenu.ForSong -> SongContextMenu(menu.song, at, onDismiss = { contextOpen = false }, preview = preview)
            is CardMenu.ForList -> CollectionContextMenu(menu.list, at, onDismiss = { contextOpen = false }, preview = preview)
        }
    }
    val rowShape = RoundedCornerShape(14.dp)
    val tap = {
        haptics.tick()
        onClick()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .menuAnchor(anchor, view)
            .then(
                if (menu == null) Modifier.radioTactilePress(onClick = tap, pressedScale = 0.98f, shape = rowShape)
                else Modifier.clip(rowShape).menuClickable(onClick = tap, onLongClick = { haptics.press(); contextOpen = true }),
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            mix.thumbnailUrl.artworkAt(ROW_ART_PX),
            Modifier
                .size(52.dp)
                .border(BorderStroke(0.5.dp, scheme.outlineVariant.copy(alpha = 0.6f)), RoundedCornerShape(8.dp)),
            RoundedCornerShape(8.dp),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                mix.title,
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = (-0.2).sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (mix.subtitle.isNotBlank()) {
                Text(
                    mix.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(scheme.primaryContainer.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                ImageVector.vectorResource(AppIcons.PlayArrow),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = scheme.onPrimaryContainer,
            )
        }
    }
}
