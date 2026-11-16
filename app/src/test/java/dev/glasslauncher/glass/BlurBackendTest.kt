package dev.glasslauncher.glass

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exercises the real initialization, including Robolectric's successful but ineffective RS backend. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class BlurBackendTest {
    @Test fun successfulNoOpBackendFallsBackToActualBlur() {
        Blur.forceCpu = false
        Blur.init(ApplicationProvider.getApplicationContext())
        val image = Bitmap.createBitmap(25, 25, Bitmap.Config.ARGB_8888)
        image.eraseColor(Color.BLACK); image.setPixel(12, 12, Color.WHITE)
        Blur.blurInPlace(image, 3)
        assertTrue(Color.red(image.getPixel(12, 12)) in 1..254)
        assertTrue(Color.red(image.getPixel(13, 12)) > 0)
        image.recycle()
    }

    @Test fun repeatedInitializationPreservesWorkingFallbackAndSourceOwnership() {
        repeat(2) { Blur.init(ApplicationProvider.getApplicationContext()) }
        val source = Bitmap.createBitmap(80, 45, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.BLACK)
        for (y in 0 until 45) for (x in 40 until 80) source.setPixel(x, y, Color.WHITE)
        val out = Blur.backdrop(source, 80, 45, 6, 1f)
        assertFalse(source.isRecycled)
        assertEquals(Color.WHITE, source.getPixel(40, 20))
        assertTrue(Color.red(out.getPixel(40, 20)) in 1..254)
        assertTrue(Color.red(out.getPixel(39, 20)) in 1..254)
        out.recycle(); source.recycle()
    }
}
