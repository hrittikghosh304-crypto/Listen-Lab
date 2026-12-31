package com.listen.lab.ui.search

import android.app.Application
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
import androidx.test.core.app.ApplicationProvider
import com.listen.lab.data.settings.AppSettings
import com.listen.lab.data.settings.ThemeMode
import com.listen.lab.data.settings.ThemeSettings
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
class SearchDesignTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        AppSettings.init(context)
        AppSettings.updateUi { it.copy(reduceAnimation = true) }
    }

    @Test fun glassPillTogglesSelection() {
        var selected by mutableStateOf(false)
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SearchGlassPill("Songs", selected = selected, onClick = { selected = !selected })
                }
            }
        }
        compose.onNodeWithText("Songs").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertTrue(selected)
        compose.onNodeWithText("Songs").assertIsSelected()
    }

    @Test fun trailingIconsSwitchBetweenVoiceClearAndListening() {
        var query by mutableStateOf("")
        var listening by mutableStateOf(false)
        var cleared = 0
        compose.setContent {
            ListenLabTheme(ThemeSettings().copy(mode = ThemeMode.DARK, dynamicColor = false)) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SearchTrailingIcons(
                        query = query,
                        listening = listening,
                        level = 0.5f,
                        onClear = { cleared++ },
                        onVoiceToggle = { listening = !listening },
                        onRecognize = {},
                    )
                }
            }
        }
        compose.onNodeWithContentDescription("Search by voice").assertIsDisplayed()
        compose.onNodeWithContentDescription("Name a song playing nearby").assertIsDisplayed()

        compose.runOnIdle { query = "arijit" }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Clear").assertIsDisplayed().performClick()
        assertEquals(1, cleared)

        compose.runOnIdle { query = ""; listening = true }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Stop voice search").assertIsDisplayed()
    }
}
