// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.model

import androidx.compose.foundation.lazy.items
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.get
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

enum class Step {
    Waiting,
    Working,
    Done,

    /** The library already has this file. */
    Duplicate,

    /** The original is gone, so the optimized file stays as it is. */
    Lost,

    /** Not a picture or a video that the phone can read. */
    Unreadable;

    val isOver get() = this != Waiting && this != Working
}

@Serializable
data class FileInfo(val format: String, val bytes: Long)

@Serializable
data class JobItem(
    val name: String,
    val uri: String,
    /** The file of the library to replace, or the new one once it is there. */
    val mediaId: String? = null,
    val step: Step = Step.Waiting,
    /** Those being compared, or the only one asked for. */
    val codecs: List<Codec> = emptyList(),
    val before: FileInfo? = null,
    val after: FileInfo? = null
)

/** Files being imported, or optimized again. Saved, to go on where it was if Android stops the app. */
@Serializable
data class OptimizationJob(
    val items: List<JobItem>,
    /** The name of the imported folder. */
    val folder: String? = null,
    val isRedo: Boolean = false
) {
    val next get() = items.indexOfFirst { !it.step.isOver }.takeIf { it >= 0 }
    val isOver get() = next == null

    /** Those that give a new file, as far as is known. */
    val expected get() = items.count { !it.step.isOver || it.step == Step.Done }
    val done get() = items.filter { it.step == Step.Done }
    val skipped get() = items.count { it.step == Step.Duplicate || it.step == Step.Lost }
    val unreadable get() = items.count { it.step == Step.Unreadable }

    /** Negative when the new files are larger. */
    val savedBytes get() = done.sumOf { (it.before?.bytes ?: 0) - (it.after?.bytes ?: 0) }
}

/** Starts it, unless another one is still going on. */
fun AppState.start(job: OptimizationJob) = if (this.job?.isOver == false) this else copy(job = job)

fun AppState.changeItem(index: Int, change: JobItem.() -> JobItem): AppState {
    val job = job ?: return this
    return copy(job = job.copy(items = job.items.mapIndexed { i, item -> if (i == index) item.change() else item }))
}

/** Adds the result of an import, or puts it in the place of the file it replaces. */
fun AppState.finishItem(index: Int, media: Media, before: FileInfo): AppState {
    val isKnown = library.any { it.id == media.id }
    val library = if (isKnown) library.map { if (it.id == media.id) media else it } else library + media
    return copy(library = library).changeItem(index) {
        copy(
            mediaId = media.id,
            step = Step.Done,
            before = before,
            after = FileInfo(media.format, media.bytes)
        )
    }
}

/** Keeps the file of an original that is gone, and does not offer to optimize it again with these settings. */
fun AppState.loseItem(index: Int): AppState {
    val id = job?.items?.getOrNull(index)?.mediaId
    val library = library.map { if (it.id == id) it.copy(recipe = optimization.recipeFor(it.kind)) else it }
    return copy(library = library).changeItem(index) { copy(step = Step.Lost) }
}

fun AppState.closeFinishedJob() = if (job?.isOver == true) copy(job = null) else this

/** Those that the current settings would optimize in another way. */
val AppState.outdated get() = library.filter { it.isOutdated(optimization) }

fun redoJob(library: List<Media>) = OptimizationJob(
    items = library.map {
        JobItem(it.name, it.original.uri, mediaId = it.id, before = FileInfo(it.format, it.bytes))
    },
    isRedo = true
)
