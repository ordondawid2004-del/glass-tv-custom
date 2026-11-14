package dev.glasslauncher.settings

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.tv.material3.Text
import dev.glasslauncher.BuildConfig
import dev.glasslauncher.R
import dev.glasslauncher.data.Auto
import dev.glasslauncher.data.LauncherConfig
import dev.glasslauncher.data.ThemeMode
import dev.glasslauncher.home.*
import dev.glasslauncher.ui.*

/** Only private preferences. No device settings, privileged services or installation actions. */
@Composable
internal fun DevelopmentSettings(model: HomeModel, cfg: LauncherConfig, active: Boolean) {
    val ui = androidx.compose.ui.platform.LocalResources.current
    val palette = LocalPalette.current
    var info by remember { mutableStateOf(false) }
    BackHandler(active && info) { info = false }
    key(info) { MenuList(active) { first ->
        PanelTitle(ui.getString(if (info) R.string.tvh_about else R.string.tvh_settings))
        if (info) {
            MenuRow(ui.getString(R.string.tvh_back), { info = false }, Modifier.focusRequester(first))
            Text("TV Home", style = Type.heading, color = palette.primary)
            Text(ui.getString(R.string.tvh_version, BuildConfig.VERSION_NAME), style = Type.body, color = palette.primary)
            Text(ui.getString(R.string.tvh_info_m31), style = Type.body, color = palette.primary)
            Text(ui.getString(R.string.tvh_isolation), style = Type.secondary, color = palette.secondary)
        } else {
            MenuRow(ui.getString(R.string.tvh_appearance, ui.getString(if (cfg.theme == ThemeMode.Light) R.string.tvh_light else R.string.tvh_dark)), {
                model.edit { it.copy(theme = if (it.theme == ThemeMode.Light) ThemeMode.Dark else ThemeMode.Light) }
            }, Modifier.focusRequester(first).testTag("development-theme"))
            MenuRow(ui.getString(R.string.tvh_background_mode, ui.getString(
                if (cfg.background == dev.glasslauncher.data.BackgroundMode.Featured) R.string.tvh_app_art else R.string.tvh_colors)), {
                model.edit { it.copy(background = if (it.background == dev.glasslauncher.data.BackgroundMode.Featured)
                    dev.glasslauncher.data.BackgroundMode.Wallpaper else dev.glasslauncher.data.BackgroundMode.Featured) }
            }, Modifier.testTag("development-background"))
            val wallpaper = if (cfg.theme == ThemeMode.Light) cfg.wallpaperLight else cfg.wallpaperDark
            val choices = listOf("aurora", "ember", "abyss", "graphite", "dawn", "mist")
            val labels = listOf(R.string.tvh_aurora, R.string.tvh_ember, R.string.tvh_abyss,
                R.string.tvh_graphite, R.string.tvh_dawn, R.string.tvh_mist)
            val index = choices.indexOf(wallpaper.value).coerceAtLeast(0)
            MenuRow(ui.getString(R.string.tvh_wallpaper, ui.getString(labels[index])), {
                model.edit {
                    val next = dev.glasslauncher.data.Wallpaper(dev.glasslauncher.data.WallpaperKind.Preset,
                        choices[(index + 1) % choices.size])
                    if (it.theme == ThemeMode.Light) it.copy(wallpaperLight = next, background = dev.glasslauncher.data.BackgroundMode.Wallpaper)
                    else it.copy(wallpaperDark = next, background = dev.glasslauncher.data.BackgroundMode.Wallpaper)
                }
            }, Modifier.testTag("development-wallpaper"))
            MenuRow(ui.getString(R.string.tvh_clock_format, if (cfg.clock24h) "24" else "12"), {
                model.edit { it.copy(clock24h = !it.clock24h) }
            }, Modifier.testTag("development-clock"))
            MenuRow(ui.getString(R.string.tvh_animations, ui.getString(if (cfg.reduceMotion == Auto.On) R.string.tvh_reduced else R.string.tvh_normal)), {
                model.edit { it.copy(reduceMotion = if (it.reduceMotion == Auto.On) Auto.Off else Auto.On) }
            }, Modifier.testTag("development-motion"))
            MenuRow(ui.getString(R.string.tvh_transparency, ui.getString(if (cfg.reduceTransparency) R.string.tvh_solid else R.string.tvh_glass)), {
                model.edit { it.copy(reduceTransparency = !it.reduceTransparency) }
            }, Modifier.testTag("development-glass"))
            MenuRow(ui.getString(R.string.tvh_text_size, ui.getString(if (cfg.textScale > 1f) R.string.tvh_large else R.string.tvh_standard)), {
                model.edit { it.copy(textScale = if (it.textScale > 1f) 1f else 1.15f) }
            }, Modifier.testTag("development-text-size"))
            if (cfg.hidden.isNotEmpty()) MenuRow(ui.getString(R.string.tvh_restore_apps), { model.edit { it.copy(hidden = emptySet()) } })
            MenuRow(ui.getString(R.string.tvh_about), { info = true }, Modifier.testTag("development-info"))
            Text(ui.getString(R.string.tvh_manage_help), style = Type.secondary, color = palette.secondary)
        }
    } }
}
