// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import io.gitlab.kazualex.m3wallpaper.model.Codec
import io.gitlab.kazualex.m3wallpaper.model.Size
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneCodecsTest {
    private fun phone(vararg codecs: Codec, isHardware: Boolean = true, side: Int = 4096) = codecs.flatMap {
        listOf(PhoneCodec(it.mimeType, true, isHardware, side), PhoneCodec(it.mimeType, false, isHardware, side))
    }

    @Test
    fun videoCodec_needsAHardwareDecoder() {
        val phone = phone(Codec.Hevc, Codec.Avc) + phone(Codec.Av1, isHardware = false)
        assertEquals(setOf(Codec.Hevc, Codec.Avc, Codec.WebP), supportedCodecs(phone, canWriteAvif = false))
        assertTrue("one picture is not much work", Codec.Avif in supportedCodecs(phone, canWriteAvif = true))
    }

    @Test
    fun videoCodec_needsAnEncoder() {
        val phone =
            phone(Codec.Avc) + PhoneCodec(Codec.Av1.mimeType, isEncoder = false, isHardware = true, longestSide = 4096)
        assertEquals(setOf(Codec.Avc, Codec.WebP), supportedCodecs(phone, canWriteAvif = true))
    }

    @Test
    fun withoutAnyHardware_softwareWillDo() {
        val emulator = phone(Codec.Av1, Codec.Avc, isHardware = false)
        assertEquals(setOf(Codec.Av1, Codec.Avc, Codec.WebP), supportedCodecs(emulator, canWriteAvif = false))
    }

    @Test
    fun everyPhone_hasOneCodecOfEachKind() =
        assertEquals(setOf(Codec.Avc, Codec.WebP), supportedCodecs(emptyList(), canWriteAvif = true))

    @Test
    fun encoderForTinyVideosOnly_isNotUsed() {
        val phone = phone(Codec.Hevc, side = 512) + phone(Codec.Avc)
        assertEquals(setOf(Codec.Avc, Codec.WebP), supportedCodecs(phone, canWriteAvif = false))
    }

    @Test
    fun codecs_areComparedAtTheSameSize() {
        val codecs = listOf(Codec.Hevc, Codec.Avc)
        fun fit(size: Size, hevc: Int, avc: Int) = fitToCodecs(size, codecs) { codec, it ->
            max(it.width, it.height) <= if (codec == Codec.Hevc) hevc else avc
        }

        val size = Size(3840, 2160)
        assertEquals(size to codecs, fit(size, hevc = 4096, avc = 4096))
        assertEquals("the one that can is alone", size to listOf(Codec.Hevc), fit(size, hevc = 4096, avc = 1920))
        val (smaller, able) = fit(size, hevc = 2048, avc = 1920)
        assertEquals(listOf(Codec.Hevc), able)
        assertTrue("$smaller", smaller.width in 1800..2048 && smaller.width % 2 == 0 && smaller.height % 2 == 0)
    }
}
