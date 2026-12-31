package com.listen.lab.ui.podcasts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.listen.lab.data.Pills
import com.listen.lab.data.podcasts.SPOKEN_MOMENT_TAGS
import com.listen.lab.data.podcasts.SpokenMoment
import com.listen.lab.data.podcasts.SpokenMoments
import com.listen.lab.data.settings.AppSettings
import com.listen.lab.ui.components.FloatingCard
import com.listen.lab.ui.components.FocusRing
import com.listen.lab.ui.components.Haptics
import com.listen.lab.ui.components.SheetButton
import com.listen.lab.ui.components.SheetTone
import com.listen.lab.ui.components.rememberHaptics
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.AppShapes
import com.listen.lab.ui.theme.Icon
import com.listen.lab.ui.theme.Text
import com.listen.lab.ui.theme.tabular
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.abs

/**
 * Compact Apple-design pill bar shown inside the Player for podcasts and audiobooks:
 * - Audio Lab pill: quick view & sheet trigger for Speed, Silence Trimming, and Voice Clarity
 * - Save Moment pill: tap to browse saved moments or quick-save; long-press to save a
 *   timestamped moment with a short note (for example, "Book recommendation @ 34:12")
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpokenPlayerPills(
    mediaId: String,
    title: String,
    showTitle: String,
    thumbnailUrl: String?,
    position: () -> Long,
    onOpenAudioLab: () -> Unit,
    onOpenMoments: () -> Unit,
    onSaveMomentWithNote: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sound by AppSettings.sound.collectAsState()
    val playback by AppSettings.playback.collectAsState()
    val itemMoments by remember(mediaId) {
        SpokenMoments.moments.map { SpokenMoments.forMedia(mediaId, it) }.distinctUntilChanged()
    }.collectAsState(initial = SpokenMoments.forMedia(mediaId))
    val reduced = podcastReducedMotion()
    val haptics = rememberHaptics()
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f

    val audioActive = abs(sound.speed - 1f) > 0.01f || playback.podcastTrimSilence || playback.podcastVoiceClarity
    val speedLabel = if (abs(sound.speed - 1f) <= 0.01f) "1×" else "%.2f×".format(sound.speed).replace(".00×", "×")
    val audioTags = buildList {
        add(speedLabel)
        if (playback.podcastTrimSilence) add("Trim")
        if (playback.podcastVoiceClarity) add("Voice+")
    }.joinToString(" · ")

    val labInteraction = remember { MutableInteractionSource() }
    val labPressed by labInteraction.collectIsPressedAsState()
    val labScale by animateFloatAsState(
        targetValue = if (labPressed && !reduced) 0.95f else 1f,
        animationSpec = if (reduced) snap() else podcastMomentumSpring(),
        label = "spokenLabPress",
    )
    val labBg by animateColorAsState(
        targetValue = if (audioActive) colors.primaryContainer else if (dark) colors.surfaceContainerHigh else colors.surfaceContainerLowest,
        animationSpec = podcastStateSpec(reduced),
        label = "spokenLabBg",
    )
    val labInk = if (audioActive) colors.onPrimaryContainer else colors.onSurface

    val momentInteraction = remember { MutableInteractionSource() }
    val momentPressed by momentInteraction.collectIsPressedAsState()
    val momentScale by animateFloatAsState(
        targetValue = if (momentPressed && !reduced) 0.94f else 1f,
        animationSpec = if (reduced) snap() else podcastMomentumSpring(),
        label = "saveMomentPress",
    )
    val hasMoments = itemMoments.isNotEmpty()
    val momentBg by animateColorAsState(
        targetValue = if (hasMoments) colors.secondaryContainer else if (dark) colors.surfaceContainerHigh else colors.surfaceContainerLowest,
        animationSpec = podcastStateSpec(reduced),
        label = "saveMomentBg",
    )
    val momentInk = if (hasMoments) colors.onSecondaryContainer else colors.onSurface

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .graphicsLayer {
                    scaleX = labScale
                    scaleY = labScale
                }
                .clip(CircleShape)
                .background(labBg)
                .specularBorder(CircleShape, highlighted = audioActive, width = 0.8.dp)
                .clickable(
                    interactionSource = labInteraction,
                    indication = FocusRing(CircleShape),
                    role = Role.Button,
                    onClick = {
                        haptics.tick()
                        onOpenAudioLab()
                    },
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ImageVector.vectorResource(AppIcons.Speed), null, Modifier.size(16.dp), tint = labInk)
            Text(
                audioTags,
                style = MaterialTheme.typography.labelLarge.tabular,
                fontWeight = if (audioActive) FontWeight.SemiBold else FontWeight.Medium,
                color = labInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            Modifier
                .graphicsLayer {
                    scaleX = momentScale
                    scaleY = momentScale
                }
                .clip(CircleShape)
                .background(momentBg)
                .specularBorder(CircleShape, highlighted = hasMoments, width = 0.8.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = "Save moment. Tap to view or quick-save, hold to save with a note."
                }
                .combinedClickable(
                    interactionSource = momentInteraction,
                    indication = FocusRing(CircleShape),
                    onClick = {
                        if (hasMoments) {
                            haptics.tick()
                            onOpenMoments()
                        } else {
                            val at = position()
                            haptics.pattern(Haptics.Pattern.DONE)
                            SpokenMoments.save(
                                mediaId = mediaId,
                                positionMs = at,
                                note = "Saved moment",
                                title = title,
                                showTitle = showTitle,
                                thumbnailUrl = thumbnailUrl,
                            )
                            Pills.done("Saved @ ${SpokenMoments.formatTimestamp(at)} · Hold to add note")
                        }
                    },
                    onLongClick = {
                        haptics.press()
                        onSaveMomentWithNote(position())
                    },
                )
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(ImageVector.vectorResource(AppIcons.BookmarkAdd), null, Modifier.size(16.dp), tint = momentInk)
            AnimatedContent(
                targetState = itemMoments.size,
                transitionSpec = {
                    if (reduced) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(180)) + scaleIn(initialScale = 0.88f, animationSpec = podcastSpring())) togetherWith
                        (fadeOut(tween(120)) + scaleOut(targetScale = 0.88f))
                },
                label = "momentCountBadge",
            ) { count ->
                Text(
                    if (count > 0) "Moments · $count" else "Save moment",
                    style = MaterialTheme.typography.labelLarge.tabular,
                    fontWeight = if (count > 0) FontWeight.SemiBold else FontWeight.Medium,
                    color = momentInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Reusable Apple-design Silence Trimming + Voice Clarity controls for Podcasts & Audiobooks,
 * used inside the player's Audio Lab sheet so listeners can flip them live while listening.
 */
@Composable
fun SpokenEnhancementRows(modifier: Modifier = Modifier) {
    val playback by AppSettings.playback.collectAsState()
    val reduced = podcastReducedMotion()
    val haptics = rememberHaptics()

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SpokenToggleCard(
            icon = ImageVector.vectorResource(AppIcons.SpaceBar),
            title = "Trim silence",
            summary = "Automatically shorten awkward pauses in podcasts and audiobooks",
            checked = playback.podcastTrimSilence,
            reduced = reduced,
            onToggle = { next ->
                haptics.tick()
                AppSettings.updatePlayback { it.copy(podcastTrimSilence = next) }
            },
        )
        SpokenToggleCard(
            icon = ImageVector.vectorResource(AppIcons.Mic),
            title = "Voice clarity",
            summary = "Boost spoken presence and cut handling rumble",
            checked = playback.podcastVoiceClarity,
            reduced = reduced,
            onToggle = { next ->
                haptics.tick()
                AppSettings.updatePlayback { it.copy(podcastVoiceClarity = next) }
            },
        )
    }
}

@Composable
private fun SpokenToggleCard(
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    reduced: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val bg by animateColorAsState(
        targetValue = if (checked) colors.primaryContainer.copy(alpha = if (dark) 0.42f else 0.55f) else colors.surfaceContainerLow,
        animationSpec = podcastStateSpec(reduced),
        label = "spokenToggleBg",
    )
    val iconBg by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.surfaceContainerHigh,
        animationSpec = podcastStateSpec(reduced),
        label = "spokenToggleIconBg",
    )
    val iconTint = if (checked) colors.onPrimary else colors.onSurfaceVariant
    val shape = AppShapes.large

    Row(
        Modifier
            .fillMaxWidth()
            .tactilePress(onClick = { onToggle(!checked) }, pressedScale = 0.98f, shape = shape)
            .background(bg)
            .specularBorder(shape, highlighted = checked)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = iconTint)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = (-0.2).sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
        )
    }
}

/**
 * Note composer modal triggered by long-pressing "Save Moment" (or editing an existing moment).
 * Stamps the exact playback position with ±5s fine nudge and one-tap preset tags.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveMomentSheet(
    mediaId: String,
    initialPositionMs: Long,
    title: String,
    showTitle: String,
    thumbnailUrl: String?,
    editing: SpokenMoment? = null,
    onDismiss: () -> Unit,
    onSaved: (SpokenMoment) -> Unit = {},
) {
    val haptics = rememberHaptics()
    val colors = MaterialTheme.colorScheme
    val reduced = podcastReducedMotion()
    var timestampMs by rememberSaveable(mediaId, editing?.id) {
        mutableLongStateOf(editing?.positionMs ?: initialPositionMs.coerceAtLeast(0L))
    }
    var note by rememberSaveable(mediaId, editing?.id) {
        mutableStateOf(editing?.note.orEmpty())
    }
    val formattedStamp = SpokenMoments.formatTimestamp(timestampMs)

    fun commit() {
        haptics.pattern(Haptics.Pattern.DONE)
        val saved = if (editing != null) {
            SpokenMoments.updateNote(editing.id, note.ifBlank { editing.note })
            editing.copy(note = note.trim().ifEmpty { editing.note })
        } else {
            val created = SpokenMoments.save(
                mediaId = mediaId,
                positionMs = timestampMs,
                note = note,
                title = title,
                showTitle = showTitle,
                thumbnailUrl = thumbnailUrl,
            )
            Pills.done(SpokenMoments.displayLabel(created))
            created
        }
        onSaved(saved)
    }

    FloatingCard(
        onDismiss = onDismiss,
        title = if (editing != null) "Edit moment note" else "Save moment",
        icon = ImageVector.vectorResource(AppIcons.BookmarkAdd),
        subtitle = title.ifBlank { showTitle }.takeIf { it.isNotBlank() },
        actions = {
            SheetButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f), closes = true)
            SheetButton(
                if (editing != null) "Save" else "Save @ $formattedStamp",
                onClick = { commit() },
                modifier = Modifier.weight(1f),
                tone = SheetTone.Primary,
                closes = true,
            )
        },
    ) {
        Column(
            Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(AppShapes.large)
                    .background(colors.primaryContainer.copy(alpha = 0.45f))
                    .specularBorder(AppShapes.large, highlighted = true)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(ImageVector.vectorResource(AppIcons.Schedule), null, Modifier.size(18.dp), tint = colors.primary)
                Text(
                    formattedStamp,
                    style = MaterialTheme.typography.titleMedium.tabular,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary,
                    modifier = Modifier.weight(1f),
                )
                if (editing == null) {
                    PodcastFilterPill("−5s", selected = false, onClick = {
                        haptics.tick()
                        timestampMs = (timestampMs - 5_000L).coerceAtLeast(0L)
                    })
                    PodcastFilterPill("+5s", selected = false, onClick = {
                        haptics.tick()
                        timestampMs += 5_000L
                    })
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("Book recommendation, quote, idea…") },
                singleLine = true,
                shape = AppShapes.large,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit() }),
                modifier = Modifier.fillMaxWidth(),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SPOKEN_MOMENT_TAGS.forEach { tag ->
                    val selected = note.trim().equals(tag, ignoreCase = true)
                    PodcastFilterPill(
                        label = tag,
                        selected = selected,
                        onClick = {
                            haptics.tick()
                            note = if (selected) "" else tag
                        },
                    )
                }
            }

            AnimatedVisibility(
                visible = true,
                enter = fadeIn(if (reduced) snap() else tween(160)) + expandVertically(),
                exit = fadeOut(snap()) + shrinkVertically(),
            ) {
                val preview = if (note.isBlank()) "Saved moment @ $formattedStamp" else "${note.trim()} @ $formattedStamp"
                Text(
                    "Preview: $preview",
                    style = MaterialTheme.typography.labelMedium.tabular,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Clickable timestamp bookmarks drawer for any podcast episode or audiobook chapter.
 */
@Composable
fun SpokenMomentsSheet(
    mediaId: String,
    title: String,
    showTitle: String,
    thumbnailUrl: String?,
    currentPositionMs: () -> Long,
    onJumpTo: (Long) -> Unit,
    onAddMoment: (Long) -> Unit,
    onDismiss: () -> Unit,
    allowAdd: Boolean = true,
) {
    val allMoments by SpokenMoments.moments.collectAsState()
    val list = remember(allMoments, mediaId) { SpokenMoments.forMedia(mediaId, allMoments) }
    var editing by remember { mutableStateOf<SpokenMoment?>(null) }
    val haptics = rememberHaptics()
    val reduced = podcastReducedMotion()
    val colors = MaterialTheme.colorScheme

    if (editing != null) {
        val target = editing!!
        SaveMomentSheet(
            mediaId = mediaId,
            initialPositionMs = target.positionMs,
            title = title,
            showTitle = showTitle,
            thumbnailUrl = thumbnailUrl,
            editing = target,
            onDismiss = { editing = null },
        )
    }

    FloatingCard(
        onDismiss = onDismiss,
        title = "Saved moments",
        icon = ImageVector.vectorResource(AppIcons.BookmarkAdd),
        subtitle = title.ifBlank { showTitle }.takeIf { it.isNotBlank() },
        contentPadding = PaddingValues(horizontal = 12.dp),
        expandable = true,
        actions = {
            if (allowAdd) {
                SheetButton(
                    "Save @ ${SpokenMoments.formatTimestamp(currentPositionMs())}",
                    onClick = {
                        onDismiss()
                        onAddMoment(currentPositionMs())
                    },
                    modifier = Modifier.weight(1f),
                    tone = SheetTone.Primary,
                )
            }
            SheetButton("Done", onClick = onDismiss, modifier = Modifier.weight(1f), closes = true)
        },
    ) {
        if (list.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp, horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(ImageVector.vectorResource(AppIcons.BookmarkAdd), null, Modifier.size(32.dp), tint = colors.primary)
                Text(
                    "No saved moments yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Long-press Save moment while listening to capture a clickable timestamp and note.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        } else {
            val currentPos = currentPositionMs()
            LazyColumn(
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(list, key = { it.id }) { moment ->
                    val near = abs(currentPos - moment.positionMs) <= 8_000L
                    val shape = AppShapes.large
                    val bg by animateColorAsState(
                        targetValue = if (near) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceContainerLow,
                        animationSpec = podcastStateSpec(reduced),
                        label = "momentRowBg",
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .animateItem(placementSpec = podcastPlacementSpec(reduced))
                            .tactilePress(
                                onClick = {
                                    haptics.tick()
                                    onJumpTo(moment.positionMs)
                                    onDismiss()
                                },
                                pressedScale = 0.98f,
                                shape = shape,
                            )
                            .background(bg)
                            .specularBorder(shape, highlighted = near)
                            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (near) colors.primary else colors.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                SpokenMoments.formatTimestamp(moment.positionMs),
                                style = MaterialTheme.typography.labelLarge.tabular,
                                fontWeight = FontWeight.Bold,
                                color = if (near) colors.onPrimary else colors.onPrimaryContainer,
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                moment.note,
                                style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = (-0.1).sp),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "Tap to jump to @ ${SpokenMoments.formatTimestamp(moment.positionMs)}",
                                style = MaterialTheme.typography.labelSmall.tabular,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { editing = moment }) {
                            Icon(ImageVector.vectorResource(AppIcons.Edit), "Edit note", Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                        }
                        IconButton(onClick = {
                            haptics.tick()
                            SpokenMoments.remove(moment.id)
                        }) {
                            Icon(ImageVector.vectorResource(AppIcons.DeleteOutline), "Delete moment", Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
