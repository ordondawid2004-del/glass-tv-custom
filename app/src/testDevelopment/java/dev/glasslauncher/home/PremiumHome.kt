package dev.glasslauncher.home

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.tv.material3.Text
import dev.glasslauncher.R
import dev.glasslauncher.app
import dev.glasslauncher.data.ThemeMode
import dev.glasslauncher.data.appKey
import dev.glasslauncher.glass.BackdropState
import dev.glasslauncher.glass.LocalBackdrop
import dev.glasslauncher.ui.*
import kotlinx.coroutines.flow.Flow

/** Native presentation of the isolated app; existing repositories, tiles, edits and safe overlays own behaviour. */
@Composable
internal fun PremiumHome(model: HomeModel, requests: Flow<HomeRequest>) {
    val context = LocalContext.current
    val cfg by model.config.collectAsStateWithLifecycle()
    val layout by model.layout.collectAsStateWithLifecycle()
    val dockSlots = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 760) 4 else DOCK_SIZE
    val visibleDock = layout.dock.take(dockSlots)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val textDensity = androidx.compose.ui.unit.Density(density.density, density.fontScale * cfg.textScale)
    val life by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val running = life.isAtLeast(Lifecycle.State.RESUMED)
    val light = cfg.theme == ThemeMode.Light || (cfg.theme == ThemeMode.System && !isSystemInDarkTheme())
    val palette = remember(light) { Palette(light) }
    val prefs = remember(cfg) { UiPrefs.resolve(context, cfg) }
    val backdrop = remember { BackdropState() }.apply { this.light = light; reduceTransparency = true }
    val anchor = remember { MenuAnchor() }
    val time = rememberHomeTime(cfg.clock24h)
    val scene = HomeScene.at(cfg.homeScene, time.hour)
    var allApps by remember { mutableStateOf(false) }
    val stack = remember { mutableStateListOf<Overlay>() }
    var moving by remember { mutableStateOf<String?>(null) }
    var folderMoving by remember { mutableStateOf<String?>(null) }
    var last by remember { mutableStateOf<String?>(null) }
    var restore by remember { mutableIntStateOf(0) }
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    val gridState = rememberLazyGridState()
    fun requester(key: String) = requesters.getOrPut(key) { FocusRequester() }
    fun stopMove() { model.endMove(); moving = null; folderMoving = null }
    fun close() { stack.removeLastOrNull(); restore++ }
    fun closeAll() { stack.clear(); restore++ }
    fun open(overlay: Overlay) { if (developmentOverlayAllowed(overlay)) stack.add(overlay) }
    val items = layout.dock.map { GridItem.App(it) } + layout.grid
    fun first() = if (allApps) items.firstOrNull()?.key else visibleDock.firstOrNull()?.let { appKey(it.packageName) }
    fun available(key: String?) = key == "premium-search" || key == "settings-tile" || key == "all-apps" || key == "all-apps-back" ||
        if (allApps) items.any { it.key == key } else visibleDock.any { appKey(it.packageName) == key }
    LaunchedEffect(layout.loaded, visibleDock, layout.grid, allApps, stack.size, restore, moving) {
        if (stack.isEmpty() && layout.loaded) {
            val target = moving ?: last?.takeIf(::available) ?: first() ?: if (allApps) "all-apps-back" else "settings-tile"
            if (allApps && moving != null) {
                val index = items.indexOfFirst { it.key == target }
                if (index >= 0) gridState.scrollToItem(index)
            }
            withFrameNanos { }
            runCatching { requester(target).requestFocus() }
        }
    }
    LaunchedEffect(requests) { requests.collect { request ->
        when (request) {
            HomeRequest.Settings, HomeRequest.ControlCenter -> { stopMove(); closeAll(); open(Overlay.Settings) }
            HomeRequest.Home -> { stopMove(); closeAll(); allApps = false; last = null; restore++ }
            else -> Unit // No system actions are introduced by this presentation.
        }
    } }
    LaunchedEffect(running) { if (!running) context.app.tileArt.trim() }
    DisposableEffect(model) { onDispose { model.endMove() } }
    BackHandler(stack.isNotEmpty() || allApps || moving != null || folderMoving != null) {
        when { folderMoving != null -> { stopMove() }; moving != null -> stopMove()
            stack.isNotEmpty() -> close(); allApps -> { allApps = false; last = "all-apps"; restore++ } }
    }
    Type.bold = cfg.boldText; Type.font = cfg.font
    CompositionLocalProvider(LocalPalette provides palette, LocalUiPrefs provides prefs,
        androidx.compose.ui.platform.LocalDensity provides textDensity, LocalMetrics provides Metrics(cfg.textScale), LocalBackdrop provides backdrop, LocalMenuAnchor provides anchor) {
        val surface = if (light) Color(0xFFF1F3F6) else Color(0xFF131C26)
        BoxWithConstraints(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }.onPreviewKeyEvent { e ->
            val native = e.nativeKeyEvent
            if (native.keyCode == KeyEvent.KEYCODE_SETTINGS) {
                if (native.action == KeyEvent.ACTION_UP) { stopMove(); closeAll(); open(Overlay.Settings) }; true
            } else if (moving != null && stack.isEmpty()) {
                val key = moving!!
                if (native.keyCode in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)) {
                    if (native.action == KeyEvent.ACTION_UP) stopMove(); true
                } else if (native.keyCode in listOf(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN)) {
                    if (native.action == KeyEvent.ACTION_DOWN) {
                        val columns = if (cfg.textScale > 1f) 5 else 6
                        val delta = when (native.keyCode) { KeyEvent.KEYCODE_DPAD_LEFT -> -1; KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                            KeyEvent.KEYCODE_DPAD_UP -> -columns; else -> columns }
                        model.move(key, delta)
                    }; true
                } else false
            } else false
        }) {
            val clockSize = (maxHeight.value * 0.17f).coerceIn(56f, 104f).sp
            SceneBackground(scene, running && !allApps, prefs.reduceMotion, Modifier.fillMaxSize())
            // Stable contrast for the large clock, independent of the luminance of the chosen photograph.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f),
                Color.Transparent, Color.Black.copy(alpha = 0.45f)))))
            if (stack.isEmpty()) {
                if (!allApps) {
                    Column(Modifier.align(Alignment.TopCenter).padding(top = (maxHeight * 0.18f).coerceAtLeast(90.dp)).testTag("home-clock"),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(time.clock, style = Type.display.copy(fontSize = clockSize, fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                            fontWeight = FontWeight.Light, shadow = Shadow(Color.Black.copy(alpha = 0.65f), blurRadius = 16f)),
                            color = Color.White, maxLines = 1)
                        Text(time.date, style = Type.body.copy(fontSize = 20.sp), color = Color.White, maxLines = 1,
                            modifier = Modifier.background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                    Row(Modifier.align(Alignment.TopEnd).padding(28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HomeAction(stringResource(R.string.tvh_search), "premium-search", requester("premium-search"),
                            { last = "premium-search" }, { open(Overlay.Search) })
                        HomeAction(stringResource(R.string.tvh_settings), "settings-tile", requester("settings-tile"),
                            { last = "settings-tile" }, { open(Overlay.Settings) })
                    }
                    val dockWidth = (maxWidth - 88.dp).coerceAtMost(920.dp)
                    Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp).width(dockWidth),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (moving != null) Text(stringResource(R.string.tvh_sort_help), color = Color.White,
                            style = Type.body, modifier = Modifier.testTag("move-help"))
                        if (layout.loaded && items.isEmpty()) Text(stringResource(R.string.tvh_no_apps), color = Color.White,
                            style = Type.heading, modifier = Modifier.testTag("empty-home"))
                        Row(Modifier.fillMaxWidth().background(surface.copy(alpha = if (prefs.reduceTransparency) 1f else 0.90f), RoundedCornerShape(28.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
                            .testTag("premium-dock").padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 34.dp).focusGroup(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            visibleDock.forEach { app -> key(app.packageName) {
                                Box(Modifier.weight(1f)) { AppCell(app, model, moving == appKey(app.packageName), requester(appKey(app.packageName)),
                                    { last = appKey(app.packageName) }, { open(Overlay.AppMenu(app, true, null)) }, showLabel = false, floatingLabel = true) }
                            } }
                            // This action stays reachable even with no installed apps.
                            Box(Modifier.width(if (layout.dock.isEmpty()) 160.dp else 100.dp)) {
                                HomeAction(stringResource(R.string.tvh_all_apps), "all-apps", requester("all-apps"),
                                    { last = "all-apps" }, { allApps = true; last = null; restore++ })
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().background(surface).padding(horizontal = 36.dp, vertical = 24.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.tvh_all_apps), color = palette.primary, style = Type.heading)
                            HomeAction(stringResource(R.string.tvh_back), "all-apps-back", requester("all-apps-back"), {},
                                { allApps = false; last = "all-apps"; restore++ })
                        }
                        if (moving != null) Text(stringResource(R.string.tvh_sort_help), color = palette.primary,
                            style = Type.secondary, modifier = Modifier.padding(vertical = 12.dp).testTag("move-help"))
                        if (items.isEmpty()) Text(stringResource(R.string.tvh_no_apps), color = palette.primary, style = Type.body)
                        LazyVerticalGrid(columns = GridCells.Fixed(if (cfg.textScale > 1f) 5 else 6), state = gridState,
                            contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f).testTag("all-apps-grid")) {
                            items(items, key = { it.key }) { item -> when (item) {
                                is GridItem.App -> AppCell(item.app, model, moving == item.key, requester(item.key),
                                    { last = item.key }, { open(Overlay.AppMenu(item.app, layout.dock.any { it.packageName == item.app.packageName }, null)) })
                                is GridItem.FolderItem -> FolderCell(item, model, moving == item.key, requester(item.key),
                                    { last = item.key }, { open(Overlay.FolderOpen(item.folder.id)) }, { open(Overlay.FolderMenu(item.folder)) })
                            } }
                        }
                    }
                }
            } else {
                // No clock/dock underneath panels: no text collisions, no captured backdrop or live blur.
                Box(Modifier.fillMaxSize().background(surface.copy(alpha = 0.96f)))
                stack.toList().forEachIndexed { index, overlay -> key(overlay) {
                    val active = index == stack.lastIndex
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (active) 1f else 0f }
                        .then(if (!active) Modifier.clearAndSetSemantics { } else Modifier.testTag("overlay-top:${overlay::class.simpleName}"))) {
                        OverlayContent(overlay, model, layout, cfg, active, ::open, ::close, ::closeAll,
                            startMove = { model.beginMove(); closeAll(); moving = it; last = it },
                            folderMoving = folderMoving,
                            startFolderMove = { model.beginMove(); close(); folderMoving = it },
                            stopFolderMove = { stopMove() })
                    }
                } }
            }
        }
    }
}

@Composable
private fun HomeAction(label: String, tag: String, requester: FocusRequester, focused: () -> Unit, click: () -> Unit) {
    val palette = LocalPalette.current
    FocusTile(label, click, Modifier.focusRequester(requester).testTag(tag), focusedScale = 1.05f,
        shape = RoundedCornerShape(20.dp), onFocusChange = { if (it) focused() }, shadow = false) { hasFocus ->
        Box(Modifier.background(if (hasFocus) palette.focusFill else if (palette.light) Color(0xFFE4E8EE) else Color(0xFF27333F))
            .padding(horizontal = 18.dp, vertical = 13.dp), contentAlignment = Alignment.Center) {
            Text(label, style = Type.secondary, color = if (hasFocus) palette.onFocusFill else palette.primary, maxLines = 1)
        }
    }
}
