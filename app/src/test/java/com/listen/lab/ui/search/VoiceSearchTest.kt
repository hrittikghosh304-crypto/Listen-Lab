package com.listen.lab.ui.search

import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class VoiceSearchTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun intentCarriesCallingPackagePartialResultsAndPrompt() {
        val intent = buildVoiceRecognitionIntent(
            action = RecognizerIntent.ACTION_RECOGNIZE_SPEECH,
            packageName = "com.listen.lab",
            prompt = "Say a song",
        )
        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
        assertEquals(RecognizerIntent.LANGUAGE_MODEL_FREE_FORM, intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL))
        assertTrue(intent.getBooleanExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
        assertEquals(3, intent.getIntExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 0))
        assertEquals("com.listen.lab", intent.getStringExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE))
        assertEquals("Say a song", intent.getStringExtra(RecognizerIntent.EXTRA_PROMPT))
    }

    @Test fun extractBestSpeechResultSkipsBlankAndTrims() {
        assertNull(extractBestSpeechResult(null))
        val emptyBundle = Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("   ", ""))
        }
        assertNull(extractBestSpeechResult(emptyBundle))

        val validBundle = Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(" ", "  Blinding Lights  ", "Blinding"))
        }
        assertEquals("Blinding Lights", extractBestSpeechResult(validBundle))
    }

    @Test fun rmsLevelNormalizesAndClamps() {
        assertEquals(0f, normalizeRmsLevel(-5f), 0.001f)
        assertEquals(0f, normalizeRmsLevel(-2f), 0.001f)
        assertEquals(0.5f, normalizeRmsLevel(4f), 0.001f)
        assertEquals(1f, normalizeRmsLevel(10f), 0.001f)
        assertEquals(1f, normalizeRmsLevel(20f), 0.001f)
    }

    @Test fun fallbackPolicyDistinguishesServiceRejectionFromUserSilence() {
        assertFalse(shouldFallbackToSystemSheet(SpeechRecognizer.ERROR_NETWORK, hadSpeech = false, wasReady = false))
        assertFalse(shouldFallbackToSystemSheet(SpeechRecognizer.ERROR_NETWORK_TIMEOUT, hadSpeech = false, wasReady = false))
        assertTrue(shouldFallbackToSystemSheet(SpeechRecognizer.ERROR_NO_MATCH, hadSpeech = false, wasReady = false))
        assertFalse(shouldFallbackToSystemSheet(SpeechRecognizer.ERROR_NO_MATCH, hadSpeech = false, wasReady = true))
        assertFalse(shouldFallbackToSystemSheet(SpeechRecognizer.ERROR_SPEECH_TIMEOUT, hadSpeech = false, wasReady = true))
        assertTrue(shouldFallbackToSystemSheet(SpeechRecognizer.ERROR_CLIENT, hadSpeech = false, wasReady = true))
        assertFalse(shouldFallbackToSystemSheet(SpeechRecognizer.ERROR_CLIENT, hadSpeech = true, wasReady = true))
    }

    @Test fun trailingIconsShowMicWhenIdleAndStopWhenListening() {
        var voiceClicks = 0
        var recognizeClicks = 0
        compose.setContent {
            MaterialTheme {
                SearchTrailingIcons(
                    query = "",
                    listening = false,
                    level = 0f,
                    onClear = {},
                    onVoiceToggle = { voiceClicks++ },
                    onRecognize = { recognizeClicks++ },
                )
            }
        }
        compose.onNodeWithContentDescription("Search by voice").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Name a song playing nearby").assertIsDisplayed().performClick()
        assertEquals(1, voiceClicks)
        assertEquals(1, recognizeClicks)
    }

    @Test fun trailingIconsShowClearWhenQueryPresentAndStopWhenListening() {
        var clears = 0
        var stops = 0
        val listening = mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                SearchTrailingIcons(
                    query = "coldplay",
                    listening = listening.value,
                    level = 0.6f,
                    onClear = { clears++ },
                    onVoiceToggle = { stops++ },
                    onRecognize = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Clear").assertIsDisplayed().performClick()
        assertEquals(1, clears)

        compose.runOnIdle { listening.value = true }
        compose.onNodeWithContentDescription("Stop voice search").assertIsDisplayed().performClick()
        assertEquals(1, stops)
    }
}
