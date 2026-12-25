// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper

import io.gitlab.kazualex.m3wallpaper.model.LANGUAGES
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What app stores like F-Droid read in the repository to present the app. */
class StoreTextsTest {
    private val folders = File("../fastlane/metadata/android").listFiles().orEmpty().sorted()

    @Test
    fun everyLanguage_hasItsTexts() {
        val languages = folders.map { if (it.name.startsWith("pt")) it.name else it.name.substringBefore('-') }
        assertEquals(LANGUAGES.keys, languages.toSet())
    }

    @Test
    fun texts_areNotTooLongForTheStores() = folders.forEach { folder ->
        mapOf("title" to 50, "short_description" to 80, "full_description" to 4000).forEach { (name, limit) ->
            val length = folder.resolve("$name.txt").readText().trim().length
            assertTrue("${folder.name}/$name has $length characters", length in 1..limit)
        }
    }
}
