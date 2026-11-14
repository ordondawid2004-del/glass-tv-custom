package dev.glasslauncher.shots

import org.robolectric.Shadows.shadowOf

/** Neutral installed-app stand-ins; never a claim about a real Fire TV. */
object GlassReviewFixture {
    fun install(app: android.app.Application, labels: Map<String, String> = emptyMap()) {
        val pm = shadowOf(app.packageManager)
        val names = TvHarness.apps.keys.mapIndexed { index, _ -> "Beispiel-App %02d".format(index + 1) }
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

}
