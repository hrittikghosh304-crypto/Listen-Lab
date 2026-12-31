package com.listen.lab.ui.radio

import com.listen.lab.ui.theme.AppShapes

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import com.listen.lab.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import com.listen.lab.ui.theme.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.listen.lab.data.radio.ApproxLocation
import com.listen.lab.data.radio.Radio
import com.listen.lab.ui.browse.SongActions
import com.listen.lab.ui.components.Artwork
import com.listen.lab.ui.components.ErrorState
import com.listen.lab.ui.components.FloatingDialog
import com.listen.lab.ui.components.MessageState
import com.listen.lab.ui.components.NowPlayingBars
import com.listen.lab.ui.components.PageHeader
import com.listen.lab.ui.components.SectionHeader
import com.listen.lab.ui.components.SheetButton
import com.listen.lab.ui.components.glass
import com.listen.lab.ui.components.rememberHaptics
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.listen.lab.ui.theme.AppIcons

/** What the list under the chips shows. */
private sealed interface RadioView {
    data object Favourites : RadioView
    data object NearYou : RadioView
    data object Country : RadioView
    data object Popular : RadioView
    data class Genre(val tag: String) : RadioView
}

/** Where the "Near you" list is up to. */
private sealed interface Near {
    data class NeedsPermission(val refused: Boolean) : Near
    data object LocationOff : Near
    data object Locating : Near
    data object NoFix : Near
    /** Stations with a map location nearby, and ones only listed for the city or state. */
    data class Done(val stations: List<Radio.Nearby>, val area: List<Radio.Station>, val areaName: String?) : Near
    data class Failed(val message: String) : Near
}

private sealed interface Load {
    data object Loading : Load
    data class Done(val stations: List<Radio.Station>) : Load
    data class Failed(val message: String) : Load
}

/**
 * Internet radio: favourites, stations near you, the most played worldwide,
 * genres and search, from Radio Browser's directory.
 */
@Composable
fun RadioScreen(contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit) {
    val favourites by Radio.favourites.collectAsState()
    val favouriteIds = remember(favourites) { favourites.mapTo(HashSet()) { it.uuid } }
    val recent by Radio.recent.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    var view by remember { mutableStateOf<RadioView>(if (favourites.isNotEmpty()) RadioView.Favourites else RadioView.NearYou) }
    var load by remember { mutableStateOf<Load>(Load.Loading) }
    var attempt by remember { mutableIntStateOf(0) }
    val country = remember { Locale.getDefault().country.takeIf { it.length == 2 } }
    val countryName = remember(country) { country?.let { Locale.Builder().setRegion(it).build().displayCountry }?.takeIf { it.isNotBlank() } }
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val reduced = radioReducedMotion()
    val listState = rememberLazyListState()
    var searchFocused by remember { mutableStateOf(false) }
    var near by remember { mutableStateOf<Near>(Near.Locating) }
    var refused by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var genresExpanded by rememberSaveable { mutableStateOf(false) }
    val suggest: () -> Unit = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://www.radio-browser.info/add".toUri())) } }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        refused = !ok
        attempt++
    }

    // Back from the app's settings with location allowed, or from turning location on: look
    // again, rather than keep saying it's off.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        val n = near
        if ((n is Near.NeedsPermission && ApproxLocation.granted(context)) || (n == Near.LocationOff && ApproxLocation.enabled(context))) attempt++
        onPauseOrDispose { }
    }
    LaunchedEffect(query, view, attempt) {
        if (query.isNotBlank() || view != RadioView.NearYou) return@LaunchedEffect
        near = when {
            !ApproxLocation.granted(context) -> Near.NeedsPermission(refused)
            !ApproxLocation.enabled(context) -> Near.LocationOff
            else -> {
                near = Near.Locating
                val here = ApproxLocation.get(context)
                if (here == null) Near.NoFix
                else coroutineScope {
                    val place = ApproxLocation.place(context, here.latitude, here.longitude)
                    val code = place?.countryCode ?: country
                    val mapped = async { runCatching { Radio.nearby(here.latitude, here.longitude) } }
                    val listed = async { runCatching { code?.let { Radio.inArea(it, place?.city, place?.state) }.orEmpty() } }
                    val m = mapped.await()
                    val l = listed.await()
                    (m.exceptionOrNull() ?: l.exceptionOrNull())?.let { if (it is CancellationException) throw it }
                    if (m.isFailure && l.isFailure) Near.Failed(m.exceptionOrNull()?.message ?: "No connection")
                    else {
                        val near = m.getOrDefault(emptyList())
                        Near.Done(near, l.getOrDefault(emptyList()).filterNot { a -> near.any { it.station.uuid == a.uuid } }, place?.city ?: place?.state)
                    }
                }
            }
        }
    }

    LaunchedEffect(query, view, attempt) {
        val q = query.trim()
        if (q.isEmpty() && (view == RadioView.Favourites || view == RadioView.NearYou)) return@LaunchedEffect
        load = Load.Loading
        if (q.isNotEmpty()) delay(350)
        load = try {
            Load.Done(
                when {
                    q.isNotEmpty() -> Radio.search(q)
                    view == RadioView.Country && country != null -> Radio.inCountry(country)
                    view is RadioView.Genre -> Radio.byTag((view as RadioView.Genre).tag)
                    else -> Radio.popular()
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Failed(e.message ?: "No connection")
        }
    }

    fun play(station: Radio.Station) {
        Radio.played(station)
        actions.playAll(listOf(station.toSong()), 0, false, "Radio")
    }

    if (adding) {
        AddStationDialog(
            onDismiss = { adding = false },
            onAdd = { name, url ->
                Radio.addCustom(name, url)
                adding = false
                query = ""
                view = RadioView.Favourites
            },
        )
    }

    RadioGlassBackdrop(
        parallaxOffset = { listState.radioParallaxOffset(reduced) },
    ) {
        LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
            item {
                PageHeader(
                    "Radio",
                    onBack = onBack,
                    actions = {
                        RadioGlassSurface(
                            shape = CircleShape,
                            touchResponse = true,
                            swell = true,
                            modifier = Modifier
                                .size(40.dp)
                                .radioTactilePress(
                                    onClick = {
                                        haptics.tick()
                                        adding = true
                                    },
                                    pressedScale = 0.92f,
                                    shape = CircleShape,
                                ),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    ImageVector.vectorResource(AppIcons.Add),
                                    contentDescription = "Add a stream",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                )
            }
            item {
                val colors = MaterialTheme.colorScheme
                val activeSearch = query.isNotEmpty() || searchFocused
                val iconTint by animateColorAsState(
                    targetValue = if (activeSearch) colors.primary else colors.onSurfaceVariant,
                    animationSpec = if (reduced) snap() else tween(180),
                    label = "radioSearchTint",
                )
                RadioGlassSurface(
                    shape = CircleShape,
                    highlighted = activeSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text("Search 50,000 stations") },
                        leadingIcon = {
                            Icon(
                                ImageVector.vectorResource(AppIcons.Search),
                                null,
                                tint = iconTint,
                            )
                        },
                        trailingIcon = {
                            AnimatedVisibility(
                                visible = query.isNotEmpty(),
                                enter = if (reduced) fadeIn(tween(120)) else fadeIn(tween(140)) + scaleIn(radioMomentumSpring(), initialScale = 0.8f),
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
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { searchFocused = it.isFocused },
                    )
                }
            }
            if (query.isBlank()) {
                item {
                    val filterState = rememberLazyListState()
                    fun pickView(next: RadioView) {
                        haptics.tick()
                        view = next
                        genresExpanded = false
                    }
                    LazyRow(
                        state = filterState,
                        flingBehavior = rememberSnapFlingBehavior(filterState),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "fav") {
                            RadioFilterPill(
                                label = "Favourites",
                                selected = view == RadioView.Favourites,
                                onClick = { pickView(RadioView.Favourites) },
                            )
                        }
                        item(key = "near") {
                            RadioFilterPill(
                                label = "Near you",
                                selected = view == RadioView.NearYou,
                                onClick = { pickView(RadioView.NearYou) },
                                leading = { tint ->
                                    Icon(ImageVector.vectorResource(AppIcons.NearMe), null, Modifier.size(17.dp), tint = tint)
                                },
                            )
                        }
                        if (countryName != null) {
                            item(key = "country") {
                                RadioFilterPill(
                                    label = countryName,
                                    selected = view == RadioView.Country,
                                    onClick = { pickView(RadioView.Country) },
                                )
                            }
                        }
                        item(key = "popular") {
                            RadioFilterPill(
                                label = "Popular",
                                selected = view == RadioView.Popular,
                                onClick = { pickView(RadioView.Popular) },
                            )
                        }
                    }
                }
                item {
                    val activeGenre = (view as? RadioView.Genre)?.tag
                    GenreDirectoryCard(
                        genres = Radio.GENRES,
                        selectedGenre = activeGenre,
                        expanded = genresExpanded,
                        onToggleExpand = {
                            haptics.tick()
                            genresExpanded = !genresExpanded
                        },
                        onSelectGenre = { tag ->
                            haptics.tick()
                            view = RadioView.Genre(tag)
                            genresExpanded = false
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            if (query.isBlank() && view == RadioView.Favourites) {
                if (favourites.isEmpty() && recent.isEmpty()) {
                    item {
                        RadioGlassCard {
                            MessageState(
                                ImageVector.vectorResource(AppIcons.Radio),
                                "No favourite stations yet",
                                message = "Tap the heart on a station to keep it here.",
                            )
                        }
                    }
                }
                if (favourites.isNotEmpty()) {
                    items(favourites, key = { "f:${it.uuid}" }) {
                        Box(Modifier.animateItem(placementSpec = radioPlacementSpec(reduced))) {
                            StationRow(it, actions.currentVideoId == it.id, ::play, favourite = true)
                        }
                    }
                }
                val others = recent.filterNot { it.uuid in favouriteIds }
                if (others.isNotEmpty()) {
                    item { SectionHeader("Recently played") }
                    items(others, key = { "r:${it.uuid}" }) {
                        Box(Modifier.animateItem(placementSpec = radioPlacementSpec(reduced))) {
                            StationRow(it, actions.currentVideoId == it.id, ::play, favourite = it.uuid in favouriteIds)
                        }
                    }
                }
                item { MissingStation(onAdd = { adding = true }, onSuggest = suggest) }
            } else if (query.isBlank() && view == RadioView.NearYou) {
                val toCountry: (() -> Unit)? = countryName?.let { { view = RadioView.Country } }
                when (val n = near) {
                    is Near.NeedsPermission -> item {
                        NearbyPrompt(
                            refused = n.refused,
                            countryName = countryName,
                            onAllow = { askLocation.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) },
                            onOpenSettings = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) }
                            },
                            onCountry = toCountry,
                        )
                    }
                    Near.LocationOff -> item {
                        RadioGlassCard {
                            MessageState(
                                ImageVector.vectorResource(AppIcons.LocationOff),
                                "Location is off",
                                message = "Turn on location to find stations around you.",
                                action = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } }) { Text("Location settings") }
                                        OutlinedButton(onClick = { attempt++ }) { Text("Try again") }
                                    }
                                },
                            )
                        }
                    }
                    Near.Locating -> {
                        item {
                            Text(
                                "Finding stations near you…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                        }
                        items(6) { com.listen.lab.ui.components.SongRowPlaceholder() }
                    }
                    Near.NoFix -> item {
                        RadioGlassCard {
                            MessageState(
                                ImageVector.vectorResource(AppIcons.LocationOff),
                                "Couldn't find where you are",
                                message = "Your phone didn't give a location in time.",
                                action = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { attempt++ }) { Text("Try again") }
                                        toCountry?.let { OutlinedButton(onClick = it) { Text(com.listen.lab.i18n.Tr.f("{0} instead", countryName)) } }
                                    }
                                },
                            )
                        }
                    }
                    is Near.Failed -> item {
                        RadioGlassCard { ErrorState(n.message, onRetry = { attempt++ }) }
                    }
                    is Near.Done -> {
                        if (n.stations.isEmpty() && n.area.isEmpty()) {
                            item {
                                RadioGlassCard {
                                    MessageState(
                                        ImageVector.vectorResource(AppIcons.Radio),
                                        "No stations listed near you",
                                        message = "Radio Browser has no stations for this area yet.",
                                        action = toCountry?.let { { OutlinedButton(onClick = it) { Text(com.listen.lab.i18n.Tr.f("Stations in {0}", countryName)) } } },
                                    )
                                }
                            }
                        }
                        if (n.stations.isNotEmpty()) {
                            val reach = Radio.formatDistance(n.stations.maxOf { it.distanceKm }).removePrefix("Under ")
                            item { SectionHeader("Live near you", subtitle = com.listen.lab.i18n.Tr.f("{0} stations within {1}", n.stations.size, reach)) }
                            items(n.stations, key = { "n:${it.station.uuid}" }) {
                                Box(Modifier.animateItem(placementSpec = radioPlacementSpec(reduced))) {
                                    StationRow(it.station, actions.currentVideoId == it.station.id, ::play, details = it.station.nearbyDetails(it.distanceKm), favourite = it.station.uuid in favouriteIds)
                                }
                            }
                        }
                        if (n.area.isNotEmpty()) {
                            item { SectionHeader(n.areaName?.let { com.listen.lab.i18n.Tr.f("More in {0}", it) } ?: com.listen.lab.i18n.Tr.t("More around you"), subtitle = "Listed for your area, without a map location") }
                            items(n.area, key = { "a:${it.uuid}" }) {
                                Box(Modifier.animateItem(placementSpec = radioPlacementSpec(reduced))) {
                                    StationRow(it, actions.currentVideoId == it.id, ::play, details = it.nearbyDetails(null), favourite = it.uuid in favouriteIds)
                                }
                            }
                        }
                        item { MissingStation(onAdd = { adding = true }, onSuggest = suggest) }
                    }
                }
            } else {
                when (val l = load) {
                    Load.Loading -> items(8) { com.listen.lab.ui.components.SongRowPlaceholder() }
                    is Load.Failed -> item { RadioGlassCard { ErrorState(l.message, onRetry = { attempt++ }) } }
                    is Load.Done -> {
                        if (l.stations.isEmpty()) {
                            item { RadioGlassCard { MessageState(ImageVector.vectorResource(AppIcons.Radio), "No stations found") } }
                        }
                        items(l.stations, key = { it.uuid }) {
                            Box(Modifier.animateItem(placementSpec = radioPlacementSpec(reduced))) {
                                StationRow(it, actions.currentVideoId == it.id, ::play, favourite = it.uuid in favouriteIds)
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Stations from radio-browser.info, a free, community-kept directory.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        }
    }
}

@Composable
private fun GenreDirectoryCard(
    genres: List<String>,
    selectedGenre: String?,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectGenre: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val reduced = radioReducedMotion()
    val highlighted = selectedGenre != null || expanded
    val cardShape = RoundedCornerShape(18.dp)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduced) snap() else radioSpring(),
        label = "genreChevron",
    )
    RadioGlassSurface(
        shape = cardShape,
        highlighted = highlighted,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (dark) 0.dp else 4.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.1f),
                spotColor = Color.Black.copy(alpha = 0.1f),
            ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (reduced) Modifier else Modifier.animateContentSize(radioSpring())),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .radioTactilePress(onClick = onToggleExpand, pressedScale = 0.985f, shape = cardShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (highlighted) scheme.primary else scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        ImageVector.vectorResource(AppIcons.FormatListBulleted),
                        contentDescription = null,
                        tint = if (highlighted) scheme.onPrimary else scheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Browse by genre",
                        style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.15).sp),
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        selectedGenre?.replaceFirstChar { it.titlecase() } ?: "${genres.size} station genres",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedGenre != null) scheme.primary else scheme.onSurfaceVariant,
                        fontWeight = if (selectedGenre != null) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                Icon(
                    ImageVector.vectorResource(AppIcons.ExpandMore),
                    contentDescription = if (expanded) "Collapse genres" else "Expand genres",
                    tint = scheme.primary,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = if (reduced) fadeIn(tween(150)) else fadeIn(tween(180)) + expandVertically(radioSpring()),
                exit = if (reduced) fadeOut(tween(120)) else fadeOut(tween(140)) + shrinkVertically(radioSpring()),
            ) {
                Column {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = scheme.primary.copy(alpha = 0.16f),
                        thickness = 0.75.dp,
                    )
                    genres.forEachIndexed { index, tag ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 42.dp, end = 14.dp),
                                thickness = 0.6.dp,
                                color = scheme.outlineVariant.copy(alpha = 0.45f),
                            )
                        }
                        val active = tag == selectedGenre
                        val itemBg by animateColorAsState(
                            targetValue = if (active) scheme.primary.copy(alpha = if (dark) 0.16f else 0.09f) else Color.Transparent,
                            animationSpec = if (reduced) snap() else tween(180),
                            label = "genreRowBg",
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .radioTactilePress(
                                    onClick = { onSelectGenre(tag) },
                                    pressedScale = 0.98f,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .background(itemBg)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (active) scheme.primary else scheme.primary.copy(alpha = 0.40f)),
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                tag.replaceFirstChar { it.titlecase() },
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) scheme.primary else scheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                ImageVector.vectorResource(if (active) AppIcons.Check else AppIcons.KeyboardArrowRight),
                                contentDescription = null,
                                tint = if (active) scheme.primary else scheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioGlassCard(content: @Composable () -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val shape = RoundedCornerShape(20.dp)
    RadioGlassSurface(
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(
                elevation = if (dark) 0.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.1f),
                spotColor = Color.Black.copy(alpha = 0.1f),
            ),
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            content()
        }
    }
}

@Composable
internal fun StationRow(
    station: Radio.Station,
    playing: Boolean,
    onPlay: (Radio.Station) -> Unit,
    details: String = station.details,
    favourite: Boolean? = null,
) {
    val resolvedFavourite = favourite ?: Radio.favourites.collectAsState().value.any { it.uuid == station.uuid }
    val scheme = MaterialTheme.colorScheme
    val reduced = radioReducedMotion()
    val haptics = rememberHaptics()
    val rowShape = RoundedCornerShape(16.dp)
    val artShape = RoundedCornerShape(8.dp)
    val favScale by animateFloatAsState(
        targetValue = if (resolvedFavourite && !reduced) 1.08f else 1f,
        animationSpec = if (reduced) snap() else radioMomentumSpring(),
        label = "stationFavScale",
    )
    RadioGlassSurface(
        shape = rowShape,
        highlighted = playing,
        touchResponse = true,
        swell = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .radioTactilePress(
                onClick = {
                    haptics.tick()
                    onPlay(station)
                },
                pressedScale = 0.975f,
                shape = rowShape,
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Artwork(
                    station.favicon,
                    Modifier
                        .size(54.dp)
                        .border(
                            width = if (playing) 1.5.dp else 0.5.dp,
                            color = if (playing) scheme.primary else scheme.onSurface.copy(alpha = 0.1f),
                            shape = artShape,
                        ),
                    artShape,
                    placeholder = ImageVector.vectorResource(AppIcons.Radio),
                )
                if (playing) {
                    Box(
                        Modifier
                            .size(54.dp)
                            .clip(artShape)
                            .background(scheme.primary.copy(alpha = 0.74f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBars(playing = true, color = scheme.onPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        station.name,
                        style = MaterialTheme.typography.titleMedium.copy(letterSpacing = (-0.2).sp),
                        fontWeight = if (playing) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (playing) scheme.primary else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (playing) {
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            LivePulseDot(color = scheme.onPrimary, size = 5.dp)
                            Text(
                                "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            )
                        }
                    }
                }
                Text(
                    details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = {
                    haptics.tick()
                    Radio.setFavourite(station, !resolvedFavourite)
                },
            ) {
                Icon(
                    if (resolvedFavourite) ImageVector.vectorResource(AppIcons.Favorite) else ImageVector.vectorResource(AppIcons.FavoriteBorder),
                    if (resolvedFavourite) "Remove from favourites" else "Add to favourites",
                    tint = if (resolvedFavourite) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer {
                        scaleX = favScale
                        scaleY = favScale
                    },
                )
            }
        }
    }
}

/** Asks for approximate location, saying what it's for and what leaves the phone. */
@Composable
internal fun NearbyPrompt(
    refused: Boolean,
    countryName: String?,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    onCountry: (() -> Unit)?,
) {
    RadioGlassCard {
        MessageState(
            ImageVector.vectorResource(AppIcons.NearMe),
            "Radio stations near you",
            message = if (refused) {
                "Location access is turned off for Listen Lab. You can allow approximate location in the app's settings."
            } else {
                "Listen Lab uses your approximate location once to find stations around you. " +
                    "Only a rounded position goes to Radio Browser, and it isn't saved."
            },
            action = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (refused) Button(onClick = onOpenSettings) { Text("Open settings") }
                    else Button(onClick = onAllow) { Text("Use my location") }
                    if (onCountry != null && countryName != null) OutlinedButton(onClick = onCountry) { Text(com.listen.lab.i18n.Tr.f("Stations in {0}", countryName)) }
                }
            },
        )
    }
}

/** What to do when a station isn't listed: add its stream, or suggest it to the directory. */
@Composable
internal fun MissingStation(onAdd: () -> Unit, onSuggest: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val shape = RoundedCornerShape(20.dp)
    RadioGlassSurface(
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .shadow(
                elevation = if (dark) 0.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.1f),
                spotColor = Color.Black.copy(alpha = 0.1f),
            ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(ImageVector.vectorResource(AppIcons.Radio), null, Modifier.size(18.dp), tint = scheme.onPrimaryContainer)
                }
                Text(
                    "Can't find a station?",
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = (-0.2).sp),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.size(8.dp))
            Text(
                "Some FM channels keep their stream inside their own app, so the open directory doesn't list them. " +
                    "If you have a station's stream address, add it here. You can also suggest a station to Radio Browser.",
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAdd) {
                    Icon(ImageVector.vectorResource(AppIcons.Add), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add a stream")
                }
                OutlinedButton(onClick = onSuggest) { Text("Suggest a station") }
            }
        }
    }
}

/** A name and a stream address for a station the directory doesn't have. */
@Composable
private fun AddStationDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    val ok = name.isNotBlank() && Radio.isStreamUrl(url)
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a station") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name, like Red FM 93.5") }, singleLine = true)
                OutlinedTextField(
                    url,
                    { url = it },
                    label = { Text("Stream address") },
                    placeholder = { Text("https://…") },
                    singleLine = true,
                    isError = url.isNotBlank() && !Radio.isStreamUrl(url),
                    supportingText = { Text("The address of the audio stream (MP3, AAC or .m3u8), not the station's web page.") },
                )
            }
        },
        confirmButton = { SheetButton("Add", onClick = { onAdd(name, url) }, enabled = ok) },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}
