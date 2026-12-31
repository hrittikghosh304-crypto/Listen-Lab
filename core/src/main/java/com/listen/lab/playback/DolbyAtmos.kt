package com.listen.lab.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.audiofx.AudioEffect
import android.os.Build
import androidx.annotation.VisibleForTesting
import java.util.UUID

/**
 * Checks whether the current device can process or decode Dolby Atmos
 * and exposes pure predicates for unit testing.
 */
object DolbyAtmos {
    data class Capability(
        val supported: Boolean,
        val hasSystemEffect: Boolean = false,
        val hasPlatformDecoder: Boolean = false,
        val hasAtmosOutput: Boolean = false,
    )

    @Volatile
    @VisibleForTesting
    var overrideSupportedForTest: Boolean? = null

    private val DOLBY_EFFECT_TYPES = setOf(
        // Standard Dolby Atmos / DAP audio effect UUIDs across Android OEMs.
        UUID.fromString("9d4921da-8225-4f29-aefa-39537a04bcaa"),
        UUID.fromString("46d279d9-9be7-453d-9d7c-ef937f675587"),
        UUID.fromString("3783c334-d3a0-4d13-874f-0032e5fb80e2"),
        UUID.fromString("ec7178ec-e5e1-4432-a3f4-4657e6795210"),
    )

    private val ATMOS_MIMES = setOf("audio/eac3-joc", "audio/ac4")

    fun detect(context: Context): Capability {
        overrideSupportedForTest?.let { forced ->
            return Capability(
                supported = forced,
                hasSystemEffect = forced,
                hasPlatformDecoder = forced,
            )
        }

        val effects = runCatching { AudioEffect.queryEffects() }.getOrNull().orEmpty()
        val hasEffect = effects.any(::isDolbyEffect)

        val codecs = runCatching { MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos }.getOrNull().orEmpty()
        val hasDecoder = codecs.any(::isPlatformDolbyDecoder)

        val am = context.getSystemService(AudioManager::class.java)
        val hasOutput = runCatching {
            am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.any(::supportsAtmosOutput) == true
        }.getOrDefault(false)

        return Capability(
            supported = hasEffect || hasDecoder || hasOutput,
            hasSystemEffect = hasEffect,
            hasPlatformDecoder = hasDecoder,
            hasAtmosOutput = hasOutput,
        )
    }

    internal fun isDolbyEffect(descriptor: AudioEffect.Descriptor): Boolean =
        isDolbyEffect(descriptor.type, descriptor.name, descriptor.implementor)

    internal fun isDolbyEffect(type: UUID?, name: String?, implementor: String?): Boolean {
        if (type != null && type in DOLBY_EFFECT_TYPES) return true
        val text = "${name.orEmpty()} ${implementor.orEmpty()}".lowercase()
        return "dolby" in text || "atmos" in text
    }

    internal fun isPlatformDolbyDecoder(info: MediaCodecInfo): Boolean =
        isPlatformDolbyDecoder(info.isEncoder, info.name, info.supportedTypes.toList())

    internal fun isPlatformDolbyDecoder(
        isEncoder: Boolean,
        codecName: String,
        supportedTypes: List<String>,
    ): Boolean {
        if (isEncoder) return false
        val name = codecName.lowercase()
        if (name.startsWith("c2.android.") || name.startsWith("omx.google.")) return false
        if ("dolby" in name) return true
        return supportedTypes.any { it.lowercase() in ATMOS_MIMES }
    }

    internal fun supportsAtmosOutput(device: AudioDeviceInfo): Boolean =
        supportsAtmosEncodings(device.encodings)

    internal fun supportsAtmosEncodings(encodings: IntArray, sdkInt: Int = Build.VERSION.SDK_INT): Boolean {
        if (sdkInt < Build.VERSION_CODES.P) return false
        return encodings.any {
            it == AudioFormat.ENCODING_E_AC3_JOC || it == AudioFormat.ENCODING_AC4
        }
    }
}
