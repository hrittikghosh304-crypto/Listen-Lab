package com.listen.lab.ui.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listen.lab.data.ExploreFeed
import com.listen.lab.data.MusicRepository
import com.listen.lab.data.model.CARD_ART_PX
import com.listen.lab.data.model.MoodGenre
import com.listen.lab.data.model.ShelfItem
import com.listen.lab.data.model.UiState
import com.listen.lab.data.model.artworkAt
import com.listen.lab.ui.components.Artwork
import com.listen.lab.ui.components.ErrorState
import com.listen.lab.ui.components.MessageState
import com.listen.lab.ui.components.PageHeader
import com.listen.lab.ui.components.Placeholder
import com.listen.lab.ui.components.ShelfPlaceholder
import com.listen.lab.ui.components.rememberHaptics
import com.listen.lab.ui.gridColumns
import com.listen.lab.ui.home.HomeShelfView
import com.listen.lab.ui.rememberLoader
import com.listen.lab.ui.search.SearchEntrance
import com.listen.lab.ui.search.SearchGlassPill
import com.listen.lab.ui.search.searchPlacementSpec
import com.listen.lab.ui.search.searchReducedMotion
import com.listen.lab.ui.search.searchSpecularBorder
import com.listen.lab.ui.search.searchTactilePress
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.AppShapes
import com.listen.lab.ui.theme.Text
import kotlin.math.absoluteValue
import kotlinx.coroutines.sync.withPermit

/**
 * Explore as a board, Pinterest-style: artist pills to jump straight to an
 * artist, chips to narrow the board, then moods, genres, new albums and
 * chart playlists in two columns of differently sized cards (more on a
 * tablet; see [TileColumns]).
 */
@Composable
fun ExploreScreen(
    contentPadding: PaddingValues,
    onMoodClick: (MoodGenre) -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    /** False inside the Search page, which has its own bar at the top. */
    showHeader: Boolean = true,
) {
    val header: (@Composable () -> Unit)? = if (!showHeader) null else ({
        PageHeader(com.listen.lab.ui.theme.tr("Explore"), actions = onOpenSettings?.let { open -> { com.listen.lab.ui.components.AccountButton(open) } })
    })
    val loader = rememberLoader("explore:canvas") { ExploreFeed.load() }
    val state by loader.state.collectAsState()
    var filter by rememberSaveable { mutableStateOf<String?>(null) }

    when (val s = state) {
        is UiState.Error -> Column(Modifier.fillMaxSize()) {
            header?.invoke()
            Box(Modifier.fillMaxSize().padding(contentPadding), Alignment.Center) { ErrorState(s.message, onRetry = { loader.reload() }) }
        }
        else -> ExploreBoard((s as? UiState.Success)?.data, contentPadding, filter, { filter = it }, onMoodClick, onItemClick, header)
    }
}

/** The board itself, from a loaded [canvas] (null while it loads). */
@Composable
internal fun ExploreBoard(
    canvas: ExploreFeed.Canvas?,
    contentPadding: PaddingValues,
    filter: String?,
    onFilter: (String?) -> Unit,
    onMoodClick: (MoodGenre) -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    header: (@Composable () -> Unit)? = { PageHeader("Explore") },
) {
    val tiles = remember(canvas, filter) { canvas?.tiles?.filter { filter == null || it.kind.name == filter }.orEmpty() }
    val reduced = searchReducedMotion()
    val haptics = rememberHaptics()
    // Back to the top when its button is tapped again: Explore's own tab, or Search, where it lives without a header.
    val grid = rememberLazyStaggeredGridState()
    LaunchedEffect(grid, header == null) {
        val route = if (header == null) com.listen.lab.ui.search.SEARCH_TAB_ROUTE else "explore"
        com.listen.lab.ui.TabEvents.reselected.collect { if (it == route) grid.animateScrollToItem(0) }
    }
    LazyVerticalStaggeredGrid(
        state = grid,
        columns = TileColumns,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 14.dp,
        modifier = Modifier.fillMaxSize(),
    ) {
        if (header != null) item(span = StaggeredGridItemSpan.FullLine, key = "header") { header() }
        if (canvas == null) {
            item(span = StaggeredGridItemSpan.FullLine, key = "pillsLoading") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                    repeat(4) { Placeholder(Modifier.width(110.dp).height(44.dp), CircleShape) }
                }
            }
            items(10, key = { "ph$it" }) { i ->
                Placeholder(Modifier.fillMaxWidth().height(tileHeights[i % tileHeights.size]), RoundedCornerShape(18.dp))
            }
            return@LazyVerticalStaggeredGrid
        }
        if (canvas.artists.isNotEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine, key = "artists") {
                val artistsState = rememberLazyListState()
                LazyRow(
                    state = artistsState,
                    flingBehavior = rememberSnapFlingBehavior(artistsState),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(canvas.artists, key = { it.browseId }) { a ->
                        ArtistPill(a) { onItemClick(ShelfItem(a.name, "", a.thumbnailUrl, null, a.browseId)) }
                    }
                }
            }
        }
        item(span = StaggeredGridItemSpan.FullLine, key = "filters") {
            val filtersState = rememberLazyListState()
            LazyRow(
                state = filtersState,
                flingBehavior = rememberSnapFlingBehavior(filtersState),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all") {
                    SearchGlassPill("For you", filter == null, onClick = {
                        haptics.tick()
                        onFilter(null)
                    })
                }
                items(ExploreFeed.Kind.entries.filter { k -> canvas.tiles.any { it.kind == k } }, key = { it.name }) { k ->
                    SearchGlassPill(k.label, filter == k.name, onClick = {
                        haptics.tick()
                        onFilter(if (filter == k.name) null else k.name)
                    })
                }
            }
        }
        if (tiles.isEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine, key = "empty") {
                MessageState(ImageVector.vectorResource(AppIcons.Explore), "Nothing to explore", message = "YouTube Music didn't send anything for this.")
            }
        }
        itemsIndexed(tiles, key = { _, tile -> tile.key }) { index, tile ->
            Box(Modifier.animateItem(placementSpec = searchPlacementSpec(reduced))) {
                SearchEntrance(index = index) {
                    when (tile) {
                        is ExploreFeed.Tile.Mood -> MoodTile(tile.mood, height = heightFor(tile.key), onClick = { onMoodClick(tile.mood) })
                        is ExploreFeed.Tile.Item -> BoardCard(tile, onClick = { onItemClick(tile.item) })
                    }
                }
            }
        }
    }
}

/** Two columns on a phone, as many as fit a tile of about 200dp on anything wider. */
private object TileColumns : StaggeredGridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): IntArray {
        val count = gridColumns(availableSize.toDp().value, spacingDp = spacing.toDp().value)
        val room = availableSize - spacing * (count - 1)
        // Spread the pixels that don't divide evenly over the first columns.
        return IntArray(count) { i -> room / count + if (i < room % count) 1 else 0 }
    }
}

private val tileHeights = listOf(150.dp, 210.dp, 180.dp, 250.dp, 130.dp, 200.dp)
private val cardAspects = listOf(1f, 0.8f, 1.2f, 0.9f)

/** A tile's height, fixed by its key so the board doesn't reshuffle on every visit. */
private fun heightFor(key: String) = tileHeights[key.hashCode().absoluteValue % tileHeights.size]
private fun aspectFor(key: String) = cardAspects[key.hashCode().absoluteValue % cardAspects.size]

/** An artist to jump to: round photo (or initial) and name, in a tactile pill. */
@Composable
private fun ArtistPill(artist: ExploreFeed.Artist, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val haptics = rememberHaptics()
    val container = if (dark) colors.surfaceContainer else colors.surfaceContainerLowest
    Row(
        Modifier
            .height(46.dp)
            .shadow(
                elevation = if (dark) 0.dp else 3.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.1f),
                spotColor = Color.Black.copy(alpha = 0.1f),
            )
            .searchTactilePress(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                pressedScale = 0.95f,
                shape = CircleShape,
            )
            .background(container, CircleShape)
            .searchSpecularBorder(CircleShape)
            .padding(start = 5.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer)
                .border(0.6.dp, colors.onSurface.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                artist.name.take(1).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimaryContainer,
            )
            if (artist.thumbnailUrl != null) {
                Artwork(artist.thumbnailUrl.artworkAt(120), Modifier.matchParentSize(), CircleShape, placeholder = ImageVector.vectorResource(AppIcons.Person))
            }
        }
        Text(
            artist.name,
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = (-0.1).sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 10.dp).widthIn(max = 160.dp),
        )
    }
}

/**
 * An album or playlist pin: elevated cover with specular rim, frosted pill
 * category badge, optical-tracked title, and tactile press response.
 */
@Composable
private fun BoardCard(tile: ExploreFeed.Tile.Item, onClick: () -> Unit) {
    val item = tile.item
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val haptics = rememberHaptics()
    val cardShape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .searchTactilePress(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                pressedScale = 0.965f,
                shape = cardShape,
            )
            .padding(2.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspectFor(tile.key))
                .shadow(
                    elevation = if (dark) 0.dp else 6.dp,
                    shape = cardShape,
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.14f),
                )
                .clip(cardShape)
                .searchSpecularBorder(cardShape),
        ) {
            Artwork(
                item.thumbnailUrl.artworkAt(CARD_ART_PX),
                Modifier.fillMaxSize(),
                cardShape,
            )
            // Soft bottom vignette for contrast continuity on bright artwork.
            val vignette = remember {
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f)))
            }
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(vignette),
            )
            Text(
                tile.kind.label.removeSuffix("s"),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp),
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f))
                    .border(0.65.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 3.5.dp),
            )
        }
        Text(
            item.title,
            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.2).sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
        )
        val sub = item.subtitle.ifBlank { tile.from }
        if (sub.isNotBlank()) {
            Text(
                sub,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 1.dp),
            )
        }
    }
}

/**
 * Covers for mood tiles, fetched lazily (the first playlist on each mood's
 * page), a few at a time, and kept for the session.
 */
private object MoodCovers {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val gate = kotlinx.coroutines.sync.Semaphore(3)

    fun cached(mood: MoodGenre): String? = mood.thumbnailUrl ?: cache[mood.browseId + mood.params]

    suspend fun load(mood: MoodGenre): String? {
        cached(mood)?.let { return it }
        return gate.withPermit {
            runCatching {
                MusicRepository.shelves(mood.browseId, mood.params)
                    .firstNotNullOfOrNull { shelf -> shelf.items.firstNotNullOfOrNull { it.thumbnailUrl } }
            }.getOrNull()?.also { cache[mood.browseId + mood.params] = it }
        }
    }
}

/**
 * A mood card: the first cover from the mood's playlists fills it behind a
 * scrim in the mood's own colour, with the name set low on the left. Until
 * the cover arrives, the colour alone carries it. The hue comes from the
 * title, so each mood keeps its colour.
 */
@Composable
private fun MoodTile(mood: MoodGenre, height: androidx.compose.ui.unit.Dp = 104.dp, onClick: () -> Unit) {
    val colour = remember(mood.title) {
        val hue = (mood.title.hashCode().absoluteValue % 360).toFloat()
        Color.hsv(hue, 0.65f, 0.55f)
    }
    val sheenBrush = remember {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.22f),
            0.4f to Color.Transparent,
        )
    }
    val scrimBrush = remember(colour) {
        Brush.verticalGradient(
            listOf(colour.copy(alpha = 0.08f), colour.copy(alpha = 0.54f), colour.copy(alpha = 0.94f)),
        )
    }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val reduced = searchReducedMotion()
    val haptics = rememberHaptics()
    val shape = RoundedCornerShape(18.dp)
    var cover by remember(mood) { mutableStateOf(MoodCovers.cached(mood)) }
    LaunchedEffect(mood) { if (cover == null) cover = MoodCovers.load(mood) }
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .shadow(
                elevation = if (dark) 0.dp else 5.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.14f),
            )
            .searchTactilePress(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                pressedScale = 0.965f,
                shape = shape,
            )
            .background(colour)
            .drawBehind { drawRect(sheenBrush) }
            .searchSpecularBorder(shape),
    ) {
        AnimatedVisibility(
            cover != null,
            enter = fadeIn(if (reduced) snap() else tween(420)),
            modifier = Modifier.matchParentSize(),
        ) {
            Artwork(cover.artworkAt(CARD_ART_PX), Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
        }
        Box(
            Modifier.matchParentSize().background(scrimBrush),
        )
        Text(
            mood.title,
            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = (-0.3).sp),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 14.dp, end = 14.dp),
        )
    }
}

/** A mood or genre's own page: shelves of playlists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodScreen(
    title: String,
    browseId: String,
    params: String?,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
) {
    val loader = rememberLoader("mood:$browseId:$params") { MusicRepository.shelves(browseId, params) }
    val state by loader.state.collectAsState()
    Column(Modifier.fillMaxSize()) {
        PageHeader(title, onBack = onBack)
        when (val s = state) {
            is UiState.Loading -> LazyColumn { items(3) { ShelfPlaceholder() } }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(contentPadding), Alignment.Center) {
                ErrorState(s.message, onRetry = { loader.reload() })
            }
            is UiState.Success -> LazyColumn(contentPadding = contentPadding) {
                // A page YouTube Music sends with nothing on it says so, rather than staying blank.
                if (s.data.isEmpty()) item {
                    MessageState(ImageVector.vectorResource(AppIcons.Explore), "Nothing here yet", Modifier.padding(top = 32.dp),
                        message = "YouTube Music didn't send anything for this.")
                }
                items(s.data, key = { "${it.title}:${it.items.size}" }) { HomeShelfView(it, onItemClick) }
            }
        }
    }
}
