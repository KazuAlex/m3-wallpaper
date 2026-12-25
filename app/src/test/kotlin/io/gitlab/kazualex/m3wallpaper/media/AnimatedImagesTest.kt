// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import java.io.File
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AnimatedImagesTest {
    private fun file(name: String) = File("src/test/resources/$name").readBytes()

    @Test
    fun gif_givesTheTimeOfItsFrames() {
        assertEquals(listOf(200, 200, 200, 200), gifDurations(file("animated.gif")))
        val gif = file("animated.gif")
        val sizes = (0..gif.size).map { gifDurations(gif.copyOf(it)).size }
        assertEquals("the frames before the cut", listOf(0, 1, 2, 3, 4), sizes.distinct())
    }

    @Test
    fun webp_givesItsFrames() {
        val webp = readAnimatedWebp(file("animated.webp"))!!
        assertEquals(64 to 96, webp.width to webp.height)
        assertEquals(listOf(200, 200, 200, 200), webp.frames.map { it.durationMillis })
        webp.frames.forEach { assertNull("each one is a still picture", readAnimatedWebp(it.image)) }
    }

    @Test
    fun otherFiles_haveNoFrames() {
        assertEquals(emptyList<Int>(), gifDurations("not a picture at all".toByteArray()))
        assertNull(readAnimatedWebp("RIFF0000WEBPVP8 0000000000000000000000000".toByteArray()))
        assertNull(readAnimatedWebp(ByteArray(0)))
    }

    @Test
    fun formats_areKnownByTheirContent() {
        fun format(vararg start: Int) = formatOf(start.map(Int::toByte).toByteArray())
        fun box(brand: String) = formatOf("0000ftyp$brand".toByteArray())

        assertEquals(Format.Jpeg, format(0xFF, 0xD8, 0xFF, 0xE0))
        assertEquals(Format.Png, format(0x89, 0x50, 0x4E, 0x47))
        assertEquals(Format.Mkv, format(0x1A, 0x45, 0xDF, 0xA3))
        assertEquals(Format.Gif, formatOf(file("animated.gif").copyOf(64)))
        assertEquals(Format.WebP, formatOf(file("animated.webp").copyOf(64)))
        assertEquals(Format.Avif, box("avif"))
        assertEquals(Format.Heic, box("heic"))
        assertEquals(Format.Mov, box("qt  "))
        assertEquals(Format.Mp4, box("isom"))
        assertNull(formatOf("Hello".toByteArray()))
    }
}
