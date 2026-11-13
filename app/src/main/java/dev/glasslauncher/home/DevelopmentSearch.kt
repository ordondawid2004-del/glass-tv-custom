package dev.glasslauncher.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import dev.glasslauncher.R
import dev.glasslauncher.data.LauncherConfig
import dev.glasslauncher.ui.MenuRow
import dev.glasslauncher.ui.Type

/** Local search deliberately searches local visible apps, not film catalogs or privileged services. */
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
