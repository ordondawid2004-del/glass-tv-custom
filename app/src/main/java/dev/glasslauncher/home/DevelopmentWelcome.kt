package dev.glasslauncher.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.glasslauncher.R
import dev.glasslauncher.data.LauncherConfig
import dev.glasslauncher.ui.LocalPalette
import dev.glasslauncher.ui.MenuRow
import dev.glasslauncher.ui.Safe
import dev.glasslauncher.ui.Type

/** Quiet, non-focusable chrome. Existing tray, glass bakes and focus paths stay in charge. */
@Composable
internal fun DevelopmentWelcome(layout: HomeLayout, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Column(modifier.padding(start = Safe.horizontal, top = 76.dp, end = Safe.horizontal),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextLine(stringResource(R.string.tvh_preview), Type.overline, palette.secondary)
        TextLine(stringResource(R.string.tvh_brand), Type.display, palette.primary)
        TextLine(stringResource(R.string.tvh_welcome), Type.heading, palette.secondary)
        Spacer(Modifier.height(4.dp))
        val status = when {
            !layout.loaded -> stringResource(R.string.tvh_loading)
            layout.dock.isEmpty() && layout.grid.isEmpty() -> stringResource(R.string.tvh_no_apps)
            else -> androidx.compose.ui.platform.LocalResources.current.getQuantityString(R.plurals.tvh_apps_count,
                layout.dock.size + layout.grid.sumOf { if (it is GridItem.FolderItem) it.apps.size else 1 },
                layout.dock.size + layout.grid.sumOf { if (it is GridItem.FolderItem) it.apps.size else 1 })
        }
        TextLine(status, Type.secondary, palette.secondary)
        if (layout.loaded && layout.dock.isEmpty() && layout.grid.isEmpty()) {
            TextLine(stringResource(R.string.tvh_no_apps_hint), Type.secondary, palette.secondary)
        } else {
            TextLine(stringResource(R.string.tvh_remote_hint), Type.caption, palette.secondary)
        }
    }
}

@Composable
private fun TextLine(text: String, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color) {
    androidx.tv.material3.Text(text, style = style, color = color, maxLines = 2)
}

/** M2 search deliberately searches local visible apps, not film catalogs or privileged services. */
@Composable
internal fun DevelopmentSearch(model: HomeModel, layout: HomeLayout, cfg: LauncherConfig,
    active: Boolean, open: (Overlay) -> Unit, closeAll: () -> Unit) {
    val ui = androidx.compose.ui.platform.LocalResources.current
    var query by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    MenuList(active) { first ->
        PanelTitle(ui.getString(R.string.tvh_search_apps))
        MenuRow(query.ifBlank { ui.getString(R.string.tvh_search_enter) }, {
            open(Overlay.TextInput(ui.getString(R.string.tvh_search_query), query) { query = it })
        }, Modifier.focusRequester(first).testTag("development-search-query"))
        if (query.isNotBlank()) MenuRow(ui.getString(R.string.tvh_search_clear), { query = "" })
        val apps = layout.installed.filter { it.packageName !in cfg.hidden && it.label.contains(query.trim(), ignoreCase = true) }
        apps.forEach { app -> MenuRow(app.label, { closeAll(); model.launch(app) },
            Modifier.testTag("search-app:${app.packageName}")) }
        if (apps.isEmpty()) androidx.tv.material3.Text(ui.getString(R.string.tvh_no_results),
            style = Type.body, color = dev.glasslauncher.ui.LocalPalette.current.primary)
        androidx.tv.material3.Text(ui.getString(R.string.tvh_search_private), style = Type.secondary,
            color = dev.glasslauncher.ui.LocalPalette.current.secondary)
    }
}
