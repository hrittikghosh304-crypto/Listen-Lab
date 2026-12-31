package com.listen.lab.ui.radio

import android.app.Application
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
import com.listen.lab.data.RadioMixes
import com.listen.lab.data.model.HomeShelf
import com.listen.lab.data.model.ShelfItem
import com.listen.lab.data.radio.Radio
import com.listen.lab.data.settings.AppSettings
import com.listen.lab.data.settings.ThemeMode
import com.listen.lab.data.settings.ThemeSettings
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
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class RadioDesignTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val actions = SongActions(null, false, { _, _, _, _ -> }, {}, {})

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        AppSettings.init(context)
        AppSettings.updateUi { it.copy(reduceAnimation = true) }
    }

    @Test fun filterPillTogglesSelection() {
        var selected by mutableStateOf(false)
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    RadioFilterPill("Popular", selected = selected, onClick = { selected = !selected })
                }
            }
        }
        compose.onNodeWithText("Popular").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertTrue(selected)
        compose.onNodeWithText("Popular").assertIsSelected()
    }

    @Test fun stationRowShowsLiveBadgeAndTriggersPlay() {
        val station = Radio.Station(
            uuid = "st-1",
            name = "Listen Lab Live FM",
            streamUrl = "https://stream.example.com/live.mp3",
            country = "India",
            codec = "AAC",
            bitrate = 128,
        )
        var played = 0
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    StationRow(station = station, playing = true, onPlay = { played++ })
                }
            }
        }
        compose.onNodeWithText("Listen Lab Live FM").assertIsDisplayed()
        compose.onNodeWithText("LIVE").assertIsDisplayed()
        compose.onNodeWithText("Listen Lab Live FM").performClick()
        compose.waitForIdle()
        assertEquals(1, played)
    }

    @Test fun radioScreenExpandsGenreDirectoryAndShowsSearchClear() {
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    RadioScreen(PaddingValues(), actions, onBack = {})
                }
            }
        }
        compose.onNodeWithText("Browse by genre").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithText(Radio.GENRES.first().replaceFirstChar { it.titlecase() }).assertIsDisplayed()

        compose.onNodeWithText("Search 50,000 stations").performTextInput("jazz")
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Clear").assertIsDisplayed()
    }

    @Test fun radioMixesPageRendersGlassSectionsAndYourMixes() {
        val page = RadioMixes.arrange(
            listOf(
                HomeShelf(
                    "Mixed for you",
                    listOf(
                        ShelfItem("My Supermix", "Artist A, Artist B", null, null, "VLRD1"),
                        ShelfItem("My Mix 1", "Track A, Track B", null, null, "VLRD2"),
                    ),
                ),
                HomeShelf(
                    "Moods",
                    listOf(
                        ShelfItem("Chill Supermix", "Ambient & Lo-Fi", null, null, "VLRD3"),
                    ),
                ),
            ),
        )
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    RadioMixesPage(
                        contentPadding = PaddingValues(),
                        page = page,
                        signedIn = true,
                        failed = false,
                        onRetry = {},
                        onItemClick = {},
                        onOpenLiked = {},
                        onOpenStations = {},
                        onSignIn = {},
                        onOpenSettings = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("My Supermix").assertExists()
        compose.onNodeWithText("Your Mixes").assertExists()
        compose.onNodeWithText("Chill").assertExists()
        compose.onNodeWithText("Live radio stations").assertExists()
    }
}
