package dev.glasslauncher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.tv.material3.Text
import dev.glasslauncher.BuildConfig
import dev.glasslauncher.R
import dev.glasslauncher.data.Auto
import dev.glasslauncher.data.LauncherConfig
import dev.glasslauncher.data.ThemeMode
import dev.glasslauncher.data.BackgroundMode
import dev.glasslauncher.data.Wallpaper
import dev.glasslauncher.data.WallpaperKind
import dev.glasslauncher.home.HomeModel
import dev.glasslauncher.home.MenuList
import dev.glasslauncher.home.PanelTitle
import dev.glasslauncher.ui.MenuRow
import dev.glasslauncher.ui.LocalPalette
import dev.glasslauncher.ui.Type

/** M1 exposes only settings stored in this app's sandbox. System features return in later milestones. */
@Composable
internal fun DevelopmentSettings(model: HomeModel, cfg: LauncherConfig, active: Boolean) {
    val ui = androidx.compose.ui.platform.LocalResources.current
    val palette = LocalPalette.current
    MenuList(active) { first ->
        PanelTitle(ui.getString(R.string.tvh_dev_settings))
        MenuRow(ui.getString(R.string.tvh_appearance, ui.getString(if (cfg.theme == ThemeMode.Light) R.string.tvh_light else R.string.tvh_dark)), {
            model.edit { it.copy(theme = if (it.theme == ThemeMode.Light) ThemeMode.Dark else ThemeMode.Light) }
        }, Modifier.focusRequester(first).testTag("development-theme"))
        MenuRow(ui.getString(R.string.tvh_animations, ui.getString(if (cfg.reduceMotion == Auto.On) R.string.tvh_reduced else R.string.tvh_normal)), {
            model.edit { it.copy(reduceMotion = if (it.reduceMotion == Auto.On) Auto.Off else Auto.On) }
        }, Modifier.testTag("development-motion"))
        MenuRow(ui.getString(R.string.tvh_transparency, ui.getString(if (cfg.reduceTransparency) R.string.tvh_solid else R.string.tvh_glass)), {
            model.edit { it.copy(reduceTransparency = !it.reduceTransparency) }
        }, Modifier.testTag("development-glass"))
        MenuRow(ui.getString(R.string.tvh_text_size, ui.getString(if (cfg.textScale > 1f) R.string.tvh_large else R.string.tvh_standard)), {
            model.edit { it.copy(textScale = if (it.textScale > 1f) 1f else 1.15f) }
        }, Modifier.testTag("development-text-size"))
        val light = cfg.theme == ThemeMode.Light
        val current = if (light) cfg.wallpaperLight else cfg.wallpaperDark
        val label = when (current.value) {
            "graphite" -> R.string.tvh_graphite
            "mist" -> R.string.tvh_mist
            "dawn" -> R.string.tvh_dawn
            else -> R.string.tvh_aurora
        }
        MenuRow(ui.getString(R.string.tvh_backdrop, ui.getString(label)), {
            model.edit {
                val onLight = it.theme == ThemeMode.Light
                val previous = if (onLight) it.wallpaperLight else it.wallpaperDark
                val next = Wallpaper(WallpaperKind.Preset, if (onLight) { if (previous.value == "dawn") "mist" else "dawn" }
                    else { if (previous.value == "aurora") "graphite" else "aurora" })
                if (onLight) it.copy(background = BackgroundMode.Wallpaper, wallpaperLight = next)
                else it.copy(background = BackgroundMode.Wallpaper, wallpaperDark = next)
            }
        }, Modifier.testTag("development-wallpaper"))
        if (cfg.hidden.isNotEmpty()) MenuRow(ui.getString(R.string.tvh_restore_apps), { model.edit { it.copy(hidden = emptySet()) } })
        Text(ui.getString(R.string.tvh_version, BuildConfig.VERSION_NAME), style = Type.secondary, color = palette.secondary)
        Text(ui.getString(R.string.tvh_isolation), style = Type.secondary, color = palette.secondary)
        Text(ui.getString(R.string.tvh_back_hint), style = Type.caption, color = palette.secondary)
    }
}
