package com.listen.lab.ui.podcasts

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.listen.lab.data.podcasts.PodcastEpisode
import com.listen.lab.data.podcasts.PodcastShow
import com.listen.lab.data.podcasts.Podcasts
import com.listen.lab.data.settings.AppSettings
import com.listen.lab.data.settings.ThemeMode
import com.listen.lab.data.settings.ThemeSettings
import com.listen.lab.ui.ScreenCache
import com.listen.lab.ui.browse.SongActions
import com.listen.lab.ui.theme.ListenLabTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class PodcastDesignTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val actions = SongActions(null, false, { _, _, _, _ -> }, {}, {})
    private val show = PodcastShow("MPSPa", "Harbour Talks", "Ilan Varo", null, "Stories from the northern coast.")
    private val episode = PodcastEpisode(
        "ep1",
        "The Lantern Keeper",
        "Harbour Talks",
        "MPSPa",
        null,
        description = "Line one of a long episode summary that keeps going past two lines so the expand button appears cleanly in the redesigned card.",
        published = "1d ago",
        durationText = "24 min",
    )

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        AppSettings.init(context)
        AppSettings.updateUi { it.copy(reduceAnimation = true) }
    }

    @Test fun filterPillTogglesSelection() {
        var selected by mutableStateOf(false)
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    PodcastFilterPill("Unfinished", selected = selected, onClick = { selected = !selected })
                }
            }
        }
        compose.onNodeWithText("Unfinished").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertTrue(selected)
        compose.onNodeWithText("Unfinished").assertIsSelected()
    }

    @Test fun podcastsScreenSearchFoldsEntryTilesAndShowsClearButton() {
        ScreenCache.put(
            podcastsHomeCacheKey(),
            Podcasts.Home(popular = listOf(episode), shows = listOf(show), more = emptyList(), suggested = emptyList()),
        )
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    PodcastsScreen(
                        PaddingValues(),
                        actions,
                        onOpenShow = {},
                        onOpenAudiobooks = {},
                        onOpenLibrary = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Your podcasts").assertIsDisplayed()
        compose.onNodeWithText("Audiobooks").assertIsDisplayed()
        compose.onNodeWithText("Search shows and episodes").performTextInput("harbour")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Clear").assertIsDisplayed()
        compose.onNodeWithText("Shows").assertIsDisplayed()
        compose.onNodeWithText("Episodes").assertIsDisplayed()
    }

    @Test fun episodePlayButtonTriggersPlayback() {
        var played = 0
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    EpisodeRow(episode, actions, showShow = true, onOpenShow = {}) { played++ }
                }
            }
        }
        compose.onNodeWithText("24 min").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, played)
    }

    @Test fun playingEpisodeDoesNotReloadPodcastsHomeScreen() {
        var playedCalls = 0
        val playbackActions = SongActions(
            null,
            false,
            { _, _, _, _ -> playedCalls++ },
            {},
            {},
        )
        val freshEpisode = episode.copy(videoId = "ep_no_reload_${System.nanoTime()}")
        ScreenCache.put(
            podcastsHomeCacheKey(),
            Podcasts.Home(popular = listOf(freshEpisode), shows = listOf(show), more = emptyList(), suggested = emptyList()),
        )
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    PodcastsScreen(PaddingValues(), playbackActions, onOpenShow = {})
                }
            }
        }
        compose.onNodeWithText("The Lantern Keeper").assertIsDisplayed()
        compose.onNodeWithText("24 min").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, playedCalls)
        compose.onNodeWithText("The Lantern Keeper").assertIsDisplayed()
        compose.onNodeWithText("Popular episodes").assertIsDisplayed()
    }
}
