// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

// The transitions of the app, from the design. Android's setting that removes animations removes them too.

private const val LEAVE_MILLIS = 90
private const val ENTER_MILLIS = 380
private const val ENTER_DELAY_MILLIS = 50
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** The part of the width by which a new tab moves. */
private const val SLIDE_PART = 10

private fun <T> entering() = tween<T>(ENTER_MILLIS, ENTER_DELAY_MILLIS, EmphasizedDecelerate)

/** To another tab: the first one fades out, and the second one comes a little from its side. */
fun slideToTab(isForward: Boolean): ContentTransform {
    val side = if (isForward) 1 else -1
    val enter = fadeIn(entering()) + slideInHorizontally(entering()) { side * it / SLIDE_PART }
    return enter togetherWith fadeOut(tween(LEAVE_MILLIS))
}

/** Goes from a page to another. The one that leaves ignores touches, so that a double tap does not act twice. */
@Composable
fun <T> AnimatedPages(
    page: T,
    transform: (from: T, to: T) -> ContentTransform,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable (T) -> Unit
) {
    AnimatedContent(
        targetState = page,
        modifier = modifier,
        transitionSpec = { transform(initialState, targetState) },
        contentAlignment = contentAlignment,
        label = "page"
    ) { shown ->
        val isLeaving = transition.targetState == EnterExitState.PostExit
        Box(if (isLeaving) Modifier.ignoreTouches() else Modifier, propagateMinConstraints = true) { content(shown) }
    }
}

private fun Modifier.ignoreTouches() = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}
