package dev.glasslauncher.home

import android.view.KeyEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.lifecycle.Lifecycle
import dev.glasslauncher.MainActivity
import dev.glasslauncher.R
import dev.glasslauncher.app
import dev.glasslauncher.data.Auto
import dev.glasslauncher.data.Folder
import dev.glasslauncher.data.ThemeMode
import dev.glasslauncher.shots.*
import dev.glasslauncher.system.GuardedDevelopmentApplication
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Actual Compose UI, fake installed apps and a process tripwire; no device, emulator or real network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = GuardedDevelopmentApplication::class, qualifiers = "en-rUS-w960dp-h540dp-land-television-xhdpi")
class DevelopmentUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val clock = PinnedClockRule()
    // AndroidX 2.11's process singleton outlives Robolectric's per-test Application.
    // Reset only the test process cache; otherwise HomeModel can launch via a previous test's app.
    @org.junit.Before @org.junit.After
    fun resetApplicationFactory() {
        org.robolectric.util.ReflectionHelpers.setStaticField(
            androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory::class.java, "_instance", null)
    }

    private val app get() = RuntimeEnvironment.getApplication() as GuardedDevelopmentApplication
    private lateinit var currentScenario: ActivityScenario<MainActivity>
    private val config get() = app.app.config.config.value

    private fun home(transform: (dev.glasslauncher.data.LauncherConfig) -> dev.glasslauncher.data.LauncherConfig = { it },
        labelOverrides: Map<String, String> = emptyMap(),
        block: (ActivityScenario<MainActivity>) -> Unit) {
        TvHarness.setUp(featured = false, config = { transform(it.copy(
            clock24h = true, background = dev.glasslauncher.data.BackgroundMode.Wallpaper,
            featured = dev.glasslauncher.data.FeaturedConfig(source = dev.glasslauncher.data.FeaturedSourceId.Off))) })
        neutralArtwork(labelOverrides)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            currentScenario = scenario
            compose.waitUntil(10_000) {
                compose.onAllNodes(SemanticsMatcher("visible app or settings") { node ->
                    node.config.getOrNull(SemanticsProperties.TestTag)?.let { it.startsWith("app:") || it == "settings-tile" } == true
                }, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.settle(); block(scenario)
            assertEquals("No process/root actions", 0, app.processAttempts.get())
            assertNull("No services", shadowOf(app).nextStartedService)
        }
    }

    private fun back() {
        currentScenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.settle()
    }

    // TV controls intentionally have no touch click handler. Focus then send an actual OK key.
    private fun SemanticsNodeInteraction.activate() {
        performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForIdle()
        compose.press(Button.Select)
        compose.settle()
    }

    private fun clickLabel(label: String) = compose.onNodeWithContentDescription(label).activate()

    private fun assertTextFits(label: String) {
        compose.onAllNodesWithText(label).onLast().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
            val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            assertTrue(read(layouts))
            assertTrue("Text layout exists", layouts.isNotEmpty())
            assertFalse("Truncated German label: $label", layouts.last().hasVisualOverflow)
        }
    }

    private fun settings(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity {
            it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SETTINGS))
            it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SETTINGS))
        }
        compose.settle()
    }

    private fun capture(name: String) {
        // Optional real Robolectric render export, never changes checked-in screenshot baselines.
        val directory = System.getenv("TVHOME_PREVIEW_SCREENSHOTS") ?: return
        compose.settle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        java.io.File(directory).mkdirs()
        java.io.File(directory, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun neutralArtwork(labels: Map<String, String> = emptyMap()) {
        val pm = shadowOf(app.packageManager)
        val names = listOf("Kino", "Mediathek", "Serien", "Musik", "Bibliothek", "Sammlung", "Filme",
            "Konzerte", "Podcasts", "Live", "Player", "Optionen", "Werkzeuge", "Dateien")
        TvHarness.apps.keys.forEachIndexed { index, pkg ->
            val component = android.content.ComponentName(pkg, "$pkg.Main")
            val info = app.packageManager.getActivityInfo(component, 0)
            info.nonLocalizedLabel = labels[pkg] ?: names[index]
            info.applicationInfo.nonLocalizedLabel = labels[pkg] ?: names[index]
            pm.addOrUpdateActivity(info)
            pm.addIntentFilterForActivity(component, android.content.IntentFilter(android.content.Intent.ACTION_MAIN).apply {
                addCategory(android.content.Intent.CATEGORY_LEANBACK_LAUNCHER)
            })
            val bitmap = android.graphics.Bitmap.createBitmap(320, 180, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.shader = android.graphics.LinearGradient(0f, 0f, 320f, 180f,
                android.graphics.Color.HSVToColor(floatArrayOf(index * 25f + 180f, 0.40f, 0.48f)),
                android.graphics.Color.HSVToColor(floatArrayOf(index * 25f + 210f, 0.65f, 0.21f)), android.graphics.Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 320f, 180f, paint)
            paint.shader = null; paint.color = android.graphics.Color.rgb(219, 232, 243)
            paint.style = android.graphics.Paint.Style.STROKE; paint.strokeWidth = 3f
            canvas.drawRoundRect(132f, 38f, 188f, 78f, 10f, 10f, paint)
            canvas.drawLine(148f, 86f, 172f, 86f, paint)
            paint.style = android.graphics.Paint.Style.FILL; paint.textAlign = android.graphics.Paint.Align.CENTER
            paint.typeface = android.graphics.Typeface.create("sans-serif-medium", 0); paint.textSize = 22f
            canvas.drawText(names[index], 160f, 132f, paint)
            pm.addDrawableResolution(pkg, info.banner, android.graphics.drawable.BitmapDrawable(app.resources, bitmap))
        }
    }

    private fun assertDockBounds() {
        val dock = compose.onNodeWithTag("premium-dock").fetchSemanticsNode().boundsInRoot
        val clock = compose.onNodeWithTag("home-clock").fetchSemanticsNode().boundsInRoot
        assertTrue("Clock does not collide with dock", clock.bottom < dock.top)
        val toolbar = compose.onNodeWithTag("premium-search").fetchSemanticsNode().boundsInRoot
        assertTrue("Clock clears toolbar", clock.top >= toolbar.bottom)
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue(dock.bottom < root.bottom)
        compose.onAllNodes(SemanticsMatcher("app tile") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("app:") == true
        }, useUnmergedTree = true).fetchSemanticsNodes().forEach { tile ->
            val box = tile.boundsInRoot
            val dx = box.width * 0.04f; val dy = box.height * 0.04f
            assertTrue("Focus scale stays inside dock: tile=$box dock=$dock", box.left - dx >= dock.left && box.right + dx <= dock.right &&
                box.top - dy >= dock.top && box.bottom + dy <= dock.bottom)
        }
    }

    @Test fun remoteSettingsKeyOpensOnlyPrivateDevelopmentSettings() = home { scenario ->
        settings(scenario)
        compose.onNodeWithText("Einstellungen").assertExists()
        compose.onNodeWithText("M3 · Development-Version für die getrennte Installation.").assertDoesNotExist()
        compose.onNodeWithText("Darstellung: Dunkel").assertExists()
        compose.onNodeWithText("Uninstall").assertDoesNotExist()
        compose.onNodeWithText("AirPlay").assertDoesNotExist()
        compose.onNodeWithText("Make VITRE your Home").assertDoesNotExist()
        capture("einstellungen-dunkel")
    }

    @Test fun germanHomeAndContextMenuEvenOnEnglishSystem() = home {
        compose.onNodeWithTag("home-clock").assertExists()
        compose.onNodeWithText("Deine Apps. Dein Zuhause.").assertDoesNotExist()
        compose.onNodeWithText("09:41").assertExists()
        capture("startseite-dunkel")
        compose.press(Button.Menu); compose.settle()
        compose.onNodeWithText("Startseite bearbeiten").assertExists()
        compose.onNodeWithText("Verschieben nach …").assertExists()
        compose.onNodeWithText("Ausblenden").assertExists()
        compose.onNodeWithText("Edit Home Screen").assertDoesNotExist()
        compose.onNodeWithText("App Info").assertDoesNotExist()
        compose.onNodeWithText("Uninstall").assertDoesNotExist()
        assertTextFits("Startseite bearbeiten")
        assertTextFits("Verschieben nach …")
        capture("app-menue")
        clickLabel("Startseite bearbeiten")
        compose.onNodeWithTag("move-help").assertExists()
        capture("apps-sortieren")
        back()
    }

    @Test fun dpadMovesBetweenTilesAndRowsWithoutLosingFocus() = home {
        val first = compose.focused()
        assertTrue(first.orEmpty().startsWith("app:"))
        compose.press(Button.Right)
        assertNotEquals(first, compose.focused())
        compose.press(Button.Left)
        assertEquals(first, compose.focused())
        compose.press(Button.Down); assertNotNull(compose.focused())
        compose.press(Button.Up); assertNotNull(compose.focused())
        compose.press(Button.Down); assertNotNull(compose.focused())
        compose.focusTag(first!!)
        compose.press(Button.Menu); compose.settle()
        compose.press(Button.Down, Button.Up); assertNotNull(compose.focused())
        back()
        assertEquals(first, compose.focused())
    }

    @Test fun selectedAppLaunchesOnceAndHomeResumesWithoutPrivilegedActions() = home { scenario ->
        while (shadowOf(app).nextStartedActivity != null) Unit
        val selected = compose.focused()!!.removePrefix("app:")
        assertNotNull("Fixture has a real resolvable leanback intent: $selected", app.packageManager.getLeanbackLaunchIntentForPackage(selected))
        val probe = dev.glasslauncher.system.NoticeProbe(app)
        dev.glasslauncher.system.RemoteNotice.overlayHostForTest = probe.host
        scenario.onActivity { activity ->
            val vm = androidx.lifecycle.ViewModelProvider(activity)[HomeModel::class.java]
            assertSame("UI ViewModel belongs to the guarded application", app, vm.getApplication<android.app.Application>())
        }
        scenario.onActivity {
            it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
            it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
        }
        compose.settle()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue("App click reaches HomeModel: $selected / ${config.recentApps}", selected in config.recentApps)
        compose.waitUntil(10_000) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
            assertNull("No launch failure notice", probe.latestOrNull())
            shadowOf(app).peekNextStartedActivity() != null
        }
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(selected, intent.component?.packageName ?: intent.`package`)
        assertNull("Exactly one activity launch", shadowOf(app).nextStartedActivity)
        scenario.moveToState(Lifecycle.State.CREATED); scenario.moveToState(Lifecycle.State.RESUMED)
        compose.settle()
        compose.onNodeWithTag("home-clock").assertExists()
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun themeMotionGlassTextAndWallpaperAreSavedOnlyInOwnConfig() = home { scenario ->
        settings(scenario)
        compose.onNodeWithTag("development-theme").activate()
        compose.waitUntil { config.theme == ThemeMode.Light }
        compose.onNodeWithTag("development-motion").activate()
        compose.waitUntil { config.reduceMotion == Auto.On }
        compose.onNodeWithTag("development-glass").activate()
        compose.waitUntil { config.reduceTransparency }
        compose.onNodeWithTag("development-text-size").activate()
        compose.waitUntil { config.textScale > 1f }
        compose.onNodeWithTag("development-scene").activate()
        compose.waitUntil { config.homeScene == "morning" }
        compose.settle()
        compose.onNodeWithText("Darstellung: Hell").assertExists()
        compose.onNodeWithText("Animationen: Reduziert").assertExists()
        capture("einstellungen-hell-gross")
        back()
        settings(scenario)
        compose.onNodeWithText("Textgröße: Groß").assertExists()
        assertEquals("io.github.ordondawid2004del.tvhome.dev", app.packageName)
    }

    @Test fun appMenuCreatesSingleGermanFolderWithDone() = home {
        compose.press(Button.Menu); compose.settle()
        clickLabel("Verschieben nach …"); compose.settle()
        clickLabel("Neuer Ordner"); compose.settle()
        compose.onNodeWithText("Ordner benennen").assertExists()
        clickLabel("Fertig"); compose.settle()
        compose.waitUntil { config.folders.size == 1 }
        assertEquals("Neuer Ordner", config.folders.single().name)
        assertEquals(1, config.folders.single().apps.size)
    }

    @Test fun folderRemovalOpensOnCancelAndBackKeepsItsApps() = home({ it.copy(textScale = 1.15f, folders = listOf(Folder("test", "Mediathek", listOf("org.jellyfin.androidtv")))) }) {
        compose.onNodeWithTag("all-apps").activate()
        compose.focusTag("folder:test"); compose.press(Button.Menu); compose.settle()
        compose.onNodeWithText("Umbenennen").assertExists()
        clickLabel("Ordner entfernen"); compose.settle()
        compose.onNodeWithText("„Mediathek“ entfernen?").assertExists()
        compose.onNodeWithText("Abbrechen").assertExists()
        assertTextFits("Ordner entfernen")
        assertTextFits("Abbrechen")
        capture("ordner-bestaetigung")
        compose.press(Button.Select); compose.settle()
        assertEquals("test", config.folders.single().id)
        assertTrue(config.folders.single().apps.contains("org.jellyfin.androidtv"))
    }

    @Test fun folderCanOpenAndRenameDialogBackReturnsFocus() = home({ it.copy(folders = listOf(Folder("test", "Mediathek", listOf("org.jellyfin.androidtv")))) }) {
        compose.onNodeWithTag("all-apps").activate()
        compose.focusTag("folder:test"); compose.press(Button.Select); compose.settle()
        compose.onNodeWithTag("folder-title").activate(); compose.settle()
        compose.onNodeWithText("Ordner umbenennen").assertExists()
        back()
        compose.onNodeWithTag("folder-panel").assertExists()
        back()
        assertEquals("folder:test", compose.focused())
    }

    @Test fun hidingAnAppOffersRestoreInSettings() = home { scenario ->
        val pkg = compose.focused()!!.removePrefix("app:")
        compose.press(Button.Menu); compose.settle()
        clickLabel("Ausblenden"); compose.settle()
        compose.waitUntil { pkg in config.hidden }
        assertNotNull(compose.focused())
        settings(scenario)
        clickLabel("Ausgeblendete Apps wieder anzeigen"); compose.settle()
        compose.waitUntil { config.hidden.isEmpty() }
    }

    @Test fun emptyHomeExplainsHowToRestoreAppsAndSettingsStayReachable() = home({ it.copy(hidden = TvHarness.apps.keys) }) { scenario ->
        compose.onNodeWithText("Keine Apps sichtbar").assertExists()
        settings(scenario)
        clickLabel("Ausgeblendete Apps wieder anzeigen"); compose.settle()
        back()
        compose.onNodeWithText("Keine Apps sichtbar").assertDoesNotExist()
        assertTrue(config.hidden.isEmpty())
    }

    @Test fun searchShowsOnlyVisibleInstalledAppsAndBackReturnsHome() = home({ it.copy(hidden = setOf("com.netflix.ninja")) }) {
        compose.onNodeWithTag("premium-search").activate(); compose.settle()
        capture("app-suche")
        compose.onNodeWithText("Installierte Apps suchen").assertExists()
        compose.onNodeWithTag("search-app:com.netflix.ninja").assertDoesNotExist()
        compose.onNodeWithTag("search-app:com.amazon.firetv.youtube").assertExists()
        compose.onNodeWithTag("development-search-query").activate(); compose.settle()
        compose.onNodeWithText("Suchbegriff").assertExists()
        clickLabel("Leer, Bearbeiten")
        compose.onNodeWithTag("text-input").performTextInput("zzzz-unbekannt")
        compose.onNodeWithTag("text-input").performImeAction()
        compose.settle()
        compose.onNodeWithText("Keine Apps gefunden").assertExists()
        clickLabel("Suche leeren")
        compose.onNodeWithTag("search-app:com.amazon.firetv.youtube").assertExists()
        back()
        compose.onNodeWithTag("home-clock").assertExists()
    }

    @Test fun backFromHomeFinishesOnlyThisActivity() = home { scenario ->
        back()
        // Robolectric records finish(), but ActivityScenario stays RESUMED in this setup.
        // Assert the real Activity finish request; do not claim an OS lifecycle/device proof.
        scenario.onActivity { assertTrue("Back requests finish of this Activity", it.isFinishing) }
    }

    @Test fun failedAppLaunchShowsGermanNoticeWithoutSystemActions() = home {
        val probe = dev.glasslauncher.system.NoticeProbe(app)
        dev.glasslauncher.system.RemoteNotice.overlayHostForTest = probe.host
        val store = androidx.lifecycle.ViewModelStore()
        try {
            val model = androidx.lifecycle.ViewModelProvider(store,
                androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(app))[HomeModel::class.java]
            currentScenario.onActivity {
                model.launch(dev.glasslauncher.apps.AppEntry("missing.tvhome.app", "Beispiel-App",
                    android.content.ComponentName("missing.tvhome.app", "missing.tvhome.app.Main")))
            }
            compose.waitUntil(10_000) {
                shadowOf(android.os.Looper.getMainLooper()).idle()
                probe.latestOrNull() != null
            }
            assertEquals("Beispiel-App konnte nicht geöffnet werden.", probe.latest())
        } finally { store.clear() }
        assertEquals("Netflix konnte nicht geöffnet werden.", app.getString(R.string.tvh_open_failed, "Netflix"))
        assertEquals("Zurück: Menü schließen · Home behält seine bisherige Funktion", app.getString(R.string.tvh_back_hint))
        assertEquals("Neuer Ordner", app.getString(R.string.tvh_new_folder))
    }

    @Test fun sceneScheduleHonoursBoundariesAndUnknownSettings() {
        assertEquals(HomeScene.Night, HomeScene.at("auto", 5))
        assertEquals(HomeScene.Morning, HomeScene.at("auto", 6))
        assertEquals(HomeScene.Morning, HomeScene.at("auto", 15))
        assertEquals(HomeScene.Evening, HomeScene.at("auto", 16))
        assertEquals(HomeScene.Evening, HomeScene.at("auto", 20))
        assertEquals(HomeScene.Night, HomeScene.at("auto", 21))
        assertEquals(HomeScene.Morning, HomeScene.at("old-unknown", 8))
        assertEquals(HomeScene.Night, HomeScene.at("night", 8))
    }

    @Test fun germanDateAndTwelveAndTwentyFourHourClockUseLocalTime() {
        val millis = java.time.Instant.parse("2026-10-07T22:05:00Z").toEpochMilli()
        val berlin = java.time.ZoneId.of("Europe/Berlin")
        assertEquals("00:05", homeTime(millis, true, berlin).clock)
        assertEquals("12:05 AM", homeTime(millis, false, berlin).clock)
        assertEquals("Donnerstag, 8. Oktober", homeTime(millis, true, berlin).date)
        assertEquals("22:05", homeTime(millis, true, java.time.ZoneOffset.UTC).clock)
    }

    @Test fun scenesDecodeWithinMemoryLimitAndMissingOrInvalidDataFallBack() {
        kotlinx.coroutines.runBlocking {
            HomeScene.entries.forEach { scene ->
                val bitmap = SceneImages.load(app, scene)!!
                assertEquals(1920, bitmap.width); assertEquals(1080, bitmap.height)
                assertTrue(bitmap.allocationByteCount <= 1920 * 1080 * 4); bitmap.recycle()
                val small = SceneImages.load(app, scene, 8)!!
                assertTrue(small.width <= 240 && small.height <= 135); small.recycle()
            }
        }
        assertNull(SceneImages.decode { throw java.io.FileNotFoundException("fixture") })
        assertNull(SceneImages.decode { java.io.ByteArrayInputStream(byteArrayOf(1, 2, 3)) to 1 })
    }

    @Test fun morningHomeHasOneCompleteDockAndNoDevelopmentChrome() = home({ it.copy(homeScene = "morning") }) {
        compose.waitUntil { compose.onAllNodesWithTag("scene:morning").fetchSemanticsNodes().isNotEmpty() }
        assertDockBounds()
        compose.onNodeWithText("M2 · ENTWICKLUNGSVORSCHAU").assertDoesNotExist()
        compose.onNodeWithText("Version 0.3.0-m1-dev").assertDoesNotExist()
        assertEquals(6, compose.onAllNodes(SemanticsMatcher("tile") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("app:") == true
        }, useUnmergedTree = true).fetchSemanticsNodes().size)
        capture("startseite-morgen")
    }

    @Test fun eveningHomeRendersWithoutClockOrDockCollisions() = home({ it.copy(homeScene = "evening") }) {
        compose.waitUntil { compose.onAllNodesWithTag("scene:evening").fetchSemanticsNodes().isNotEmpty() }
        assertDockBounds(); capture("startseite-abend")
    }

    @Test fun nightHomeRendersWithoutClockOrDockCollisions() = home({ it.copy(homeScene = "night") }) {
        compose.waitUntil { compose.onAllNodesWithTag("scene:night").fetchSemanticsNodes().isNotEmpty() }
        assertDockBounds(); capture("startseite-nacht")
    }

    @Test fun lightHomeAndMenusHaveReadableSeparateSurfaces() = home({ it.copy(theme = ThemeMode.Light, homeScene = "morning") }) {
        assertDockBounds(); capture("startseite-hell")
        compose.press(Button.Menu); compose.settle(); capture("app-menue-hell")
        assertTextFits("Startseite bearbeiten")
        compose.onNodeWithTag("premium-dock").assertDoesNotExist()
        back(); compose.onNodeWithTag("premium-search").activate()
        compose.onNodeWithTag("home-clock").assertDoesNotExist()
        capture("suche-hell")
    }

    @Test fun allAppsAreReachableAndBackRestoresDockAction() = home {
        compose.onNodeWithTag("all-apps").activate()
        compose.onNodeWithTag("all-apps-grid").assertExists()
        compose.press(Button.Right, Button.Down); assertNotNull(compose.focused())
        capture("alle-apps")
        back(); compose.onNodeWithTag("premium-dock").assertExists()
        assertEquals("all-apps", compose.focused())
    }

    @Test fun scenePreviewsAndAutomaticChoicePersist() = home { scenario ->
        settings(scenario)
        compose.onNodeWithTag("choose-scene:night").activate()
        compose.waitUntil { config.homeScene == "night" }
        compose.onNodeWithTag("scene-preview").assertExists()
        capture("szenenwahl")
        compose.onNodeWithTag("development-scene").activate()
        compose.waitUntil { config.homeScene == "auto" }
        compose.onNodeWithTag("development-clock").activate()
        compose.waitUntil { !config.clock24h }
        back(); compose.onNodeWithText("9:41 AM").assertExists()
    }

    @Test fun infoIsOnlyShownAfterOpeningInfo() = home { scenario ->
        settings(scenario)
        compose.onNodeWithTag("development-info").activate()
        compose.onNodeWithText("M3 · Development-Version für die getrennte Installation.").assertExists()
        back(); compose.onNodeWithTag("development-theme").assertExists()
    }

    @Test fun emptyLightHomeAndAllAppsRemainNavigable() = home({ it.copy(theme = ThemeMode.Light, hidden = TvHarness.apps.keys) }) {
        compose.onNodeWithText("Keine Apps sichtbar").assertExists()
        capture("leerzustand-hell")
        compose.onNodeWithTag("all-apps").activate()
        compose.onNodeWithContentDescription("Zurück").activate()
        compose.onNodeWithTag("premium-dock").assertExists()
    }

    @Test fun moveHelpIsOutsideDockAndActuallyReorders() = home {
        val first = compose.focused()!!
        compose.press(Button.Menu); compose.settle(); clickLabel("Startseite bearbeiten")
        val before = config.dock
        val help = compose.onNodeWithTag("move-help").fetchSemanticsNode().boundsInRoot
        val dock = compose.onNodeWithTag("premium-dock").fetchSemanticsNode().boundsInRoot
        assertTrue(help.bottom <= dock.top)
        compose.press(Button.Right, Button.Select); compose.settle()
        compose.waitUntil { config.dock != before }
        assertEquals(first, compose.focused())
        compose.onNodeWithTag("move-help").assertDoesNotExist()
    }

    @Config(qualifiers = "en-rUS-w640dp-h360dp-land-television-xhdpi")
    @Test
    fun smallerTvLayoutKeepsClockAndDockOnScreen() = home({ it.copy(homeScene = "night") }) {
        assertDockBounds(); capture("startseite-720p")
    }

    @Test fun installedBannerPrecedesBuiltinArtAndIcon() {
        TvHarness.setUp(featured = false); neutralArtwork()
        val tile = dev.glasslauncher.apps.TileArt(app, dev.glasslauncher.apps.IconPacks(app), null)
        val entry = dev.glasslauncher.apps.AppEntry("com.netflix.ninja", "Kino", android.content.ComponentName("com.netflix.ninja", "com.netflix.ninja.Main"))
        assertEquals("banner", tile.installedArtwork(entry).second)
        val loaded = kotlinx.coroutines.runBlocking { tile.loadTile(dev.glasslauncher.apps.TileSpec(entry, null, null)) }
        val pixels = loaded.image.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
        val color = pixels.getPixel(pixels.width / 2, pixels.height / 2)
        assertTrue("Neutral installed banner, not Netflix red", android.graphics.Color.blue(color) >= android.graphics.Color.red(color))
        pixels.recycle()
    }

    @Test fun declaredIconIsUsedWhenBannerIsMissing() {
        val pkg = "tvhome.fixture.icon"
        val pm = shadowOf(app.packageManager)
        val application = android.content.pm.ApplicationInfo().apply { packageName = pkg; icon = 12345 }
        pm.installPackage(android.content.pm.PackageInfo().apply { packageName = pkg; applicationInfo = application })
        val component = android.content.ComponentName(pkg, "$pkg.Main")
        pm.addOrUpdateActivity(android.content.pm.ActivityInfo().apply { packageName = pkg; name = component.className; applicationInfo = application; icon = 12345 })
        pm.addDrawableResolution(pkg, 12345, android.graphics.drawable.ColorDrawable(android.graphics.Color.CYAN))
        val tile = dev.glasslauncher.apps.TileArt(app, dev.glasslauncher.apps.IconPacks(app), null)
        val entry = dev.glasslauncher.apps.AppEntry(pkg, "Icon", component)
        assertEquals("icon", tile.installedArtwork(entry).second)
        val loaded = kotlinx.coroutines.runBlocking { tile.loadTile(dev.glasslauncher.apps.TileSpec(entry, null, null)) }
        assertEquals(340, loaded.image.width)
    }

    @Test fun missingArtworkUsesNeutralTileAndSharesBoundedCache() {
        val entry = dev.glasslauncher.apps.AppEntry("missing.fixture", "Fehlendes Bild", android.content.ComponentName("missing.fixture", "Main"))
        val tile = dev.glasslauncher.apps.TileArt(app, dev.glasslauncher.apps.IconPacks(app), null)
        assertEquals("fallback", tile.installedArtwork(entry).second)
        val spec = dev.glasslauncher.apps.TileSpec(entry, null, null)
        kotlinx.coroutines.runBlocking {
            val first = tile.loadTile(spec)
            assertSame(first, tile.loadTile(spec))
            assertEquals(1, tile.rendered)
            assertEquals(340, first.image.width); assertEquals(204, first.image.height)
        }
    }

    @Test fun lightFolderAndConfirmationKeepGermanTextReadable() = home({ it.copy(theme = ThemeMode.Light,
        folders = listOf(Folder("test", "Mediathek", listOf("org.jellyfin.androidtv")))) }) {
        compose.onNodeWithTag("all-apps").activate()
        compose.focusTag("folder:test"); compose.press(Button.Select); compose.settle()
        capture("ordner-hell"); compose.onNodeWithTag("folder-panel").assertExists()
        back(); compose.focusTag("folder:test"); compose.press(Button.Menu); compose.settle()
        clickLabel("Ordner entfernen"); assertTextFits("Ordner entfernen"); assertTextFits("Abbrechen")
        capture("ordnerdialog-hell")
        back(); assertTrue(config.folders.isNotEmpty())
    }

    @Test fun longFolderNameAndLargeTextDoNotClipActions() = home({ it.copy(textScale = 1.15f,
        folders = listOf(Folder("long", "Eine außerordentlich lange Sammlung meiner Lieblingsfilme und Serien", listOf("org.jellyfin.androidtv")))) },
        labelOverrides = mapOf("com.netflix.ninja" to "Eine besonders lange Beispiel-App für Filme, Serien und persönliche Favoriten")) {
        compose.onNodeWithTag("app:com.netflix.ninja").assertContentDescriptionEquals("Eine besonders lange Beispiel-App für Filme, Serien und persönliche Favoriten")
        assertDockBounds(); capture("startseite-langer-appname")
        compose.onNodeWithTag("all-apps").activate()
        compose.focusTag("folder:long"); compose.press(Button.Menu); compose.settle()
        assertTextFits("Umbenennen"); assertTextFits("Ordner entfernen")
        capture("langer-name-menue")
        back(); assertEquals("folder:long", compose.focused())
    }

    @Test fun textInputUsesItsOwnPanelAndBackPreservesSearch() = home {
        compose.onNodeWithTag("premium-search").activate()
        compose.onNodeWithTag("development-search-query").activate()
        clickLabel("Leer, Bearbeiten")
        compose.onNodeWithTag("text-input").performTextInput("Kino")
        compose.onNodeWithTag("premium-dock").assertDoesNotExist()
        compose.onNodeWithTag("home-clock").assertDoesNotExist()
        capture("suche-texteingabe")
        compose.onNodeWithTag("text-input").performImeAction(); compose.settle()
        compose.onNodeWithTag("search-app:com.netflix.ninja").assertExists()
        back(); assertEquals("premium-search", compose.focused())
    }

    @Test fun sceneThumbnailsHaveUnclippedGermanLabels() = home { scenario ->
        settings(scenario)
        for (name in listOf("Morgen", "Abend", "Nacht")) assertTextFits(name)
    }

    @Test fun longOkOpensContextMenuWithoutLaunchingApp() = home { scenario ->
        while (shadowOf(app).nextStartedActivity != null) Unit
        scenario.onActivity {
            val now = android.os.SystemClock.uptimeMillis()
            it.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0))
            it.dispatchKeyEvent(KeyEvent(now, now + 600, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 8))
            it.dispatchKeyEvent(KeyEvent(now, now + 620, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0))
        }
        compose.settle()
        compose.onNodeWithText("Startseite bearbeiten").assertExists()
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun oldConfigDefaultsAndManualSceneRoundTrip() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val old = json.decodeFromString(dev.glasslauncher.data.LauncherConfig.serializer(), "{}")
        assertEquals("auto", old.homeScene)
        val encoded = json.encodeToString(dev.glasslauncher.data.LauncherConfig.serializer(), old.copy(homeScene = "night"))
        assertEquals("night", json.decodeFromString(dev.glasslauncher.data.LauncherConfig.serializer(), encoded).homeScene)
    }

    @Test fun clockAndSceneRefreshOnResume() = home({ it.copy(homeScene = "morning") }) { scenario ->
        compose.waitUntil { compose.onAllNodesWithTag("scene:morning").fetchSemanticsNodes().isNotEmpty() }
        scenario.moveToState(Lifecycle.State.STARTED)
        // Paused activities are deliberately absent from ComposeTestRule's active-root registry.
        // Check the actual lifecycle here, then rendered scene/time after resume; no fake GC claim.
        assertEquals(Lifecycle.State.STARTED, scenario.state)
        dev.glasslauncher.widgets.WallClock.now = { java.time.Instant.parse("2026-10-08T14:22:00Z").toEpochMilli() }
        scenario.moveToState(Lifecycle.State.RESUMED); compose.settle()
        compose.onNodeWithText("14:22").assertExists()
        compose.onNodeWithText("Donnerstag, 8. Oktober").assertExists()
        compose.waitUntil { compose.onAllNodesWithTag("scene:morning").fetchSemanticsNodes().isNotEmpty() }
    }

    @Config(qualifiers = "en-rUS-w960dp-h240dp-land-television-xhdpi")
    @Test fun textEntryRemainsUsableWithKeyboardSizedWindowReduction() = home {
        // Simulates the visible height after window resize, not a rendered system keyboard.
        compose.onNodeWithTag("premium-search").activate()
        compose.onNodeWithTag("development-search-query").activate()
        clickLabel("Leer, Bearbeiten")
        val field = compose.onNodeWithTag("text-input").fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue(field.top >= root.top && field.bottom <= root.bottom)
        compose.onNodeWithTag("text-input").performTextInput("Kino")
        compose.onNodeWithTag("text-input").performImeAction(); compose.settle()
        compose.onNodeWithTag("search-app:com.netflix.ninja").assertExists()
        back(); compose.onNodeWithTag("premium-search").assertIsFocused()
    }
}
