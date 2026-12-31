package com.listen.lab.data.podcasts

import android.content.Context
import com.listen.lab.data.audiobooks.Audiobooks
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Timestamped bookmarks with user notes saved while listening to podcasts and audiobooks
 * (for example, `"Book recommendation @ 34:12"`).
 */
@Serializable
data class SpokenMoment(
    val id: String,
    val mediaId: String,
    val positionMs: Long,
    val note: String,
    val title: String = "",
    val showTitle: String = "",
    val thumbnailUrl: String? = null,
    val createdAt: Long = 0L,
)

/** Quick preset prompts offered inside the Save Moment sheet so tagging takes one tap. */
val SPOKEN_MOMENT_TAGS = listOf(
    "Key insight",
    "Book recommendation",
    "Great quote",
    "Revisit later",
    "Action item",
)

/** Whether [mediaId] is a podcast episode, RSS episode, or audiobook chapter. */
fun isSpokenContent(mediaId: String?): Boolean {
    if (mediaId.isNullOrBlank()) return false
    return Podcasts.isEpisode(mediaId) ||
        PodcastFeeds.isFeedEpisode(mediaId) ||
        Audiobooks.isChapter(mediaId)
}

object SpokenMoments {
    private const val MAX_MOMENTS = 1_000
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val diskFile = AtomicReference<File?>(null)
    private var saveJob: Job? = null

    private val _moments = MutableStateFlow<List<SpokenMoment>>(emptyList())
    val moments: StateFlow<List<SpokenMoment>> = _moments.asStateFlow()

    fun init(context: Context) {
        loadFrom(File(context.filesDir, "spoken_moments.json"))
    }

    internal fun loadFrom(target: File) {
        diskFile.set(target)
        val loaded = runCatching {
            if (!target.exists()) emptyList()
            else json.decodeFromString<List<SpokenMoment>>(target.readText())
        }.getOrDefault(emptyList())
        _moments.value = loaded
    }

    /** Sorted timestamps saved for [mediaId], earliest position first. */
    fun forMedia(mediaId: String, all: List<SpokenMoment> = _moments.value): List<SpokenMoment> =
        all.filter { it.mediaId == mediaId }.sortedWith(compareBy<SpokenMoment> { it.positionMs }.thenBy { it.createdAt })

    /** Formats [positionMs] into a compact clock string (`34:12` or `1:05:09`). */
    fun formatTimestamp(positionMs: Long): String {
        val totalSeconds = (positionMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
        else "%d:%02d".format(minutes, seconds)
    }

    /** Builds a display label combining [moment.note] and `@ MM:SS` without duplicating timestamps. */
    fun displayLabel(moment: SpokenMoment): String {
        val stamp = formatTimestamp(moment.positionMs)
        val clean = moment.note.trim()
        return when {
            clean.isEmpty() -> "Saved moment @ $stamp"
            clean.contains("@ $stamp") -> clean
            else -> "$clean @ $stamp"
        }
    }

    /** Saves a new bookmark at [positionMs] for [mediaId]. Blank notes default cleanly. */
    fun save(
        mediaId: String,
        positionMs: Long,
        note: String,
        title: String = "",
        showTitle: String = "",
        thumbnailUrl: String? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): SpokenMoment {
        val clampedPos = positionMs.coerceAtLeast(0L)
        val cleaned = note.trim()
        val entry = SpokenMoment(
            id = UUID.randomUUID().toString(),
            mediaId = mediaId,
            positionMs = clampedPos,
            note = cleaned.ifEmpty { "Saved moment" },
            title = title,
            showTitle = showTitle,
            thumbnailUrl = thumbnailUrl,
            createdAt = nowMs,
        )
        _moments.value = (listOf(entry) + _moments.value).take(MAX_MOMENTS)
        scheduleSave()
        return entry
    }

    fun updateNote(id: String, note: String) {
        val cleaned = note.trim()
        if (cleaned.isEmpty()) return
        var changed = false
        _moments.value = _moments.value.map { m ->
            if (m.id == id) {
                changed = true
                m.copy(note = cleaned)
            } else m
        }
        if (changed) scheduleSave()
    }

    fun remove(id: String) {
        val before = _moments.value
        val after = before.filterNot { it.id == id }
        if (after.size == before.size) return
        _moments.value = after
        scheduleSave()
    }

    fun flush() {
        saveJob?.cancel()
        writeNow(_moments.value)
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        val snapshot = _moments.value
        saveJob = scope.launch {
            delay(250)
            writeNow(snapshot)
        }
    }

    private fun writeNow(snapshot: List<SpokenMoment>) {
        val target = diskFile.get() ?: return
        runCatching {
            target.parentFile?.mkdirs()
            target.writeText(json.encodeToString(snapshot))
        }
    }
}
