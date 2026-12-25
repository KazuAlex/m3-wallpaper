// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.media

import androidx.core.net.toUri
import io.gitlab.kazualex.m3wallpaper.data.WallpaperRepository
import io.gitlab.kazualex.m3wallpaper.model.AppState
import io.gitlab.kazualex.m3wallpaper.model.FileInfo
import io.gitlab.kazualex.m3wallpaper.model.JobItem
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.Step
import io.gitlab.kazualex.m3wallpaper.model.changeItem
import io.gitlab.kazualex.m3wallpaper.model.finishItem
import io.gitlab.kazualex.m3wallpaper.model.loseItem
import io.gitlab.kazualex.m3wallpaper.model.next
import java.util.UUID
import kotlinx.coroutines.flow.first

/** Goes through the files of the current job, one at a time. */
class Optimizer(private val repository: WallpaperRepository, private val converter: MediaConverter) {
    suspend fun run() {
        while (true) {
            val state = repository.states.first()
            val job = state.job ?: return
            val index = job.next ?: return
            val item = job.items[index]
            repository.update { changeItem(index) { copy(step = Step.Working) } }
            if (job.isRedo) redo(state, index, item) else import(state, index, item)
        }
    }

    private suspend fun import(state: AppState, index: Int, item: JobItem) {
        val source = converter.read(item.uri.toUri())
        val known = state.library.find { it.original.hash == source?.hash }
        when {
            source == null -> repository.update { changeItem(index) { copy(step = Step.Unreadable) } }

            known != null -> repository.update {
                changeItem(index) { copy(step = Step.Duplicate, mediaId = known.id) }
            }

            else -> convert(state, index, source, id = UUID.randomUUID().toString(), name = source.name)
        }
    }

    private suspend fun redo(state: AppState, index: Int, item: JobItem) {
        // Deleted from the library in the meantime.
        val media = item.mediaId?.let(state::media)
        val source = media?.let { converter.read(it.original.uri.toUri()) }
        // Another file may have taken its place.
        if (source == null || source.hash != media.original.hash) {
            repository.update { loseItem(index) }
        } else {
            convert(state, index, source, id = media.id, name = media.name, replaced = media)
        }
    }

    private suspend fun convert(
        state: AppState,
        index: Int,
        source: Source,
        id: String,
        name: String,
        replaced: Media? = null
    ) {
        val recipe = state.optimization.recipeFor(source.kind)
        val converted = converter.convert(source, recipe) { codecs ->
            repository.update { changeItem(index) { copy(codecs = codecs, before = before ?: source.info) } }
        }
        if (converted == null) {
            repository.update {
                if (replaced != null) loseItem(index) else changeItem(index) { copy(step = Step.Unreadable) }
            }
            return
        }
        val media = Media(
            id = id,
            name = name,
            kind = source.kind,
            original = source.original,
            file = converted.file,
            bytes = converted.bytes,
            codec = converted.codec,
            recipe = recipe,
            durationMillis = converted.durationMillis
        )
        val before = replaced?.let { FileInfo(it.format, it.bytes) } ?: source.info
        repository.update { finishItem(index, media, before) }
    }
}
