// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.render

import io.gitlab.kazualex.m3wallpaper.media.blur
import io.gitlab.kazualex.m3wallpaper.model.Adjustment
import io.gitlab.kazualex.m3wallpaper.model.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneTest {
    private val screen = Size(1080, 2400)

    @Test
    fun picture_isCutToFillTheScreen() {
        assertEquals(1f to 1f, screen.visiblePart(screen))
        assertEquals("on the sides", 0.3f to 1f, Size(3600, 2400).visiblePart(screen))
        assertEquals("above and below", 1f to 0.5f, Size(1080, 4800).visiblePart(screen))
        assertEquals("enlarged", 0.45f to 1f, Size(100, 100).visiblePart(screen))
    }

    @Test
    fun blur_readsEnoughNeighbors() {
        assertNull(blurPlan(screen, 0))
        Adjustment.BLUR.step(Adjustment.STEP).drop(1).forEach { blur ->
            listOf(screen, Size(2400, 1080), Size(300, 600)).forEach { target ->
                val plan = blurPlan(target, blur)!!
                assertTrue("$blur on $target: ${plan.sigma}", plan.sigma > 0 && plan.sigma * 2.5f <= BLUR_RADIUS)
                assertTrue(plan.size.width > 0 && plan.size.height > 0)
            }
        }
    }

    @Test
    fun blur_isTheSameOnAnySurface() {
        fun part(target: Size) = blurPlan(target, 60)!!.run { sigma / size.width }
        assertEquals(part(screen), part(Size(540, 1200)), 0.001f)
    }
}
