package com.example.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.util.AppLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.math.AngleMode
import com.example.domain.math.DisplayLayoutMode
import com.example.domain.math.EvalResult
import com.example.domain.math.ExprCursor
import com.example.domain.math.KeypadMode
import com.example.domain.math.MathConst
import com.example.domain.math.MathFunc
import com.example.domain.math.MathOp
import com.example.ui.theme.CasioLegendBlue
import com.example.ui.theme.CasioLegendDark
import com.example.ui.theme.DeskWoodShadow
import com.example.ui.theme.Dseg14ClassicFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.viewmodel.CalculatorSurfaceUiState
import com.example.ui.viewmodel.CalculatorUiState
import com.example.ui.viewmodel.toCalculatorSurfaceState
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

private data class RelativeHitboxRect(
    val leftPx: Float = 0f,
    val topPx: Float = 0f,
    val widthPx: Float = 0f,
    val heightPx: Float = 0f
) {
    val isValid: Boolean get() = widthPx > 1f && heightPx > 1f

    fun differsFrom(other: RelativeHitboxRect): Boolean =
        abs(leftPx - other.leftPx) > 0.5f ||
            abs(topPx - other.topPx) > 0.5f ||
            abs(widthPx - other.widthPx) > 0.5f ||
            abs(heightPx - other.heightPx) > 0.5f
}

/**
 * 1:1 Direct Photorealistic Casio Calculator Hardware Layer.
 *
 * Renders the full-resolution calculator chassis photograph (`img_casio_chassis_photo`, 1428x2880)
 * completely unaltered on the brushed anodized chassis, CASIO emblem, solar panel, top buttons,
 * all 20 resting keys (with their real shadows, wear, and legends), and engraved chin.
 *
 * Extracts a clean brushed-aluminum tile once from the blank top brow (`x=0.42..0.58, y=0.015..0.064`)
 * so both the realistic circular Undo-Clear bezel button (right next to `≡ Akıllı`) and the
 * slightly lightened number boxes inside the LCD share the exact native metal grain of the chassis.
 */
private const val NATIVE_CHASSIS_HEIGHT_OVER_WIDTH = 2880f / 1428f

@Composable
fun PhotorealisticCalculator(
    state: CalculatorUiState,
    onToggleLayout: () -> Unit,
    onUndoClear: () -> Unit,
    onToggleFinger: () -> Unit,
    onOpenLabelArchive: () -> Unit,
    onBackspace: () -> Unit,
    onRemoveLastToken: () -> Unit,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (MathOp) -> Unit,
    onParenthesis: () -> Unit,
    onToggleSign: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onToggleSecond: () -> Unit = {},
    onToggleAngleMode: () -> Unit = {},
    onToggleHyp: () -> Unit = {},
    onScientificFunction: (MathFunc) -> Unit = {},
    onConstant: (MathConst) -> Unit = {},
    onAns: () -> Unit = {},
    onRand: () -> Unit = {},
    onMoveCursor: (ExprCursor) -> Unit,
    onTokenSingleTap: (Long) -> Unit,
    onTokenLongPress: (Long) -> Unit,
    onDismissPopovers: () -> Unit,
    onLiveTokenAnnotation: (Long, String, String) -> Unit,
    onSaveTokenAnnotation: (Long, String, String) -> Unit,
    onOpenCategoryPicker: (noteLabel: String, currentCategoryId: String, tokenId: Long?) -> Unit = { _, _, _ -> },
    onDisplayBoundsChanged: (Rect) -> Unit = {},
    onBackspaceExtensionBoundsChanged: (Rect) -> Unit = {},
    isDeskPanning: Boolean = false,
    isSurfaceVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    PhotorealisticCalculator(
        state = state.toCalculatorSurfaceState(),
        onToggleLayout = onToggleLayout,
        onUndoClear = onUndoClear,
        onToggleFinger = onToggleFinger,
        onOpenLabelArchive = onOpenLabelArchive,
        onBackspace = onBackspace,
        onRemoveLastToken = onRemoveLastToken,
        onDigit = onDigit,
        onDecimal = onDecimal,
        onOperator = onOperator,
        onParenthesis = onParenthesis,
        onToggleSign = onToggleSign,
        onClear = onClear,
        onEquals = onEquals,
        onToggleSecond = onToggleSecond,
        onToggleAngleMode = onToggleAngleMode,
        onToggleHyp = onToggleHyp,
        onScientificFunction = onScientificFunction,
        onConstant = onConstant,
        onAns = onAns,
        onRand = onRand,
        onMoveCursor = onMoveCursor,
        onTokenSingleTap = onTokenSingleTap,
        onTokenLongPress = onTokenLongPress,
        onDismissPopovers = onDismissPopovers,
        onLiveTokenAnnotation = onLiveTokenAnnotation,
        onSaveTokenAnnotation = onSaveTokenAnnotation,
        onOpenCategoryPicker = onOpenCategoryPicker,
        onDisplayBoundsChanged = onDisplayBoundsChanged,
        onBackspaceExtensionBoundsChanged = onBackspaceExtensionBoundsChanged,
        isDeskPanning = isDeskPanning,
        isSurfaceVisible = isSurfaceVisible,
        modifier = modifier
    )
}

@Composable
fun PhotorealisticCalculator(
    state: CalculatorSurfaceUiState,
    onToggleLayout: () -> Unit,
    onUndoClear: () -> Unit,
    onToggleFinger: () -> Unit,
    onOpenLabelArchive: () -> Unit,
    onBackspace: () -> Unit,
    onRemoveLastToken: () -> Unit,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (MathOp) -> Unit,
    onParenthesis: () -> Unit,
    onToggleSign: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onToggleSecond: () -> Unit = {},
    onToggleAngleMode: () -> Unit = {},
    onToggleHyp: () -> Unit = {},
    onScientificFunction: (MathFunc) -> Unit = {},
    onConstant: (MathConst) -> Unit = {},
    onAns: () -> Unit = {},
    onRand: () -> Unit = {},
    onMoveCursor: (ExprCursor) -> Unit,
    onTokenSingleTap: (Long) -> Unit,
    onTokenLongPress: (Long) -> Unit,
    onDismissPopovers: () -> Unit,
    onLiveTokenAnnotation: (Long, String, String) -> Unit,
    onSaveTokenAnnotation: (Long, String, String) -> Unit,
    onOpenCategoryPicker: (noteLabel: String, currentCategoryId: String, tokenId: Long?) -> Unit = { _, _, _ -> },
    onDisplayBoundsChanged: (Rect) -> Unit = {},
    onBackspaceExtensionBoundsChanged: (Rect) -> Unit = {},
    isDeskPanning: Boolean = false,
    isSurfaceVisible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val chassisBitmap = rememberDeskImageBitmap(resId = R.drawable.img_casio_chassis_photo)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val backspaceExtScope = rememberCoroutineScope()
    val vibrationEngine = rememberKeyVibrationEngine()
    val onKeyVibrate = remember(vibrationEngine, haptic) {
        { isEmphasis: Boolean -> vibrationEngine.trigger(isEmphasis, haptic) }
    }
    val currentHasTokens by rememberUpdatedState(state.tokens.isNotEmpty())
    val currentOnBackspace by rememberUpdatedState(onBackspace)
    val currentOnRemoveLastToken by rememberUpdatedState(onRemoveLastToken)
    val currentOnKeyVibrate by rememberUpdatedState(onKeyVibrate)
    var externalBackspacePressed by remember { mutableStateOf(false) }
    val overlapPx = with(density) { 4.dp.toPx() }
    var backspaceExtRect by remember { mutableStateOf(RelativeHitboxRect()) }
    val layoutBoundsHolder = remember {
        object {
            var rootTopLeft: Offset = Offset.Zero
            var rootWidthPx: Float = 0f
            var backspaceInRoot: Rect = Rect.Zero
        }
    }
    val recomputeBackspaceExt = remember(overlapPx) {
        {
            val bs = layoutBoundsHolder.backspaceInRoot
            val rw = layoutBoundsHolder.rootWidthPx
            if (!bs.isEmpty && rw > 0f) {
                val extLeft = (bs.right - layoutBoundsHolder.rootTopLeft.x - overlapPx).coerceIn(0f, rw)
                val extTop = (bs.top - layoutBoundsHolder.rootTopLeft.y - overlapPx).coerceAtLeast(0f)
                val extW = (rw - extLeft).coerceAtLeast(0f)
                val extH = (bs.height + overlapPx * 2f).coerceAtLeast(0f)
                val candidate = RelativeHitboxRect(extLeft, extTop, extW, extH)
                if (candidate.differsFrom(backspaceExtRect)) {
                    backspaceExtRect = candidate
                }
            }
        }
    }
    val onBackspaceBoundsCallback = remember(recomputeBackspaceExt) {
        { rect: Rect ->
            layoutBoundsHolder.backspaceInRoot = rect
            recomputeBackspaceExt()
        }
    }

    // Crop the clean, shadow-free warm pearl-cream region from the blank top brow once per process
    val (chassisTileBitmap, chassisTextureBrush) = remember(chassisBitmap) {
        DeskTextureCache.getOrCreateChassisTile(chassisBitmap)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                layoutBoundsHolder.rootTopLeft = coords.positionInRoot()
                layoutBoundsHolder.rootWidthPx = coords.size.width.toFloat()
                recomputeBackspaceExt()
            }
    ) {
        // On taller phones (e.g. 21:9, 22:9), lock the chassis to its native 1428x2880 aspect ratio
        // horizontally centered at TopCenter so resolution stays crisp and the existing oak desk wood
        // shows naturally beneath the calculator without vertical stretching.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 10.dp),
            contentAlignment = Alignment.TopCenter
        ) {
        val maxBodyW = (minOf(maxWidth, 520.dp) - 3.dp).coerceAtLeast(1.dp)
        val maxBodyH = (maxHeight - 6.dp).coerceAtLeast(1.dp)
        val aspectBodyW = minOf(maxBodyW, maxBodyH / NATIVE_CHASSIS_HEIGHT_OVER_WIDTH)
        val outerW = aspectBodyW + 3.dp
        val outerH = aspectBodyW * NATIVE_CHASSIS_HEIGHT_OVER_WIDTH + 6.dp

        // Real 3-Layer Optical Gaussian Studio Desk Shadows behind the photographed pearl-cream chassis
        Box(
            modifier = Modifier
                .width(outerW)
                .height(outerH)
                .drawWithCache {
                    // Exact outer corner radius measured from 507x1024 body: 37.5 / 507 = 0.0740f
                    val cornerPx = size.width * 0.0740f

                    val farAmbientPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = DeskWoodShadow.copy(alpha = 0.26f).toArgb()
                        maskFilter = BlurMaskFilter(18.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }
                    val midCastPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = Color(0xFF1D1813).copy(alpha = 0.30f).toArgb()
                        maskFilter = BlurMaskFilter(9.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }
                    val contactAoPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = Color(0xFF111418).copy(alpha = 0.42f).toArgb()
                        maskFilter = BlurMaskFilter(3.5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }

                    val farDx = 8.dp.toPx()
                    val farDy = 15.dp.toPx()
                    val midDx = 4.5.dp.toPx()
                    val midDy = 9.dp.toPx()
                    val aoDx = 1.5.dp.toPx()
                    val aoDy = 4.dp.toPx()
                    val bodyW = size.width - 3.dp.toPx()
                    val bodyH = size.height - 6.dp.toPx()

                    onDrawBehind {
                        drawIntoCanvas { canvas ->
                            val nc = canvas.nativeCanvas
                            nc.drawRoundRect(
                                farDx, farDy, farDx + bodyW, farDy + bodyH,
                                cornerPx, cornerPx, farAmbientPaint
                            )
                            nc.drawRoundRect(
                                midDx, midDy, midDx + bodyW, midDy + bodyH,
                                cornerPx, cornerPx, midCastPaint
                            )
                            nc.drawRoundRect(
                                aoDx, aoDy, aoDx + bodyW + 0.8.dp.toPx(), aoDy + bodyH + 1.2.dp.toPx(),
                                cornerPx, cornerPx, contactAoPaint
                            )
                        }
                    }
                }
                .padding(end = 3.dp, bottom = 6.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = if (isDeskPanning) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
            ) {
                val bodyW = maxWidth
                val bodyH = maxHeight

                // 1. 1:1 Photorealistic Casio Calculator Photograph (with localized English `≡ Smart` cap & chin title)
                val isTurkishLocale = AppLocale.isTurkish(LocalContext.current)
                StaticChassisPhoto(
                    chassisBitmap = chassisBitmap,
                    bodyW = bodyW,
                    bodyH = bodyH,
                    showEnglishSmartButton = !isTurkishLocale
                )

                // 1.5. RETRO RED DSEG14 CLASSIC LED STATUS PANEL INSIDE THE TOP-RIGHT SOLAR GLASS
                //      Lights up ONLY active modes (2ND, RAD/DEG, HYP, MEM) in bright glowing red LED,
                //      or flashes the entire glass panel red with `E R R O R` on math errors (e.g. 1 ÷ 0).
                SolarRetroLedPanel(
                    bodyW = bodyW,
                    bodyH = bodyH,
                    isError = state.liveResult is EvalResult.Error,
                    isSecondMode = state.isSecondMode,
                    angleMode = state.angleMode,
                    keypadMode = state.keypadMode,
                    isHypMode = state.isHypMode,
                    hasAnsMemory = state.hasAnsMemory,
                    isBlinkActive = isSurfaceVisible && !isDeskPanning
                )

                // 2. TOP BROW HIT TARGETS + REALISTIC TEXTURED UNDO BUTTON (Skips during digit typing!)
                TopBrowControls(
                    bodyW = bodyW,
                    bodyH = bodyH,
                    chassisTileBitmap = chassisTileBitmap,
                    layoutMode = state.layoutMode,
                    canUndoClear = state.canUndoClear,
                    fingerAnimationEnabled = state.fingerAnimationEnabled,
                    onToggleLayout = onToggleLayout,
                    onUndoClear = onUndoClear,
                    onToggleFinger = onToggleFinger,
                    onOpenLabelArchive = onOpenLabelArchive
                )

                // 3. LIVE ANNOTATED LCD OVERLAY (Exact bounds of recessed LCD
                //    glass in 507x1024 chassis: left=0.054, top=0.087, width=0.892, height=0.319)
                Box(
                    modifier = Modifier
                        .offset(x = bodyW * 0.054f, y = bodyH * 0.087f)
                        .width(bodyW * 0.892f)
                        .height(bodyH * 0.319f)
                        .onGloballyPositioned { coords ->
                            onDisplayBoundsChanged(coords.boundsInRoot())
                        }
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    ExpressionDisplayCanvas(
                        tokens = state.tokens,
                        liveResult = state.liveResult,
                        layoutMode = state.layoutMode,
                        cursor = state.cursor,
                        chassisTextureBrush = chassisTextureBrush,
                        detailTokenId = state.detailTokenId,
                        editingNoteTokenId = state.editingNoteTokenId,
                        onMoveCursor = onMoveCursor,
                        onTokenSingleTap = onTokenSingleTap,
                        onTokenLongPress = onTokenLongPress,
                        onDismissPopovers = onDismissPopovers,
                        onLiveTokenAnnotation = onLiveTokenAnnotation,
                        onSaveTokenAnnotation = onSaveTokenAnnotation,
                        onOpenCategoryPicker = onOpenCategoryPicker,
                        onBackspace = onBackspace,
                        onRemoveLastToken = onRemoveLastToken,
                        onKeyVibrate = onKeyVibrate,
                        externalBackspacePressed = externalBackspacePressed,
                        onBackspaceBoundsInRoot = onBackspaceBoundsCallback,
                        keypadMode = state.keypadMode,
                        angleMode = state.angleMode,
                        isSecondMode = state.isSecondMode,
                        isHypMode = state.isHypMode,
                        isCursorActive = isSurfaceVisible && !isDeskPanning,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // 4. PIXEL-EXACT 20-KEY INTERACTIVE PRESS, 3D COIN-FLIP SCIENTIFIC MODE & FINGERTIP
                //    Receives only stable primitives/callbacks -> skips 100% during digit typing!
                PhotorealisticKeypad(
                    chassisBitmap = chassisBitmap,
                    fingerAnimationEnabled = state.fingerAnimationEnabled,
                    onDigit = onDigit,
                    onDecimal = onDecimal,
                    onOperator = onOperator,
                    onParenthesis = onParenthesis,
                    onToggleSign = onToggleSign,
                    onClear = onClear,
                    onEquals = onEquals,
                    keypadMode = state.keypadMode,
                    isSecondMode = state.isSecondMode,
                    angleMode = state.angleMode,
                    isHypMode = state.isHypMode,
                    onToggleSecond = onToggleSecond,
                    onToggleAngleMode = onToggleAngleMode,
                    onToggleHyp = onToggleHyp,
                    onScientificFunction = onScientificFunction,
                    onConstant = onConstant,
                    onAns = onAns,
                    onRand = onRand,
                    vibrationEngine = vibrationEngine,
                    modifier = Modifier.fillMaxSize()
                )

                // 4.5. STATIONARY LCD-ANGLE ROOM-WINDOW SUNLIGHT GLINT (0 recompositions, 0 idle VSync wakeups!)
                //      Drawn cleanly above both standard & scientific keycaps without intercepting touches.
                WindowSunlightReflectionOverlay(
                    isActive = isSurfaceVisible && !isDeskPanning,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        }

        // 5. INVISIBLE RIGHT-EDGE BACKSPACE HITBOX EXTENSION:
        //    Extends the tappable/holdable Backspace zone seamlessly across the right bezel all
        //    the way to the phone screen's far right edge while the visible capsule stops at the LCD glass.
        if (backspaceExtRect.isValid) {
            val ext = backspaceExtRect
            Box(
                modifier = Modifier
                    .offset { IntOffset(ext.leftPx.roundToInt(), ext.topPx.roundToInt()) }
                    .width(with(density) { ext.widthPx.toDp() })
                    .height(with(density) { ext.heightPx.toDp() })
                    .onGloballyPositioned { coords ->
                        onBackspaceExtensionBoundsChanged(coords.boundsInRoot())
                    }
                    .testTag("key_backspace_right_extension")
                    .backspaceHoldGesture(
                        scope = backspaceExtScope,
                        hasTokensProvider = { currentHasTokens },
                        onBackspaceProvider = { currentOnBackspace() },
                        onRemoveLastTokenProvider = { currentOnRemoveLastToken() },
                        onKeyVibrateProvider = { emphasis -> currentOnKeyVibrate(emphasis) },
                        onPressedChanged = { pressed -> externalBackspacePressed = pressed }
                    )
            )
        }
    }
}

private val SUNLIGHT_KEY_COL_L = floatArrayOf(0.0651f, 0.2978f, 0.5286f, 0.7594f)
private val SUNLIGHT_KEY_COL_R = floatArrayOf(0.2406f, 0.4714f, 0.7041f, 0.9349f)
private val SUNLIGHT_KEY_ROW_T = floatArrayOf(0.4434f, 0.5410f, 0.6387f, 0.7373f, 0.8350f)
private val SUNLIGHT_KEY_ROW_B = floatArrayOf(0.5293f, 0.6279f, 0.7256f, 0.8232f, 0.9209f)

// Smooth slow organic bell envelope (0 -> 1 -> 0) for stationary sunlight bloom & fade-out.
private fun sunlightBellEnvelope(u: Float): Float {
    if (u <= 0f || u >= 1f) return 0f
    return when {
        u < 0.42f -> {
            val k = u / 0.42f
            k * k * (3f - 2f * k)
        }
        u > 0.58f -> {
            val k = (1f - u) / 0.42f
            k * k * (3f - 2f * k)
        }
        else -> 1f
    }
}

/**
 * Completely stationary, subtle, slow-breathing room-window sunlight reflection aligned directly
 * with the LCD glass's natural upper-right → lower-left reflection line (~22.3° from vertical):
 *
 * - **Zero movement (0px translation):** Never slides horizontally or vertically; realistically
 *   blooms in place and softly fades back out.
 * - **Exact LCD reflection alignment:** Primary slender rays sit squarely on the left LCD reflection
 *   line and extend cleanly down onto the left keypad column.
 * - **Rare wider right-side bloom:** 1 out of 3 appearances gently illuminates a wider soft swath
 *   in place on the right side.
 * - **Natural subtle prominence & slow cadence:** 36s cycle with 5.4s, 5.0s, and 4.4s gentle glows
 *   (14.8s = 41% on) separated by 7.6s, 7.2s, and 6.4s completely dark intervals (21.2s = 59% off).
 * - **Zero idle Choreographer wakeups:** Sleeps with `delay(...)` during dark intervals, peak
 *   plateaus, offscreen states, and active desk panning so it consumes 0 GPU frames when idle.
 */
@Composable
private fun WindowSunlightReflectionOverlay(
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val glowProgress = remember { Animatable(0f) }
    val cycleMeta = remember {
        object {
            var isRightSide: Boolean = false
            var peakScale: Float = 1f
            var stepIndex: Int = 0
        }
    }

    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect

        suspend fun runGlowWindow(durationMs: Int, isRight: Boolean, peakScale: Float) {
            cycleMeta.isRightSide = isRight
            cycleMeta.peakScale = peakScale
            val bloomMs = (durationMs * 0.42f).roundToInt()
            val peakMs = (durationMs * 0.16f).roundToInt().toLong()
            val fadeMs = (durationMs - bloomMs - peakMs.toInt()).coerceAtLeast(1)
            if (glowProgress.value < 0.42f) {
                val remFrac = ((0.42f - glowProgress.value) / 0.42f).coerceIn(0f, 1f)
                glowProgress.animateTo(
                    targetValue = 0.42f,
                    animationSpec = tween(durationMillis = (bloomMs * remFrac).roundToInt().coerceAtLeast(1), easing = LinearEasing)
                )
            }
            if (glowProgress.value <= 0.58f) {
                delay(peakMs)
                glowProgress.snapTo(0.58f)
            }
            val remFadeFrac = ((1f - glowProgress.value) / 0.42f).coerceIn(0f, 1f)
            glowProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = (fadeMs * remFadeFrac).roundToInt().coerceAtLeast(1), easing = LinearEasing)
            )
            glowProgress.snapTo(0f)
        }

        while (true) {
            when (cycleMeta.stepIndex) {
                0 -> {
                    delay(800L)
                    cycleMeta.stepIndex = 1
                }
                1 -> {
                    runGlowWindow(durationMs = 5400, isRight = false, peakScale = 1.0f)
                    cycleMeta.stepIndex = 2
                }
                2 -> {
                    delay(7600L)
                    cycleMeta.stepIndex = 3
                }
                3 -> {
                    runGlowWindow(durationMs = 5000, isRight = false, peakScale = 0.88f)
                    cycleMeta.stepIndex = 4
                }
                4 -> {
                    delay(7200L)
                    cycleMeta.stepIndex = 5
                }
                5 -> {
                    runGlowWindow(durationMs = 4400, isRight = true, peakScale = 0.90f)
                    cycleMeta.stepIndex = 6
                }
                else -> {
                    delay(5600L)
                    cycleMeta.stepIndex = 0
                }
            }
        }
    }

    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val bodyCornerPx = w * 0.0740f
            val bodyClipPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = w,
                        bottom = h,
                        cornerRadius = CornerRadius(bodyCornerPx, bodyCornerPx)
                    )
                )
            }

            // Recessed LCD glass exact bounds matching PhotorealisticCalculator
            val lcdLeft = w * 0.054f
            val lcdTop = h * 0.087f
            val lcdRight = lcdLeft + w * 0.892f
            val lcdBottom = lcdTop + h * 0.319f
            val lcdCornerPx = 8.dp.toPx()
            val lcdClipPath = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = lcdLeft,
                        top = lcdTop,
                        right = lcdRight,
                        bottom = lcdBottom,
                        cornerRadius = CornerRadius(lcdCornerPx, lcdCornerPx)
                    )
                )
            }

            // Combined clip path for all 20 rounded 3D keycap domes
            val allKeysClipPath = Path().apply {
                for (r in 0 until 5) {
                    val top = h * SUNLIGHT_KEY_ROW_T[r]
                    val bottom = h * SUNLIGHT_KEY_ROW_B[r]
                    val insetY = (bottom - top) * 0.045f
                    for (c in 0 until 4) {
                        val left = w * SUNLIGHT_KEY_COL_L[c]
                        val right = w * SUNLIGHT_KEY_COL_R[c]
                        val insetX = (right - left) * 0.045f
                        addOval(
                            Rect(
                                left = left + insetX,
                                top = top + insetY,
                                right = right - insetX,
                                bottom = bottom - insetY
                            )
                        )
                    }
                }
            }

            // Exact normal vector perpendicular to the LCD photo's ~22.3° reflection line
            // (upper-right -> lower-left along LCD panel, aligned directly at the LCD glass sheen!)
            val nx = 0.925f
            val ny = 0.380f
            val span = w * 1.15f
            val halfSpan = span * 0.5f

            // Stationary anchor 1: Directly aligned with the LCD glass reflection edge on the left
            val leftCenterX = w * 0.29f
            val leftCenterY = h * 0.25f
            val leftStart = Offset(leftCenterX - nx * halfSpan, leftCenterY - ny * halfSpan)
            val leftEnd = Offset(leftCenterX + nx * halfSpan, leftCenterY + ny * halfSpan)

            // Stationary anchor 2: Rare wider soft sunlight bloom on the right side
            val rightCenterX = w * 0.78f
            val rightCenterY = h * 0.42f
            val rightStart = Offset(rightCenterX - nx * halfSpan, rightCenterY - ny * halfSpan)
            val rightEnd = Offset(rightCenterX + nx * halfSpan, rightCenterY + ny * halfSpan)

            // --- LEFT STATIONARY SLENDER RAYS (subtle, natural, aligned with LCD line) ---
            val leftBodyBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.000f to Color.Transparent,
                    0.375f to Color.Transparent,
                    0.392f to Color(0xFFFFFDF8).copy(alpha = 0.075f),
                    0.408f to Color.Transparent,
                    0.445f to Color.Transparent,
                    0.472f to Color(0xFFFFFDF9).copy(alpha = 0.085f),
                    0.496f to Color(0xFFFFFFFF).copy(alpha = 0.155f),
                    0.518f to Color(0xFFFFFCF6).copy(alpha = 0.075f),
                    0.542f to Color.Transparent,
                    0.568f to Color.Transparent,
                    0.584f to Color(0xFFFFFFFF).copy(alpha = 0.100f),
                    0.600f to Color.Transparent,
                    1.000f to Color.Transparent
                ),
                start = leftStart,
                end = leftEnd
            )
            val leftLcdBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.000f to Color.Transparent,
                    0.378f to Color.Transparent,
                    0.393f to Color(0xFFFFFFFF).copy(alpha = 0.105f),
                    0.408f to Color.Transparent,
                    0.452f to Color.Transparent,
                    0.476f to Color(0xFFFFFFFF).copy(alpha = 0.115f),
                    0.496f to Color(0xFFFFFFFF).copy(alpha = 0.195f),
                    0.515f to Color(0xFFFFFFFF).copy(alpha = 0.090f),
                    0.535f to Color.Transparent,
                    0.570f to Color.Transparent,
                    0.584f to Color(0xFFFFFFFF).copy(alpha = 0.130f),
                    0.598f to Color.Transparent,
                    1.000f to Color.Transparent
                ),
                start = leftStart,
                end = leftEnd
            )
            val leftKeyBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.000f to Color.Transparent,
                    0.380f to Color.Transparent,
                    0.394f to Color(0xFFFFFFFF).copy(alpha = 0.065f),
                    0.408f to Color.Transparent,
                    0.458f to Color.Transparent,
                    0.496f to Color(0xFFFFFFFF).copy(alpha = 0.130f),
                    0.530f to Color.Transparent,
                    0.572f to Color.Transparent,
                    0.585f to Color(0xFFFFFFFF).copy(alpha = 0.085f),
                    0.598f to Color.Transparent,
                    1.000f to Color.Transparent
                ),
                start = leftStart,
                end = leftEnd
            )

            // --- RIGHT RARE WIDER STATIONARY BLOOM (softer, broader swath on the right) ---
            val rightBodyBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.000f to Color.Transparent,
                    0.220f to Color.Transparent,
                    0.330f to Color(0xFFFFFDF8).copy(alpha = 0.075f),
                    0.450f to Color(0xFFFFFFFF).copy(alpha = 0.130f),
                    0.560f to Color(0xFFFFFCF6).copy(alpha = 0.105f),
                    0.670f to Color(0xFFFFFDF8).copy(alpha = 0.055f),
                    0.780f to Color.Transparent,
                    1.000f to Color.Transparent
                ),
                start = rightStart,
                end = rightEnd
            )
            val rightLcdBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.000f to Color.Transparent,
                    0.240f to Color.Transparent,
                    0.350f to Color(0xFFFFFFFF).copy(alpha = 0.095f),
                    0.460f to Color(0xFFFFFFFF).copy(alpha = 0.165f),
                    0.570f to Color(0xFFFFFFFF).copy(alpha = 0.115f),
                    0.720f to Color.Transparent,
                    1.000f to Color.Transparent
                ),
                start = rightStart,
                end = rightEnd
            )
            val rightKeyBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.000f to Color.Transparent,
                    0.240f to Color.Transparent,
                    0.350f to Color(0xFFFFFFFF).copy(alpha = 0.065f),
                    0.460f to Color(0xFFFFFFFF).copy(alpha = 0.115f),
                    0.580f to Color(0xFFFFFFFF).copy(alpha = 0.075f),
                    0.720f to Color.Transparent,
                    1.000f to Color.Transparent
                ),
                start = rightStart,
                end = rightEnd
            )

            onDrawBehind {
                val u = glowProgress.value
                if (u <= 0f || u >= 1f) return@onDrawBehind

                val envelope = sunlightBellEnvelope(u) * cycleMeta.peakScale
                if (envelope <= 0.002f) return@onDrawBehind

                val isRightSide = cycleMeta.isRightSide
                val bodyBrush = if (isRightSide) rightBodyBrush else leftBodyBrush
                val lcdBrush = if (isRightSide) rightLcdBrush else leftLcdBrush
                val keyBrush = if (isRightSide) rightKeyBrush else leftKeyBrush

                clipPath(bodyClipPath) {
                    // 1. Stationary subtle sunlight bloom on body
                    drawRect(
                        brush = bodyBrush,
                        alpha = envelope,
                        blendMode = BlendMode.Screen
                    )

                    // 2. Stationary aligned specular sheen on recessed LCD glass
                    clipPath(lcdClipPath) {
                        drawRect(
                            brush = lcdBrush,
                            alpha = envelope,
                            blendMode = BlendMode.Screen
                        )
                    }

                    // 3. Stationary delicate catch-light on the 20 rounded 3D keycap domes
                    clipPath(allKeysClipPath) {
                        drawRect(
                            brush = keyBrush,
                            alpha = envelope,
                            blendMode = BlendMode.Screen
                        )
                    }
                }
            }
        }
    )
}

private val SolarLedNoFontPadding = PlatformTextStyle(includeFontPadding = false)
private val SolarLedCrimsonColor = Color(0xFFD01C1C)
private val SolarLedErrorRedColor = Color(0xFFDC2020)
private val SolarLedGhostColor = Color(0x1E540C0C)
private val SolarLedSubtleShadow = Shadow(
    color = Color(0x6E520606),
    offset = Offset.Zero,
    blurRadius = 3.2f
)

/**
 * Retro 14-segment DSEG14 Classic crimson LED status overlay positioned directly over the
 * unaltered, lighter photorealistic solar panel glass (`x=0.5995..0.7780, y=0.0222..0.0582`).
 *
 * - Leaves the underlying realistic reddish-brown solar cell photo completely open and untinted.
 * - Idle: whisper-faint unlit 14-segment ghost filaments (`~~~~~`), 0 animations.
 * - Active modes: ONLY active indicators (`2ND`, `RAD` / `DEG`, `HYP`, `MEM`) appear in clear
 *   rich crimson red, dynamically maximized inside the solar glass and auto-shrinking if needed.
 * - Math error (e.g. `1 ÷ 0`): cleanly blinks crimson `ERROR` without glowing/flashing the panel.
 */
@Composable
private fun SolarRetroLedPanel(
    bodyW: androidx.compose.ui.unit.Dp,
    bodyH: androidx.compose.ui.unit.Dp,
    isError: Boolean,
    isSecondMode: Boolean,
    angleMode: AngleMode,
    keypadMode: KeypadMode,
    isHypMode: Boolean,
    hasAnsMemory: Boolean,
    isBlinkActive: Boolean = true
) {
    val density = LocalDensity.current
    // Proportional hardware-engraved LED sizing immune to system Large Font scaling (1.5x-2.0x)
    // and consistent across compact 16:9 phones, tall 22:9 phones, foldables, and tablets.
    val unitSpVal = with(density) { (bodyW * 0.0315f).toSp().value }
    val panelShape = remember { RoundedCornerShape(3.dp) }
    val activeBadges = remember(isSecondMode, angleMode, keypadMode, isHypMode, hasAnsMemory) {
        buildList(4) {
            if (isSecondMode) add("2ND")
            if (angleMode == AngleMode.RAD) {
                add("RAD")
            } else if (keypadMode == KeypadMode.SCIENTIFIC) {
                add("DEG")
            }
            if (isHypMode) add("HYP")
            if (hasAnsMemory) add("MEM")
        }
    }

    Box(
        modifier = Modifier
            .offset(x = bodyW * 0.5995f, y = bodyH * 0.0222f)
            .width(bodyW * 0.1785f)
            .height(bodyH * 0.0360f)
            .clip(panelShape)
            .padding(horizontal = 2.dp, vertical = 1.dp)
            .testTag("solar_retro_led_panel"),
        contentAlignment = Alignment.Center
    ) {
        if (isError) {
            SolarRetroLedErrorBlink(unitSpVal = unitSpVal, isBlinkActive = isBlinkActive)
        } else {
            // Whisper-faint unlit 14-segment filaments letting the real solar cell photo stay bright & realistic
            Text(
                text = "~~~~~",
                style = TextStyle(
                    fontFamily = Dseg14ClassicFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = (unitSpVal * 0.96f).sp,
                    letterSpacing = (unitSpVal * 0.08f).sp,
                    color = SolarLedGhostColor,
                    textAlign = TextAlign.Center,
                    platformStyle = SolarLedNoFontPadding
                ),
                maxLines = 1,
                softWrap = false
            )

            when (activeBadges.size) {
                0 -> Unit
                1 -> {
                    SolarLedSegmentText(
                        text = activeBadges[0],
                        fontSizeSp = unitSpVal * 1.16f,
                        letterSpacingSp = unitSpVal * 0.09f
                    )
                }
                2 -> {
                    SolarLedSegmentText(
                        text = "${activeBadges[0]} ${activeBadges[1]}",
                        fontSizeSp = unitSpVal * 0.86f,
                        letterSpacingSp = unitSpVal * 0.04f
                    )
                }
                else -> {
                    val topLine = "${activeBadges[0]} ${activeBadges[1]}"
                    val bottomLine = if (activeBadges.size >= 4) {
                        "${activeBadges[2]} ${activeBadges[3]}"
                    } else {
                        activeBadges[2]
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(bodyH * 0.0015f)
                    ) {
                        SolarLedSegmentText(text = topLine, fontSizeSp = unitSpVal * 0.69f, letterSpacingSp = unitSpVal * 0.03f)
                        SolarLedSegmentText(text = bottomLine, fontSizeSp = unitSpVal * 0.69f, letterSpacingSp = unitSpVal * 0.03f)
                    }
                }
            }
        }
    }
}

@Composable
private fun SolarLedSegmentText(
    text: String,
    fontSizeSp: Float,
    letterSpacingSp: Float,
    color: Color = SolarLedCrimsonColor,
    modifier: Modifier = Modifier
) {
    // Auto-shrinks cleanly if a glyph run would ever overflow the solar panel bounds
    var fitScale by remember(text, fontSizeSp) { mutableStateOf(1f) }
    val effectiveSp = (fontSizeSp * fitScale).coerceAtLeast(5.5f)
    Text(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = Dseg14ClassicFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = effectiveSp.sp,
            lineHeight = (effectiveSp * 1.05f).sp,
            letterSpacing = (letterSpacingSp * fitScale).sp,
            color = color,
            shadow = SolarLedSubtleShadow,
            textAlign = TextAlign.Center,
            platformStyle = SolarLedNoFontPadding
        ),
        maxLines = 1,
        softWrap = false,
        onTextLayout = { result ->
            if ((result.didOverflowWidth || result.didOverflowHeight) && fitScale > 0.55f) {
                fitScale *= 0.88f
            }
        }
    )
}

@Composable
private fun SolarRetroLedErrorBlink(
    unitSpVal: Float,
    isBlinkActive: Boolean = true
) {
    val blinkVisible = remember { mutableStateOf(true) }
    LaunchedEffect(isBlinkActive) {
        blinkVisible.value = true
        if (!isBlinkActive) return@LaunchedEffect
        while (true) {
            delay(280L)
            blinkVisible.value = false
            delay(200L)
            blinkVisible.value = true
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Faint unlit 14-segment filaments visible between blinks
        Text(
            text = "~~~~~",
            style = TextStyle(
                fontFamily = Dseg14ClassicFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (unitSpVal * 0.96f).sp,
                letterSpacing = (unitSpVal * 0.085f).sp,
                color = SolarLedGhostColor,
                textAlign = TextAlign.Center,
                platformStyle = SolarLedNoFontPadding
            ),
            maxLines = 1,
            softWrap = false
        )
        // Clean blinking rich-crimson DSEG14 Classic `ERROR` with NO background panel glow (auto-fits panel width)
        SolarLedSegmentText(
            text = "ERROR",
            fontSizeSp = unitSpVal * 1.02f,
            letterSpacingSp = unitSpVal * 0.085f,
            color = SolarLedErrorRedColor,
            modifier = Modifier.graphicsLayer {
                alpha = if (blinkVisible.value) 1f else 0f
            }
        )
    }
}

@Composable
private fun StaticChassisPhoto(
    chassisBitmap: ImageBitmap,
    bodyW: androidx.compose.ui.unit.Dp,
    bodyH: androidx.compose.ui.unit.Dp,
    showEnglishSmartButton: Boolean
) {
    Image(
        bitmap = chassisBitmap,
        contentDescription = stringResource(id = R.string.cd_brand_logo),
        contentScale = ContentScale.FillBounds,
        modifier = Modifier
            .fillMaxSize()
            .testTag("bezel_casio_logo")
    )
    if (showEnglishSmartButton) {
        // Pixel-exact 2K photorealistic `≡ Smart` pill cap cropped from the 1428x2880 chassis at (+354,+59, 229x116)
        val smartBtnEn = rememberDeskImageBitmap(resId = R.drawable.img_casio_smart_btn_en)
        Image(
            bitmap = smartBtnEn,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .offset(
                    x = bodyW * (354f / 1428f),
                    y = bodyH * (59f / 2880f)
                )
                .width(bodyW * (229f / 1428f))
                .height(bodyH * (116f / 2880f))
        )
    }

    // Engraved localized bottom chin title centered along the chin centerline (y=0.958)
    // Sized proportionally to chassis width so system font scaling never clips the hardware engraving.
    val chinTitle = stringResource(id = R.string.chassis_chin_title)
    val chinSpVal = with(LocalDensity.current) { (bodyW * 0.0245f).toSp().value }
    Box(
        modifier = Modifier
            .offset(y = bodyH * 0.938f)
            .width(bodyW)
            .height(bodyH * 0.040f)
            .testTag("chassis_chin_title"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(bodyW * 0.052f)
                    .height(0.9.dp)
                    .background(Color(0x905A5B56))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = chinTitle,
                fontFamily = PlusJakartaFontFamily,
                fontSize = chinSpVal.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (chinSpVal * 0.11f).sp,
                color = Color(0xCC555652),
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .width(bodyW * 0.052f)
                    .height(0.9.dp)
                    .background(Color(0x905A5B56))
            )
        }
    }
}

@Composable
private fun TopBrowControls(
    bodyW: androidx.compose.ui.unit.Dp,
    bodyH: androidx.compose.ui.unit.Dp,
    chassisTileBitmap: ImageBitmap,
    layoutMode: DisplayLayoutMode,
    canUndoClear: Boolean,
    fingerAnimationEnabled: Boolean,
    onToggleLayout: () -> Unit,
    onUndoClear: () -> Unit,
    onToggleFinger: () -> Unit,
    onOpenLabelArchive: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    // 1. Invisible generous hitbox over printed `≡ Akıllı` pill button (visual: x=0.2584..0.3984, y=0.0244..0.0566)
    val modeInteraction = remember { MutableInteractionSource() }
    val modePressed by modeInteraction.collectIsPressedAsState()
    val layoutSmartCd = stringResource(id = R.string.cd_layout_smart)
    val layoutListCd = stringResource(id = R.string.cd_layout_list)
    val layoutListLabel = stringResource(id = R.string.label_layout_list)
    Box(
        modifier = Modifier
            .offset(x = bodyW * 0.246f, y = bodyH * 0.008f)
            .width(bodyW * 0.164f)
            .height(bodyH * 0.065f)
            .testTag("toggle_layout_mode_button")
            .semantics {
                contentDescription = if (layoutMode == DisplayLayoutMode.SMART_FLOW) {
                    layoutSmartCd
                } else {
                    layoutListCd
                }
                role = Role.Button
            }
            .clickable(
                interactionSource = modeInteraction,
                indication = null,
                onClick = onToggleLayout
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(bodyW * 0.138f)
                .height(bodyH * 0.032f)
                .clip(RoundedCornerShape(50))
                .graphicsLayer {
                    if (modePressed) {
                        translationY = 1.5.dp.toPx()
                        scaleX = 0.97f
                        scaleY = 0.97f
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (layoutMode == DisplayLayoutMode.LEDGER_LIST) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (modePressed) Color(0xFFDFDDD6) else Color(0xFFECEAE4),
                    border = BorderStroke(1.0.dp, Color(0xFF5C5B57)),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxSize().padding(0.5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                            contentDescription = null,
                            tint = CasioLegendBlue,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = layoutListLabel,
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CasioLegendDark,
                            maxLines = 1
                        )
                    }
                }
            } else if (modePressed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x2E10151A))
                )
            }
        }
    }

    // 1b. Photorealistic circular Undo-Clear button right beside `≡ Akıllı` (aligned with the right-side circular buttons)
    //     Uses the calculator's own warm pearl-cream chassis texture, crisp charcoal hairline rim,
    //     soft cast shadow, and subtle engraved Undo arrow so it matches the Finger & List buttons 1:1.
    val undoInteraction = remember { MutableInteractionSource() }
    val undoPressed by undoInteraction.collectIsPressedAsState()
    val undoCd = stringResource(id = R.string.cd_undo_clear)
    val undoDiameter = minOf(bodyW * 0.066f, bodyH * 0.033f)
    Box(
        modifier = Modifier
            .offset(x = bodyW * 0.415f, y = bodyH * 0.008f)
            .width(bodyW * 0.090f)
            .height(bodyH * 0.065f)
            .testTag("bezel_undo_clear_button")
            .semantics {
                contentDescription = undoCd
                role = Role.Button
            }
            .clickable(
                interactionSource = undoInteraction,
                indication = null,
                onClick = {
                    if (canUndoClear) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onUndoClear()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(undoDiameter + 4.dp),
            contentAlignment = Alignment.Center
        ) {
            // Soft cast shadow matching the circular finger/list buttons on the right brow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val capR = (size.minDimension / 2f) - 2.dp.toPx()
                        val shadowCenter = Offset(center.x + 0.4.dp.toPx(), center.y + 1.5.dp.toPx())
                        val shadowR = capR + 1.5.dp.toPx()
                        val shadowBrush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x5522201C),
                                Color(0x2222201C),
                                Color.Transparent
                            ),
                            center = shadowCenter,
                            radius = shadowR
                        )
                        onDrawBehind {
                            if (!undoPressed) {
                                drawCircle(brush = shadowBrush, radius = shadowR, center = shadowCenter)
                            }
                        }
                    }
            )

            // Warm pearl-cream circular button cap matching Finger/List hardware buttons
            Box(
                modifier = Modifier
                    .size(undoDiameter)
                    .graphicsLayer {
                        if (undoPressed) {
                            translationY = 1.0.dp.toPx()
                            scaleX = 0.94f
                            scaleY = 0.94f
                        }
                    }
                    .clip(CircleShape)
                    .drawWithCache {
                        val dstSize = IntSize(
                            size.width.roundToInt().coerceAtLeast(1),
                            size.height.roundToInt().coerceAtLeast(1)
                        )
                        val srcSize = IntSize(chassisTileBitmap.width, chassisTileBitmap.height)
                        val pressedSheen = Brush.verticalGradient(
                            colors = listOf(Color(0x361A1816), Color(0x141A1816), Color(0x26FFFFFF))
                        )
                        val restingSheen = Brush.verticalGradient(
                            colors = listOf(Color(0x66FFFFFF), Color(0x18FFFFFF), Color(0x2238342E))
                        )
                        val outerRimBrush = Brush.verticalGradient(
                            colors = listOf(Color(0xBB7A7872), Color(0xE03C3A36))
                        )
                        val innerHighlightBrush = Brush.verticalGradient(
                            colors = listOf(Color(0xCCFFFFFF), Color(0x00FFFFFF))
                        )
                        val outerRimR = (size.minDimension / 2f) - 0.55.dp.toPx()
                        val innerHighlightR = (size.minDimension / 2f) - 1.4.dp.toPx()
                        val rimStroke = Stroke(width = 1.05.dp.toPx())
                        val highlightStroke = Stroke(width = 0.8.dp.toPx())
                        onDrawBehind {
                            drawImage(
                                image = chassisTileBitmap,
                                srcOffset = IntOffset.Zero,
                                srcSize = srcSize,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize
                            )
                            drawCircle(brush = if (undoPressed) pressedSheen else restingSheen)
                            drawCircle(brush = innerHighlightBrush, radius = innerHighlightR, style = highlightStroke)
                            drawCircle(brush = outerRimBrush, radius = outerRimR, style = rimStroke)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = null,
                    tint = Color(0x70FFFFFF),
                    modifier = Modifier
                        .offset(y = 0.5.dp)
                        .size(undoDiameter * 0.58f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = null,
                    tint = if (canUndoClear) {
                        Color(0xFF434340).copy(alpha = 0.94f)
                    } else {
                        Color(0xFF434340).copy(alpha = 0.36f)
                    },
                    modifier = Modifier.size(undoDiameter * 0.58f)
                )
            }
        }
    }

    // 2. Invisible generous hitbox over printed Finger Toggle circular button (visual: x=0.8067..0.8718, y=0.0244..0.0576)
    val fingerInteraction = remember { MutableInteractionSource() }
    val fingerPressed by fingerInteraction.collectIsPressedAsState()
    val fingerCd = stringResource(id = R.string.cd_toggle_finger)
    val browCircleSize = minOf(bodyW * 0.066f, bodyH * 0.033f)
    Box(
        modifier = Modifier
            .offset(x = bodyW * 0.796f, y = bodyH * 0.008f)
            .width(bodyW * 0.086f)
            .height(bodyH * 0.066f)
            .testTag("bezel_toggle_finger_button")
            .semantics {
                contentDescription = fingerCd
                role = Role.Button
            }
            .clickable(
                interactionSource = fingerInteraction,
                indication = null,
                onClick = onToggleFinger
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(browCircleSize)
                .clip(CircleShape)
        ) {
            if (!fingerAnimationEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x78565A5F))
                )
            } else if (fingerPressed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x3010151A))
                )
            }
        }
    }

    // 3. Invisible generous hitbox over printed List/Label Archive circular button (visual: x=0.8915..0.9566, y=0.0244..0.0576)
    val archiveInteraction = remember { MutableInteractionSource() }
    val archivePressed by archiveInteraction.collectIsPressedAsState()
    val archiveCd = stringResource(id = R.string.cd_label_archive)
    Box(
        modifier = Modifier
            .offset(x = bodyW * 0.881f, y = bodyH * 0.008f)
            .width(bodyW * 0.086f)
            .height(bodyH * 0.066f)
            .testTag("bezel_label_archive_button")
            .semantics {
                contentDescription = archiveCd
                role = Role.Button
            }
            .clickable(
                interactionSource = archiveInteraction,
                indication = null,
                onClick = onOpenLabelArchive
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(browCircleSize)
                .clip(CircleShape)
        ) {
            if (archivePressed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x3410151A))
                )
            }
        }
    }
}
