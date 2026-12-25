// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import androidx.core.graphics.get
import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.MediaKind
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.toEven
import kotlin.math.min
import kotlinx.coroutines.flow.map

/** Those that this phone can both write and play without draining the battery. */
fun phoneCodecs(): Set<Codec> {
    val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .flatMap { info ->
            info.supportedTypes.map { PhoneCodec(it, info.isEncoder, info.isHardware, info.longestSide(it)) }
        }
    return supportedCodecs(codecs, canWriteAvif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
}

/** With the [longestSide] of the videos it can handle. */
internal data class PhoneCodec(
    val mimeType: String,
    val isEncoder: Boolean,
    val isHardware: Boolean,
    val longestSide: Int
)

/** Some phones have encoders for tiny videos only. They would ruin a wallpaper. */
private const val FULL_HD_SIDE = 1920

internal fun supportedCodecs(codecs: List<PhoneCodec>, canWriteAvif: Boolean): Set<Codec> {
    val decoders = codecs.filter { !it.isEncoder }
    // An emulator plays every video with its processor: there is no better choice.
    val hasHardware = decoders.any { it.mimeType == Codec.Avc.mimeType && it.isHardware }
    fun canWrite(codec: Codec, side: Int = 0) =
        codecs.any { it.isEncoder && it.mimeType == codec.mimeType && it.longestSide >= side }
    fun canPlay(codec: Codec) = decoders.any { it.mimeType == codec.mimeType && (it.isHardware || !hasHardware) }
    return buildSet {
        addAll(Codec.of(MediaKind.Video).filter { canWrite(it, FULL_HD_SIDE) && canPlay(it) })
        // AVIF is a frame of AV1. A picture is only read once, so any decoder will do.
        if (canWriteAvif && canWrite(Codec.Av1) && decoders.any { it.mimeType == Codec.Av1.mimeType }) add(Codec.Avif)
        // Every phone has these two.
        add(Codec.Avc)
        add(Codec.WebP)
    }
}

private val MediaCodecInfo.isHardware
    get() = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> isHardwareAccelerated
        else -> !name.startsWith("OMX.google.") && !name.startsWith("c2.android.")
    }

private fun MediaCodecInfo.longestSide(mimeType: String) =
    getCapabilitiesForType(mimeType).videoCapabilities?.supportedWidths?.upper ?: 0

/** Whether an encoder of the phone can write a video of this size, or nearly: some want multiples of 16. */
fun canWriteVideo(codec: Codec, size: Size) = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
    info.isEncoder && codec.mimeType in info.supportedTypes &&
        info.getCapabilitiesForType(codec.mimeType).videoCapabilities?.run {
            isSizeSupported(
                size.width / widthAlignment * widthAlignment,
                size.height / heightAlignment * heightAlignment
            )
        } == true
}

/** The codecs that can write this [size]. When none can, the size is reduced until one does. */
internal fun fitToCodecs(size: Size, codecs: List<Codec>, canWrite: (Codec, Size) -> Boolean): Pair<Size, List<Codec>> =
    generateSequence(size) { Size(it.width * 9 / 10, it.height * 9 / 10).toEven() }
        .takeWhile { min(it.width, it.height) >= SMALLEST_SIDE }
        .map { smaller -> smaller to codecs.filter { canWrite(it, smaller) } }
        .firstOrNull { it.second.isNotEmpty() }
        ?: (size to codecs)

private const val SMALLEST_SIDE = 96
