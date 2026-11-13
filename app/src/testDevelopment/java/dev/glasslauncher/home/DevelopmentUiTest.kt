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
    private val app get() = RuntimeEnvironment.getApplication() as GuardedDevelopmentApplication
    private lateinit var currentScenario: ActivityScenario<MainActivity>
    private val config get() = app.app.config.config.value

    private fun home(transform: (dev.glasslauncher.data.LauncherConfig) -> dev.glasslauncher.data.LauncherConfig = { it },
        block: (ActivityScenario<MainActivity>) -> Unit) {
        TvHarness.setUp(featured = false, config = { transform(it.copy(
            clock24h = true, background = dev.glasslauncher.data.BackgroundMode.Wallpaper,
            featured = dev.glasslauncher.data.FeaturedConfig(source = dev.glasslauncher.data.FeaturedSourceId.Off))) })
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

    @Test fun remoteSettingsKeyOpensOnlyPrivateDevelopmentSettings() = home { scenario ->
        settings(scenario)
        compose.onNodeWithText("TV Home – Entwicklung").assertExists()
        compose.onNodeWithText("Darstellung: Dunkel").assertExists()
        compose.onNodeWithText("Uninstall").assertDoesNotExist()
        compose.onNodeWithText("AirPlay").assertDoesNotExist()
        compose.onNodeWithText("Make VITRE your Home").assertDoesNotExist()
        capture("einstellungen-dunkel")
    }

    @Test fun germanHomeAndContextMenuEvenOnEnglishSystem() = home {
        compose.onNodeWithText("TV Home").assertExists()
        compose.onNodeWithText("Deine Apps. Dein Zuhause.").assertExists()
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
        compose.onNodeWithText("Sortieren").assertExists()
        compose.onNodeWithText("Fertig").assertExists()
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
        compose.press(Button.Menu); compose.settle()
        compose.press(Button.Down, Button.Up); assertNotNull(compose.focused())
        back()
        assertEquals(first, compose.focused())
    }

    @Test fun selectedAppLaunchesOnceAndHomeResumesWithoutPrivilegedActions() = home { scenario ->
        while (shadowOf(app).nextStartedActivity != null) Unit
        val selected = compose.focused()!!.removePrefix("app:")
        compose.press(Button.Select); compose.settle()
        compose.waitUntil(10_000) { shadowOf(app).peekNextStartedActivity() != null }
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(selected, intent.component?.packageName ?: intent.`package`)
        assertNull("Exactly one activity launch", shadowOf(app).nextStartedActivity)
        scenario.moveToState(Lifecycle.State.CREATED); scenario.moveToState(Lifecycle.State.RESUMED)
        compose.settle()
        compose.onNodeWithText("TV Home").assertExists()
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

    @Test fun folderRemovalOpensOnCancelAndBackKeepsItsApps() = home({ it.copy(textScale = 1.15f, folders = listOf(Folder("test", "Mediathek", listOf("org.jellyfin.androidtv")))) }) {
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
        compose.press(Button.Up, Button.Left, Button.Select); compose.settle()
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
        compose.onNodeWithText("TV Home").assertExists()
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
}
