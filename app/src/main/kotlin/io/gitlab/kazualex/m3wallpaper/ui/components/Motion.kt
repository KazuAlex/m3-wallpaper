// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.flow.first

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

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val OPEN_MILLIS = 450
private const val CLOSE_MILLIS = 400

/** The part of the width by which a page moves away under the one that opens. */
private const val AWAY_PART = 0.22f
private const val AWAY_ALPHA = 0.35f

/** To a page that comes over this one from its end. */
fun slideOver(): ContentTransform {
    val enter = slideInHorizontally(tween(OPEN_MILLIS, easing = Emphasized)) { it }
    val exit = slideOutHorizontally(tween(OPEN_MILLIS, easing = Emphasized)) { -(it * AWAY_PART).toInt() } +
        fadeOut(tween(OPEN_MILLIS, easing = Emphasized), AWAY_ALPHA)
    return enter togetherWith exit
}

/** Back from a page opened with [slideOver]. */
fun slideAway(): ContentTransform {
    val enter = slideInHorizontally(tween(CLOSE_MILLIS, easing = Emphasized)) { -(it * AWAY_PART).toInt() } +
        fadeIn(tween(CLOSE_MILLIS, easing = Emphasized), AWAY_ALPHA)
    return enter togetherWith slideOutHorizontally(tween(CLOSE_MILLIS, easing = Emphasized)) { it }
}

/** Options that unfold under the switch that needs them. */
@Composable
fun Unfolding(isOpen: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(
        visible = isOpen,
        modifier = modifier,
        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
    ) {
        Column(content = content)
    }
}

/** An icon that turns into another one, like play and pause. */
@Composable
fun ChangingIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    AnimatedContent(
        targetState = icon,
        modifier = modifier,
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith
                (fadeOut() + scaleOut(targetScale = 0.6f))
        },
        label = "icon"
    ) { shown ->
        Icon(painterResource(shown), contentDescription, Modifier.fillMaxSize(), tint)
    }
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
