package com.example.ui.components

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint as AndroidPaint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.math.AngleMode
import com.example.domain.math.KeypadMode
import com.example.domain.math.MathConst
import com.example.domain.math.MathFunc
import com.example.domain.math.MathOp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CalcKeyStyle {
    DIGIT,
    FUNCTION,
    OPERATOR,
    EQUALS,
    CLEAR
}

@Immutable
data class CalcKeySpec(
    val id: String,
    val label: String,
    @StringRes val contentDescRes: Int,
    val style: CalcKeyStyle,
    val testTag: String
)

private val KEYPAD_ROWS: List<List<CalcKeySpec>> = listOf(
    // Exact 4x5 layout matching the user's photograph 1:1:
    // Row 1: C  ()  %  ÷
    listOf(
        CalcKeySpec("C", "C", R.string.cd_key_clear, CalcKeyStyle.CLEAR, "key_clear"),
        CalcKeySpec("()", "()", R.string.cd_key_paren, CalcKeyStyle.FUNCTION, "key_paren"),
        CalcKeySpec("%", "%", R.string.cd_key_percent, CalcKeyStyle.FUNCTION, "key_percent"),
        CalcKeySpec("÷", "÷", R.string.cd_key_div, CalcKeyStyle.OPERATOR, "key_div")
    ),
    // Row 2: 7  8  9  ×
    listOf(
        CalcKeySpec("7", "7", R.string.cd_key_7, CalcKeyStyle.DIGIT, "key_7"),
        CalcKeySpec("8", "8", R.string.cd_key_8, CalcKeyStyle.DIGIT, "key_8"),
        CalcKeySpec("9", "9", R.string.cd_key_9, CalcKeyStyle.DIGIT, "key_9"),
        CalcKeySpec("×", "×", R.string.cd_key_mul, CalcKeyStyle.OPERATOR, "key_mul")
    ),
    // Row 3: 4  5  6  −
    listOf(
        CalcKeySpec("4", "4", R.string.cd_key_4, CalcKeyStyle.DIGIT, "key_4"),
        CalcKeySpec("5", "5", R.string.cd_key_5, CalcKeyStyle.DIGIT, "key_5"),
        CalcKeySpec("6", "6", R.string.cd_key_6, CalcKeyStyle.DIGIT, "key_6"),
        CalcKeySpec("-", "−", R.string.cd_key_sub, CalcKeyStyle.OPERATOR, "key_sub")
    ),
    // Row 4: 1  2  3  +
    listOf(
        CalcKeySpec("1", "1", R.string.cd_key_1, CalcKeyStyle.DIGIT, "key_1"),
        CalcKeySpec("2", "2", R.string.cd_key_2, CalcKeyStyle.DIGIT, "key_2"),
        CalcKeySpec("3", "3", R.string.cd_key_3, CalcKeyStyle.DIGIT, "key_3"),
        CalcKeySpec("+", "+", R.string.cd_key_add, CalcKeyStyle.OPERATOR, "key_add")
    ),
    // Row 5: ±  0  .  =
    listOf(
        CalcKeySpec("±", "±", R.string.cd_key_sign, CalcKeyStyle.DIGIT, "key_sign"),
        CalcKeySpec("0", "0", R.string.cd_key_0, CalcKeyStyle.DIGIT, "key_0"),
        CalcKeySpec(".", ".", R.string.cd_key_dot, CalcKeyStyle.DIGIT, "key_dot"),
        CalcKeySpec("=", "=", R.string.cd_key_equals, CalcKeyStyle.EQUALS, "key_equals")
    )
)

// Flat 20-key lookup table indexed as (row * 4 + col) for zero-allocation O(1) hit-testing & draw loops
private val FLAT_KEYS: Array<CalcKeySpec> = KEYPAD_ROWS.flatten().toTypedArray()
private const val KEY_COUNT = 20

// Exact subpixel fractional bounds of all 4 columns and 5 rows of circular keys measured directly
// from `img_casio_chassis_photo.png` (507x1024 warm pearl-cream Casio chassis with circular keys).
private val PHOTO_COL_LEFT = floatArrayOf(0.0651f, 0.2978f, 0.5286f, 0.7594f)
private val PHOTO_COL_RIGHT = floatArrayOf(0.2406f, 0.4714f, 0.7041f, 0.9349f)
private val PHOTO_ROW_TOP = floatArrayOf(0.4434f, 0.5410f, 0.6387f, 0.7373f, 0.8350f)
private val PHOTO_ROW_BOTTOM = floatArrayOf(0.5293f, 0.6279f, 0.7256f, 0.8232f, 0.9209f)
// Bounded touch envelope strictly below the LCD (LCD ends at 0.4082f, Row 1 starts at 0.4434f)
private const val KEYPAD_TOUCH_TOP_FRAC = 0.432f
private const val KEYPAD_TOUCH_HEIGHT_FRAC = 0.502f

// Preserved approved animation specs — hoisted as constants to eliminate per-tap allocations
private val KEY_PRESS_SPEC = tween<Float>(durationMillis = 30, easing = FastOutSlowInEasing)
private val KEY_RELEASE_SPEC = spring<Float>(dampingRatio = 0.84f, stiffness = 2200f)
private val FINGER_PRESS_SPEC = tween<Float>(durationMillis = 26, easing = FastOutSlowInEasing)
private val FINGER_LIFT_SPEC = tween<Float>(durationMillis = 55, easing = FastOutSlowInEasing)
private val FINGER_FADE_SPEC = tween<Float>(durationMillis = 85, easing = FastOutSlowInEasing)
private const val FINGER_HOLD_DELAY_MS = 72L

/**
 * Direct-imperative, zero-recomposition fingertip controller.
 *
 * Eliminates the 1–2 frame Compose `LaunchedEffect` dispatch hop completely:
 * - `fingerAlpha`, `fingerPressDepth`, and `targetCenter` are mutated synchronously via
 *   `CoroutineStart.UNDISPATCHED` inside the touch-down callback and read ONLY in GPU
 *   `draw`/`graphicsLayer` scopes (0 recompositions per keypress!).
 * - Tracks `activePointerId` so rapid overlapping multi-finger / rolling taps (e.g., pressing
 *   key '2' milliseconds before lifting off key '1') never cancel or flicker the new key's finger.
 */
@Stable
private class FingerOverlayController(
    private val scope: CoroutineScope
) {
    val fingerAlpha = Animatable(0f)
    val fingerPressDepth = Animatable(0f)

    // Read ONLY inside Canvas draw & graphicsLayer -> NEVER triggers Composition!
    var targetCenter by mutableStateOf(Offset.Zero)
        private set

    val keyCenterX = FloatArray(KEY_COUNT)
    val keyCenterY = FloatArray(KEY_COUNT)

    @Volatile
    private var enabled: Boolean = true
    private var activePointerId: Long = -1L
    private var alphaJob: Job? = null
    private var depthJob: Job? = null
    private var fadeJob: Job? = null

    fun setEnabled(isEnabled: Boolean) {
        if (enabled == isEnabled) return
        enabled = isEnabled
        if (!isEnabled) {
            activePointerId = -1L
            alphaJob?.cancel()
            depthJob?.cancel()
            fadeJob?.cancel()
            alphaJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                fingerAlpha.snapTo(0f)
            }
            depthJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                fingerPressDepth.snapTo(0f)
            }
        }
    }

    fun onKeyDown(keyIndex: Int, pointerId: Long) {
        if (!enabled) return
        activePointerId = pointerId
        targetCenter = Offset(keyCenterX[keyIndex], keyCenterY[keyIndex])

        fadeJob?.cancel()
        alphaJob?.cancel()
        depthJob?.cancel()

        // UNDISPATCHED executes snapTo(1f) and snapTo(0.25f) synchronously on the touch event
        // so the very next VSync frame already draws the fingertip at full opacity on the key!
        alphaJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            fingerAlpha.snapTo(1f)
        }
        depthJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            fingerPressDepth.snapTo(0.25f)
            fingerPressDepth.animateTo(
                targetValue = 1f,
                animationSpec = FINGER_PRESS_SPEC
            )
        }
    }

    fun onKeyUp(pointerId: Long, cancelledBySwipe: Boolean) {
        // Ignore stale lifts from earlier overlapping taps once a newer tap owns the fingertip
        if (activePointerId != pointerId) return
        activePointerId = -1L

        fadeJob?.cancel()
        depthJob?.cancel()
        alphaJob?.cancel()

        if (cancelledBySwipe || !enabled) {
            alphaJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                fingerAlpha.snapTo(0f)
            }
            depthJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                fingerPressDepth.snapTo(0f)
            }
            return
        }

        depthJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            fingerPressDepth.animateTo(
                targetValue = 0f,
                animationSpec = FINGER_LIFT_SPEC
            )
        }
        fadeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            delay(FINGER_HOLD_DELAY_MS)
            fingerAlpha.animateTo(
                targetValue = 0f,
                animationSpec = FINGER_FADE_SPEC
            )
        }
    }
}

/**
 * Mutable geometry holder updated during layout without restarting the unified `pointerInput(Unit)`
 * touch router.
 */
private class KeypadMetricsHolder {
    var bodyWPx: Float = 1f
    var bodyHPx: Float = 1f
    var keypadTopPx: Float = 0f
    var dragCancelSlopPx: Float = 48f
}

private class ActiveKeyTouch(
    val keyIndex: Int,
    var cancelled: Boolean = false
)

/**
 * Off-main-thread pre-cached hardware vibration engine.
 *
 * Pre-queries `hasVibrator()` / `hasAmplitudeControl()` and pre-allocates both `VibrationEffect`
 * instances once, then dispatches hardware Binder IPC through a conflated channel on
 * `Dispatchers.Default` so keypress vibration consumes 0.0ms on the 120Hz UI thread.
 *
 * - Standard pulse (`34ms`, amplitude `155`): digit/operator keys & single-tap Backspace.
 * - Emphasis pulse (`88ms`, amplitude `245`): stronger single sustained pulse for `C`, `=`,
 *   and every whole-box deletion while holding Backspace.
 */
class KeyVibrationEngine(private val appContext: Context) {
    @Volatile
    private var vibrator: Vibrator? = null

    @Volatile
    var hasHardwareVibrator: Boolean = false
        private set

    @Volatile
    private var shortEffect: VibrationEffect? = null

    @Volatile
    private var emphasisEffect: VibrationEffect? = null

    @Volatile
    private var initialized: Boolean = false

    val requests = Channel<Boolean>(capacity = Channel.CONFLATED)

    fun warmUpOffMainThread() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val vib = resolveKeyVibrator(appContext)
            val hasVib = runCatching { vib?.hasVibrator() == true }.getOrDefault(false)
            if (hasVib && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val hasAmp = runCatching { vib?.hasAmplitudeControl() == true }.getOrDefault(false)
                shortEffect = VibrationEffect.createOneShot(
                    34L,
                    if (hasAmp) 155 else VibrationEffect.DEFAULT_AMPLITUDE
                )
                emphasisEffect = VibrationEffect.createOneShot(
                    88L,
                    if (hasAmp) 245 else VibrationEffect.DEFAULT_AMPLITUDE
                )
            }
            vibrator = vib
            hasHardwareVibrator = hasVib
            initialized = true
        }
    }

    fun trigger(isEmphasisKey: Boolean, fallbackHaptic: HapticFeedback) {
        if (hasHardwareVibrator) {
            requests.trySend(isEmphasisKey)
        } else {
            fallbackHaptic.performHapticFeedback(
                if (isEmphasisKey) {
                    HapticFeedbackType.LongPress
                } else {
                    HapticFeedbackType.TextHandleMove
                }
            )
        }
    }

    fun executeHardwareVibrate(isEmphasisKey: Boolean) {
        val vib = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (isEmphasisKey) emphasisEffect else shortEffect
                if (effect != null) {
                    vib.vibrate(effect)
                }
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(if (isEmphasisKey) 88L else 34L)
            }
        }
    }
}

private object SharedKeyVibrationEngineHolder {
    @Volatile
    private var instance: KeyVibrationEngine? = null

    fun get(appContext: Context): KeyVibrationEngine {
        return instance ?: synchronized(this) {
            instance ?: KeyVibrationEngine(appContext.applicationContext).also { instance = it }
        }
    }
}

@Composable
fun rememberKeyVibrationEngine(): KeyVibrationEngine {
    val appContext = LocalContext.current.applicationContext
    val engine = remember(appContext) { SharedKeyVibrationEngineHolder.get(appContext) }
    LaunchedEffect(engine) {
        launch(Dispatchers.Default) {
            engine.warmUpOffMainThread()
            if (!engine.hasHardwareVibrator) return@launch
            for (isEmphasis in engine.requests) {
                engine.executeHardwareVibrate(isEmphasis)
            }
        }
    }
    return engine
}

/**
 * O(1) hit-test mapping chassis-local coordinates `(xPx, yPx)` directly to a flat key index `0..19`,
 * or `-1` outside the keypad. Checks exact photographic key bounds first, then snaps hairline
 * inter-key gaps (never intruding on the LCD) so rapid typing never drops a keystroke on a seam.
 */
private fun hitTestKeyIndex(xPx: Float, yPx: Float, bodyWPx: Float, bodyHPx: Float): Int {
    if (bodyWPx <= 1f || bodyHPx <= 1f) return -1
    val fx = xPx / bodyWPx
    val fy = yPx / bodyHPx
    // Quick reject outside keypad outer envelope (LCD ends at 0.4082f, top row starts at 0.4434f)
    if (fx < 0.036f || fx > 0.964f || fy < 0.436f || fy > 0.930f) return -1

    var col = -1
    for (c in 0 until 4) {
        if (fx >= PHOTO_COL_LEFT[c] && fx <= PHOTO_COL_RIGHT[c]) {
            col = c
            break
        }
    }
    if (col == -1) {
        var bestDist = 0.029f
        for (c in 0 until 4) {
            val d = if (fx < PHOTO_COL_LEFT[c]) PHOTO_COL_LEFT[c] - fx else fx - PHOTO_COL_RIGHT[c]
            if (d < bestDist) {
                bestDist = d
                col = c
            }
        }
    }
    if (col == -1) return -1

    var row = -1
    for (r in 0 until 5) {
        if (fy >= PHOTO_ROW_TOP[r] && fy <= PHOTO_ROW_BOTTOM[r]) {
            row = r
            break
        }
    }
    if (row == -1) {
        var bestDist = 0.0075f
        for (r in 0 until 5) {
            val d = if (fy < PHOTO_ROW_TOP[r]) PHOTO_ROW_TOP[r] - fy else fy - PHOTO_ROW_BOTTOM[r]
            if (d < bestDist) {
                bestDist = d
                row = r
            }
        }
    }
    if (row == -1) return -1

    return row * 4 + col
}

private fun isWithinKeyCancelBounds(
    keyIndex: Int,
    xPx: Float,
    yPx: Float,
    bodyWPx: Float,
    bodyHPx: Float,
    slopPx: Float
): Boolean {
    val row = keyIndex / 4
    val col = keyIndex % 4
    val left = bodyWPx * PHOTO_COL_LEFT[col] - slopPx
    val right = bodyWPx * PHOTO_COL_RIGHT[col] + slopPx
    val top = bodyHPx * PHOTO_ROW_TOP[row] - slopPx
    val bottom = bodyHPx * PHOTO_ROW_BOTTOM[row] + slopPx
    return xPx >= left && xPx <= right && yPx >= top && yPx <= bottom
}

/**
 * Zero-Alteration, Zero-Latency Multi-Pointer Photorealistic Interactive Keypad Overlay.
 *
 * At rest (`pressProgress == 0f`), renders ZERO pixels over the 20 keys so 100.00% of the
 * unmodified photograph (`img_casio_chassis_photo.png`) is shown. On touch:
 * - Single unified multi-pointer router handles rapid rolling & simultaneous two-finger taps
 *   with zero dropped inputs and instant cancellation on desk swipes.
 * - Direct imperative `FingerOverlayController` snaps the fingertip synchronously on touch-down
 *   with zero Compose recomposition and zero `LaunchedEffect` frame delay (preserving exact
 *   approved animation speeds).
 * - Single shared zero-allocation 120Hz draw pass renders depressed photographic keycaps with
 *   Gaussian cavity shadows and pre-allocated directional rim shaders.
 * - Off-main-thread pre-cached vibration engine eliminates main-thread Binder IPC stalls.
 */
private const val SCI_CELL_SIZE = 256
private const val SCI_CROP_INSET = 4
private const val SCI_CROP_SIZE = 248

// The 12 keys that change appearance when toggling `2nd` (the other 8 keys stay 100% motionless!)
private val SCI_SECOND_CHANGED_MASK = booleanArrayOf(
    false, false, false, true,  // Row 0: 2nd, DEG, hyp, √ -> ³√
    true,  true,  true,  true,  // Row 1: sin, cos, tan, x² -> sin⁻¹, cos⁻¹, tan⁻¹, x³
    true,  true,  true,  true,  // Row 2: ln, log, x!, xʸ -> eˣ, 10ˣ, Rand, ʸ√x
    true,  true,  false, true,  // Row 3: |x|, mod, EE, 1/x -> ⌊x⌋, log₂, EE, 2ˣ
    false, false, false, false  // Row 4: π, e, Ans, =
)

private val SCI_KEY_LABELS_1ST = arrayOf(
    "2nd", "DEG", "hyp", "√",
    "sin", "cos", "tan", "x²",
    "ln", "log", "x!", "xʸ",
    "|x|", "mod", "EE", "1/x",
    "π", "e", "Ans", "="
)

private val SCI_KEY_LABELS_2ND = arrayOf(
    "2nd", "DEG", "hyp", "³√",
    "sin⁻¹", "cos⁻¹", "tan⁻¹", "x³",
    "eˣ", "10ˣ", "Rand", "ʸ√x",
    "⌊x⌋", "log₂", "EE", "2ˣ",
    "π", "e", "Ans", "="
)

private val COIN_MODE_FLIP_SPEC = tween<Float>(durationMillis = 560, easing = FastOutSlowInEasing)
private val COIN_MINI_FLIP_SPEC = tween<Float>(durationMillis = 300, easing = FastOutSlowInEasing)

@Composable
fun PhotorealisticKeypad(
    chassisBitmap: ImageBitmap,
    fingerAnimationEnabled: Boolean,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (MathOp) -> Unit,
    onParenthesis: () -> Unit,
    onToggleSign: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    keypadMode: KeypadMode = KeypadMode.STANDARD,
    isSecondMode: Boolean = false,
    angleMode: AngleMode = AngleMode.DEG,
    isHypMode: Boolean = false,
    onToggleSecond: () -> Unit = {},
    onToggleAngleMode: () -> Unit = {},
    onToggleHyp: () -> Unit = {},
    onScientificFunction: (MathFunc) -> Unit = {},
    onConstant: (MathConst) -> Unit = {},
    onAns: () -> Unit = {},
    onRand: () -> Unit = {},
    vibrationEngine: KeyVibrationEngine = rememberKeyVibrationEngine(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val isSciImmediate = keypadMode == KeypadMode.SCIENTIFIC
    val sci1stAtlas = rememberAsyncDeskImageBitmap(resId = R.drawable.img_sci_keys_1st, immediate = isSciImmediate)
    val sci2ndAtlas = rememberAsyncDeskImageBitmap(resId = R.drawable.img_sci_keys_2nd, immediate = isSciImmediate)
    val sciRadBitmap = rememberAsyncDeskImageBitmap(resId = R.drawable.img_sci_key_rad, immediate = isSciImmediate)
    val sciHypAtlas = rememberAsyncDeskImageBitmap(resId = R.drawable.img_sci_keys_hyp, immediate = isSciImmediate)

    val fingerController = remember(scope) { FingerOverlayController(scope) }
    SideEffect {
        fingerController.setEnabled(fingerAnimationEnabled)
    }

    val currentKeypadMode by rememberUpdatedState(keypadMode)
    val currentSecondMode by rememberUpdatedState(isSecondMode)
    val currentAngleMode by rememberUpdatedState(angleMode)
    val currentHypMode by rememberUpdatedState(isHypMode)

    // 3D Mid-Air Coin-Flip Animatables (read ONLY inside drawBehind -> 0 recompositions at 120Hz!)
    val modeFlipAnim = remember { Animatable(if (keypadMode == KeypadMode.SCIENTIFIC) 1f else 0f) }
    val secondFlipAnim = remember { Animatable(if (isSecondMode) 1f else 0f) }
    val angleFlipAnim = remember { Animatable(if (angleMode == AngleMode.RAD) 1f else 0f) }
    val hypFlipAnim = remember { Animatable(if (isHypMode) 1f else 0f) }
    var lastModeFlipToSci by remember { mutableStateOf(keypadMode == KeypadMode.SCIENTIFIC) }

    LaunchedEffect(keypadMode) {
        val target = if (keypadMode == KeypadMode.SCIENTIFIC) 1f else 0f
        if (abs(modeFlipAnim.value - target) > 0.001f) {
            lastModeFlipToSci = (keypadMode == KeypadMode.SCIENTIFIC)
            modeFlipAnim.animateTo(targetValue = target, animationSpec = COIN_MODE_FLIP_SPEC)
        }
        if (keypadMode == KeypadMode.STANDARD) {
            secondFlipAnim.snapTo(if (currentSecondMode) 1f else 0f)
            hypFlipAnim.snapTo(if (currentHypMode) 1f else 0f)
        }
    }
    LaunchedEffect(isSecondMode) {
        val target = if (isSecondMode) 1f else 0f
        if (currentKeypadMode == KeypadMode.SCIENTIFIC) {
            if (abs(secondFlipAnim.value - target) > 0.001f) {
                secondFlipAnim.animateTo(targetValue = target, animationSpec = COIN_MINI_FLIP_SPEC)
            }
        } else if (modeFlipAnim.value <= 0.001f) {
            secondFlipAnim.snapTo(target)
        }
    }
    LaunchedEffect(angleMode) {
        val target = if (angleMode == AngleMode.RAD) 1f else 0f
        if (currentKeypadMode == KeypadMode.SCIENTIFIC && abs(angleFlipAnim.value - target) > 0.001f) {
            angleFlipAnim.animateTo(targetValue = target, animationSpec = COIN_MINI_FLIP_SPEC)
        } else if (modeFlipAnim.value <= 0.001f) {
            angleFlipAnim.snapTo(target)
        }
    }
    LaunchedEffect(isHypMode) {
        val target = if (isHypMode) 1f else 0f
        if (currentKeypadMode == KeypadMode.SCIENTIFIC) {
            if (abs(hypFlipAnim.value - target) > 0.001f) {
                hypFlipAnim.animateTo(targetValue = target, animationSpec = COIN_MINI_FLIP_SPEC)
            }
        } else if (modeFlipAnim.value <= 0.001f) {
            hypFlipAnim.snapTo(target)
        }
    }

    val dispatchKeyIndex = remember(
        onDigit, onDecimal, onOperator, onParenthesis, onToggleSign, onClear, onEquals,
        onToggleSecond, onToggleAngleMode, onToggleHyp, onScientificFunction, onConstant, onAns, onRand
    ) {
        { keyIndex: Int ->
            if (currentKeypadMode == KeypadMode.STANDARD) {
                val key = FLAT_KEYS[keyIndex]
                when (key.id) {
                    "C" -> onClear()
                    "()" -> onParenthesis()
                    "%" -> onOperator(MathOp.PERCENT)
                    "÷" -> onOperator(MathOp.DIV)
                    "×" -> onOperator(MathOp.MUL)
                    "+" -> onOperator(MathOp.ADD)
                    "-" -> onOperator(MathOp.SUB)
                    "±" -> onToggleSign()
                    "." -> onDecimal()
                    "=" -> onEquals()
                    else -> onDigit(key.id)
                }
            } else {
                val sec = currentSecondMode
                val hyp = currentHypMode
                when (keyIndex) {
                    0 -> onToggleSecond()
                    1 -> onToggleAngleMode()
                    2 -> onToggleHyp()
                    3 -> onScientificFunction(if (sec) MathFunc.CBRT else MathFunc.SQRT)
                    4 -> onScientificFunction(
                        when {
                            hyp && sec -> MathFunc.ASINH
                            hyp -> MathFunc.SINH
                            sec -> MathFunc.ASIN
                            else -> MathFunc.SIN
                        }
                    )
                    5 -> onScientificFunction(
                        when {
                            hyp && sec -> MathFunc.ACOSH
                            hyp -> MathFunc.COSH
                            sec -> MathFunc.ACOS
                            else -> MathFunc.COS
                        }
                    )
                    6 -> onScientificFunction(
                        when {
                            hyp && sec -> MathFunc.ATANH
                            hyp -> MathFunc.TANH
                            sec -> MathFunc.ATAN
                            else -> MathFunc.TAN
                        }
                    )
                    7 -> onOperator(if (sec) MathOp.CUBE else MathOp.SQUARE)
                    8 -> onScientificFunction(if (sec) MathFunc.EXP else MathFunc.LN)
                    9 -> onScientificFunction(if (sec) MathFunc.POW10 else MathFunc.LOG10)
                    10 -> if (sec) onRand() else onOperator(MathOp.FACTORIAL)
                    11 -> onOperator(if (sec) MathOp.NTH_ROOT else MathOp.POW)
                    12 -> onScientificFunction(if (sec) MathFunc.FLOOR else MathFunc.ABS)
                    13 -> if (sec) onScientificFunction(MathFunc.LOG2) else onOperator(MathOp.MOD)
                    14 -> onOperator(MathOp.EXP10)
                    15 -> if (sec) onScientificFunction(MathFunc.POW2) else onOperator(MathOp.RECIPROCAL)
                    16 -> onConstant(MathConst.PI)
                    17 -> onConstant(MathConst.E)
                    18 -> onAns()
                    19 -> onEquals()
                }
            }
        }
    }
    val currentDispatchKeyIndex by rememberUpdatedState(dispatchKeyIndex)
    val currentHaptic by rememberUpdatedState(haptic)

    // 20 independent key-depression Animatables (flat array, zero per-key composition overhead)
    val keyAnims = remember { Array(KEY_COUNT) { Animatable(0f) } }
    val keyPressJobs = remember { arrayOfNulls<Job>(KEY_COUNT) }
    val metrics = remember { KeypadMetricsHolder() }

    // Pre-computed exact integer crop rectangles inside chassisBitmap for all 20 standard keys
    val srcOffsets = remember(chassisBitmap) {
        val iw = chassisBitmap.width
        val ih = chassisBitmap.height
        Array(KEY_COUNT) { idx ->
            val row = idx / 4
            val col = idx % 4
            val sx = (PHOTO_COL_LEFT[col] * iw).roundToInt().coerceIn(0, iw - 2)
            val sy = (PHOTO_ROW_TOP[row] * ih).roundToInt().coerceIn(0, ih - 2)
            IntOffset(sx, sy)
        }
    }
    val srcSizes = remember(chassisBitmap, srcOffsets) {
        val iw = chassisBitmap.width
        val ih = chassisBitmap.height
        Array(KEY_COUNT) { idx ->
            val row = idx / 4
            val col = idx % 4
            val off = srcOffsets[idx]
            val sw = ((PHOTO_COL_RIGHT[col] - PHOTO_COL_LEFT[col]) * iw).roundToInt().coerceIn(1, iw - off.x)
            val sh = ((PHOTO_ROW_BOTTOM[row] - PHOTO_ROW_TOP[row]) * ih).roundToInt().coerceIn(1, ih - off.y)
            IntSize(sw, sh)
        }
    }

    // Pre-computed exact integer crop offsets dynamically derived from actual bitmap dimensions
    // so atlas slicing remains pixel-exact across all densities and drawable-nodpi WebP assets.
    val sci1stW = sci1stAtlas?.width ?: 1024
    val sci1stH = sci1stAtlas?.height ?: 1280
    val sciAtlasCellW = (sci1stW / 4).coerceAtLeast(1)
    val sciAtlasCellH = (sci1stH / 5).coerceAtLeast(1)
    val sciAtlasInsetX = (sciAtlasCellW * SCI_CROP_INSET / SCI_CELL_SIZE).coerceAtLeast(0)
    val sciAtlasInsetY = (sciAtlasCellH * SCI_CROP_INSET / SCI_CELL_SIZE).coerceAtLeast(0)
    val sciCellOffsets = remember(sci1stW, sci1stH) {
        Array(KEY_COUNT) { idx ->
            val row = idx / 4
            val col = idx % 4
            IntOffset(col * sciAtlasCellW + sciAtlasInsetX, row * sciAtlasCellH + sciAtlasInsetY)
        }
    }
    val sciCellSize = remember(sci1stW, sci1stH) {
        IntSize(
            (sciAtlasCellW - sciAtlasInsetX * 2).coerceAtLeast(1),
            (sciAtlasCellH - sciAtlasInsetY * 2).coerceAtLeast(1)
        )
    }
    val sciRadW = sciRadBitmap?.width ?: 256
    val sciRadH = sciRadBitmap?.height ?: 256
    val sciRadInsetX = (sciRadW * SCI_CROP_INSET / SCI_CELL_SIZE).coerceAtLeast(0)
    val sciRadInsetY = (sciRadH * SCI_CROP_INSET / SCI_CELL_SIZE).coerceAtLeast(0)
    val sciRadOffset = remember(sciRadW, sciRadH) {
        IntOffset(sciRadInsetX, sciRadInsetY)
    }
    val sciRadSize = remember(sciRadW, sciRadH) {
        IntSize(
            (sciRadW - sciRadInsetX * 2).coerceAtLeast(1),
            (sciRadH - sciRadInsetY * 2).coerceAtLeast(1)
        )
    }
    val sciHypW = sciHypAtlas?.width ?: 768
    val sciHypH = sciHypAtlas?.height ?: 512
    val sciHypCellW = (sciHypW / 3).coerceAtLeast(1)
    val sciHypCellH = (sciHypH / 2).coerceAtLeast(1)
    val sciHypInsetX = (sciHypCellW * SCI_CROP_INSET / SCI_CELL_SIZE).coerceAtLeast(0)
    val sciHypInsetY = (sciHypCellH * SCI_CROP_INSET / SCI_CELL_SIZE).coerceAtLeast(0)
    val sciHypOffsets1st = remember(sciHypW, sciHypH) {
        Array(3) { col -> IntOffset(col * sciHypCellW + sciHypInsetX, sciHypInsetY) }
    }
    val sciHypOffsets2nd = remember(sciHypW, sciHypH) {
        Array(3) { col -> IntOffset(col * sciHypCellW + sciHypInsetX, sciHypCellH + sciHypInsetY) }
    }
    val sciHypSize = remember(sciHypW, sciHypH) {
        IntSize(
            (sciHypCellW - sciHypInsetX * 2).coerceAtLeast(1),
            (sciHypCellH - sciHypInsetY * 2).coerceAtLeast(1)
        )
    }

    // Single shared pre-allocated paint & shader pack for ALL 20 circular keys (0 allocations per 120Hz frame!)
    val sharedKeyPaints = remember(density) {
        with(density) {
            SharedKeyPressPaints(
                wellCavity = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF5A5852).toArgb()
                    maskFilter = BlurMaskFilter(2.2.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                },
                innerCavityAo = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF171614).toArgb()
                    maskFilter = BlurMaskFilter(3.0.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                },
                airShadow = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF141310).toArgb()
                    maskFilter = BlurMaskFilter(7.5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                },
                coinEdgeIvory = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFFC5BFA9).toArgb()
                },
                coinEdgeCoral = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFFB1584B).toArgb()
                },
                coinEdgeBlue = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF5A7996).toArgb()
                },
                coinShadePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF181612).toArgb()
                },
                coinSpecPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFFFFFFFF).toArgb()
                },
                coralGlow = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF942B22).toArgb()
                    maskFilter = BlurMaskFilter(3.8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                },
                blueGlow = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF2E547A).toArgb()
                    maskFilter = BlurMaskFilter(3.8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                },
                vertRimShader = LinearGradient(
                    0f, 0f, 0f, 1f,
                    intArrayOf(
                        Color(0xFF121210).copy(alpha = 0.34f).toArgb(),
                        Color(0xFF181814).copy(alpha = 0.12f).toArgb(),
                        0x00000000,
                        Color(0xFF121210).copy(alpha = 0.10f).toArgb()
                    ),
                    floatArrayOf(0f, 0.33f, 0.66f, 1f),
                    Shader.TileMode.CLAMP
                ),
                horizRimShader = LinearGradient(
                    0f, 0f, 1f, 0f,
                    intArrayOf(
                        Color(0xFF121210).copy(alpha = 0.22f).toArgb(),
                        0x00000000,
                        Color(0xFF121210).copy(alpha = 0.10f).toArgb()
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                ),
                rimPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG),
                shaderMatrix = Matrix(),
                clipPath = Path(),
                maxTravelPx = 3.8.dp.toPx(),
                coinJumpPx = 15.dp.toPx(),
                coinMiniJumpPx = 9.5.dp.toPx(),
                coinEdgeThicknessPx = 4.6.dp.toPx(),
                wellExpandX = 1.4.dp.toPx(),
                wellExpandTop = 1.0.dp.toPx(),
                wellExpandBot = 2.8.dp.toPx(),
                aoInset = 0.5.dp.toPx(),
                aoBotExtra = 1.4.dp.toPx(),
                glowInsetX = 1.dp.toPx(),
                glowTop = 1.8.dp.toPx(),
                glowBotExtra = 2.2.dp.toPx()
            )
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val bodyW = maxWidth
        val bodyH = maxHeight
        val bodyWPx = with(density) { bodyW.toPx() }
        val bodyHPx = with(density) { bodyH.toPx() }
        val dragCancelSlopPx = with(density) { 20.dp.toPx() }

        metrics.bodyWPx = bodyWPx
        metrics.bodyHPx = bodyHPx
        metrics.keypadTopPx = bodyHPx * KEYPAD_TOUCH_TOP_FRAC
        metrics.dragCancelSlopPx = dragCancelSlopPx

        // Update exact key centers in primitive float arrays (zero Offset allocations during layout)
        for (row in 0 until 5) {
            val cy = bodyHPx * ((PHOTO_ROW_TOP[row] + PHOTO_ROW_BOTTOM[row]) * 0.5f)
            val rowBase = row * 4
            for (col in 0 until 4) {
                fingerController.keyCenterX[rowBase + col] =
                    bodyWPx * ((PHOTO_COL_LEFT[col] + PHOTO_COL_RIGHT[col]) * 0.5f)
                fingerController.keyCenterY[rowBase + col] = cy
            }
        }

        // 1. Keypad-ONLY unified multi-pointer touch router (strictly below the LCD so the
        //    top 3 brow buttons, LCD expression chips, and LCD backspace button receive all touches!).
        Box(
            modifier = Modifier
                .offset(y = bodyH * KEYPAD_TOUCH_TOP_FRAC)
                .width(bodyW)
                .height(bodyH * KEYPAD_TOUCH_HEIGHT_FRAC)
                .pointerInput(Unit) {
                    val activeTouches = HashMap<Long, ActiveKeyTouch>(8)

                    fun releaseKeyIfUnheld(keyIndex: Int) {
                        var stillHeld = false
                        for (touch in activeTouches.values) {
                            if (touch.keyIndex == keyIndex && !touch.cancelled) {
                                stillHeld = true
                                break
                            }
                        }
                        if (!stillHeld) {
                            keyPressJobs[keyIndex]?.cancel()
                            keyPressJobs[keyIndex] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                keyAnims[keyIndex].animateTo(
                                    targetValue = 0f,
                                    animationSpec = KEY_RELEASE_SPEC
                                )
                            }
                        }
                    }

                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val changes = event.changes
                            val bw = metrics.bodyWPx
                            val bh = metrics.bodyHPx
                            val topOffsetPx = metrics.keypadTopPx
                            val slop = metrics.dragCancelSlopPx

                            for (i in 0 until changes.size) {
                                val change = changes[i]
                                val pointerId = change.id.value
                                val chassisX = change.position.x
                                val chassisY = change.position.y + topOffsetPx

                                if (change.changedToDownIgnoreConsumed()) {
                                    if (!change.isConsumed) {
                                        val keyIndex = hitTestKeyIndex(
                                            chassisX,
                                            chassisY,
                                            bw,
                                            bh
                                        )
                                        if (keyIndex >= 0) {
                                            change.consume()
                                            activeTouches[pointerId] = ActiveKeyTouch(keyIndex)

                                            val spec = FLAT_KEYS[keyIndex]
                                            val isEmphasis = spec.style == CalcKeyStyle.EQUALS ||
                                                spec.style == CalcKeyStyle.CLEAR
                                            // 1. Non-blocking off-main-thread vibration (0.0ms UI stall)
                                            vibrationEngine.trigger(isEmphasis, currentHaptic)
                                            // 2. Synchronous UNDISPATCHED fingertip snap (0 frame delay!)
                                            fingerController.onKeyDown(keyIndex, pointerId)
                                            // 3. Synchronous UNDISPATCHED 3D key depression (exact 30ms!)
                                            keyPressJobs[keyIndex]?.cancel()
                                            keyPressJobs[keyIndex] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                keyAnims[keyIndex].animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = KEY_PRESS_SPEC
                                                )
                                            }
                                        }
                                    }
                                    continue
                                }

                                val active = activeTouches[pointerId] ?: continue

                                if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                    activeTouches.remove(pointerId)
                                    val cancelledBySwipe = active.cancelled || change.isConsumed
                                    fingerController.onKeyUp(pointerId, cancelledBySwipe = cancelledBySwipe)
                                    releaseKeyIfUnheld(active.keyIndex)
                                    if (!cancelledBySwipe) {
                                        change.consume()
                                        currentDispatchKeyIndex(active.keyIndex)
                                    }
                                } else if (change.isConsumed) {
                                    // Parent DeskWorkspaceScreen latched a desk swipe or coin-flip swipe in Initial pass
                                    activeTouches.remove(pointerId)
                                    active.cancelled = true
                                    fingerController.onKeyUp(pointerId, cancelledBySwipe = true)
                                    releaseKeyIfUnheld(active.keyIndex)
                                } else if (!isWithinKeyCancelBounds(
                                        active.keyIndex,
                                        chassisX,
                                        chassisY,
                                        bw,
                                        bh,
                                        slop
                                    )
                                ) {
                                    // Finger slid far off the keycap without committing
                                    activeTouches.remove(pointerId)
                                    active.cancelled = true
                                    fingerController.onKeyUp(pointerId, cancelledBySwipe = false)
                                    releaseKeyIfUnheld(active.keyIndex)
                                }
                            }
                        }
                    }
                }
        )

        // 2. Full-chassis zero-pointerInput 120Hz keycap & 3D mid-air coin-flip draw layer
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val totalW = size.width
                    val totalH = size.height
                    val paints = sharedKeyPaints
                    val modeT = modeFlipAnim.value
                    val secT = secondFlipAnim.value
                    val angT = angleFlipAnim.value
                    val hypT = hypFlipAnim.value
                    val isModeAnimating = modeT > 0.001f && modeT < 0.999f
                    val isRestingStandard = modeT <= 0.001f

                    fun drawSciKeyFace(
                        idx: Int,
                        useSecond: Boolean,
                        useRad: Boolean,
                        useHyp: Boolean,
                        dstOffset: IntOffset,
                        dstSize: IntSize
                    ) {
                        val bmp: ImageBitmap
                        val srcOff: IntOffset
                        val srcSz: IntSize
                        if (idx == 1 && useRad) {
                            bmp = sciRadBitmap ?: DeskTextureCache.getOrLoad(context, R.drawable.img_sci_key_rad)
                            srcOff = sciRadOffset
                            srcSz = sciRadSize
                        } else if (useHyp && idx in 4..6) {
                            val col = idx - 4
                            bmp = sciHypAtlas ?: DeskTextureCache.getOrLoad(context, R.drawable.img_sci_keys_hyp)
                            srcOff = if (useSecond) sciHypOffsets2nd[col] else sciHypOffsets1st[col]
                            srcSz = sciHypSize
                        } else if (useSecond) {
                            bmp = sci2ndAtlas ?: DeskTextureCache.getOrLoad(context, R.drawable.img_sci_keys_2nd)
                            srcOff = sciCellOffsets[idx]
                            srcSz = sciCellSize
                        } else {
                            bmp = sci1stAtlas ?: DeskTextureCache.getOrLoad(context, R.drawable.img_sci_keys_1st)
                            srcOff = sciCellOffsets[idx]
                            srcSz = sciCellSize
                        }
                        drawImage(
                            image = bmp,
                            srcOffset = srcOff,
                            srcSize = srcSz,
                            dstOffset = dstOffset,
                            dstSize = dstSize,
                            filterQuality = FilterQuality.High
                        )
                    }

                    for (idx in 0 until KEY_COUNT) {
                        val pressP = keyAnims[idx].value
                        val row = idx / 4
                        val col = idx % 4
                        val kx = totalW * PHOTO_COL_LEFT[col]
                        val ky = totalH * PHOTO_ROW_TOP[row]
                        val w = totalW * (PHOTO_COL_RIGHT[col] - PHOTO_COL_LEFT[col])
                        val h = totalH * (PHOTO_ROW_BOTTOM[row] - PHOTO_ROW_TOP[row])
                        val specStyle = FLAT_KEYS[idx].style
                        val isCoralKey = specStyle == CalcKeyStyle.CLEAR || specStyle == CalcKeyStyle.EQUALS
                        val isBlueKey = specStyle == CalcKeyStyle.FUNCTION

                        // Compute active coin-flip local progress `coinP` (0..1) if this coin is airborne
                        var coinP = 0f
                        var isMiniFlip = false
                        var showScientificFace = !isRestingStandard
                        var faceSecond = secT >= 0.5f
                        var faceRad = angT >= 0.5f
                        var faceHyp = hypT >= 0.5f

                        if (isModeAnimating) {
                            // Wave stagger across columns & rows so all 20 coins leap in a tactile diagonal ripple
                            val waveProgress = if (lastModeFlipToSci) modeT else (1f - modeT)
                            val colOrder = if (lastModeFlipToSci) (3 - col) else col
                            val delayFrac = colOrder * 0.052f + row * 0.028f
                            val localSpan = 0.72f
                            val localU = ((waveProgress - delayFrac) / localSpan).coerceIn(0f, 1f)
                            coinP = localU
                            showScientificFace = if (lastModeFlipToSci) (localU >= 0.5f) else (localU < 0.5f)
                        } else if (!isRestingStandard) {
                            // Selective mini coin-flips ONLY on keys whose face actually changes!
                            if (idx == 1 && angT > 0.001f && angT < 0.999f) {
                                coinP = angT
                                isMiniFlip = true
                                faceRad = angT >= 0.5f
                            } else if (idx in 4..6 && hypT > 0.001f && hypT < 0.999f) {
                                coinP = hypT
                                isMiniFlip = true
                                faceHyp = hypT >= 0.5f
                            } else if (SCI_SECOND_CHANGED_MASK[idx] && secT > 0.001f && secT < 0.999f) {
                                val delayFrac = col * 0.045f + row * 0.025f
                                val localSpan = 0.76f
                                val wave = if (currentSecondMode) secT else (1f - secT)
                                val localU = ((wave - delayFrac) / localSpan).coerceIn(0f, 1f)
                                coinP = localU
                                isMiniFlip = true
                                faceSecond = if (currentSecondMode) (localU >= 0.5f) else (localU < 0.5f)
                            }
                        }

                        val isCoinAirborne = coinP > 0.001f && coinP < 0.999f

                        // At rest in Standard mode and not pressed: draw NOTHING (100.00% untouched photo!)
                        if (!showScientificFace && !isCoinAirborne && pressP <= 0.004f) continue

                        if (isCoinAirborne) {
                            // === 3D MID-AIR COIN-FLIP PHYSICS ===
                            val angle = coinP * PI.toFloat()
                            val arc = sin(angle).coerceIn(0f, 1f)
                            val cosA = cos(angle)
                            val flipScaleX = abs(cosA).coerceAtLeast(0.055f)
                            val popScale = 1f + arc * (if (isMiniFlip) 0.11f else 0.17f)
                            val jumpY = -arc * (if (isMiniFlip) paints.coinMiniJumpPx else paints.coinJumpPx)

                            // 1. Recessed vacated socket + expanded floating drop shadow on the chassis below the coin
                            drawIntoCanvas { canvas ->
                                val nc = canvas.nativeCanvas
                                paints.wellCavity.alpha = (228f * (0.35f + 0.65f * arc)).roundToInt().coerceIn(0, 255)
                                nc.drawOval(
                                    kx - paints.wellExpandX,
                                    ky - paints.wellExpandTop,
                                    kx + w + paints.wellExpandX,
                                    ky + h + paints.wellExpandBot,
                                    paints.wellCavity
                                )
                                paints.innerCavityAo.alpha = (182f * (0.30f + 0.70f * arc)).roundToInt().coerceIn(0, 255)
                                nc.drawOval(
                                    kx + paints.aoInset,
                                    ky + paints.aoInset,
                                    kx + w - paints.aoInset,
                                    ky + h + paints.aoBotExtra,
                                    paints.innerCavityAo
                                )
                                // Soft floating coin shadow beneath the airborne keycap
                                val shW = w * (0.48f + 0.52f * flipScaleX) * (1f + arc * 0.14f)
                                val shH = h * (0.94f + arc * 0.08f)
                                val shCx = kx + w * 0.5f + arc * 3.5f
                                val shCy = ky + h * 0.5f + arc * 10f
                                paints.airShadow.alpha = (118f * arc).roundToInt().coerceIn(0, 255)
                                nc.drawOval(
                                    shCx - shW * 0.5f,
                                    shCy - shH * 0.5f,
                                    shCx + shW * 0.5f,
                                    shCy + shH * 0.5f,
                                    paints.airShadow
                                )
                            }

                            // 2. Airborne 3D coin geometry (flipped horizontally as scaleX narrows through 90°)
                            val cx = kx + w * 0.5f
                            val cy = ky + h * 0.5f + jumpY
                            val coinW = (w * popScale * flipScaleX).coerceAtLeast(5f)
                            val coinH = (h * popScale).coerceAtLeast(8f)
                            val dstLeft = cx - coinW * 0.5f
                            val dstTop = cy - coinH * 0.5f

                            // Visible 3D metallic/ceramic coin rim thickness behind the turning face
                            val edgeOffset = (if (cosA >= 0f) -1f else 1f) * (1f - flipScaleX) * paints.coinEdgeThicknessPx
                            val edgePaint = when {
                                isCoralKey -> paints.coinEdgeCoral
                                isBlueKey -> paints.coinEdgeBlue
                                else -> paints.coinEdgeIvory
                            }
                            drawIntoCanvas { canvas ->
                                val nc = canvas.nativeCanvas
                                nc.drawOval(
                                    dstLeft + edgeOffset,
                                    dstTop,
                                    dstLeft + coinW + edgeOffset,
                                    dstTop + coinH,
                                    edgePaint
                                )
                            }

                            // 3. Draw the active front or back circular face clipped cleanly to the turning oval
                            paints.clipPath.reset()
                            paints.clipPath.addOval(
                                Rect(dstLeft, dstTop, dstLeft + coinW, dstTop + coinH)
                            )
                            clipPath(paints.clipPath) {
                                val coinDstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt())
                                val coinDstSize = IntSize(coinW.roundToInt(), coinH.roundToInt())
                                if (showScientificFace) {
                                    drawSciKeyFace(idx, faceSecond, faceRad, faceHyp, coinDstOffset, coinDstSize)
                                } else {
                                    drawImage(
                                        image = chassisBitmap,
                                        srcOffset = srcOffsets[idx],
                                        srcSize = srcSizes[idx],
                                        dstOffset = coinDstOffset,
                                        dstSize = coinDstSize,
                                        filterQuality = FilterQuality.High
                                    )
                                }
                                // Realistic angle-dependent shading + edge specular glint as coin rotates past 90°
                                drawIntoCanvas { canvas ->
                                    val nc = canvas.nativeCanvas
                                    val tiltShade = ((1f - flipScaleX) * 62f).roundToInt().coerceIn(0, 90)
                                    if (tiltShade > 0) {
                                        paints.coinShadePaint.alpha = tiltShade
                                        nc.drawRect(dstLeft, dstTop, dstLeft + coinW, dstTop + coinH, paints.coinShadePaint)
                                    }
                                    val glint = (1f - abs(coinP - 0.5f) * 6f).coerceIn(0f, 1f)
                                    if (glint > 0.01f) {
                                        paints.coinSpecPaint.alpha = (glint * 96f).roundToInt().coerceIn(0, 120)
                                        nc.drawRect(dstLeft, dstTop, dstLeft + coinW, dstTop + coinH, paints.coinSpecPaint)
                                    }
                                }
                            }
                            continue
                        }

                        // === RESTING SCIENTIFIC KEYCAP OR DEPRESSED STANDARD/SCIENTIFIC KEYCAP ===
                        // Latched physical depression for toggled-on `2nd` (idx=0) and `hyp` (idx=2):
                        // stays naturally sunken in its shaded keywell instead of drawing a bright white ring.
                        val latchP = if (showScientificFace) {
                            when (idx) {
                                0 -> secT * 0.86f
                                2 -> hypT * 0.86f
                                else -> 0f
                            }
                        } else {
                            0f
                        }
                        val effectivePressP = maxOf(pressP, latchP)

                        if (effectivePressP > 0.004f) {
                            // 1. Recessed circular keywell cavity covering resting key & cast shadow
                            drawIntoCanvas { canvas ->
                                val nc = canvas.nativeCanvas
                                paints.wellCavity.alpha = (224f * effectivePressP).roundToInt().coerceIn(0, 255)
                                nc.drawOval(
                                    kx - paints.wellExpandX,
                                    ky - paints.wellExpandTop,
                                    kx + w + paints.wellExpandX,
                                    ky + h + paints.wellExpandBot,
                                    paints.wellCavity
                                )

                                paints.innerCavityAo.alpha = (168f * effectivePressP).roundToInt().coerceIn(0, 255)
                                nc.drawOval(
                                    kx + paints.aoInset,
                                    ky + paints.aoInset,
                                    kx + w - paints.aoInset,
                                    ky + h + paints.aoBotExtra,
                                    paints.innerCavityAo
                                )

                                if (isCoralKey) {
                                    paints.coralGlow.alpha = (110f * effectivePressP).roundToInt().coerceIn(0, 255)
                                    nc.drawOval(
                                        kx + paints.glowInsetX,
                                        ky + paints.glowTop,
                                        kx + w - paints.glowInsetX,
                                        ky + h + paints.glowBotExtra,
                                        paints.coralGlow
                                    )
                                } else if (isBlueKey) {
                                    paints.blueGlow.alpha = (95f * effectivePressP).roundToInt().coerceIn(0, 255)
                                    nc.drawOval(
                                        kx + paints.glowInsetX,
                                        ky + paints.glowTop,
                                        kx + w - paints.glowInsetX,
                                        ky + h + paints.glowBotExtra,
                                        paints.blueGlow
                                    )
                                }
                            }
                        }

                        // 2. Resting scientific or depressed exact circular photographic keycap
                        val shrinkX = w * 0.024f * effectivePressP
                        val shrinkY = h * 0.024f * effectivePressP
                        val shiftY = paints.maxTravelPx * effectivePressP
                        // Slight +1px bleed coverage at rest in Scientific mode so underlying standard rim never peeks out
                        val restBleed = if (showScientificFace && effectivePressP <= 0.004f) 1.2f else 0f
                        val dstLeft = kx + shrinkX - restBleed
                        val dstTop = ky + shiftY - restBleed
                        val dstWidth = (w - shrinkX * 2f + restBleed * 2f).coerceAtLeast(8f)
                        val dstHeight = (h - shrinkY * 1.6f + restBleed * 2f).coerceAtLeast(8f)

                        paints.clipPath.reset()
                        paints.clipPath.addOval(
                            Rect(
                                left = dstLeft,
                                top = dstTop,
                                right = dstLeft + dstWidth,
                                bottom = dstTop + dstHeight
                            )
                        )

                        clipPath(paints.clipPath) {
                            val keyDstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt())
                            val keyDstSize = IntSize(dstWidth.roundToInt(), dstHeight.roundToInt())
                            if (showScientificFace) {
                                drawSciKeyFace(idx, faceSecond, faceRad, faceHyp, keyDstOffset, keyDstSize)
                            } else {
                                drawImage(
                                    image = chassisBitmap,
                                    srcOffset = srcOffsets[idx],
                                    srcSize = srcSizes[idx],
                                    dstOffset = keyDstOffset,
                                    dstSize = keyDstSize,
                                    filterQuality = FilterQuality.High
                                )
                            }

                            if (effectivePressP > 0.004f) {
                                // 3. Zero-allocation pre-cached directional rim depression shadows
                                drawIntoCanvas { canvas ->
                                    val nc = canvas.nativeCanvas
                                    val rimAlpha = (255f * effectivePressP).roundToInt().coerceIn(0, 255)
                                    paints.shaderMatrix.setScale(dstWidth, dstHeight)
                                    paints.shaderMatrix.postTranslate(dstLeft, dstTop)

                                    paints.vertRimShader.setLocalMatrix(paints.shaderMatrix)
                                    paints.rimPaint.shader = paints.vertRimShader
                                    paints.rimPaint.alpha = rimAlpha
                                    nc.drawRect(dstLeft, dstTop, dstLeft + dstWidth, dstTop + dstHeight, paints.rimPaint)

                                    paints.horizRimShader.setLocalMatrix(paints.shaderMatrix)
                                    paints.rimPaint.shader = paints.horizRimShader
                                    paints.rimPaint.alpha = rimAlpha
                                    nc.drawRect(dstLeft, dstTop, dstLeft + dstWidth, dstTop + dstHeight, paints.rimPaint)
                                }
                            }
                        }
                    }
                }
        )

        // Lightweight accessibility + testTag semantics layer (zero pointerInput, zero draw cost)
        for (row in 0 until 5) {
            val rowTopF = PHOTO_ROW_TOP[row]
            val rowHeightF = PHOTO_ROW_BOTTOM[row] - rowTopF
            val rowBase = row * 4
            for (col in 0 until 4) {
                val colLeftF = PHOTO_COL_LEFT[col]
                val colWidthF = PHOTO_COL_RIGHT[col] - colLeftF
                val keyIdx = rowBase + col
                val spec = FLAT_KEYS[keyIdx]
                val stdCd = stringResource(id = spec.contentDescRes)
                val effectiveCd = if (keypadMode == KeypadMode.SCIENTIFIC) {
                    if (keyIdx == 1 && angleMode == AngleMode.RAD) {
                        "RAD"
                    } else if (isHypMode && keyIdx in 4..6) {
                        val base = when (keyIdx) {
                            4 -> "sinh"
                            5 -> "cosh"
                            else -> "tanh"
                        }
                        if (isSecondMode) "$base⁻¹" else base
                    } else if (isSecondMode) {
                        SCI_KEY_LABELS_2ND[keyIdx]
                    } else {
                        SCI_KEY_LABELS_1ST[keyIdx]
                    }
                } else {
                    stdCd
                }
                Box(
                    modifier = Modifier
                        .offset(x = bodyW * colLeftF, y = bodyH * rowTopF)
                        .width(bodyW * colWidthF)
                        .height(bodyH * rowHeightF)
                        .testTag(if (keypadMode == KeypadMode.SCIENTIFIC) "sci_key_$keyIdx" else spec.testTag)
                        .semantics {
                            contentDescription = effectiveCd
                            role = Role.Button
                            onClick {
                                currentDispatchKeyIndex(keyIdx)
                                true
                            }
                        }
                )
            }
        }

        // Permanently mounted, zero-recomposition GPU-layered fingertip overlay
        val keyWidthDp = bodyW * 0.195f
        FingertipPressOverlay(
            controller = fingerController,
            keyWidthDp = keyWidthDp,
            modifier = Modifier.fillMaxSize()
        )
    }
}

private class SharedKeyPressPaints(
    val wellCavity: AndroidPaint,
    val innerCavityAo: AndroidPaint,
    val airShadow: AndroidPaint,
    val coinEdgeIvory: AndroidPaint,
    val coinEdgeCoral: AndroidPaint,
    val coinEdgeBlue: AndroidPaint,
    val coinShadePaint: AndroidPaint,
    val coinSpecPaint: AndroidPaint,
    val coralGlow: AndroidPaint,
    val blueGlow: AndroidPaint,
    val vertRimShader: LinearGradient,
    val horizRimShader: LinearGradient,
    val rimPaint: AndroidPaint,
    val shaderMatrix: Matrix,
    val clipPath: Path,
    val maxTravelPx: Float,
    val coinJumpPx: Float,
    val coinMiniJumpPx: Float,
    val coinEdgeThicknessPx: Float,
    val wellExpandX: Float,
    val wellExpandTop: Float,
    val wellExpandBot: Float,
    val aoInset: Float,
    val aoBotExtra: Float,
    val glowInsetX: Float,
    val glowTop: Float,
    val glowBotExtra: Float
)

private class FingertipShadowPaints(
    val padShader: RadialGradient,
    val midShader: RadialGradient,
    val padPaint: AndroidPaint,
    val midPaint: AndroidPaint,
    val matrix: Matrix,
    val dp1Px: Float
)

/**
 * Permanently mounted, zero-recomposition, zero-allocation GPU-layered fingertip overlay.
 *
 * Reads `controller.fingerAlpha.value`, `controller.fingerPressDepth.value`, and
 * `controller.targetCenter` ONLY inside `Canvas` draw and `graphicsLayer` scopes so rapid
 * consecutive key presses never recompose this composable or wait on `LaunchedEffect`.
 */
@Composable
private fun FingertipPressOverlay(
    controller: FingerOverlayController,
    keyWidthDp: Dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val fingerBitmap = rememberAsyncDeskImageBitmap(resId = R.drawable.img_fingertip_cutout, immediate = false)
    val fingerCd = stringResource(id = R.string.cd_fingertip_press)

    // Uniformly scale fingertip size proportionally to actual key width (~60% of key width)
    val fingerSizeDp = (keyWidthDp * 3.55f).coerceIn(235.dp, 370.dp)
    val shadowScale = (fingerSizeDp / 166.dp).coerceIn(1.25f, 2.3f)
    val fingerSizePx = with(density) { fingerSizeDp.toPx() }
    val anchorX = fingerSizePx * 0.365f
    val anchorY = fingerSizePx * 0.345f
    val maxPressShiftPx = with(density) { 4.8.dp.toPx() }

    // Pre-allocated normalized radial shadow shaders (0 object allocations per 120Hz frame!)
    val shadowPaints = remember(density) {
        val padShader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                Color(0xFF1F1C18).copy(alpha = 0.48f).toArgb(),
                Color(0xFF1F1C18).copy(alpha = 0.18f).toArgb(),
                0x00000000
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        val midShader = RadialGradient(
            0f, 0f, 1f,
            intArrayOf(
                Color(0xFF26231E).copy(alpha = 0.19f).toArgb(),
                Color(0xFF26231E).copy(alpha = 0.045f).toArgb(),
                0x00000000
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        FingertipShadowPaints(
            padShader = padShader,
            midShader = midShader,
            padPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { shader = padShader },
            midPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { shader = midShader },
            matrix = Matrix(),
            dp1Px = with(density) { 1.dp.toPx() }
        )
    }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = controller.fingerAlpha.value }
        ) {
            val a = controller.fingerAlpha.value
            if (a <= 0.01f) return@Canvas

            val target = controller.targetCenter
            val depth = controller.fingerPressDepth.value
            val hoverDist = 1f - depth
            val pressShift = maxPressShiftPx * depth
            val dpScale = shadowPaints.dp1Px * shadowScale

            val padX = target.x - (2f + 3f * hoverDist) * dpScale
            val padY = target.y + pressShift + (3f + 4f * hoverDist) * dpScale
            val padRadius = (20f + 7f * hoverDist) * dpScale

            val midX = target.x - (23f + 4f * hoverDist) * dpScale
            val midY = target.y + pressShift + (30f + 5f * hoverDist) * dpScale
            val midRadius = (33f + 5f * hoverDist) * dpScale

            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas

                shadowPaints.matrix.setScale(padRadius, padRadius)
                shadowPaints.matrix.postTranslate(padX, padY)
                shadowPaints.padShader.setLocalMatrix(shadowPaints.matrix)
                shadowPaints.padPaint.alpha = ((0.42f + 0.58f * depth) * 255f).roundToInt().coerceIn(0, 255)
                nc.drawCircle(padX, padY, padRadius, shadowPaints.padPaint)

                shadowPaints.matrix.setScale(midRadius, midRadius)
                shadowPaints.matrix.postTranslate(midX, midY)
                shadowPaints.midShader.setLocalMatrix(shadowPaints.matrix)
                shadowPaints.midPaint.alpha = ((0.68f + 0.32f * depth) * 255f).roundToInt().coerceIn(0, 255)
                nc.drawCircle(midX, midY, midRadius, shadowPaints.midPaint)
            }
        }

        if (fingerBitmap != null) {
            Image(
                bitmap = fingerBitmap,
                contentDescription = fingerCd,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .size(fingerSizeDp)
                    .graphicsLayer {
                        val a = controller.fingerAlpha.value
                        alpha = a * 0.98f
                        if (a > 0.005f) {
                            val target = controller.targetCenter
                            val depth = controller.fingerPressDepth.value
                            transformOrigin = TransformOrigin(0.365f, 0.345f)
                            translationX = target.x - anchorX
                            translationY = target.y - anchorY + (maxPressShiftPx * depth)
                            val scale = 1.02f - (0.045f * depth)
                            scaleX = -scale
                            scaleY = scale
                        }
                    }
            )
        }
    }
}

private fun resolveKeyVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}.getOrNull()
