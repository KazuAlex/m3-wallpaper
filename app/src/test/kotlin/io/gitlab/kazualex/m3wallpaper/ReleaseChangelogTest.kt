// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper

import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What the release jobs do to the changelog. */
class ReleaseChangelogTest {
    @get:Rule
    val project = TemporaryFolder()

    private val script by lazy { project.newFolder("scripts").resolve("release-changelog.sh") }
    private val changelog by lazy { project.newFile("CHANGELOG.md") }
    private val released = "## 0.1.0 - 2026-12-25\n\n### Added\n\n- First\n"
    private val unreleased = "# Changelog\n\n## Unreleased\n\n### Fixed\n\n- Second\n\n$released"

    @Before
    fun prepare() {
        File("../scripts/release-changelog.sh").copyTo(script)
        changelog.writeText(unreleased)
    }

    private fun release(version: String) {
        val process = ProcessBuilder("bash", script.path, version).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        assertEquals(output, 0, process.waitFor())
    }

    @Test
    fun release_takesTheUnreleasedChanges() {
        release("0.2.0")
        val today = LocalDate.now(ZoneOffset.UTC)
        val expected = "# Changelog\n\n## Unreleased\n\n## 0.2.0 - $today\n\n### Fixed\n\n- Second\n\n$released"
        assertEquals(expected, changelog.readText())

        // Started again after a failure, then a release without any change to tell.
        release("0.2.0")
        release("0.2.1")
        assertEquals(expected, changelog.readText())
    }

    @Test
    fun versionAlreadyReleased_isNotReleasedTwice() {
        release("0.1.0")
        assertEquals(unreleased, changelog.readText())
    }
}
