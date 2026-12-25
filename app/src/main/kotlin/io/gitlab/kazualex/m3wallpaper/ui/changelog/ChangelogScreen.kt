// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.changelog

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.model.ChangeKind
import io.gitlab.kazualex.m3wallpaper.model.Release
import io.gitlab.kazualex.m3wallpaper.model.broughtByUpdate
import io.gitlab.kazualex.m3wallpaper.model.parseChangelog
import io.gitlab.kazualex.m3wallpaper.ui.components.AnimatedPages
import io.gitlab.kazualex.m3wallpaper.ui.components.GroupTitle
import io.gitlab.kazualex.m3wallpaper.ui.components.MainButton
import io.gitlab.kazualex.m3wallpaper.ui.components.Sheet
import io.gitlab.kazualex.m3wallpaper.ui.components.SubPage
import io.gitlab.kazualex.m3wallpaper.ui.nameRes
import io.gitlab.kazualex.m3wallpaper.ui.optimization.text
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The version of the app on this phone. */
val Context.installedVersion get() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

/** Every release, in the language of the app. */
@Composable
private fun rememberChangelog(): List<Release> {
    val resources = LocalResources.current
    val language = LocalConfiguration.current.locales[0]
    return remember(resources, language) {
        parseChangelog(resources.openRawResource(R.raw.changelog).bufferedReader().use { it.readText() })
    }
}

@Composable
fun ChangelogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    SubPage(stringResource(R.string.whats_new), onBack, modifier) {
        Releases(rememberChangelog(), Modifier.padding(horizontal = 8.dp))
    }
}

/** Opens by itself after an update, with the changes since the version [seen]. Not after an installation. */
@Composable
fun WhatsNew(seen: String?, onSee: (version: String) -> Unit, changelog: List<Release> = rememberChangelog()) {
    val context = LocalContext.current
    val installed = remember(context) { context.installedVersion }
    if (seen == installed) return
    val news = remember(changelog, seen) { changelog.broughtByUpdate(seen, installed) }
    if (news.isEmpty()) {
        val currentOnSee by rememberUpdatedState(onSee)
        LaunchedEffect(installed) { currentOnSee(installed) }
    } else {
        WhatsNewSheet(installed, news, changelog, onDismiss = { onSee(installed) })
    }
}

@Composable
private fun WhatsNewSheet(version: String, news: List<Release>, changelog: List<Release>, onDismiss: () -> Unit) {
    var isWhole by rememberSaveable { mutableStateOf(false) }
    val subtitle = stringResource(R.string.updated_to, version)
    Sheet(stringResource(R.string.whats_new), onDismiss, subtitle = subtitle) { close ->
        val padding = Modifier.padding(horizontal = 24.dp)
        AnimatedPages(isWhole, transform = { _, _ ->
            fadeIn() togetherWith fadeOut()
        }) { Releases(if (it) changelog else news, padding.fillMaxWidth()) }
        if (!isWhole && news.size < changelog.size) {
            TextButton({ isWhole = true }, Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)) {
                Text(stringResource(R.string.all_versions))
            }
        }
        MainButton(stringResource(R.string.done), close, padding.padding(top = 16.dp))
    }
}

@Composable
private fun Releases(releases: List<Release>, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val dates = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
    Column(modifier, Arrangement.spacedBy(28.dp)) {
        releases.forEach { release ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = release.version?.let { stringResource(R.string.version, it) }
                            ?: stringResource(R.string.unreleased),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() }
                    )
                    release.date?.let {
                        Text(
                            text = dates.format(it),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                release.changes.groupBy { it.kind }.forEach { (kind, changes) ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        GroupTitle(stringResource(kind.nameRes))
                        changes.forEach { ChangeText(it.text) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangeText(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", style = MaterialTheme.typography.bodyLarge)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@get:StringRes
private val ChangeKind.nameRes
    get() = when (this) {
        ChangeKind.Added -> R.string.change_added
        ChangeKind.Changed -> R.string.change_changed
        ChangeKind.Fixed -> R.string.change_fixed
    }

@PreviewLightDark
@Composable
private fun ChangelogPreview() {
    M3WallpaperTheme { ChangelogScreen(onBack = {}) }
}
