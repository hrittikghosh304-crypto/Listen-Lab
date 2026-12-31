package com.listen.lab.ui.library

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.listen.lab.data.library.LibraryStore
import com.listen.lab.data.settings.AppSettings
import com.listen.lab.data.settings.ThemeMode
import com.listen.lab.data.settings.ThemeSettings
import com.listen.lab.ui.browse.SongActions
import com.listen.lab.ui.theme.AppIcons
import com.listen.lab.ui.theme.ListenLabTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class LibraryDesignTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val actions = SongActions(null, false, { _, _, _, _ -> }, {}, {})
    private val nav = LibraryNav({}, {}, {}, {}, {}, {}, {}, {}, {})

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        AppSettings.init(context)
        LibraryStore.init(context)
        AppSettings.updateUi { it.copy(reduceAnimation = true) }
    }

    @Test fun libraryShortcutsRenderAndInvokeCallbacks() {
        var likedClicks = 0
        var downloadsClicks = 0
        var localClicks = 0
        var podcastsClicks = 0
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.LIGHT, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LibraryShortcuts(
                        liked = LibraryShortcut(ImageVector.vectorResource(AppIcons.Favorite), "Liked Music", "41 songs") { likedClicks++ },
                        likedCovers = emptyList(),
                        downloads = LibraryShortcut(ImageVector.vectorResource(AppIcons.Download), "Downloads", "Offline songs") { downloadsClicks++ },
                        downloadCovers = emptyList(),
                        others = listOf(
                            LibraryShortcut(ImageVector.vectorResource(AppIcons.LibraryMusic), "On this phone", "Local files") { localClicks++ },
                            LibraryShortcut(ImageVector.vectorResource(AppIcons.Podcasts), "Podcasts", "Your shows") { podcastsClicks++ },
                        ),
                    )
                }
            }
        }
        compose.onNodeWithText("Liked Music").assertIsDisplayed().performClick()
        compose.onNodeWithText("Downloads").assertIsDisplayed().performClick()
        compose.onNodeWithText("On this phone").assertIsDisplayed().performClick()
        compose.onNodeWithText("Podcasts").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, likedClicks)
        assertEquals(1, downloadsClicks)
        assertEquals(1, localClicks)
        assertEquals(1, podcastsClicks)
    }

    @Test fun smartTileTriggersOnClick() {
        var opened = 0
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SmartTile("Late Night Focus", "12 songs", onClick = { opened++ }, modifier = androidx.compose.ui.Modifier)
                }
            }
        }
        compose.onNodeWithText("Late Night Focus").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(1, opened)
    }

    @Test fun libraryScreenSwitchesFacesAndShowsSmartPlaylists() {
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LibraryScreen(PaddingValues(), actions, nav)
                }
            }
        }
        compose.onNodeWithText("Liked Music").assertIsDisplayed()
        compose.onNodeWithText("Smart playlists").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("New smart playlist").assertExists()
    }

    @Test fun libraryScreenShowsSpotifyShowcaseCardOutsideTopSwitcher() {
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LibraryScreen(PaddingValues(), actions, nav)
                }
            }
        }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodes(hasText("Spotify") and isSelectable()).fetchSemanticsNodes().size)
        compose.onNodeWithText("Connect Spotify").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Connect or import").assertIsDisplayed()
    }
}
