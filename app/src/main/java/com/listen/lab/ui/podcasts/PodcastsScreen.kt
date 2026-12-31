package com.listen.lab.ui.podcasts

import com.listen.lab.ui.theme.AppShapes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listen.lab.data.model.UiState
import com.listen.lab.data.model.artworkAt
import com.listen.lab.data.podcasts.PodcastEpisode
import com.listen.lab.data.podcasts.PodcastShow
import com.listen.lab.data.podcasts.Podcasts
import com.listen.lab.ui.browse.SongActions
import com.listen.lab.ui.components.Artwork
import com.listen.lab.ui.components.ErrorState
import com.listen.lab.ui.components.MessageState
import com.listen.lab.ui.components.PageHeader
import com.listen.lab.ui.components.PillSegmented
import com.listen.lab.ui.components.Placeholder
import com.listen.lab.ui.components.SectionHeader
import com.listen.lab.ui.components.ShelfPlaceholder
import com.listen.lab.ui.components.SongRowPlaceholder
import com.listen.lab.ui.components.posterGlass
import com.listen.lab.ui.components.rememberHaptics
import com.listen.lab.ui.ScreenCache
import com.listen.lab.ui.rememberLoader
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.Icon
import com.listen.lab.ui.theme.Text
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Plays [episodes] from [index] as a queue, each remembered so its place is kept. */
fun SongActions.playEpisodes(episodes: List<PodcastEpisode>, index: Int, source: String?) {
    Podcasts.startingAll(episodes, index)
    playAll(episodes.map { it.toSong() }, index, false, source)
}

internal fun podcastsHomeCacheKey(
    region: String? = com.listen.lab.data.innertube.Innertube.currentRegion,
): String = "podcasts:home:$region"

private enum class SearchKind(val label: String) { SHOWS("Shows"), EPISODES("Episodes") }

/**
 * Podcasts: search shows and episodes, topics, what you're in the middle
 * of, your shows and their newest episodes, popular episodes and shows to
 * try, from YouTube Music.
 */
@Composable
fun PodcastsScreen(contentPadding: PaddingValues, actions: SongActions, onOpenShow: (String) -> Unit, onOpenSettings: (() -> Unit)? = null, onOpenAudiobooks: (() -> Unit)? = null, onOpenLibrary: (() -> Unit)? = null) {
    var query by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(SearchKind.SHOWS) }
    val subscriptions by Podcasts.subscriptions.collectAsState()
    val progress by Podcasts.progress.collectAsState()
    val loader = rememberLoader(podcastsHomeCacheKey()) { Podcasts.home() }
    val state by loader.state.collectAsState()
    val inProgress = remember(progress) { Podcasts.inProgress(progress).take(10) }
    var refreshGeneration by remember { mutableIntStateOf(0) }
    val subIds = remember(subscriptions) { subscriptions.map { it.browseId } }
    val latestKey = remember(subIds) { "podcasts:latest:${subIds.joinToString(",")}" }
    var latest by remember(latestKey) {
        val cached = ScreenCache.get(latestKey)?.first as? List<*>
        mutableStateOf(cached?.filterIsInstance<PodcastEpisode>().orEmpty())
    }
    LaunchedEffect(latestKey, refreshGeneration) {
        if (subIds.isEmpty()) {
            latest = emptyList()
            return@LaunchedEffect
        }
        val entry = ScreenCache.get(latestKey)
        val fresh = refreshGeneration == 0 && entry != null &&
            System.currentTimeMillis() - entry.second < ScreenCache.freshMs()
        if (!fresh) {
            val loaded = runCatching { Podcasts.latestFromSubscriptions() }.getOrNull()
            if (loaded != null) {
                ScreenCache.put(latestKey, loaded)
                latest = loaded
            }
        }
    }

    var shows by remember { mutableStateOf<List<PodcastShow>?>(null) }
    var episodes by remember { mutableStateOf<List<PodcastEpisode>?>(null) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    // A chip that lists episodes instead of searching: a show listened to, or a quick filter.
    var pick by remember { mutableStateOf<ChipPick?>(null) }
    val topShows = remember(progress, subscriptions) { com.listen.lab.data.podcasts.PodcastInterests.topShows(progress.values, subscriptions) }
    val topicUse by Podcasts.topicUse.collectAsState()
    val topics = remember(topicUse, progress) { Podcasts.topicsInOrder(topicUse, progress.values) }
    val suggested = (state as? UiState.Success)?.data?.suggested.orEmpty()
    // Under half an hour, of what's new from the shows followed and what's suggested, not yet heard.
    val short = remember(latest, suggested, progress) {
        (latest + suggested).filter { ep ->
            val p = progress[ep.videoId]
            (p == null || !p.finished) && (com.listen.lab.data.podcasts.PodcastInterests.minutes(ep.durationText) ?: Int.MAX_VALUE) < 30
        }.distinctBy { it.videoId }
    }
    LaunchedEffect(query, kind, attempt, pick) {
        val q = query.trim()
        val chosen = pick
        shows = null; episodes = null; searchError = null
        if (chosen != null) {
            episodes = when (chosen) {
                is ChipPick.Show -> try { Podcasts.show(chosen.show.browseId).episodes } catch (e: CancellationException) { throw e } catch (e: Exception) { searchError = e.message ?: "The show didn't load"; null }
                ChipPick.Unfinished -> inProgress.map { it.episode }
                ChipPick.NewFromYourShows -> latest
                ChipPick.Short -> short
            }
            return@LaunchedEffect
        }
        if (q.isEmpty()) return@LaunchedEffect
        delay(350)
        try {
            if (kind == SearchKind.SHOWS) shows = Podcasts.searchShows(q) else episodes = Podcasts.searchEpisodes(q)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            searchError = e.message ?: "Search failed"
        }
    }

    val refreshing by loader.refreshing.collectAsState()
    // Only the account in the tab pill: no buttons of the page's own.
    val pill = com.listen.lab.ui.components.rememberTabPill()
    com.listen.lab.ui.components.MarkRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refreshGeneration++; attempt++; loader.reload(keepContent = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        // A wide page lays its episodes out two to a row; its entries are long and low there.
        val columns = if (maxWidth >= TWO_COLUMNS_FROM) 2 else 1
        val wide = maxWidth >= WIDE_ENTRIES_FROM
        // Continue listening's cards: most of a phone's width, so the next one peeks in.
        val continueWidth = minOf(CONTINUE_CARD_MAX, maxWidth - 64.dp)
        val poster = com.listen.lab.ui.components.posterLayout()
        val reduced = podcastReducedMotion()
        val haptics = rememberHaptics()
        val booksStarted by com.listen.lab.data.audiobooks.Audiobooks.progress.collectAsState()
        val filtering = query.isNotBlank() || pick != null
        var searchFocused by remember { mutableStateOf(false) }
        val colors = MaterialTheme.colorScheme
        LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
            item(key = "header") { PageHeader(com.listen.lab.ui.theme.tr("Podcasts"), actions = onOpenSettings?.let { open -> { com.listen.lab.ui.components.TabPillSlot(pill, open, buttons = 0) } }) }
            item(key = "search") {
                val rimColor by animateColorAsState(
                    targetValue = if (query.isNotEmpty() || searchFocused) colors.primary.copy(alpha = 0.65f) else colors.outlineVariant.copy(alpha = 0.85f),
                    animationSpec = if (reduced) snap() else tween(180),
                    label = "searchRim",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (query.isNotEmpty() || searchFocused) colors.primary else colors.onSurfaceVariant,
                    animationSpec = if (reduced) snap() else tween(180),
                    label = "searchIconTint",
                )
                TextField(
                    value = query,
                    onValueChange = { query = it; pick = null },
                    singleLine = true,
                    placeholder = { Text("Search shows and episodes", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(ImageVector.vectorResource(AppIcons.Search), null, tint = iconTint) },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = query.isNotEmpty(),
                            enter = if (reduced) fadeIn(tween(120)) else fadeIn(tween(140)) + scaleIn(podcastMomentumSpring(), initialScale = 0.8f),
                            exit = if (reduced) fadeOut(tween(100)) else fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.8f),
                        ) {
                            IconButton(onClick = { haptics.tick(); query = "" }) {
                                Icon(ImageVector.vectorResource(AppIcons.Close), "Clear")
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = if (poster) Color.Transparent else colors.surfaceContainerLow,
                        unfocusedContainerColor = if (poster) Color.Transparent else colors.surfaceContainerLow,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
                        .onFocusChanged { searchFocused = it.isFocused }
                        .then(
                            if (poster) Modifier.posterGlass(CircleShape)
                            else Modifier.border(1.dp, rimColor, CircleShape),
                        ),
                )
            }
            item(key = "filters") {
                val filterState = rememberLazyListState()
                LazyRow(
                    state = filterState,
                    flingBehavior = rememberSnapFlingBehavior(filterState),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // The shows listened to most (each with its cover), then quick filters, then the topics, the listener's first.
                    fun choose(p: ChipPick) {
                        haptics.tick()
                        pick = if (pick == p) null else p
                        query = ""
                    }
                    items(topShows, key = { "show:${it.browseId}" }) { show ->
                        val p = ChipPick.Show(show)
                        val selected = pick == p
                        PodcastFilterPill(
                            label = show.title,
                            selected = selected,
                            onClick = { choose(p) },
                            modifier = Modifier.widthIn(max = 200.dp),
                            leading = {
                                Artwork(
                                    show.thumbnailUrl.artworkAt(96),
                                    Modifier.size(20.dp),
                                    PodcastArtChipShape,
                                    placeholder = ImageVector.vectorResource(AppIcons.Podcasts),
                                )
                            },
                        )
                    }
                    if (inProgress.isNotEmpty()) item(key = "unfinished") {
                        val selected = pick == ChipPick.Unfinished
                        PodcastFilterPill(
                            label = "Unfinished",
                            selected = selected,
                            onClick = { choose(ChipPick.Unfinished) },
                            leading = { FilterIcon(AppIcons.History, selected) },
                        )
                    }
                    if (latest.isNotEmpty()) item(key = "new") {
                        val selected = pick == ChipPick.NewFromYourShows
                        PodcastFilterPill(
                            label = "New from your shows",
                            selected = selected,
                            onClick = { choose(ChipPick.NewFromYourShows) },
                            leading = { FilterIcon(AppIcons.NewReleases, selected) },
                        )
                    }
                    if (short.isNotEmpty()) item(key = "short") {
                        val selected = pick == ChipPick.Short
                        PodcastFilterPill(
                            label = "Under 30 min",
                            selected = selected,
                            onClick = { choose(ChipPick.Short) },
                            leading = { FilterIcon(AppIcons.Timer, selected) },
                        )
                    }
                    items(topics, key = { "topic:$it" }) { topic ->
                        val selected = query == topic
                        PodcastFilterPill(
                            label = topic,
                            selected = selected,
                            onClick = {
                                haptics.tick()
                                pick = null
                                if (!selected) Podcasts.pickedTopic(topic)
                                query = if (selected) "" else topic
                                kind = SearchKind.SHOWS
                            },
                        )
                    }
                }
            }
            if (onOpenLibrary != null || onOpenAudiobooks != null) item(key = "entries") {
                AnimatedVisibility(
                    visible = !filtering,
                    enter = if (reduced) fadeIn(tween(160)) else fadeIn(tween(180)) + expandVertically(podcastSpring()),
                    exit = if (reduced) fadeOut(tween(140)) else fadeOut(tween(140)) + shrinkVertically(podcastSpring()),
                ) {
                    // Library's lead tiles: the podcast library and Audiobooks side by side, each with
                    // its mark, the covers of what's in it, its name and a count.
                    val books = remember(booksStarted) { com.listen.lab.data.audiobooks.Audiobooks.inProgress() }
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (onOpenLibrary != null) PodcastLibraryEntry(subscriptions, wide, onOpenLibrary, Modifier.weight(1f))
                        if (onOpenAudiobooks != null) AudiobooksEntry(books, wide, onOpenAudiobooks, Modifier.weight(1f))
                    }
                }
            }

            if (filtering) {
                // A show or a filter lists episodes; only a search has shows to choose from.
                item(key = "search-kind") {
                    AnimatedVisibility(
                        visible = pick == null,
                        enter = if (reduced) fadeIn(tween(160)) else fadeIn(tween(160)) + expandVertically(podcastSpring()),
                        exit = if (reduced) fadeOut(tween(120)) else fadeOut(tween(120)) + shrinkVertically(podcastSpring()),
                    ) {
                        PillSegmented(
                            SearchKind.entries,
                            kind,
                            { it.label },
                            { haptics.tick(); kind = it },
                            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                when {
                    searchError != null -> item(key = "search-error") { ErrorState(searchError!!, onRetry = { attempt++ }) }
                    pick == null && kind == SearchKind.SHOWS -> {
                        val s = shows
                        if (s == null) items(6, key = { "sh-ph:$it" }) { SongRowPlaceholder() }
                        else if (s.isEmpty()) item(key = "no-shows") { MessageState(ImageVector.vectorResource(AppIcons.Podcasts), "No shows found") }
                        else items(s, key = { "sr:${it.browseId}" }) {
                            Box(Modifier.animateItem(placementSpec = podcastPlacementSpec(reduced))) {
                                ShowRow(it) { onOpenShow(it.browseId) }
                            }
                        }
                    }
                    else -> {
                        val e = episodes
                        if (e == null) items(6, key = { "ep-ph:$it" }) { SongRowPlaceholder() }
                        else if (e.isEmpty()) item(key = "no-eps") { MessageState(ImageVector.vectorResource(AppIcons.Podcasts), "No episodes found") }
                        else episodeItems(e, "res:", columns, reduced) { ep, fill ->
                            EpisodeRow(ep, actions, showShow = true, onOpenShow = onOpenShow, fillHeight = fill) { actions.playEpisodes(listOf(ep), 0, ep.showTitle) }
                        }
                    }
                }
                return@LazyColumn
            }

            if (inProgress.isNotEmpty()) {
                item(key = "continue-hdr") { SectionHeader("Continue listening") }
                item(key = "continue-row") {
                    val continueState = rememberLazyListState()
                    LazyRow(
                        state = continueState,
                        flingBehavior = rememberSnapFlingBehavior(continueState),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(inProgress, key = { it.episode.videoId }) { p ->
                            ContinueCard(p, actions.currentVideoId == p.episode.videoId, actions.isPlaying, Modifier.width(continueWidth)) {
                                actions.playEpisodes(listOf(p.episode), 0, p.episode.showTitle)
                            }
                        }
                    }
                }
            }
            if (subscriptions.isNotEmpty()) {
                item(key = "your-shows-hdr") { SectionHeader("Your shows") }
                item(key = "your-shows-row") { ShowCarousel(subscriptions, onOpenShow) }
                if (latest.isNotEmpty()) {
                    item(key = "new-shows-hdr") { SectionHeader("New from your shows") }
                    episodeItems(latest.take(8), "new:", columns, reduced) { ep, fill ->
                        EpisodeRow(ep, actions, showShow = true, onOpenShow = onOpenShow, fillHeight = fill) { actions.playEpisodes(listOf(ep), 0, ep.showTitle) }
                    }
                }
            }
            when (val s = state) {
                is UiState.Loading -> {
                    item(key = "load-shelf") { ShelfPlaceholder() }
                    items(5, key = { "load-ep:$it" }) { SongRowPlaceholder() }
                }
                is UiState.Error -> item(key = "home-error") { ErrorState(s.message, onRetry = { loader.reload() }) }
                is UiState.Success -> {
                    val home = s.data
                    home.becauseOf.forEach { (show, list) ->
                        item(key = "because:$show") { SectionHeader(show, subtitle = "Because you listened to") }
                        item(key = "becauseRow:$show") { ShowCarousel(list, onOpenShow) }
                    }
                    if (home.suggested.isNotEmpty()) {
                        item(key = "suggestedHeader") { SectionHeader("Episodes you might like") }
                        episodeItems(home.suggested, "sug:", columns, reduced) { ep, fill ->
                            EpisodeRow(ep, actions, showShow = true, onOpenShow = onOpenShow, fillHeight = fill) { actions.playEpisodes(listOf(ep), 0, ep.showTitle) }
                        }
                    }
                    if (home.shows.isNotEmpty()) {
                        item(key = "try-hdr") { SectionHeader("Shows to try") }
                        item(key = "try-row") { ShowCarousel(home.shows, onOpenShow) }
                    }
                    if (home.popular.isNotEmpty()) {
                        item(key = "popular-hdr") { SectionHeader("Popular episodes") }
                        episodeItems(home.popular, "pop:", columns, reduced) { ep, fill ->
                            EpisodeRow(ep, actions, showShow = true, onOpenShow = onOpenShow, fillHeight = fill) { actions.playEpisodes(listOf(ep), 0, "Popular episodes") }
                        }
                    }
                    // The topics under one heading, each a shelf with a smaller title of its own.
                    if (home.more.isNotEmpty()) item(key = "topicsHeader") { SectionHeader("Browse by topic") }
                    home.more.forEachIndexed { i, (topic, list) ->
                        item(key = "topic:$topic") {
                            // In line with the heading over it, which the Poster layout sets further in.
                            TopicTitle(topic, Modifier.padding(start = if (poster) 20.dp else 16.dp, end = 16.dp, top = if (i == 0) 0.dp else 14.dp, bottom = 2.dp))
                        }
                        item(key = "topicRow:$topic") { ShowCarousel(list, onOpenShow) }
                    }
                }
            }
        }
        }
    }
}

/** The page's width from which episodes sit two to a row. */
private val TWO_COLUMNS_FROM = 720.dp

/** The page's width from which its two entries are long and low, as Library's are. */
private val WIDE_ENTRIES_FROM = 600.dp

/** The widest a Continue listening card gets. */
private val CONTINUE_CARD_MAX = 320.dp

/** A topic's name over its shelf, under "Browse by topic". */
@Composable
private fun TopicTitle(topic: String, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .width(3.5.dp)
                .height(16.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Text(
            com.listen.lab.ui.theme.tr(topic),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * [list] as rows of [columns] episodes each, keyed by [keyPrefix] and the (first) episode's
 * id; a short last row keeps its episodes at the same width as the rest.
 */
private fun androidx.compose.foundation.lazy.LazyListScope.episodeItems(
    list: List<PodcastEpisode>,
    keyPrefix: String,
    columns: Int,
    reduced: Boolean,
    row: @Composable (PodcastEpisode, fillHeight: Boolean) -> Unit,
) {
    if (columns <= 1) {
        items(list, key = { keyPrefix + it.videoId }) { ep ->
            Box(Modifier.animateItem(placementSpec = podcastPlacementSpec(reduced))) {
                row(ep, false)
            }
        }
        return
    }
    items(list.chunked(columns), key = { keyPrefix + it.first().videoId }) { group ->
        // Side by side as tall as the taller, so both rows' Play sits on one line however long their words run.
        Row(
            Modifier
                .fillMaxWidth()
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                .padding(horizontal = 4.dp)
                .animateItem(placementSpec = podcastPlacementSpec(reduced)),
            verticalAlignment = Alignment.Top,
        ) {
            group.forEach { ep -> Box(Modifier.weight(1f).fillMaxHeight()) { row(ep, true) } }
            repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** A row of shows as tactile cards with momentum-projecting snap fling. */
@Composable
private fun ShowCarousel(shows: List<PodcastShow>, onOpenShow: (String) -> Unit) {
    val state = rememberLazyListState()
    LazyRow(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(shows, key = { it.browseId }) { show ->
            PodcastShowCard(show) { onOpenShow(show.browseId) }
        }
    }
}

@Composable
private fun PodcastShowCard(show: PodcastShow, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val haptics = rememberHaptics()
    Column(
        Modifier
            .width(SHOW_CARD_WIDTH)
            .tactilePress(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                pressedScale = 0.96f,
                shape = PodcastArtCoverShape,
            )
            .padding(2.dp),
    ) {
        Artwork(
            show.thumbnailUrl.artworkAt(400),
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(
                    if (dark) 0.dp else 6.dp,
                    PodcastArtCoverShape,
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.14f),
                )
                .specularBorder(PodcastArtCoverShape),
            PodcastArtCoverShape,
            placeholder = ImageVector.vectorResource(AppIcons.Podcasts),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            show.title,
            style = MaterialTheme.typography.titleSmall.scriptSafe().copy(letterSpacing = (-0.2).sp),
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (show.author.isNotBlank()) {
            Text(
                show.author,
                style = MaterialTheme.typography.bodySmall.scriptSafe(),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

/** Card width for podcast show shelves. */
private val SHOW_CARD_WIDTH = 152.dp

@Composable
fun ShowRow(show: PodcastShow, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberHaptics()
    val shape = AppShapes.large
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .tactilePress(
                onClick = {
                    haptics.tick()
                    onClick()
                },
                pressedScale = 0.975f,
                shape = shape,
            )
            .background(colors.surfaceContainerLow, shape)
            .specularBorder(shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            show.thumbnailUrl.artworkAt(200),
            Modifier.size(64.dp).border(0.5.dp, colors.onSurface.copy(alpha = 0.08f), PodcastArtThumbShape),
            PodcastArtThumbShape,
            placeholder = ImageVector.vectorResource(AppIcons.Podcasts),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                show.title,
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = (-0.2).sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (show.author.isNotBlank()) {
                Text(show.author, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(ImageVector.vectorResource(AppIcons.ChevronRight), null, tint = colors.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
    }
}

/**
 * Room above and below each line for scripts whose marks stand taller than Latin letters
 * (Devanagari's, above all): at least one and a half times the type's size, centred on the
 * line and never trimmed at the top or foot, so a first line's marks aren't shaved off.
 */
internal fun androidx.compose.ui.text.TextStyle.scriptSafe(): androidx.compose.ui.text.TextStyle {
    if (!fontSize.isSp) return this
    val wanted = fontSize.value * 1.5f
    val height = if (lineHeight.isSp && lineHeight.value >= wanted) lineHeight else androidx.compose.ui.unit.TextUnit(wanted, androidx.compose.ui.unit.TextUnitType.Sp)
    return copy(
        lineHeight = height,
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
        ),
    )
}

/** A podcast show: cover, name, who makes it, subscribe, play newest, and the episodes. */
@Composable
fun PodcastShowScreen(browseId: String, contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit, onOpenShow: (String) -> Unit) {
    val loader = rememberLoader("podcast:$browseId") { Podcasts.show(browseId) }
    val state by loader.state.collectAsState()
    val subscriptions by Podcasts.subscriptions.collectAsState()
    var more by remember(browseId) { mutableStateOf<List<PodcastEpisode>>(emptyList()) }
    var token by remember(browseId) { mutableStateOf<String?>(null) }
    var loadingMore by remember { mutableStateOf(false) }
    // The next page didn't load: it waits for a tap on Retry. Asked for again at once, as the
    // last row coming back asked, a page that kept failing was asked for over and over.
    var moreFailed by remember(browseId) { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }
    val page = (state as? UiState.Success)?.data
    LaunchedEffect(page) { if (page != null && more.isEmpty()) token = page.continuation }
    var wantMore by remember { mutableIntStateOf(0) }
    LaunchedEffect(wantMore) {
        val t = token ?: return@LaunchedEffect
        val show = page?.show ?: return@LaunchedEffect
        if (wantMore == 0) return@LaunchedEffect
        loadingMore = true
        try {
            val (list, next) = Podcasts.moreEpisodes(show, t)
            more = (more + list).distinctBy { it.videoId }
            // The same token again would only bring the same page back.
            token = next?.takeIf { it != t }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            moreFailed = true
        } finally {
            loadingMore = false
        }
    }

    val colors = MaterialTheme.colorScheme
    val reduced = podcastReducedMotion()
    val haptics = rememberHaptics()
    val listState = rememberLazyListState()
    val dark = colors.background.luminance() < 0.5f
    LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item(key = "header") { PageHeader(page?.show?.title ?: "Podcast", onBack = onBack) }
        when (val s = state) {
            is UiState.Loading -> {
                item { Placeholder(Modifier.padding(16.dp).size(180.dp), PodcastArtCoverShape) }
                items(5) { SongRowPlaceholder() }
            }
            is UiState.Error -> item { ErrorState(s.message, onRetry = { loader.reload() }) }
            is UiState.Success -> {
                val show = s.data.show
                val all = (s.data.episodes + more).distinctBy { it.videoId }
                val subscribed = subscriptions.any { it.browseId == show.browseId }
                item(key = "hero") {
                    val heroShape = AppShapes.extraLarge
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .graphicsLayer {
                                if (!reduced) {
                                    val scroll = if (listState.firstVisibleItemIndex == 0) 0f
                                    else if (listState.firstVisibleItemIndex == 1) listState.firstVisibleItemScrollOffset.toFloat()
                                    else 400f
                                    val t = (scroll / 420f).coerceIn(0f, 1f)
                                    val scale = 1f - 0.055f * t
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = 1f - 0.14f * t
                                }
                            }
                            .shadow(if (dark) 0.dp else 8.dp, heroShape, ambientColor = Color.Black.copy(alpha = 0.14f), spotColor = Color.Black.copy(alpha = 0.14f))
                            .clip(heroShape)
                            .background(if (dark) colors.surfaceContainer else colors.surfaceContainerLowest)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        colors.primary.copy(alpha = if (dark) 0.22f else 0.13f),
                                        colors.tertiary.copy(alpha = if (dark) 0.08f else 0.05f),
                                        Color.Transparent,
                                    ),
                                    center = Offset.Zero,
                                    radius = 800f,
                                ),
                            )
                            .specularBorder(heroShape)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Artwork(
                                show.thumbnailUrl.artworkAt(600),
                                Modifier
                                    .size(128.dp)
                                    .shadow(12.dp, PodcastArtCoverShape, ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
                                    .border(0.5.dp, colors.onSurface.copy(alpha = 0.1f), PodcastArtCoverShape),
                                PodcastArtCoverShape,
                                placeholder = ImageVector.vectorResource(AppIcons.Podcasts),
                            )
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    com.listen.lab.ui.theme.tr("Podcast").uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = colors.onPrimaryContainer,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.primaryContainer)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                                Text(
                                    show.title,
                                    style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = (-0.4).sp),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (show.author.isNotBlank()) {
                                    Text(show.author, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            androidx.compose.material3.Button(
                                onClick = {
                                    if (all.isNotEmpty()) {
                                        haptics.tick()
                                        actions.playEpisodes(all, 0, show.title)
                                    }
                                },
                                enabled = all.isNotEmpty(),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                Icon(ImageVector.vectorResource(AppIcons.PlayArrow), null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play newest")
                            }
                            val subContainer by animateColorAsState(
                                targetValue = if (subscribed) colors.primaryContainer else colors.secondaryContainer,
                                animationSpec = if (reduced) snap() else tween(200),
                                label = "subBtnBg",
                            )
                            val subInk by animateColorAsState(
                                targetValue = if (subscribed) colors.onPrimaryContainer else colors.onSecondaryContainer,
                                animationSpec = if (reduced) snap() else tween(200),
                                label = "subBtnInk",
                            )
                            androidx.compose.material3.FilledTonalButton(
                                onClick = {
                                    haptics.tick()
                                    Podcasts.setSubscribed(show, !subscribed)
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = subContainer,
                                    contentColor = subInk,
                                ),
                                modifier = Modifier.weight(1f).height(46.dp),
                            ) {
                                AnimatedContent(
                                    targetState = subscribed,
                                    transitionSpec = {
                                        if (reduced) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                                        else (fadeIn(tween(160)) + scaleIn(podcastMomentumSpring(), initialScale = 0.88f)) togetherWith
                                            (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.88f))
                                    },
                                    label = "subState",
                                ) { sub ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(ImageVector.vectorResource(if (sub) AppIcons.Check else AppIcons.Add), null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (sub) "Subscribed" else "Subscribe")
                                    }
                                }
                            }
                        }
                    }
                }
                show.description?.let { d ->
                    item(key = "about") {
                        val aboutShape = AppShapes.large
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (aboutOpen) 180f else 0f,
                            animationSpec = if (reduced) snap() else podcastSpring(),
                            label = "aboutChevron",
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .tactilePress(
                                    onClick = {
                                        haptics.tick()
                                        aboutOpen = !aboutOpen
                                    },
                                    pressedScale = 0.985f,
                                    shape = aboutShape,
                                )
                                .background(colors.surfaceContainerLow, aboutShape)
                                .specularBorder(aboutShape)
                                .padding(14.dp)
                                .then(if (reduced) Modifier else Modifier.animateContentSize(podcastSpring())),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(com.listen.lab.ui.theme.tr("About"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        com.listen.lab.ui.theme.tr(if (aboutOpen) "Show less" else "Read more"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.primary,
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        ImageVector.vectorResource(AppIcons.ExpandMore),
                                        null,
                                        Modifier
                                            .size(18.dp)
                                            .graphicsLayer { rotationZ = chevronRotation },
                                        tint = colors.primary,
                                    )
                                }
                            }
                            Text(
                                d,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                maxLines = if (aboutOpen) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                item(key = "episodes-hdr") { SectionHeader("Episodes", subtitle = com.listen.lab.i18n.Tr.f("{0}{1} episodes", all.size, if (token != null) "+" else "")) }
                items(all.size, key = { all[it].videoId }) { i ->
                    Box(Modifier.animateItem(placementSpec = podcastPlacementSpec(reduced))) {
                        EpisodeRow(all[i], actions, showShow = false, onOpenShow = onOpenShow) { actions.playEpisodes(all, i, show.title) }
                    }
                    if (i == all.lastIndex && token != null && !loadingMore && !moreFailed) LaunchedEffect(all.size) { wantMore++ }
                }
                if (loadingMore) item(key = "more-loading") { SongRowPlaceholder() }
                else if (moreFailed && token != null) item(key = "more-failed") {
                    // Back in view, the last row asks for the page again.
                    TextButton(onClick = { moreFailed = false }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text("Couldn't load more episodes. Retry")
                    }
                }
            }
        }
    }
}

/** A quick filter's mark at the start of its chip. */
@Composable
private fun FilterIcon(icon: Int, selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Icon(
        ImageVector.vectorResource(icon),
        null,
        Modifier.size(18.dp),
        tint = if (selected) colors.onPrimary else colors.onSurfaceVariant,
    )
}

/** A chip that lists episodes rather than searching: a show's own, or a quick filter of the listener's. */
private sealed interface ChipPick {
    data class Show(val show: PodcastShow) : ChipPick
    data object Unfinished : ChipPick
    data object NewFromYourShows : ChipPick
    data object Short : ChipPick
}
