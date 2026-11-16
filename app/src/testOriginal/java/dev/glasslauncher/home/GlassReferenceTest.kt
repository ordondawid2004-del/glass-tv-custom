package dev.glasslauncher.home

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.glasslauncher.GlassApp
import dev.glasslauncher.app
import dev.glasslauncher.data.*
import dev.glasslauncher.shots.*
import dev.glasslauncher.system.ProcessBoundary
import dev.glasslauncher.system.Root
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Rendering host only: original Application/Activity system integration is deliberately not started. */
class GlassReferenceApplication : GlassApp() {
    var processAttempts = 0
    override fun onCreate() {
        ReflectionHelpers.setStaticField(Root::class.java, "granted", false)
        ProcessBoundary.factory = { processAttempts++; throw AssertionError("No process in visual reference") }
    }
}

/** Actual Original HomeScreen and materials; no modified copy of HomeScreen, mockup or device. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = GlassReferenceApplication::class, qualifiers = "en-rUS-w960dp-h540dp-land-television-xhdpi")
class GlassReferenceTest {
    @get:Rule val compose = createComposeRule()
    @get:Rule val clock = PinnedClockRule()

    private lateinit var backDispatcher: androidx.activity.OnBackPressedDispatcher

    private fun show(light: Boolean, block: () -> Unit) {
        val app = RuntimeEnvironment.getApplication() as GlassReferenceApplication
        TvHarness.setUp(featured = false, config = { it.copy(clock24h = true,
            background = BackgroundMode.Wallpaper, featured = FeaturedConfig(source = FeaturedSourceId.Off),
            theme = if (light) ThemeMode.Light else ThemeMode.Dark) })
        GlassReviewFixture.install(app)
        // Original prioritises built-in branding. Its existing custom-art seam supplies exactly the same neutral PM banners.
        val icons = TvHarness.apps.keys.associateWith { pkg ->
            val drawable = app.packageManager.getActivityBanner(android.content.ComponentName(pkg, "$pkg.Main")) as android.graphics.drawable.BitmapDrawable
            java.io.File(app.cacheDir, "$pkg.png").also { file -> file.outputStream().use {
                drawable.bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            } }.absolutePath
        }
        runBlocking { app.app.config.update { it.copy(customIcons = icons) } }
        val store = androidx.lifecycle.ViewModelStore()
        try {
            val model = HomeModel(app)
            store.put("reference", model)
            compose.setContent {
                backDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
                HomeScreen(model, kotlinx.coroutines.flow.emptyFlow())
            }
            compose.waitForHome(); compose.settle()
            compose.onNodeWithTag("home").assertExists()
            compose.onNodeWithTag("tray").assertExists()
            compose.onNodeWithTag("premium-dock").assertDoesNotExist()
            assertEquals("app:com.netflix.ninja", compose.focused())
            block()
            assertEquals(0, app.processAttempts)
        } finally { store.clear() }
    }

    private fun capture(name: String) {
        val path = System.getenv("TVHOME_PREVIEW_SCREENSHOTS") ?: return
        compose.settle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        java.io.File(path).mkdirs()
        java.io.File(path, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun originalDarkHomeReference() = show(false) { capture("A-original-glass-dark") }
    @Test fun originalLightHomeReference() = show(true) { capture("A-original-glass-light") }
    @Test fun originalAppMenuReference() = show(false) {
        compose.press(Button.Menu); compose.settle()
        compose.onNodeWithText("Edit Home Screen").assertExists()
        capture("A-original-app-menu")
    }
    @Test fun originalFocusAndMenuStillWorkWithReducedMotion() = show(false) {
        val app = RuntimeEnvironment.getApplication() as GlassReferenceApplication
        runBlocking { app.app.config.update { it.copy(reduceMotion = Auto.On) } }
        compose.settle(); val first = compose.focused()
        compose.press(Button.Right); compose.settle(); val next = compose.focused()
        assertNotEquals(first, next)
        compose.press(Button.Menu); compose.settle()
        compose.onNodeWithText("Edit Home Screen").assertExists()
        compose.runOnIdle { backDispatcher.onBackPressed() }; compose.settle()
        assertEquals(next, compose.focused())
        capture("A-original-reduced-motion")
    }

}
