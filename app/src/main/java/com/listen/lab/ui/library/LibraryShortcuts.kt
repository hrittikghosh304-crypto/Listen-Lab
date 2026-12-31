package com.listen.lab.ui.library

import com.listen.lab.ui.theme.AppShapes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listen.lab.data.model.ROW_ART_PX
import com.listen.lab.data.model.artworkAt
import com.listen.lab.i18n.Tr
import com.listen.lab.ui.components.Artwork
import com.listen.lab.ui.components.rememberHaptics
import com.listen.lab.ui.theme.Icon
import com.listen.lab.ui.theme.Text

/** One of Library's shortcuts: what it shows and where a tap on it leads. */
internal class LibraryShortcut(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
)

/** The shortcuts block, for tests to find. */
internal const val LIBRARY_SHORTCUTS_TAG = "library-shortcuts"

/** "1 song", "2 songs". */
internal fun songCount(n: Int): String = if (n == 1) Tr.t("1 song") else Tr.f("{0} songs", n)

/** "1 show", "2 shows". */
internal fun showCount(n: Int): String = if (n == 1) Tr.t("1 show") else Tr.f("{0} shows", n)

/** Liked Music's own colours, as on its cover: a violet that warms to pink. */
private val LIKED_VIOLET = Color(0xFF8C6AF0)
private val LIKED_PINK = Color(0xFFF95AAE)

private val GAP = 8.dp
private val LEAD_HEIGHT = 112.dp
private val LEAD_HEIGHT_WIDE = 76.dp
private val TILE_HEIGHT = 60.dp
private val LEAD_SHAPE: androidx.compose.foundation.shape.CornerBasedShape
    @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = com.listen.lab.ui.theme.AppShapes.large
private val TILE_SHAPE: androidx.compose.foundation.shape.CornerBasedShape
    @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = com.listen.lab.ui.theme.AppShapes.medium

/**
 * The top of Library: Liked Music and Downloads first, larger, each with the covers of
 * the songs last added to it; under them the rest, quieter, on the page's own surface
 * with the theme's accent on their icons. The rest are spread over even rows, as many
 * across as fit (two on a phone), and a row left short shares its width between the
 * tiles in it, so whichever of them are shown, none is left on its own beside a gap.
 */
@Composable
internal fun LibraryShortcuts(
    liked: LibraryShortcut,
    likedCovers: List<String>,
    downloads: LibraryShortcut,
    downloadCovers: List<String>,
    others: List<LibraryShortcut>,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.testTag(LIBRARY_SHORTCUTS_TAG)) {
        val wide = maxWidth >= 600.dp
        val most = if (!wide) 2 else com.listen.lab.ui.gridColumns(maxWidth.value, minCellDp = 200f, spacingDp = GAP.value)
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            LibraryEntrance(index = 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    LeadTile(
                        liked, likedCovers, Modifier.weight(1f), wide,
                        badge = Brush.linearGradient(listOf(LIKED_VIOLET, LIKED_PINK)), onBadge = Color.White, wash = LIKED_VIOLET, tone = 0,
                    )
                    val accent = MaterialTheme.colorScheme.primary
                    LeadTile(
                        downloads, downloadCovers, Modifier.weight(1f), wide,
                        badge = Brush.linearGradient(listOf(accent, accent)), onBadge = MaterialTheme.colorScheme.onPrimary, wash = accent, tone = 1,
                    )
                }
            }
            var rowIndex = 1
            evenRows(others.size, most).fold(0) { start, count ->
                val currentRow = rowIndex++
                LibraryEntrance(index = currentRow) {
                    Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                        for (i in start until start + count) QuietTile(others[i], Modifier.weight(1f))
                    }
                }
                start + count
            }
        }
    }
}

/**
 * How many tiles go in each row for [n] tiles at up to [most] across: as few rows as
 * that allows, filled as evenly as they can be, the fuller rows first.
 */
internal fun evenRows(n: Int, most: Int): List<Int> {
    if (n <= 0) return emptyList()
    val rows = (n + most - 1) / most
    val across = (n + rows - 1) / rows
    return List(rows) { r -> minOf(across, n - r * across) }.filter { it > 0 }
}

/** A tactile press on a tile with synchronized haptic tick and Apple spring release. */
@Composable
private fun Modifier.tap(onClick: () -> Unit, shape: Shape, pressedScale: Float = 0.965f): Modifier {
    val haptics = rememberHaptics()
    return libraryTactilePress(
        onClick = {
            haptics.tick()
            onClick()
        },
        pressedScale = pressedScale,
        shape = shape,
    )
}

/**
 * Liked Music or Downloads (and on the Podcasts tab, the podcast library and Audiobooks):
 * its mark, the covers last added, its name and how many songs.
 * On a phone the name sits under the mark; [wide], where the tile is long and low, beside it.
 */
@Composable
internal fun LeadTile(
    item: LibraryShortcut,
    covers: List<String>,
    modifier: Modifier,
    wide: Boolean,
    badge: Brush,
    onBadge: Color,
    wash: Color,
    /** In the Material look, which coloured container fills the tile (see tonalContainer). */
    tone: Int = 0,
) {
    // The Material look: the whole tile one of the tonal containers, its mark and words in that
    // container's ink, as Material 3 Expressive's colourful cards are.
    val card = if (com.listen.lab.ui.theme.expressiveLook()) com.listen.lab.ui.theme.tonalContainer(tone) else null
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val surface = card?.first ?: if (dark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest
    val shape = LEAD_SHAPE
    val radialWash = remember(wash, dark) {
        Brush.radialGradient(
            colors = listOf(wash.copy(alpha = if (dark) 0.28f else 0.18f), Color.Transparent),
            center = Offset.Zero,
            radius = 440f,
        )
    }
    val linearWash = remember(wash, dark) {
        Brush.linearGradient(
            listOf(wash.copy(alpha = if (dark) 0.16f else 0.10f), wash.copy(alpha = 0f)),
        )
    }
    val tile = modifier
        .height(if (wide) LEAD_HEIGHT_WIDE else LEAD_HEIGHT)
        .libraryCardSurface(shape, containerColor = surface, elevation = if (card != null) 0.dp else 5.dp)
        .tap(item.onClick, shape = shape, pressedScale = 0.96f)
        // Soft luminous wash radiating from the top-left badge corner.
        .then(
            if (card != null) Modifier
            else Modifier.background(radialWash).background(linearWash),
        )
        .padding(14.dp)
    val badgeShape = if (card != null) CircleShape else RoundedCornerShape(11.dp)
    val mark = @Composable {
        Box(
            Modifier
                .size(40.dp)
                .shadow(if (dark || card != null) 0.dp else 4.dp, badgeShape, ambientColor = wash.copy(alpha = 0.3f), spotColor = wash.copy(alpha = 0.3f))
                .clip(badgeShape)
                .then(if (card != null) Modifier.background(card.second) else Modifier.background(badge))
                .border(0.75.dp, Color.White.copy(alpha = if (dark) 0.22f else 0.42f), badgeShape),
            Alignment.Center,
        ) {
            Icon(item.icon, null, Modifier.size(22.dp), tint = card?.first ?: onBadge)
        }
    }
    val words = @Composable {
        Text(
            item.title,
            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = (-0.2).sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = card?.second ?: Color.Unspecified,
        )
        Text(
            item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = card?.second?.copy(alpha = 0.78f) ?: MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (wide) {
        Row(tile, verticalAlignment = Alignment.CenterVertically) {
            mark()
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 12.dp)) { words() }
            CoverFan(covers, surface, size = 40.dp)
        }
    } else {
        Column(tile) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                mark()
                Spacer(Modifier.weight(1f))
                CoverFan(covers, surface)
            }
            Spacer(Modifier.weight(1f))
            words()
        }
    }
}

/** Up to three covers overlapping, the newest in front, each ringed in the tile's colour so they read apart. */
@Composable
internal fun CoverFan(covers: List<String>, ring: Color, size: Dp = 30.dp) {
    val shown = covers.take(3)
    if (shown.isEmpty()) return
    val sleeveShape = RoundedCornerShape(size / 4)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Row(horizontalArrangement = Arrangement.spacedBy(-(size * 0.4f))) {
        shown.reversed().forEach { url ->
            Artwork(
                url.artworkAt(ROW_ART_PX),
                Modifier
                    .size(size)
                    .shadow(if (dark) 0.dp else 3.dp, sleeveShape, ambientColor = Color.Black.copy(alpha = 0.16f), spotColor = Color.Black.copy(alpha = 0.16f))
                    .border(1.5.dp, ring, sleeveShape),
                shape = sleeveShape,
            )
        }
    }
}

/** One of the other shortcuts: its icon on a tinted glass chip, its name and a short line. */
@Composable
private fun QuietTile(item: LibraryShortcut, modifier: Modifier) {
    // In the Material look a plain card with its icon on a round chip of the secondary container.
    val card = if (com.listen.lab.ui.theme.expressiveLook()) com.listen.lab.ui.theme.expressiveCard() else null
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val chip = if (card != null) colors.secondaryContainer else colors.primary.copy(alpha = if (dark) 0.18f else 0.12f)
    val accent = if (card != null) colors.onSecondaryContainer else colors.primary
    val container = card?.first ?: if (dark) colors.surfaceContainer else colors.surfaceContainerLowest
    val shape = TILE_SHAPE
    val chipShape = if (card != null) CircleShape else RoundedCornerShape(10.dp)
    Row(
        modifier
            .height(TILE_HEIGHT)
            .libraryCardSurface(shape, containerColor = container, elevation = if (card != null) 0.dp else 3.dp)
            .tap(item.onClick, shape = shape, pressedScale = 0.965f)
            .padding(start = 11.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(chipShape)
                .background(chip)
                .border(0.6.dp, accent.copy(alpha = if (dark) 0.24f else 0.18f), chipShape),
            Alignment.Center,
        ) {
            Icon(item.icon, null, Modifier.size(18.dp), tint = accent)
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.15).sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = card?.second ?: Color.Unspecified,
            )
            Text(
                item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = card?.second?.copy(alpha = 0.78f) ?: colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
