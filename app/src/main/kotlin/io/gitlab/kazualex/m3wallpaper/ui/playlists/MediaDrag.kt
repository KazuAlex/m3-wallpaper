// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.playlists

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.graphics.get
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.apply
import io.gitlab.kazualex.m3wallpaper.model.start
import kotlinx.coroutines.flow.first

/**
 * The order of the files of a [list] while one of them is being dragged. The other items of the list stay in place.
 * The order is only saved when the finger lifts.
 */
class MediaDrag(ids: List<String>, private val list: LazyListState, private val onReorder: (List<String>) -> Unit) {
    var order by mutableStateOf(ids)
        private set
    var dragged by mutableStateOf<String?>(null)
        private set

    /** Where the finger holds the top of the dragged file, in the list. */
    private var top by mutableFloatStateOf(0f)

    private val item get() = list.layoutInfo.visibleItemsInfo.find { it.key == dragged }

    /** How far the dragged file is from its place. */
    val shift get() = item?.let { top - it.offset } ?: 0f

    /** How far the dragged file goes above or below what is visible of the list. */
    private val overflow: Float
        get() {
            val height = item?.size ?: return 0f
            val above = top - list.layoutInfo.viewportStartOffset
            val below = top + height - list.layoutInfo.viewportEndOffset
            return if (above < 0) above else below.coerceAtLeast(0f)
        }
    val isAtAnEdge by derivedStateOf { overflow != 0f }

    fun start(id: String) {
        dragged = id
        top = item?.offset?.toFloat() ?: 0f
    }

    fun moveFinger(distance: Float) {
        top += distance
        followFinger()
    }

    fun end() {
        dragged = null
        onReorder(order)
    }

    suspend fun scrollAtTheEdge() {
        // The further out, the faster.
        list.scrollBy(overflow / 8)
        followFinger()
    }

    /** Without a finger. Returns false at the start and at the end. */
    fun moveBy(id: String, by: Int): Boolean {
        val from = order.indexOf(id)
        if (from + by !in order.indices) return false
        move(from, from + by)
        onReorder(order)
        return true
    }

    private fun followFinger() {
        val item = item ?: return
        val from = order.indexOf(dragged)
        val files = list.layoutInfo.visibleItemsInfo.filter { it.key in order }
        // The list is not laid out yet since the last move.
        if (files.any { it.index - item.index != order.indexOf(it.key) - from }) return
        val middle = (top + item.size / 2f).coerceIn(
            files.first().offset.toFloat(),
            files.last().run { offset + size - 1f }
        )
        val target = files.find { middle >= it.offset && middle < it.offset + it.size } ?: return
        if (target.index != item.index) move(from, order.indexOf(target.key))
    }

    private fun move(from: Int, to: Int) {
        // Otherwise the list scrolls to follow the file that was at the top.
        val first = list.layoutInfo.visibleItemsInfo.firstOrNull()?.key
        if (order.indexOf(first) in minOf(from, to)..maxOf(from, to)) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
}

@Composable
fun rememberMediaDrag(ids: List<String>, list: LazyListState, onReorder: (List<String>) -> Unit): MediaDrag {
    val currentOnReorder by rememberUpdatedState(onReorder)
    val drag = remember(ids, list) { MediaDrag(ids, list, onReorder = { currentOnReorder(it) }) }
    LaunchedEffect(drag, drag.isAtAnEdge) {
        while (drag.isAtAnEdge) {
            withFrameNanos {}
            drag.scrollAtTheEdge()
        }
    }
    return drag
}

/** Keeps the dragged file under the finger, over the others. */
fun Modifier.draggedItem(drag: MediaDrag, id: String) =
    if (drag.dragged == id) zIndex(1f).graphicsLayer { translationY = drag.shift } else this

@Composable
fun DragHandle(drag: MediaDrag, id: String, description: String, modifier: Modifier = Modifier) {
    val currentDrag by rememberUpdatedState(drag)
    // For those who cannot drag, such as TalkBack users.
    val moves = listOf(
        CustomAccessibilityAction(stringResource(R.string.move_up)) { drag.moveBy(id, -1) },
        CustomAccessibilityAction(stringResource(R.string.move_down)) { drag.moveBy(id, 1) }
    )
    Box(
        modifier = modifier
            .pointerInput(id) {
                detectVerticalDragGestures(
                    onDragStart = { currentDrag.start(id) },
                    onDragEnd = { currentDrag.end() },
                    onDragCancel = { currentDrag.end() }
                ) { change, distance ->
                    change.consume()
                    currentDrag.moveFinger(distance)
                }
            }
            .size(48.dp)
            .semantics {
                contentDescription = description
                customActions = moves
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(R.drawable.ic_drag), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
