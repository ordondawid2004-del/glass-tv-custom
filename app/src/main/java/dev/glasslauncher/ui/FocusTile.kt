package dev.glasslauncher.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.platform.LocalView
import android.view.SoundEffectConstants
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A focusable surface with tvOS-style motion: spring lift and scale with a soft shadow, and a
 * slight tilt in from the direction focus arrived from. All motion runs in the layer/draw phase.
 * Select = click, hold Select or press Menu = long click, Play/Pause = [onPlay] (defaults to click).
 * Honours [LocalUiPrefs]: reduce motion drops tilt and wiggle; sounds use the system's
 * navigation sound setting.
 */
@Composable
fun FocusTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = Shapes.tile,
    focusedScale: Float = FOCUSED_SCALE,
    wiggle: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onPlay: (() -> Unit)? = onClick,
    shadow: Boolean = true,
    /** The shadow follows [shape] (Control Center's circles and capsules) instead of a 5:3 tile's (P149). */
    shapedShadow: Boolean = false,
    /** The wide lifted shadow on focus. Off in Control Center (P188): it fell across the neighbouring tiles and darkened them. */
    focusShadow: Boolean = true,
    /** tvOS 27's focus edge light: for app tiles and shelf cards only (not pills, circles or thumbnails). */
    edgeLight: Boolean = false,
    onFocusChange: (Boolean) -> Unit = {},
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val longFired = remember { booleanArrayOf(false) }
    val prefs = LocalUiPrefs.current
    val view = LocalView.current
    val isolated = dev.glasslauncher.system.RuntimeSafety.isolated
    val focusColor = if (LocalPalette.current.light) Color(0xFF125A91) else Color.White
    val optionsLabel = androidx.compose.ui.res.stringResource(dev.glasslauncher.R.string.tvh_options)

    val scale by animateFloatAsState(
        when {
            pressed -> focusedScale * 0.95f
            focused -> focusedScale
            else -> 1f
        },
        // tvOS 27: a quick, slightly springy arrival; a soft departure with no bounce.
        when {
            prefs.reduceMotion -> tween(120)
            focused || pressed -> Motion.focusIn()
            else -> Motion.focusOut()
        },
        label = "scale",
    )
    // The shadow lifts in step with the tile.
    val lift by animateFloatAsState(if (focused) 1f else 0f, if (prefs.reduceMotion) tween(120) else if (focused) Motion.focusIn() else Motion.focusOut(), label = "lift")
    val tiltX = remember { Animatable(0f) }
    val tiltY = remember { Animatable(0f) }
    // Move mode's jiggle (P109, tvOS 26.6 HBAppGridView): only the moved cell, rotation +-1.62 deg and a 5-point
    // translate, 0.325 s linear, forever; one clock read in the layer phase (nothing recomposes per frame).
    val wiggleClock = remember { Animatable(0f) }
    val wiggleOn = remember { Animatable(0f) }

    LaunchedEffect(focused, prefs.reduceMotion) {
        if (!focused || prefs.reduceMotion) {
            tiltX.snapTo(0f); tiltY.snapTo(0f)
            return@LaunchedEffect
        }
        // A hint of direction, not a wobble: tvOS doesn't tilt on D-pad moves at all (motion-spec §10), so
        // this is tiny and critically damped, settled before the focus scale is (was 8° with overshoot).
        launch { tiltY.snapTo(KeyDirection.dx * TILT_DEG); tiltY.animateTo(0f, spring(dampingRatio = 1f, stiffness = 600f)) }
        launch { tiltX.snapTo(-KeyDirection.dy * TILT_DEG); tiltX.animateTo(0f, spring(dampingRatio = 1f, stiffness = 600f)) }
    }
    LaunchedEffect(wiggle, prefs.reduceMotion) {
        if (wiggle && !prefs.reduceMotion) {
            // Entering is a state change only: it starts at once. tvOS has no lift scale here; the cell keeps its focused look.
            wiggleOn.snapTo(1f)
            wiggleClock.snapTo(0f)
            wiggleClock.animateTo(1f, infiniteRepeatable(tween(Jiggle.PERIOD_MS, easing = androidx.compose.animation.core.LinearEasing), RepeatMode.Restart))
        } else {
            // Leaving settles from where it is to rest in 0.0875 s.
            wiggleOn.animateTo(0f, tween(Jiggle.EXIT_MS, easing = androidx.compose.animation.core.LinearEasing))
        }
    }

    Box(
        modifier
            .drawBehind {
                // Pre-blurred shadow bitmaps instead of animated elevation, which the render thread
                // would otherwise re-tessellate every frame (see TileShadow for the numbers).
                // tvOS 27: a resting tile has a tight contact shadow; on focus a wide soft one fades in,
                // drops away and the contact one fades out. Both follow the tile's animated scale.
                if (shadow) {
                    val k = size.width / 250f
                    // GlassApp bakes the shadows at startup; if a tile draws first, these touch (and wait for) the same lazy bake.
                    val aspect = size.height / size.width
                    val radiusFrac = if (!shapedShadow) 0f else when (val o = shape.createOutline(size, layoutDirection, this)) {
                        is androidx.compose.ui.graphics.Outline.Rounded -> o.roundRect.topLeftCornerRadius.x / size.width
                        is androidx.compose.ui.graphics.Outline.Rectangle -> 0f
                        else -> minOf(size.width, size.height) / 2f / size.width
                    }
                    val focusImage = if (shapedShadow) TileShadow.shaped(TileShadow.Kind.Focus, aspect, radiusFrac) else TileShadow.focus
                    val contactImage = if (shapedShadow) TileShadow.shaped(TileShadow.Kind.Contact, aspect, radiusFrac) else TileShadow.contact
                    val rectOf = if (shapedShadow) TileShadow::shapedRect else TileShadow::destRect
                    val focusAlpha = TileShadow.alpha(TileShadow.Kind.Focus, lift)
                    if (focusShadow && focusImage != null && focusAlpha > 0.002f) {
                        val r = rectOf(TileShadow.Kind.Focus, size.width, size.height, scale, lift, k)
                        if (!r.isEmpty) drawImage(
                            focusImage,
                            dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
                            dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
                            alpha = focusAlpha,
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                    val contactAlpha = TileShadow.alpha(TileShadow.Kind.Contact, lift)
                    if (contactImage != null && contactAlpha > 0.002f) {
                        val r = rectOf(TileShadow.Kind.Contact, size.width, size.height, scale, lift, k)
                        if (!r.isEmpty) drawImage(
                            contactImage,
                            dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
                            dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
                            alpha = contactAlpha,
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                }
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationX = tiltX.value
                rotationY = tiltY.value
                val k = wiggleOn.value
                if (k > 0f) {
                    val t = wiggleClock.value
                    rotationZ = k * Jiggle.rotationDeg(t)
                    val dp = 0.667f * density
                    translationX = k * Jiggle.dx(t) * dp
                    translationY = k * Jiggle.dy(t) * dp
                } else rotationZ = 0f
                cameraDistance = 14f * density
                this.shape = shape
                clip = true
            }
            .drawWithContent {
                drawContent()
                if (isolated && focused && edgeLight) {
                    val stroke = 2.dp.toPx()
                    val corner = (shape.createOutline(size, layoutDirection, this) as? Outline.Rounded)?.roundRect?.topLeftCornerRadius
                    if (corner != null) drawRoundRect(focusColor, Offset(stroke / 2, stroke / 2),
                        Size(size.width - stroke, size.height - stroke), corner, style = Stroke(stroke))
                }
                // Reduce motion replaces the move-mode wiggle with a plain outline.
                if (focused && wiggle && prefs.reduceMotion) drawRect(Color.White, style = Stroke(3.dp.toPx()))
            }
            // tvOS 27 lights the edge of a focused app tile: a thin bright line along the top, a fainter one
            // along the bottom. Opt-in via [edgeLight], so other tiles don't carry the modifier at all. Static
            // (it fades with focus, no sweep); the brush is built once per tile size.
            .then(
                if (!edgeLight) Modifier else Modifier.drawWithCache {
                    val stroke = Stroke(EDGE_LIGHT_WIDTH.toPx())
                    val half = stroke.width / 2
                    // Inset by half the stroke so the line sits wholly inside the tile's edge; the corner is the tile's own.
                    val corner = (shape.createOutline(size, layoutDirection, this) as? Outline.Rounded)?.roundRect?.topLeftCornerRadius
                    val brush = Brush.verticalGradient(*EDGE_LIGHT_STOPS, startY = 0f, endY = size.height)
                    onDrawWithContent {
                        drawContent()
                        val strength = lift.coerceAtMost(1f)
                        if (corner != null && strength >= 0.01f) {
                            drawRoundRect(
                                brush, Offset(half, half), Size(size.width - stroke.width, size.height - stroke.width),
                                corner, alpha = strength, style = stroke,
                            )
                        }
                    }
                },
            )
            .onFocusChanged {
                if (it.isFocused && !focused && prefs.sounds) view.playSoundEffect(navigationSound())
                focused = it.isFocused
                if (!it.isFocused) pressed = false
                onFocusChange(it.isFocused)
            }
            .onKeyEvent { event ->
                val e = event.nativeKeyEvent
                when {
                    isSelectKey(e.keyCode) -> {
                        if (e.action == AndroidKeyEvent.ACTION_DOWN) {
                            if (e.repeatCount == 0) {
                                pressed = true
                                longFired[0] = false
                            } else if (!longFired[0] && onLongClick != null && (e.isLongPress || e.repeatCount >= 8)) {
                                longFired[0] = true
                                pressed = false
                                onLongClick()
                            }
                        } else if (e.action == AndroidKeyEvent.ACTION_UP) {
                            val wasPressed = pressed
                            pressed = false
                            if (wasPressed && !longFired[0]) {
                                if (prefs.sounds) view.playSoundEffect(SoundEffectConstants.CLICK)
                                onClick()
                            }
                            longFired[0] = false
                        }
                        true
                    }
                    e.keyCode == AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || e.keyCode == AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                        if (e.action == AndroidKeyEvent.ACTION_UP) onPlay?.invoke()
                        onPlay != null
                    }
                    e.keyCode == AndroidKeyEvent.KEYCODE_MENU -> {
                        if (e.action == AndroidKeyEvent.ACTION_UP) onLongClick?.invoke()
                        onLongClick != null
                    }
                    else -> false
                }
            }
            .semantics {
                contentDescription = label
                role = Role.Button
                onClick { onClick(); true }
                if (onLongClick != null) onLongClick(label = optionsLabel) { onLongClick(); true }
            }
            .focusable(),
    ) {
        content(focused)
    }
}

/** The focus edge light's line: white, 1.25 dp, bright at the top edge, faint through the sides, a little at the bottom. */
private val EDGE_LIGHT_WIDTH = 1.25.dp
private val EDGE_LIGHT_STOPS = arrayOf(
    0f to Color.White.copy(alpha = 0.34f),
    0.2f to Color.White.copy(alpha = 0.08f),
    0.8f to Color.White.copy(alpha = 0.06f),
    1f to Color.White.copy(alpha = 0.16f),
)

/** Matches the system's directional focus sounds to the last D-pad press. */
fun navigationSound(): Int = when {
    KeyDirection.dx < 0 -> SoundEffectConstants.NAVIGATION_LEFT
    KeyDirection.dx > 0 -> SoundEffectConstants.NAVIGATION_RIGHT
    KeyDirection.dy < 0 -> SoundEffectConstants.NAVIGATION_UP
    else -> SoundEffectConstants.NAVIGATION_DOWN
}

private const val TILT_DEG = 1.5f

/** How much bigger a focused tile is drawn, unless it says otherwise: tvOS's measured ×1.224 (F11), matching the baked shadow (TileShadow.FOCUS_SCALE). */
const val FOCUSED_SCALE = 1.224f

/**
 * The tvOS 26.6 Home edit jiggle (HBAppGridView, REA's decode): rotation keyframes -0.02822, +0.02822, -0.02822 rad and a
 * translate through (-1,1) (-1,-2) (-1,0) (1,-1) (-1,1) pt, evenly spaced and linear, over 0.325 s, repeating. Pure.
 */
internal object Jiggle {
    const val PERIOD_MS = 325
    const val EXIT_MS = 88
    private const val ROT_DEG = 1.617f
    private val X = floatArrayOf(-1f, -1f, -1f, 1f, -1f)
    private val Y = floatArrayOf(1f, -2f, 0f, -1f, 1f)

    /** [t] in 0..1 over one period: -a at 0, +a at 0.5, -a at 1 (linear). */
    fun rotationDeg(t: Float): Float {
        val tri = 1f - kotlin.math.abs(2f * t.coerceIn(0f, 1f) - 1f)
        return -ROT_DEG + 2f * ROT_DEG * tri
    }

    private fun along(v: FloatArray, t: Float): Float {
        val p = t.coerceIn(0f, 1f) * (v.size - 1)
        val i = p.toInt().coerceAtMost(v.size - 2)
        return v[i] + (v[i + 1] - v[i]) * (p - i)
    }

    fun dx(t: Float) = along(X, t)
    fun dy(t: Float) = along(Y, t)
}
