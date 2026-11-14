package dev.glasslauncher.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.glasslauncher.widgets.WallClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class HomeScene(val id: String, val asset: String) {
    Morning("morning", "dawn"), Evening("evening", "golden"), Night("night", "night");
    companion object {
        fun at(selection: String, hour: Int): HomeScene = entries.firstOrNull { it.id == selection }
            ?: when (hour) { in 6..15 -> Morning; in 16..20 -> Evening; else -> Night }
    }
}

internal data class HomeTime(val clock: String, val date: String, val hour: Int)
internal fun homeTime(millis: Long, h24: Boolean, zone: ZoneId = ZoneId.systemDefault()): HomeTime {
    val at = Instant.ofEpochMilli(millis).atZone(zone)
    return HomeTime(at.format(DateTimeFormatter.ofPattern(if (h24) "HH:mm" else "h:mm a", Locale.GERMAN)),
        at.format(DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)), at.hour)
}

/** One minute tick only while RESUMED; resume/timezone changes are read from the system again. */
@Composable
internal fun rememberHomeTime(h24: Boolean): HomeTime {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val value by produceState(homeTime(WallClock.now(), h24), h24, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { value = homeTime(WallClock.now(), h24); delay(60_000 - WallClock.now() % 60_000 + 20) }
        }
    }
    return value
}

/** Bounded local JPEG decode. One decoder at a time, no full scene cache, no network. */
internal object SceneImages {
    private val decoder = Mutex()
    suspend fun load(context: Context, scene: HomeScene, sampleSize: Int = 1): Bitmap? = decoder.withLock {
        withContext(Dispatchers.IO) {
            val result = decode { checkNotNull(SceneImages::class.java.getResourceAsStream("/m3-scenes/${scene.asset}.jpg")) to sampleSize }
            try { ensureActive() } catch (e: kotlinx.coroutines.CancellationException) { result?.recycle(); throw e }
            result
        }
    }
    internal fun decode(source: () -> Pair<java.io.InputStream, Int>): Bitmap? = runCatching {
        val (input, sampleSize) = source()
        input.use { raw ->
            require(sampleSize in listOf(1, 2, 8))
            val stream = raw.buffered().apply { mark(1_048_576) }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(stream, null, bounds)
            if (bounds.outWidth !in 1..1920 || bounds.outHeight !in 1..1080) return@use null
            stream.reset()
            BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                inScaled = false; inSampleSize = sampleSize; inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        }
    }.getOrNull()
}

@Composable
internal fun SceneBackground(scene: HomeScene, running: Boolean, reduceMotion: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    val alpha = remember { Animatable(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) { onDispose { bitmap = null } }
    LaunchedEffect(scene, running, reduceMotion, lifecycle) {
        if (!running) { alpha.snapTo(0f); bitmap = null; return@LaunchedEffect }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                // Fade through the existing aurora gradient; no cache of full scenes.
                if (bitmap != null) alpha.animateTo(0f, tween(if (reduceMotion) 0 else 180))
                bitmap = null
                bitmap = SceneImages.load(context, scene)
                alpha.animateTo(1f, tween(if (reduceMotion) 0 else 420))
                kotlinx.coroutines.awaitCancellation()
            } finally {
                // Lifecycle cancellation also runs when the window recomposer is paused.
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) bitmap = null
            }
        }
    }
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF344D6C), Color(0xFF10292F))))) {
        bitmap?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().testTag("scene:${scene.id}").graphicsLayer { this.alpha = alpha.value }) }
    }
}

@Composable
internal fun SceneThumbnail(scene: HomeScene, modifier: Modifier = Modifier, large: Boolean = false) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, scene, large) { value = SceneImages.load(context, scene, sampleSize = if (large) 2 else 8) }
    Box(modifier.background(Color(0xFF344D6C))) {
        bitmap?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}
