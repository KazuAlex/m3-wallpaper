// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.gitlab.kazualex.m3wallpaper.R

enum class Tab(
    @StringRes val label: Int,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int
) {
    // This Material symbol looks the same when filled.
    Current(R.string.tab_current, R.string.app_name, R.drawable.ic_current, R.drawable.ic_current),
    Library(R.string.tab_library, R.string.tab_library, R.drawable.ic_library, R.drawable.ic_library_filled),
    Playlists(R.string.tab_playlists, R.string.tab_playlists, R.drawable.ic_playlists, R.drawable.ic_playlists_filled)
}
