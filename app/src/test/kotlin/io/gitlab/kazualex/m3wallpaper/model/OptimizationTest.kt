// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OptimizationTest {
    private val screen = Size(1080, 2400)

    @Test
    fun pictures_fillTheScreenWithoutMore() {
        assertEquals("cut on the sides", Size(3600, 2400), Size(6000, 4000).toFill(screen))
        assertEquals(
            "cut above and below",
            Size(1080, 4096),
            Size(1000, 4096).toFill(Size(1080, 2400)).copy(width = 1080)
        )
        assertEquals("never larger", Size(800, 600), Size(800, 600).toFill(screen))
        assertEquals("as large as a phone can show", Size(4096, 1024), Size(16_000, 4000).toFill(screen))
        assertEquals(Size(1080, 2400), screen.toFill(screen))
    }

    @Test
    fun videos_haveEvenSides() = assertEquals(Size(1080, 1918), Size(1081, 1919).toEven())

    @Test
    fun bitrate_followsTheCodecAndTheQuality() {
        fun bitrate(codec: Codec, quality: Quality, original: Int? = null) =
            videoBitrate(screen, 30f, codec, quality, original)

        val balanced = bitrate(Codec.Avc, Quality.Balanced)
        assertEquals(7_776_000, balanced)
        assertTrue(bitrate(Codec.Avc, Quality.Small) < balanced)
        assertTrue(bitrate(Codec.Avc, Quality.Best) > balanced)
        assertTrue(bitrate(Codec.Hevc, Quality.Balanced) < balanced)
        assertTrue(bitrate(Codec.Av1, Quality.Balanced) < bitrate(Codec.Hevc, Quality.Balanced))
        assertEquals("no more than the original", 2_000_000, bitrate(Codec.Avc, Quality.Best, original = 2_000_000))
    }

    @Test
    fun codecs_areComparedOnTheStartOfLongVideosOnly() {
        assertNull(comparedPart(29_999))
        assertEquals(20_000L, comparedPart(30_000))
    }

    @Test
    fun media_isOutdatedWhenTheSettingsWouldChangeIt() {
        val video = testMedia("a", MediaKind.Video, codec = Codec.Hevc)
        assertFalse(video.isOutdated(Optimization()))
        assertTrue(video.isOutdated(Optimization(quality = Quality.Best)))
        assertTrue(video.isOutdated(Optimization(videoCodec = Codec.Av1)))
        assertFalse("already in this codec", video.isOutdated(Optimization(videoCodec = Codec.Hevc)))
        assertFalse("not about videos", video.isOutdated(Optimization(imageCodec = Codec.Avif)))

        val forced = video.copy(recipe = Recipe(Quality.Balanced, Codec.Hevc))
        assertTrue("another codec may be better", forced.isOutdated(Optimization()))
    }
}
