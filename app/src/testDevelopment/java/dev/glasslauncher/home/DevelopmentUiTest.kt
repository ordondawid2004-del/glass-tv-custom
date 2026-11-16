package dev.glasslauncher.home

import android.view.KeyEvent
import androidx.activity.compose.setContent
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

    private fun openSearch() {
        // Glass deliberately enters its chrome group at the clock. Exercise the real Left key to search.
        compose.onNodeWithTag("status-pill").performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForIdle(); compose.press(Button.Left)
        compose.onNodeWithTag("status-search").assertIsFocused()
        compose.press(Button.Select); compose.settle()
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

    private fun neutralArtwork(labels: Map<String, String> = emptyMap()) = GlassReviewFixture.install(app, labels)

    private fun assertDockBounds() {
        val tray = compose.onNodeWithTag("tray").fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("Glass tray stays on screen: $tray / $root", tray.top >= root.top && tray.bottom <= root.bottom)
        val dock = compose.onNodeWithTag("dock").fetchSemanticsNode().boundsInRoot
        assertTrue(dock.top >= tray.top && dock.bottom <= tray.bottom)
        compose.onNodeWithTag("status-search").assertExists()
        compose.onNodeWithTag("premium-dock").assertDoesNotExist()
        compose.onNodeWithTag("home-clock").assertDoesNotExist()
        compose.onNodeWithTag("all-apps-grid").assertDoesNotExist()
    }

    @Test fun remoteSettingsKeyOpensOnlyPrivateDevelopmentSettings() = home { scenario ->
        settings(scenario)
        compose.onAllNodesWithText("Einstellungen").onLast().assertIsDisplayed()
        compose.onNodeWithText("M3.2 · Glass-Oberfläche für die getrennte Installation.").assertDoesNotExist()
        compose.onNodeWithText("Darstellung: Dunkel").assertExists()
        compose.onNodeWithText("Uninstall").assertDoesNotExist()
        compose.onNodeWithText("AirPlay").assertDoesNotExist()
        compose.onNodeWithText("Make VITRE your Home").assertDoesNotExist()
        capture("einstellungen-dunkel")
    }

    @Test fun germanHomeAndContextMenuEvenOnEnglishSystem() = home {
        compose.onNodeWithTag("home").assertExists()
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
        compose.onNodeWithTag("move-banner").assertExists()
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
        compose.onNodeWithTag("home").assertExists()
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
        compose.onNodeWithTag("development-wallpaper").activate()
        compose.waitUntil { config.wallpaperLight.value == "mist" }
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

    @Test fun folderRemovalOpensOnCancelAndBackKeepsItsApps() = home({ it.copy(textScale = 1.15f, folders = listOf(Folder("test", "Beispielordner", listOf("org.jellyfin.androidtv")))) }) {
        compose.press(Button.Down); compose.settle()
        compose.focusTag("folder:test"); compose.press(Button.Menu); compose.settle()
        compose.onNodeWithText("Umbenennen").assertExists()
        clickLabel("Ordner entfernen"); compose.settle()
        compose.onNodeWithText("„Beispielordner“ entfernen?").assertExists()
        compose.onNodeWithText("Abbrechen").assertExists()
        assertTextFits("Ordner entfernen")
        assertTextFits("Abbrechen")
        capture("ordner-bestaetigung")
        compose.press(Button.Select); compose.settle()
        assertEquals("test", config.folders.single().id)
        assertTrue(config.folders.single().apps.contains("org.jellyfin.androidtv"))
    }

    @Test fun folderCanOpenAndRenameDialogBackReturnsFocus() = home({ it.copy(folders = listOf(Folder("test", "Beispielordner", listOf("org.jellyfin.androidtv")))) }) {
        compose.press(Button.Down); compose.settle()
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
        openSearch(); compose.settle()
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
        compose.onNodeWithTag("home").assertExists()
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

    @Test fun developmentUsesGlassArchitectureEvenWithSavedPremiumScene() = home({ it.copy(homeScene = "morning") }) {
        assertDockBounds()
        compose.onNodeWithTag("scene:morning").assertDoesNotExist()
        compose.onNodeWithText("M2 · ENTWICKLUNGSVORSCHAU").assertDoesNotExist()
        compose.onNodeWithText("Version 0.3.0-m1-dev").assertDoesNotExist()
        capture("C-glass-restored-dark")
    }

    @Test fun glassAppHeroUsesInstalledBanner() = home({ it.copy(background = dev.glasslauncher.data.BackgroundMode.Featured) }) {
        val selected = compose.focused()!!.removePrefix("app:")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("top-shelf-app-hero:$selected").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("app-art:$selected").assertExists()
        assertDockBounds()
    }

    @Test fun savedNightSceneDoesNotReplaceGlassBackdrop() = home({ it.copy(homeScene = "night") }) {
        assertDockBounds(); compose.onNodeWithTag("scene:night").assertDoesNotExist()
        capture("C-glass-restored-legacy-config")
    }

    @Test fun lightHomeAndMenusHaveReadableGlassSurfaces() = home({ it.copy(theme = ThemeMode.Light) }) {
        assertDockBounds(); capture("C-glass-restored-light")
        compose.press(Button.Menu); compose.settle(); capture("app-menue-hell")
        assertTextFits("Startseite bearbeiten")
        back(); openSearch()
        compose.onNodeWithText("Installierte Apps suchen").assertExists()
        capture("suche-hell")
    }

    @Test fun originalGridRowsAreReachableAndBackRestoresDock() = home {
        val first = compose.focused()
        compose.press(Button.Down); compose.settle()
        assertNotEquals(first, compose.focused())
        assertNotNull(compose.focused())
        capture("apps-raster")
        back(); assertEquals(first, compose.focused())
        assertDockBounds()
    }

    @Test fun settingsExposeWorkingGlassWallpaperAndClockInsteadOfScenes() = home { scenario ->
        settings(scenario)
        compose.onNodeWithTag("development-scene").assertDoesNotExist()
        compose.onNodeWithTag("scene-preview").assertDoesNotExist()
        compose.onNodeWithTag("development-wallpaper").activate()
        compose.waitUntil { config.wallpaperDark.value == "ember" }
        capture("glass-einstellungen")
        compose.onNodeWithTag("development-clock").activate()
        compose.waitUntil { !config.clock24h }
        back(); compose.onNodeWithText("9:41 AM").assertExists()
    }

    @Test fun infoIsOnlyShownAfterOpeningInfo() = home { scenario ->
        settings(scenario)
        compose.onNodeWithTag("development-info").activate()
        compose.onNodeWithText("M3.2 · Glass-Oberfläche für die getrennte Installation.").assertExists()
        back(); compose.onNodeWithTag("development-theme").assertExists()
    }

    @Test fun emptyLightHomeAndSettingsRemainNavigable() = home({ it.copy(theme = ThemeMode.Light, hidden = TvHarness.apps.keys) }) { scenario ->
        compose.onNodeWithText("Keine Apps sichtbar").assertExists()
        capture("leerzustand-hell")
        settings(scenario); compose.onNodeWithTag("development-theme").assertExists()
        back(); compose.onNodeWithTag("status-search").assertExists()
    }

    @Test fun moveHelpIsOutsideDockAndActuallyReorders() = home {
        val first = compose.focused()!!
        compose.press(Button.Menu); compose.settle(); clickLabel("Startseite bearbeiten")
        val before = config.dock
        val help = compose.onNodeWithTag("move-banner").fetchSemanticsNode().boundsInRoot
        val dock = compose.onNodeWithTag("tray").fetchSemanticsNode().boundsInRoot
        assertTrue("Hints above tray: $help / $dock", help.bottom <= dock.top)
        compose.press(Button.Right, Button.Select); compose.settle()
        compose.waitUntil { config.dock != before }
        assertEquals(first, compose.focused())
        compose.onNodeWithTag("move-banner").assertDoesNotExist()
    }

    @Config(qualifiers = "en-rUS-w640dp-h360dp-land-television-xhdpi")
    @Test
    fun smallerTvLayoutKeepsClockAndDockOnScreen() = home({ it.copy(homeScene = "night") }) {
        assertDockBounds(); capture("startseite-720p")
    }

    @Test fun installedBannerPrecedesBuiltinArtAndIcon() {
        TvHarness.setUp(featured = false); neutralArtwork()
        val tile = dev.glasslauncher.apps.TileArt(app, dev.glasslauncher.apps.IconPacks(app), null)
        val entry = dev.glasslauncher.apps.AppEntry("com.netflix.ninja", "Beispiel-App 01", android.content.ComponentName("com.netflix.ninja", "com.netflix.ninja.Main"))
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
        assertNull("No generic Android icon as app hero", tile.heroArt(entry))
        val spec = dev.glasslauncher.apps.TileSpec(entry, null, null)
        kotlinx.coroutines.runBlocking {
            val first = tile.loadTile(spec)
            assertSame(first, tile.loadTile(spec))
            assertEquals(1, tile.rendered)
            assertEquals(340, first.image.width); assertEquals(204, first.image.height)
        }
    }

    @Test fun lightFolderAndConfirmationKeepGermanTextReadable() = home({ it.copy(theme = ThemeMode.Light,
        folders = listOf(Folder("test", "Beispielordner", listOf("org.jellyfin.androidtv")))) }) {
        compose.press(Button.Down); compose.settle()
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
        compose.press(Button.Down); compose.settle()
        compose.focusTag("folder:long"); compose.press(Button.Menu); compose.settle()
        assertTextFits("Umbenennen"); assertTextFits("Ordner entfernen")
        capture("langer-name-menue")
        back(); assertEquals("folder:long", compose.focused())
    }

    @Test fun textInputUsesItsOwnPanelAndBackPreservesSearch() = home {
        openSearch()
        compose.onNodeWithTag("development-search-query").activate()
        clickLabel("Leer, Bearbeiten")
        compose.onNodeWithTag("text-input").performTextInput("Beispiel-App 01")
        compose.onNodeWithTag("text-input").assertIsFocused()
        capture("suche-texteingabe")
        compose.onNodeWithTag("text-input").performImeAction(); compose.settle()
        compose.onNodeWithTag("search-app:com.netflix.ninja").assertExists()
        back(); assertTrue("Glass returns to the previous app", compose.focused().orEmpty().startsWith("app:"))
    }

    @Test fun glassSettingsLabelsFitAndHeroModeWorks() = home { scenario ->
        settings(scenario)
        listOf("Hintergrundstil: Farben", "Hintergrund: Polarlicht", "Uhr: 24 Stunden").forEach(::assertTextFits)
        compose.onNodeWithTag("development-background").activate()
        compose.waitUntil { config.background == dev.glasslauncher.data.BackgroundMode.Featured }
        back()
        val selected = compose.focused()!!.removePrefix("app:")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("app-art:$selected").fetchSemanticsNodes().isNotEmpty() }
        capture("app-hero")
        settings(scenario)
        compose.onNodeWithTag("development-wallpaper").activate()
        compose.waitUntil { config.background == dev.glasslauncher.data.BackgroundMode.Wallpaper }
        back(); compose.onNodeWithTag("app-art:$selected").assertDoesNotExist()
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

    @Test fun glassClockRefreshesOnResume() = home { scenario ->
        scenario.moveToState(Lifecycle.State.STARTED)
        assertEquals(Lifecycle.State.STARTED, scenario.state)
        dev.glasslauncher.widgets.WallClock.now = { java.time.Instant.parse("2026-10-08T14:22:00Z").toEpochMilli() }
        scenario.moveToState(Lifecycle.State.RESUMED); compose.settle()
        // StatusPill reads the shared minute clock; advancing virtual time reaches its next tick.
        compose.mainClock.advanceTimeBy(60_000); compose.waitForIdle()
        compose.onNodeWithText("14:22").assertExists()
        compose.onNodeWithTag("scene:morning").assertDoesNotExist()
    }

    @Config(qualifiers = "en-rUS-w960dp-h240dp-land-television-xhdpi")
    @Test fun textEntryRemainsUsableWithKeyboardSizedWindowReduction() = home {
        // Simulates the visible height after window resize, not a rendered system keyboard.
        openSearch()
        compose.onNodeWithTag("development-search-query").activate()
        clickLabel("Leer, Bearbeiten")
        val field = compose.onNodeWithTag("text-input").fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue(field.top >= root.top && field.bottom <= root.bottom)
        compose.onNodeWithTag("text-input").performTextInput("Beispiel-App 01")
        compose.onNodeWithTag("text-input").performImeAction(); compose.settle()
        compose.onNodeWithTag("search-app:com.netflix.ninja").assertExists()
        back(); assertTrue(compose.focused().orEmpty().startsWith("app:"))
    }
    @Test fun historicalPremiumHomeComparisonOnly() = home { scenario ->
        scenario.onActivity { activity ->
            val model = androidx.lifecycle.ViewModelProvider(activity)[HomeModel::class.java]
            activity.setContent { PremiumHome(model, kotlinx.coroutines.flow.emptyFlow()) }
        }
        compose.settle()
        compose.onNodeWithTag("premium-dock").assertExists()
        compose.onNodeWithTag("home-clock").assertExists()
        capture("B-m3-premium-home")
    }

    @Test fun nonMediaLauncherAppsAreDynamicallyDiscoveredAndSearchable() {
        val pkg = "example.fixture.vpn" // absent from every production default list
        val pm = shadowOf(app.packageManager)
        val ai = android.content.pm.ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = "Beispiel-VPN" }
        pm.installPackage(android.content.pm.PackageInfo().apply { packageName = pkg; applicationInfo = ai })
        val component = android.content.ComponentName(pkg, "$pkg.Main")
        pm.addOrUpdateActivity(android.content.pm.ActivityInfo().apply {
            packageName = pkg; name = component.className; applicationInfo = ai; nonLocalizedLabel = "Beispiel-VPN"; exported = true
        })
        pm.addIntentFilterForActivity(component, android.content.IntentFilter(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        })
        home {
            openSearch()
            compose.onNodeWithTag("search-app:$pkg").assertExists()
            compose.onNodeWithTag("search-app:$pkg").assertContentDescriptionEquals("Beispiel-VPN")
            compose.onNodeWithTag("search-app:$pkg").activate()
            compose.waitUntil(10_000) { shadowOf(app).peekNextStartedActivity() != null }
            assertEquals(pkg, shadowOf(app).nextStartedActivity.component?.packageName)
        }
    }

    @Test fun longOkOpensSafeAppMenuAndBackRestoresFocus() = home { scenario ->
        val focused = compose.focused()
        scenario.onActivity {
            it.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0))
            it.dispatchKeyEvent(KeyEvent(0, 700, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 1, 0, -1, 0, KeyEvent.FLAG_LONG_PRESS))
            it.dispatchKeyEvent(KeyEvent(0, 800, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0))
        }
        compose.settle(); compose.onNodeWithText("Ausblenden").assertExists()
        back(); assertEquals(focused, compose.focused())
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun blockedHomeRequestsCannotOpenSystemPanels() = home { scenario ->
        val requests = kotlinx.coroutines.flow.MutableSharedFlow<HomeRequest>(extraBufferCapacity = 10)
        scenario.onActivity { activity ->
            val model = androidx.lifecycle.ViewModelProvider(activity)[HomeModel::class.java]
            activity.setContent { HomeScreen(model, requests) }
        }
        compose.settle()
        assertEquals(1, requests.subscriptionCount.value)
        listOf(HomeRequest.AppSwitcher, HomeRequest.TvSettings, HomeRequest.Remotes, HomeRequest.Downloads).forEach { request ->
            assertTrue(requests.tryEmit(request)); compose.settle()
            compose.onNodeWithTag("home").assertExists()
            compose.onNodeWithText("Uninstall").assertDoesNotExist()
            listOf("app-switcher", "tv-settings", "remotes", "downloads").forEach { compose.onNodeWithTag(it).assertDoesNotExist() }
        }
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun reducedMotionDoubleRequestStartsExactlyOneActivity() = home({ it.copy(reduceMotion = Auto.On) }) { scenario ->
        while (shadowOf(app).nextStartedActivity != null) Unit
        scenario.onActivity { activity ->
            val model = androidx.lifecycle.ViewModelProvider(activity)[HomeModel::class.java]
            val entry = model.layout.value.dock.first()
            model.launch(entry); model.launch(entry)
        }
        compose.waitUntil(10_000) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
            shadowOf(app).peekNextStartedActivity() != null
        }
        compose.settle()
        assertNotNull(shadowOf(app).nextStartedActivity)
        assertNull("Pending duplicate request is ignored", shadowOf(app).nextStartedActivity)
        scenario.moveToState(Lifecycle.State.CREATED); scenario.moveToState(Lifecycle.State.RESUMED)
        compose.settle(); compose.onNodeWithTag("home").assertExists()
    }

    @Test fun noSearchResultsRemainGermanAndBackRestoresFocus() = home {
        val prior = compose.focused()
        openSearch(); compose.onNodeWithTag("development-search-query").activate()
        clickLabel("Leer, Bearbeiten")
        compose.onNodeWithTag("text-input").performTextInput("zzzz-keine-app-123")
        compose.onNodeWithTag("text-input").performImeAction(); compose.settle()
        compose.onNodeWithText(app.getString(R.string.tvh_no_results)).assertExists()
        capture("suche-keine-treffer")
        back(); assertEquals(prior, compose.focused())
    }

    @Test fun appearanceSurvivesActivityRecreationAndMenuRemainsUsable() = home { scenario ->
        settings(scenario)
        compose.onNodeWithTag("development-theme").activate()
        compose.onNodeWithTag("development-text-size").activate()
        compose.onNodeWithTag("development-clock").activate()
        compose.waitUntil { config.theme == ThemeMode.Light && config.textScale > 1f && !config.clock24h }
        scenario.recreate(); compose.settle()
        settings(scenario)
        listOf("Darstellung: Hell", "Textgröße: Groß", "Uhr: 12 Stunden").forEach(::assertTextFits)
        capture("einstellungen-neustart")
        back(); compose.onNodeWithTag("home").assertExists()
    }

    @Test fun normalMotionFocusAndMenusRemainStable() = home({ it.copy(reduceMotion = Auto.Off) }) {
        val initial = compose.focused()
        compose.press(Button.Right); compose.settle()
        val next = compose.focused(); assertNotEquals(initial, next)
        capture("app-fokus-animationen-normal")
        compose.press(Button.Menu); compose.settle()
        compose.onNodeWithTag("overlay-top:AppMenu").assertExists()
        back(); assertEquals(next, compose.focused())
        compose.press(Button.Left); compose.settle(); assertEquals(initial, compose.focused())
    }

    @Test fun missingArtworkIsShownAsNeutralFallbackInActualHome() {
        val pkg = "example.fixture.browser"
        val pm = shadowOf(app.packageManager)
        val ai = android.content.pm.ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = "Beispiel-Browser ohne Grafik" }
        pm.installPackage(android.content.pm.PackageInfo().apply { packageName = pkg; applicationInfo = ai })
        val component = android.content.ComponentName(pkg, "$pkg.Main")
        pm.addOrUpdateActivity(android.content.pm.ActivityInfo().apply {
            packageName = pkg; name = component.className; applicationInfo = ai; nonLocalizedLabel = "Beispiel-Browser ohne Grafik"; exported = true
        })
        pm.addIntentFilterForActivity(component, android.content.IntentFilter(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        })
        home({ it.copy(dock = listOf(pkg) + it.dock.take(5)) }) {
            compose.onNodeWithTag("app:$pkg").assertExists()
            compose.onNodeWithTag("app:$pkg").performSemanticsAction(SemanticsActions.RequestFocus)
            compose.settle(); capture("fehlendes-artwork")
            openSearch(); compose.onNodeWithTag("search-app:$pkg").assertExists()
        }
    }

    @Test fun repeatedMenuPressDuringCaptureDoesNotStackDuplicatePanels() = home { scenario ->
        val focused = compose.focused()
        scenario.onActivity { activity ->
            repeat(2) {
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU))
                activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU))
            }
        }
        compose.settle()
        compose.onAllNodesWithTag("overlay-top:AppMenu").assertCountEquals(1)
        back()
        compose.onNodeWithTag("overlay-top:AppMenu").assertDoesNotExist()
        assertEquals(focused, compose.focused())
    }

    @Test fun normalAnimationLaunchHandsOffOnceAndReturnsToHome() = home({ it.copy(reduceMotion = Auto.Off) }) { scenario ->
        val selected = compose.focused()!!.removePrefix("app:")
        while (shadowOf(app).nextStartedActivity != null) Unit
        compose.press(Button.Select)
        compose.settle()
        compose.waitUntil(15_000) {
            shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
            shadowOf(app).peekNextStartedActivity() != null
        }
        assertEquals(selected, shadowOf(app).nextStartedActivity.component?.packageName)
        assertNull(shadowOf(app).nextStartedActivity)
        scenario.moveToState(Lifecycle.State.CREATED); scenario.moveToState(Lifecycle.State.RESUMED)
        compose.settle(); compose.onNodeWithTag("home").assertExists()
    }

    @Test fun warmAppHeroSurvivesActivityRecreation() = home({ it.copy(background = dev.glasslauncher.data.BackgroundMode.Featured) }) { scenario ->
        val selected = compose.focused()!!.removePrefix("app:")
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("app-art:$selected").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("Hero memory cache is populated", HeroCache.app.size > 0)
        scenario.recreate(); compose.settle()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("app-art:$selected").fetchSemanticsNodes().isNotEmpty() }
        capture("app-hero-wiederaufnahme")
    }

    @Test fun fallbackNamesAreDistinctAndRenamesInvalidateDiskArtwork() = kotlinx.coroutines.runBlocking {
        val tile = dev.glasslauncher.apps.TileArt(app, dev.glasslauncher.apps.IconPacks(app), null)
        val entry = dev.glasslauncher.apps.AppEntry("example.missing", "Beispiel-Browser", android.content.ComponentName("example.missing", "Main"), updated = 1L)
        val first = dev.glasslauncher.apps.TileSpec(entry, null, null)
        val renamed = first.copy(app = entry.copy(label = "Beispiel-Dateimanager"))
        assertNotEquals(tile.diskKey(first), tile.diskKey(renamed))
        val a = tile.loadTile(first).image.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
        val b = tile.loadTile(renamed).image.asAndroidBitmap().copy(android.graphics.Bitmap.Config.ARGB_8888, false)
        assertFalse("Real labels make unknown app tiles distinguishable", a.sameAs(b))
        // The lower part contains the label, rather than an otherwise identical blank tile.
        val pixels = IntArray(a.width * 70)
        a.getPixels(pixels, 0, a.width, 0, 125, a.width, 70)
        assertTrue(pixels.any { android.graphics.Color.red(it) > 180 })
        a.recycle(); b.recycle()
    }

}
