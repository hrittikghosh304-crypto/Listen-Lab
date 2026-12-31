package com.listen.lab.playback

import android.media.AudioFormat
import java.util.UUID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class DolbyAtmosTest {
    @Test fun dolbyEffectMatchesKnownUuidOrName() {
        assertTrue(DolbyAtmos.isDolbyEffect(UUID.fromString("9d4921da-8225-4f29-aefa-39537a04bcaa"), "DAP", "OEM"))
        assertTrue(DolbyAtmos.isDolbyEffect(UUID.randomUUID(), "Dolby Atmos", "Samsung"))
        assertTrue(DolbyAtmos.isDolbyEffect(UUID.randomUUID(), "Spatializer", "Dolby Laboratories"))
        assertFalse(DolbyAtmos.isDolbyEffect(UUID.randomUUID(), "Equalizer", "AOSP"))
    }

    @Test fun platformDolbyDecoderIgnoresGenericSoftwareCodecs() {
        assertFalse(DolbyAtmos.isPlatformDolbyDecoder(isEncoder = true, codecName = "c2.dolby.ac4.decoder", supportedTypes = listOf("audio/ac4")))
        assertFalse(DolbyAtmos.isPlatformDolbyDecoder(isEncoder = false, codecName = "c2.android.aac.decoder", supportedTypes = listOf("audio/mp4a-latm")))
        assertFalse(DolbyAtmos.isPlatformDolbyDecoder(isEncoder = false, codecName = "OMX.google.aac.decoder", supportedTypes = listOf("audio/eac3-joc")))
        assertTrue(DolbyAtmos.isPlatformDolbyDecoder(isEncoder = false, codecName = "c2.dolby.ddp.decoder", supportedTypes = listOf("audio/eac3")))
        assertTrue(DolbyAtmos.isPlatformDolbyDecoder(isEncoder = false, codecName = "OMX.qti.audio.decoder.ac4", supportedTypes = listOf("audio/ac4")))
        assertTrue(DolbyAtmos.isPlatformDolbyDecoder(isEncoder = false, codecName = "c2.vendor.eac3joc.decoder", supportedTypes = listOf("audio/eac3-joc")))
    }

    @Test fun atmosEncodingsRecognizeEac3JocAndAc4() {
        assertTrue(DolbyAtmos.supportsAtmosEncodings(intArrayOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_E_AC3_JOC)))
        assertTrue(DolbyAtmos.supportsAtmosEncodings(intArrayOf(AudioFormat.ENCODING_AC4)))
        assertFalse(DolbyAtmos.supportsAtmosEncodings(intArrayOf(AudioFormat.ENCODING_PCM_16BIT, AudioFormat.ENCODING_MP3)))
    }
}
