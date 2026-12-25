// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.system

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.provider.DocumentsContract
import android.view.Display
import androidx.core.content.getSystemService
import io.gitlab.kazualex.m3wallpaper.data.WallpaperRepository
import io.gitlab.kazualex.m3wallpaper.media.MediaFiles
import io.gitlab.kazualex.m3wallpaper.media.Optimizer
import io.gitlab.kazualex.m3wallpaper.media.PhoneMediaConverter
import io.gitlab.kazualex.m3wallpaper.media.SourceReader
import io.gitlab.kazualex.m3wallpaper.media.phoneCodecs
import io.gitlab.kazualex.m3wallpaper.media.withoutExtension
import io.gitlab.kazualex.m3wallpaper.model.Battery
import io.gitlab.kazualex.m3wallpaper.model.JobItem
import io.gitlab.kazualex.m3wallpaper.model.Media
import io.gitlab.kazualex.m3wallpaper.model.OptimizationJob
import io.gitlab.kazualex.m3wallpaper.model.Screen
import io.gitlab.kazualex.m3wallpaper.model.Size
import io.gitlab.kazualex.m3wallpaper.model.delete
import io.gitlab.kazualex.m3wallpaper.model.outdated
import io.gitlab.kazualex.m3wallpaper.model.redoJob
import io.gitlab.kazualex.m3wallpaper.model.start
import io.gitlab.kazualex.m3wallpaper.render.WallpaperPlayer
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AndroidWallpaperSystem(
    private val context: Context,
    private val scope: CoroutineScope,
    private val repository: WallpaperRepository
) : WallpaperSystem {
    private val files = MediaFiles(context)
    private val reader = SourceReader(context)

    override val screen by lazy {
        val mode = context.getSystemService<DisplayManager>()!!.getDisplay(Display.DEFAULT_DISPLAY).mode
        Size(min(mode.physicalWidth, mode.physicalHeight), max(mode.physicalWidth, mode.physicalHeight))
    }

    override val codecs by lazy { phoneCodecs() }

    val optimizer by lazy { Optimizer(repository, PhoneMediaConverter(context, files, screen, codecs)) }

    override val presence = MutableStateFlow<Presence?>(null)

    override val battery = context.batteryStates().stateIn(scope, SharingStarted.WhileSubscribed(), Battery())

    /** The one to show in the page where Android asks to confirm. */
    var previewedScreen = Screen.Home
        private set

    override fun refresh() {
        scope.launch { readPresence() }
    }

    override suspend fun readPresence() =
        withContext(Dispatchers.IO) { context.readPresence().also { presence.value = it } }

    override fun confirmation(screen: Screen): Intent {
        previewedScreen = screen
        return Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            ComponentName(context, LiveWallpaper::class.java)
        )
    }

    override fun createPlayer() = WallpaperPlayer(context)

    override fun fileOf(media: Media) = files.of(media.file)

    override fun thumbnailOf(media: Media) = files.thumbnailOf(media.file)

    override fun importFiles(uris: List<Uri>) = start {
        uris.forEach(::keepAccess)
        OptimizationJob(uris.map { JobItem(reader.nameOf(it), it.toString()) })
    }

    override fun importFolder(folder: Uri) = start {
        keepAccess(folder)
        val (name, files) = context.contentResolver.listFolder(folder)
        OptimizationJob(files.map { (name, uri) -> JobItem(withoutExtension(name), uri.toString()) }, folder = name)
    }

    override fun redo() = start { redoJob(repository.states.first().outdated) }

    private fun start(createJob: suspend () -> OptimizationJob) {
        scope.launch(Dispatchers.IO) {
            val job = createJob()
            repository.update { start(job) }
            resumeJob()
        }
    }

    /** Goes on with the files left, if any. */
    suspend fun resumeJob() {
        if (repository.states.first().job?.isOver == false) OptimizerService.start(context)
    }

    /** To optimize the original again later. */
    private fun keepAccess(uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Some apps only lend their files for a moment, which is enough to import them.
        }
    }

    override fun forgetDeletedFiles() {
        scope.launch(Dispatchers.IO) {
            val state = repository.states.first()
            // A job adds files before they are in the state.
            if (state.job?.isOver != false) files.deleteAllBut(state.library.map { it.file }.toSet())
        }
    }

    /** A phone restored from a backup has the state of the app, but not its files. */
    suspend fun forgetMissingFiles() = withContext(Dispatchers.IO) {
        val missing = repository.states.first().library.filter { !files.of(it.file).exists() }.map { it.id }.toSet()
        if (missing.isNotEmpty()) repository.update { delete(missing) }
    }
}

/** The name of a folder picked by the user, then its pictures and videos, also those of the folders inside. */
private fun ContentResolver.listFolder(folder: Uri): Pair<String?, List<Pair<String, Uri>>> {
    val root = DocumentsContract.getTreeDocumentId(folder)
    val name = documents(DocumentsContract.buildDocumentUriUsingTree(folder, root)).firstOrNull()?.name
    val files = mutableListOf<Pair<String, Uri>>()
    fun list(id: String) {
        documents(DocumentsContract.buildChildDocumentsUriUsingTree(folder, id)).sortedBy { it.name }.forEach {
            when {
                it.type == DocumentsContract.Document.MIME_TYPE_DIR -> list(it.id)

                it.type.startsWith("image/") || it.type.startsWith("video/") ->
                    files += it.name to DocumentsContract.buildDocumentUriUsingTree(folder, it.id)
            }
        }
    }
    list(root)
    return name to files
}

private class Document(val id: String, val name: String, val type: String)

private fun ContentResolver.documents(uri: Uri): List<Document> {
    val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE
    )
    return try {
        query(uri, columns, null, null, null)?.use { rows ->
            generateSequence { if (rows.moveToNext()) rows else null }
                .map { Document(it.getString(0), it.getString(1).orEmpty(), it.getString(2).orEmpty()) }
                .toList()
        }.orEmpty()
    } catch (_: RuntimeException) {
        // A folder that cannot be read is left out.
        emptyList()
    }
}
