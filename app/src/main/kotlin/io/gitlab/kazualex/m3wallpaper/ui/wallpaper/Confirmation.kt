// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.wallpaper

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Wallpaper
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.system.readPresence
import io.gitlab.kazualex.m3wallpaper.system.visibleScreens
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.Sheet
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.icon
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Shows a wallpaper on some screens. Android asks the user to confirm for those where the app is not yet. */
class WallpaperSetter internal constructor(private val set: (Wallpaper, Set<Screen>?) -> Unit) {
    /** Without [screens], the user picks them in the page of Android. */
    fun set(wallpaper: Wallpaper, screens: Set<Screen>?) = set.invoke(wallpaper, screens)
}

/** What waits for the user in the page of Android, and what to put back if they refuse. */
@Serializable
private data class Pending(
    val wallpaper: Wallpaper,
    val screens: Set<Screen>?,
    val visible: Set<Screen>,
    val wallpapers: Map<Screen, Wallpaper>,
    val isSame: Boolean
)

/** Saved, because Android may stop the app behind its own page. */
private val PendingSaver = Saver<Pending?, String>(
    save = { pending -> pending?.let { Json.encodeToString(it) } },
    restore = { Json.decodeFromString<Pending>(it) }
)

/** With [onSet] called once the screens show their wallpaper. */
@Composable
fun rememberWallpaperSetter(
    state: AppState,
    onChange: (StateChange) -> Unit,
    onSet: (Set<Screen>) -> Unit
): WallpaperSetter {
    val system = LocalWallpaperSystem.current
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    val unsupported = stringResource(R.string.live_wallpapers_unsupported)
    val visible = visibleScreens()
    var waiting by rememberSaveable(stateSaver = PendingSaver) { mutableStateOf(null) }

    val confirmation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val before = waiting ?: return@rememberLauncherForActivityResult
        waiting = null
        scope.launch {
            val presence = system.readPresence()
            // Some phones do not say that the user confirmed.
            val isConfirmed = result.resultCode == Activity.RESULT_OK || !before.visible.containsAll(presence.screens)
            if (isConfirmed && presence.screens.isNotEmpty()) {
                val screens = before.screens?.takeIf(presence.screens::containsAll)
                    ?: presence.pickedAfter(before.visible)
                onChange { undo(before).apply(before.wallpaper, screens) }
                onSet(screens)
            } else {
                onChange { undo(before) }
            }
        }
    }
    return WallpaperSetter { wallpaper, screens ->
        if (screens != null && visible.containsAll(screens)) {
            onChange { apply(wallpaper, screens) }
            onSet(screens)
        } else {
            val before = Pending(wallpaper, screens, visible, state.wallpapers, state.isSame)
            waiting = before
            // The page of Android shows it, and nobody sees these screens until the user confirms.
            val hidden = (Screen.entries - visible).ifEmpty { Screen.entries }.toSet()
            onChange { apply(wallpaper, hidden) }
            try {
                confirmation.launch(system.confirmation(hidden.first()))
            } catch (_: ActivityNotFoundException) {
                waiting = null
                onChange { undo(before) }
                messages.show(unsupported)
            }
        }
    }
}

private fun AppState.undo(before: Pending) = copy(wallpapers = before.wallpapers, isSame = before.isSame)

private fun AppState.apply(wallpaper: Wallpaper, screens: Set<Screen>) = apply(wallpaper, screens.singleOrNull())

/**
 * Asks on which screens to show a wallpaper. Where the app is not [visible] yet, Android asks the same question in its
 * own page: the choice is then left to it, with null.
 */
@Composable
fun ApplySheet(
    visible: Set<Screen>,
    suggested: Screen?,
    onPick: (Set<Screen>?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val all = Screen.entries.toSet()
    val choices = visible.sorted().map(::setOf) + listOf(all.takeIf { visible == all })
    Sheet(stringResource(R.string.set_wallpaper), onDismiss, modifier) { close ->
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            choices.forEachIndexed { index, screens ->
                val screen = screens?.singleOrNull()
                val isSuggested = screen != null && screen == suggested
                Surface(
                    onClick = {
                        close()
                        onPick(screens)
                    },
                    shape = groupShape(index, choices.size),
                    color = MaterialTheme.colorScheme.run {
                        if (isSuggested) primaryContainer else surfaceContainerHigh
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(screen?.icon ?: R.drawable.ic_wallpaper), null)
                        Column {
                            val name = screen?.nameRes
                                ?: if (screens == null) R.string.other_screens else R.string.both_screens
                            Text(stringResource(name), style = MaterialTheme.typography.bodyLarge)
                            if (screens == null) {
                                Text(
                                    text = stringResource(R.string.other_screens_text),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@get:StringRes
internal val Set<Screen>.updatedRes
    get() = when {
        size > 1 -> R.string.both_screens_updated
        Screen.Home in this -> R.string.home_screen_updated
        else -> R.string.lock_screen_updated
    }
