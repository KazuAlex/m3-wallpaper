// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.gitlab.kazualex.m3wallpaper.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The short messages at the bottom of the screen. They stay while the user goes from a page to another. */
class Messages(private val scope: CoroutineScope, private val undo: String) {
    val host = SnackbarHostState()

    /** With [onUndo], the message has a button that calls it. [onGone] is called when it is too late to undo. */
    fun show(text: String, onGone: () -> Unit = {}, onUndo: (() -> Unit)? = null) {
        scope.launch {
            // The last action is the one that matters.
            host.currentSnackbarData?.dismiss()
            val result = host.showSnackbar(
                message = text,
                actionLabel = undo.takeIf { onUndo != null },
                duration = if (onUndo == null) SnackbarDuration.Short else SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) onUndo?.invoke() else onGone()
        }
    }
}

val LocalMessages = staticCompositionLocalOf<Messages> { error("No messages") }

@Composable
fun rememberMessages(): Messages {
    val scope = rememberCoroutineScope()
    val undo = stringResource(R.string.undo)
    return remember(scope, undo) { Messages(scope, undo) }
}

@Composable
fun MessageHost(modifier: Modifier = Modifier) = SnackbarHost(LocalMessages.current.host, modifier)
