package com.listen.lab.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.listen.lab.data.library.LibraryStore
import com.listen.lab.data.settings.AppSettings
import com.listen.lab.data.settings.ThemeMode
import com.listen.lab.data.settings.ThemeSettings
import com.listen.lab.playback.DolbyAtmos
import com.listen.lab.ui.theme.ListenLabTheme
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class DolbyAtmosSettingsTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        AppSettings.init(context)
        LibraryStore.init(context)
        AppSettings.updatePlayback { it.copy(dolbyAtmos = false) }
    }

    @After fun tearDown() {
        DolbyAtmos.overrideSupportedForTest = null
        AppSettings.updatePlayback { it.copy(dolbyAtmos = false) }
    }

    @Test fun unsupportedDeviceShowsDisabledMessageAndCannotTurnOn() {
        DolbyAtmos.overrideSupportedForTest = false
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(PaddingValues(), onBack = {}, onOpenEqualizer = {}, onOpenReplay = {}, startPage = "audio")
                }
            }
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Dolby Atmos"))
        compose.onNodeWithText("Dolby Atmos").assertIsDisplayed()
        compose.onNodeWithText("This device isn't capable of Dolby Atmos, so this option cannot be turned on").assertIsDisplayed()
        compose.onNodeWithText("Dolby Atmos").performClick()
        compose.waitForIdle()
        assertFalse(AppSettings.playback.value.dolbyAtmos)
    }

    @Test fun capableDeviceCanEnableAndDisableDolbyAtmos() {
        DolbyAtmos.overrideSupportedForTest = true
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SettingsScreen(PaddingValues(), onBack = {}, onOpenEqualizer = {}, onOpenReplay = {}, startPage = "audio")
                }
            }
        }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Dolby Atmos"))
        compose.onNodeWithText("Dolby Atmos").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertTrue(AppSettings.playback.value.dolbyAtmos)

        compose.onNodeWithText("Dolby Atmos").performClick()
        compose.waitForIdle()
        assertFalse(AppSettings.playback.value.dolbyAtmos)
    }
}
