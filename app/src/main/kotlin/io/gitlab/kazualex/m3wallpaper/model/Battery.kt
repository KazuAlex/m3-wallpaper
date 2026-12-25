// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import kotlinx.serialization.Serializable

/** The state of the phone's battery, with its [level] in percents. */
data class Battery(val level: Int = 100, val isSaving: Boolean = false)

/** When the videos stop on a still picture to save the battery. */
@Serializable
data class BatteryRules(
    val pausesWhenLow: Boolean = true,
    /** In percents. */
    val limit: Int = 20,
    val pausesInSaver: Boolean = true
) {
    fun isTooLow(battery: Battery) = pausesWhenLow && battery.level < limit

    fun pauses(battery: Battery) = isTooLow(battery) || (pausesInSaver && battery.isSaving)

    companion object {
        val LIMITS = 5..80
        const val STEP = 5
    }
}
