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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.data.StateChange
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Wallpaper
import io.gitlab.kazualex.m3wallpaper.system.LocalWallpaperSystem
import io.gitlab.kazualex.m3wallpaper.system.readPresence
import io.gitlab.kazualex.m3wallpaper.ui.components.LocalMessages
import io.gitlab.kazualex.m3wallpaper.ui.components.Sheet
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.icon
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Changes what screens show. The first time, Android asks the user to confirm: the change is undone if they do not. */
class WallpaperSetter internal constructor(private val set: (Set<Screen>, StateChange) -> Unit) {
    fun set(screens: Set<Screen>, change: StateChange) = set.invoke(screens, change)
}

/** What waits for the user in the page of Android, and what to put back if they refuse. */
@Serializable
private data class Pending(val screens: Set<Screen>, val wallpapers: Map<Screen, Wallpaper>, val isSame: Boolean)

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
    val presence by system.presence.collectAsStateWithLifecycle()
    var waiting by rememberSaveable(stateSaver = PendingSaver) { mutableStateOf(null) }

    fun undo(before: Pending) = onChange { copy(wallpapers = before.wallpapers, isSame = before.isSame) }

    val confirmation = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val before = waiting ?: return@rememberLauncherForActivityResult
        waiting = null
        scope.launch {
            val old = presence?.screens.orEmpty()
            val shown = system.readPresence().screens
            // Some phones do not say that the user confirmed.
            val isConfirmed = result.resultCode == Activity.RESULT_OK || !old.containsAll(shown)
            // The page of Android lets the user choose other screens than the app did.
            if (isConfirmed &&
                shown.isNotEmpty()
            ) {
                onSet((before.screens intersect shown).ifEmpty { shown })
            } else {
                undo(before)
            }
        }
    }
    return WallpaperSetter { screens, change ->
        onChange(change)
        if (presence?.screens.orEmpty().containsAll(screens)) {
            onSet(screens)
        } else {
            val before = Pending(screens, state.wallpapers, state.isSame)
            waiting = before
            try {
                confirmation.launch(system.confirmation(screens.first()))
            } catch (_: ActivityNotFoundException) {
                waiting = null
                undo(before)
                messages.show(unsupported)
            }
        }
    }
}

/** Asks on which screens to show a wallpaper. */
@Composable
fun ApplySheet(suggested: Screen?, onPick: (Screen?) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val text = stringResource(R.string.confirm_note)
    Sheet(stringResource(R.string.set_wallpaper), onDismiss, modifier, text) { close ->
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val choices = Screen.entries + null
            choices.forEachIndexed { index, screen ->
                val isSuggested = screen != null && screen == suggested
                Surface(
                    onClick = {
                        close()
                        onPick(screen)
                    },
                    shape = groupShape(index, choices.size),
                    color = MaterialTheme.colorScheme.run {
                        if (isSuggested) primaryContainer else surfaceContainerHigh
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(painterResource(screen?.icon ?: R.drawable.ic_wallpaper), null)
                        Text(
                            text = stringResource(screen?.nameRes ?: R.string.both_screens),
                            style = MaterialTheme.typography.bodyLarge
                        )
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
