// SPDX-License-Identifier: AGPL-3.0-or-later
package io.gitlab.kazualex.m3wallpaper.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.gitlab.kazualex.m3wallpaper.R
import io.gitlab.kazualex.m3wallpaper.ui.Page
import io.gitlab.kazualex.m3wallpaper.ui.changelog.installedVersion
import io.gitlab.kazualex.m3wallpaper.ui.components.GroupTitle
import io.gitlab.kazualex.m3wallpaper.ui.components.Logo
import io.gitlab.kazualex.m3wallpaper.ui.components.OptionRow
import io.gitlab.kazualex.m3wallpaper.ui.components.SubPage
import io.gitlab.kazualex.m3wallpaper.ui.components.groupShape
import io.gitlab.kazualex.m3wallpaper.ui.optimization.text
import io.gitlab.kazualex.m3wallpaper.ui.theme.M3WallpaperTheme

/** The licenses whose text comes with the app, as they ask. */
enum class License(val title: String, @param:RawRes val text: Int) {
    Agpl("GNU AGPL v3", R.raw.license_agpl),
    Apache("Apache 2.0", R.raw.license_apache)
}

/** The work of others the app is made with. All of it has the same license. */
private val CREDITS = listOf(
    "AndroidX, Jetpack Compose, Media3" to "Android Open Source Project",
    "Kotlin, kotlinx" to "JetBrains",
    "Material Symbols" to "Google"
)

private const val REPOSITORY = "gitlab.com/KazuAlex/m3-wallpaper"

/** Where the app comes from, and the work of others it is made with. */
@Composable
fun AboutScreen(onOpen: (Page) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    SubPage(stringResource(R.string.about), onBack, modifier) {
        AppCard()
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OpenRow(
                icon = R.drawable.ic_history,
                title = stringResource(R.string.whats_new),
                subtitle = stringResource(R.string.whats_new_text),
                shape = groupShape(0, 4),
                onOpen = { onOpen(Page.Changelog) }
            )
            SourceCodeRow(groupShape(1, 4))
            OpenRow(
                icon = R.drawable.ic_description,
                title = stringResource(R.string.license),
                subtitle = stringResource(R.string.about_license),
                shape = groupShape(2, 4),
                onOpen = { onOpen(Page.LicenseText(License.Agpl)) }
            )
            OptionRow(
                icon = R.drawable.ic_shield,
                title = stringResource(R.string.privacy),
                subtitle = stringResource(R.string.privacy_text),
                shape = groupShape(3, 4)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            GroupTitle(stringResource(R.string.credits), Modifier.padding(bottom = 6.dp))
            CREDITS.forEachIndexed { index, (name, authors) ->
                OpenRow(
                    icon = R.drawable.ic_description,
                    title = name,
                    subtitle = "$authors, ${License.Apache.title}",
                    shape = groupShape(index, CREDITS.size),
                    onOpen = { onOpen(Page.LicenseText(License.Apache)) }
                )
            }
        }
    }
}

@Composable
private fun AppCard() {
    val context = LocalContext.current
    val version = remember(context) { context.installedVersion }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Logo(Modifier.size(80.dp))
            Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = stringResource(R.string.version, version),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun SourceCodeRow(shape: Shape) {
    val browser = LocalUriHandler.current
    OptionRow(
        icon = R.drawable.ic_code,
        title = stringResource(R.string.source_code),
        subtitle = REPOSITORY,
        shape = shape,
        modifier = Modifier.clickable {
            try {
                browser.openUri("https://$REPOSITORY")
            } catch (_: IllegalArgumentException) {
                // A phone without a browser: there is nothing to open.
            }
        }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = stringResource(R.string.opens_in_browser),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun OpenRow(@DrawableRes icon: Int, title: String, subtitle: String, shape: Shape, onOpen: () -> Unit) {
    OptionRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        shape = shape,
        modifier = Modifier.clickable(onClick = onOpen)
    ) {
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LicenseScreen(license: License, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    val paragraphs = remember(resources, license) {
        paragraphsOf(resources.openRawResource(license.text).bufferedReader().use { it.readText() })
    }
    SubPage(license.title, onBack, modifier) {
        paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

/** Undoes the line breaks of a text laid out for 80 columns. */
internal fun paragraphsOf(text: String) = text.trim()
    .split(Regex("\n\\s*\n"))
    .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() } }

@PreviewLightDark
@Composable
private fun AboutPreview() {
    M3WallpaperTheme { AboutScreen(onOpen = {}, onBack = {}) }
}
