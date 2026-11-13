package dev.glasslauncher.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
    val previewHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.31f).dp.coerceAtMost(170.dp)
    Row(Modifier.fillMaxSize().padding(30.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Box(Modifier.weight(1f)) {
            key(info) { MenuList(active) { first ->
                PanelTitle(ui.getString(if (info) R.string.tvh_about else R.string.tvh_settings))
                if (info) {
                    MenuRow(ui.getString(R.string.tvh_back), { info = false }, Modifier.focusRequester(first))
                    Text("TV Home", style = Type.heading, color = palette.primary)
                    Text(ui.getString(R.string.tvh_version, BuildConfig.VERSION_NAME), style = Type.body, color = palette.primary)
                    Text(ui.getString(R.string.tvh_info_m3), style = Type.body, color = palette.primary)
                    Text(ui.getString(R.string.tvh_isolation), style = Type.secondary, color = palette.secondary)
                    Text(ui.getString(R.string.tvh_scene_credit), style = Type.secondary, color = palette.secondary)
                } else {
                    MenuRow(ui.getString(R.string.tvh_appearance, ui.getString(if (cfg.theme == ThemeMode.Light) R.string.tvh_light else R.string.tvh_dark)), {
                        model.edit { it.copy(theme = if (it.theme == ThemeMode.Light) ThemeMode.Dark else ThemeMode.Light) }
                    }, Modifier.focusRequester(first).testTag("development-theme"))
                    MenuRow(ui.getString(R.string.tvh_scene, sceneLabel(cfg.homeScene)), {
                        model.edit { current ->
                            val choices = listOf("auto", "morning", "evening", "night")
                            current.copy(homeScene = choices[(choices.indexOf(current.homeScene) + 1).mod(choices.size)])
                        }
                    }, Modifier.testTag("development-scene"))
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
            }
        } }
        Column(Modifier.weight(1f).padding(top = 30.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.tvh_scenes), style = Type.heading, color = palette.primary)
            Text(stringResource(R.string.tvh_scene_schedule), style = Type.secondary, color = palette.secondary)
            val time = rememberHomeTime(cfg.clock24h)
            SceneThumbnail(HomeScene.at(cfg.homeScene, time.hour), Modifier.fillMaxWidth().height(previewHeight).clip(RoundedCornerShape(20.dp)).testTag("scene-preview"), large = true)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeScene.entries.forEach { scene ->
                    val title = sceneLabel(scene.id)
                    FocusTile(title, { model.edit { it.copy(homeScene = scene.id) } },
                        Modifier.weight(1f).testTag("choose-scene:${scene.id}"), focusedScale = 1.04f, shadow = false) { focused ->
                        Column(Modifier.background(if (focused) palette.focusFill else palette.rowFill)) {
                            SceneThumbnail(scene, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                            Text(title, style = Type.caption, color = if (focused) palette.onFocusFill else palette.primary,
                                modifier = Modifier.padding(8.dp), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun sceneLabel(id: String): String = stringResource(when (id) {
    "morning" -> R.string.tvh_morning; "evening" -> R.string.tvh_evening; "night" -> R.string.tvh_night
    else -> R.string.tvh_automatic
})
