// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.gitlab.kazualex.m3wallpaper.model.AppState
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

fun createAppStateStore(context: Context, scope: CoroutineScope): DataStore<AppState> = DataStoreFactory.create(
    serializer = AppStateSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { AppState() },
    scope = scope,
    produceFile = { context.dataStoreFile("state.json") }
)

internal object AppStateSerializer : Serializer<AppState> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = AppState()

    override suspend fun readFrom(input: InputStream): AppState = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable state", e)
    }

    override suspend fun writeTo(t: AppState, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}
