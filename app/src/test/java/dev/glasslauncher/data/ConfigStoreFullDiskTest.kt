package dev.glasslauncher.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** A disk that cannot take a write (full storage) must leave the saved config alone and never throw into the launcher (a crash found by the monkey on a full /data). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ConfigStoreFullDiskTest {
    @Test fun aFailedWriteDoesNotThrowAndKeepsTheSavedConfig() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            // Its own DataStore on this test's files: the launcher's is one per process and stays on whichever test's folder came first.
            val dir = File(context.filesDir, "full-disk-test").also { it.mkdirs() }
            val files = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = scope) { File(dir, "launcher.preferences_pb") }
            val store = ConfigStore(context, scope, files)
            assertTrue(runBlocking { store.update { it.copy(boldText = true) } })
            assertTrue("the store writes into ${dir.path}", dir.isDirectory)
            // A directory nothing can be created in: the write's temp file fails with an IOException, as ENOSPC does.
            check(dir.setWritable(false)) { "cannot make the directory read-only here" }
            try {
                val writes = store.writes
                assertFalse(runBlocking { store.update { it.copy(boldText = false) } })
                assertEquals("no write was counted", writes, store.writes)
                assertTrue("the saved config is unchanged", runBlocking { kotlinx.coroutines.flow.flowOf(store.config.value).let { store.config.value.boldText } })
            } finally { dir.setWritable(true) }
        } finally { scope.cancel() }
    }
    @Test fun privateAppearanceSettingsSurviveClosingAndReopeningTheActualStore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.filesDir, "m32-persistence.preferences_pb")
        val firstJob = SupervisorJob()
        val firstScope = CoroutineScope(firstJob + Dispatchers.IO)
        val data = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = firstScope) { file }
        val first = ConfigStore(context, firstScope, data)
        val expected = first.config.value.copy(theme = ThemeMode.Light, reduceMotion = Auto.On,
            reduceTransparency = true, textScale = 1.15f, clock24h = false,
            background = BackgroundMode.Wallpaper, wallpaperLight = Wallpaper(WallpaperKind.Preset, "mist"),
            hidden = setOf("example.browser"))
        assertTrue(first.update { expected })
        firstJob.cancel(); firstJob.join()
        val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val reopened = ConfigStore(context, secondScope,
                androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = secondScope) { file })
            assertEquals(expected, reopened.config.value)
        } finally { secondScope.cancel() }
    }

}
