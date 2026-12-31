package com.listen.lab.data.podcasts

import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenMomentsTest {
    @Test
    fun formatTimestampHandlesMinutesAndHours() {
        assertEquals("0:00", SpokenMoments.formatTimestamp(0L))
        assertEquals("34:12", SpokenMoments.formatTimestamp((34 * 60 + 12) * 1_000L))
        assertEquals("1:05:09", SpokenMoments.formatTimestamp((3600 + 5 * 60 + 9) * 1_000L))
    }

    @Test
    fun saveUpdateDeleteAndReloadRoundTrip() {
        val dir = createTempDirectory("spoken-moments").toFile()
        try {
            val file = File(dir, "spoken_moments.json")
            SpokenMoments.loadFrom(file)

            val b = SpokenMoments.save("ep-1", 2_052_000L, "Book recommendation", "Episode 1", "Show A")
            val a = SpokenMoments.save("ep-1", 125_000L, "Intro idea", "Episode 1", "Show A")
            val other = SpokenMoments.save("book:demo/ch1.mp3", 45_000L, "", "Chapter 1", "Classic Book")

            assertEquals("Book recommendation @ 34:12", SpokenMoments.displayLabel(b))
            assertEquals("Saved moment @ 0:45", SpokenMoments.displayLabel(other))

            val ordered = SpokenMoments.forMedia("ep-1")
            assertEquals(listOf(a.id, b.id), ordered.map { it.id })

            SpokenMoments.updateNote(b.id, "Deep work book recommendation")
            assertEquals("Deep work book recommendation", SpokenMoments.forMedia("ep-1").last().note)

            SpokenMoments.flush()
            SpokenMoments.loadFrom(file)
            assertEquals("Deep work book recommendation", SpokenMoments.forMedia("ep-1").last().note)

            SpokenMoments.remove(a.id)
            assertEquals(listOf(b.id), SpokenMoments.forMedia("ep-1").map { it.id })
            SpokenMoments.remove(b.id)
            SpokenMoments.remove(other.id)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun isSpokenContentRecognizesFeedsAndAudiobookChapters() {
        assertTrue(isSpokenContent("book:item123/chapter_01.mp3"))
        assertFalse(isSpokenContent("dQw4w9WgXcQ"))
    }
}
