package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.DeskWoodShadow
import kotlin.math.roundToInt

/**
 * Generates a subtle tileable archival cotton-fiber paper micro-grain bitmap once per process.
 * Neutral grayscale modulation preserves the exact underlying paper color while adding tactile tooth.
 */
internal object CottonPaperGrainCache {
    val tile: ImageBitmap by lazy {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x5A3C91E7L
        fun nextRand(): Int {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            return ((seed ushr 33) and 0x7FFFFFFFL).toInt()
        }
        // Subtle organic cotton tooth (micro luminance speckles)
        for (i in pixels.indices) {
            val r = nextRand() % 100
            pixels[i] = when {
                r < 22 -> (11 shl 24) or 0x1E1C19 // micro paper pore shadow
                r < 42 -> (14 shl 24) or 0xFFFFFF // micro cotton fiber highlight
                else -> 0x00000000
            }
        }
        // Scatter a few ultra-fine horizontal/diagonal archival linen fibers (3–7px long)
        repeat(48) {
            var fx = nextRand() % size
            var fy = nextRand() % size
            val len = 3 + (nextRand() % 5)
            val dx = if ((nextRand() and 1) == 0) 1 else -1
            val dy = (nextRand() % 3) - 1
            val color = if ((nextRand() and 1) == 0) {
                (16 shl 24) or 0x4A463F
            } else {
                (18 shl 24) or 0xFFFFFF
            }
            repeat(len) {
                val px = (fx + size) % size
                val py = (fy + size) % size
                pixels[py * size + px] = color
                fx += dx
                fy += dy
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        runCatching { bmp.prepareToDraw() }
        bmp.asImageBitmap()
    }

    val brush: ShaderBrush by lazy {
        ShaderBrush(
            ImageShader(
                image = tile,
                tileModeX = TileMode.Repeated,
                tileModeY = TileMode.Repeated
            )
        )
    }
}

private val NotebookPageShape = RoundedCornerShape(
    topStart = 3.dp,
    bottomStart = 3.dp,
    topEnd = 10.dp,
    bottomEnd = 10.dp
)

private val PaperBrighteningVeil = Color(0x28FFFFFF)

/**
 * Shared 120Hz zero-allocation Photorealistic Physical Notebook Shell.
 *
 * Preserves the exact beloved whitish-cotton archival paper color (`img_ledger_paper` + `0x28FFFFFF`)
 * while upgrading realism to studio-photograph fidelity:
 * - Multi-layer optical Gaussian BlurMaskFilter desk shadow matching the Casio calculator's key light.
 * - Realistic 3D stacked paper block fore-edges (right & bottom micro-sheet striations + linen cover lip).
 * - Concave left binding gutter shadow, subtle saddle-stitch thread marks, and natural page-swell sheen.
 * - Tiled archival cotton-fiber micro-tooth and directional overhead studio lighting (zero color shift).
 * - Flattens the static 8-layer paper base into a 1:1 native-pixel GPU layer while viewing/scrolling,
 *   and elevates the clipped page into a single 1:1 GPU quad during active desk panning without ever
 *   clipping the outer desk shadows or reducing texture clarity.
 */
@Composable
fun PhotorealisticNotebookShell(
    contentDescription: String,
    modifier: Modifier = Modifier,
    isDeskPanning: Boolean = false,
    isSurfaceVisible: Boolean = true,
    pageContent: @Composable BoxWithConstraintsScope.() -> Unit
) {
    val paperBitmap = rememberDeskImageBitmap(resId = R.drawable.img_ledger_paper)
    val cottonGrainBrush = CottonPaperGrainCache.brush

    Box(
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxSize()
            .drawWithCache {
                val rightEndPad = 5.5.dp.toPx()
                val bottomEndPad = 6.dp.toPx()
                val pageW = (size.width - rightEndPad).coerceAtLeast(16f)
                val pageH = (size.height - bottomEndPad).coerceAtLeast(16f)
                val cornerR = 10.dp.toPx()

                // 3-layer optical Gaussian studio desk shadows (matching top-left desk lighting)
                val farAmbientPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = DeskWoodShadow.copy(alpha = 0.25f).toArgb()
                    maskFilter = BlurMaskFilter(16.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
                val midCastPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF1F1A14).copy(alpha = 0.28f).toArgb()
                    maskFilter = BlurMaskFilter(8.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
                val contactAoPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = Color(0xFF14120F).copy(alpha = 0.36f).toArgb()
                    maskFilter = BlurMaskFilter(3.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }

                val farDx = 6.dp.toPx()
                val farDy = 11.dp.toPx()
                val midDx = 3.5.dp.toPx()
                val midDy = 6.5.dp.toPx()
                val aoDx = 1.5.dp.toPx()
                val aoDy = 3.dp.toPx()

                val coverLip = 1.6.dp.toPx()
                val stackStep = 0.9.dp.toPx()
                val stackLayers = 4
                val coverLipBrush = Brush.linearGradient(
                    colors = listOf(Color(0xFFCFCBC3), Color(0xFFB5B0A7))
                )
                val coverTopLeft = Offset(1.dp.toPx(), 1.5.dp.toPx())
                val coverSize = Size(
                    pageW + rightEndPad - 0.5.dp.toPx(),
                    pageH + bottomEndPad - 0.8.dp.toPx()
                )
                val coverCornerR = CornerRadius(cornerR + 1.dp.toPx(), cornerR + 1.dp.toPx())
                val pageCornerR = CornerRadius(cornerR, cornerR)
                val sepInset = 0.4.dp.toPx()
                val sepStroke = 0.45.dp.toPx()
                val sepLeftPad = 4.dp.toPx()
                val topLipTopLeft = Offset(coverLip * 0.25f, coverLip * 0.55f)
                val topLipSize = Size(pageW + 0.6.dp.toPx(), pageH + 0.7.dp.toPx())
                val stackTones = arrayOf(
                    Color(0xFFF3F2EE),
                    Color(0xFFECEBE6),
                    Color(0xFFE4E2DC),
                    Color(0xFFDAD8D2)
                )

                onDrawBehind {
                    // 1. Soft multi-layer studio desk shadow cast onto the light oak tabletop
                    drawIntoCanvas { canvas ->
                        val nc = canvas.nativeCanvas
                        nc.drawRoundRect(
                            farDx, farDy, farDx + pageW + rightEndPad * 0.85f, farDy + pageH + bottomEndPad * 0.85f,
                            cornerR, cornerR, farAmbientPaint
                        )
                        nc.drawRoundRect(
                            midDx, midDy, midDx + pageW + rightEndPad * 0.85f, midDy + pageH + bottomEndPad * 0.85f,
                            cornerR, cornerR, midCastPaint
                        )
                        nc.drawRoundRect(
                            aoDx, aoDy, aoDx + pageW + rightEndPad * 0.95f, aoDy + pageH + bottomEndPad * 0.95f,
                            cornerR, cornerR, contactAoPaint
                        )
                    }

                    // 2. Subtle archival hardboard/linen back cover lip peeking past the page block
                    drawRoundRect(
                        brush = coverLipBrush,
                        topLeft = coverTopLeft,
                        size = coverSize,
                        cornerRadius = coverCornerR
                    )

                    // 3. Layered 3D stacked paper sheets along the right and bottom fore-edges
                    for (layer in stackLayers downTo 1) {
                        val offset = layer * stackStep
                        drawRoundRect(
                            color = stackTones[layer - 1],
                            topLeft = Offset(offset * 0.55f, offset * 0.6f),
                            size = Size(pageW + offset * 0.45f, pageH + offset * 0.42f),
                            cornerRadius = pageCornerR
                        )
                        // Ultra-fine sheet separation shadow line between individual pages
                        drawLine(
                            color = Color(0x2A3A3630),
                            start = Offset(pageW + offset - sepInset, cornerR),
                            end = Offset(pageW + offset - sepInset, pageH + offset - cornerR * 0.55f),
                            strokeWidth = sepStroke
                        )
                        drawLine(
                            color = Color(0x2E3A3630),
                            start = Offset(sepLeftPad, pageH + offset - sepInset),
                            end = Offset(pageW + offset - cornerR * 0.55f, pageH + offset - sepInset),
                            strokeWidth = sepStroke
                        )
                    }

                    // 4. Crisp top-page shadow lip right underneath the active sheet
                    drawRoundRect(
                        color = Color(0x2426221C),
                        topLeft = topLipTopLeft,
                        size = topLipSize,
                        cornerRadius = pageCornerR
                    )
                }
            }
            .padding(end = 5.5.dp, bottom = 6.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(NotebookPageShape)
                .graphicsLayer {
                    compositingStrategy = if (isDeskPanning) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                }
        ) {
            // 1. Unified static archival paper base: full-res `img_ledger_paper` (ContentScale.Crop +
            //    Alignment.TopCenter) + `0x28FFFFFF` veil + cotton-fiber grain + studio page lighting +
            //    stitched left spine + crisp sunlit bevels, cached in a single 1:1 GPU layer while visible.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        this.contentDescription = contentDescription
                        role = Role.Image
                    }
                    .graphicsLayer {
                        compositingStrategy = if (isSurfaceVisible && !isDeskPanning) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val srcW = paperBitmap.width.toFloat().coerceAtLeast(1f)
                        val srcH = paperBitmap.height.toFloat().coerceAtLeast(1f)
                        val cropScale = maxOf(w / srcW, h / srcH)
                        val drawnW = srcW * cropScale
                        val drawnH = srcH * cropScale
                        val paperDstOffset = IntOffset(((w - drawnW) * 0.5f).roundToInt(), 0)
                        val paperDstSize = IntSize(
                            drawnW.roundToInt().coerceAtLeast(1),
                            drawnH.roundToInt().coerceAtLeast(1)
                        )
                        val studioLightBrush = Brush.linearGradient(
                            colors = listOf(
                                Color(0x14FFFFFF),
                                Color.Transparent,
                                Color(0x0D24211D)
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                        val gutterW = 24.dp.toPx()
                        val gutterBrush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0x3E231F1A),
                                0.18f to Color(0x2429251F),
                                0.48f to Color(0x0E2B2721),
                                1.00f to Color.Transparent
                            ),
                            startX = 0f,
                            endX = gutterW
                        )
                        val swellStart = 18.dp.toPx()
                        val swellEnd = 68.dp.toPx()
                        val swellBrush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.38f to Color(0x1CFFFFFF),
                                1.0f to Color.Transparent
                            ),
                            startX = swellStart,
                            endX = swellEnd
                        )
                        val creaseX = 3.2.dp.toPx()
                        val creaseStroke = 0.85.dp.toPx()
                        val stitchPitch = 52.dp.toPx()
                        val stitchLen = 11.dp.toPx()
                        val stitchStartY = 26.dp.toPx()
                        val stitchEndLimit = h - 20.dp.toPx()
                        val threadShadowDx = 0.6.dp.toPx()
                        val threadShadowStroke = 1.25.dp.toPx()
                        val threadHiInset = 0.4.dp.toPx()
                        val threadHiStroke = 0.85.dp.toPx()
                        val edgeHalf = 0.5.dp.toPx()
                        val topBevelStroke = 1.dp.toPx()
                        val edgeShadowStroke = 0.9.dp.toPx()

                        onDrawBehind {
                            // Exact approved whitish-cotton archival paper base (preserves exact tone 1:1)
                            drawImage(
                                image = paperBitmap,
                                dstOffset = paperDstOffset,
                                dstSize = paperDstSize,
                                filterQuality = FilterQuality.High
                            )
                            drawRect(color = PaperBrighteningVeil, size = size)

                            // Micro cotton-paper tooth (zero color shift)
                            drawRect(brush = cottonGrainBrush, size = size)

                            // Subtle directional studio light across the page
                            drawRect(brush = studioLightBrush, size = size)

                            // Concave stitched spine gutter shadow on far left (0..24dp) + natural page-swell highlight
                            drawRect(
                                brush = gutterBrush,
                                topLeft = Offset.Zero,
                                size = Size(gutterW, h)
                            )
                            drawRect(
                                brush = swellBrush,
                                topLeft = Offset(swellStart, 0f),
                                size = Size(swellEnd - swellStart, h)
                            )

                            // Delicate saddle-stitched thread marks & binding fold crease along the left spine
                            drawLine(
                                color = Color(0x38201C18),
                                start = Offset(creaseX, 0f),
                                end = Offset(creaseX, h),
                                strokeWidth = creaseStroke
                            )
                            var sy = stitchStartY
                            while (sy < stitchEndLimit) {
                                // Thread shadow
                                drawLine(
                                    color = Color(0x4A1E1B17),
                                    start = Offset(creaseX + threadShadowDx, sy),
                                    end = Offset(creaseX + threadShadowDx, sy + stitchLen),
                                    strokeWidth = threadShadowStroke,
                                    cap = StrokeCap.Round
                                )
                                // Natural cotton thread highlight
                                drawLine(
                                    color = Color(0xB8F5F3EE),
                                    start = Offset(creaseX, sy + threadHiInset),
                                    end = Offset(creaseX, sy + stitchLen - threadHiInset),
                                    strokeWidth = threadHiStroke,
                                    cap = StrokeCap.Round
                                )
                                sy += stitchPitch
                            }

                            // Crisp sunlit paper-cut bevel highlight along top edge & subtle shadow on right/bottom edge
                            drawLine(
                                color = Color(0x99FFFFFF),
                                start = Offset(0f, edgeHalf),
                                end = Offset(w, edgeHalf),
                                strokeWidth = topBevelStroke
                            )
                            drawLine(
                                color = Color(0x1E2A2620),
                                start = Offset(w - edgeHalf, 0f),
                                end = Offset(w - edgeHalf, h),
                                strokeWidth = edgeShadowStroke
                            )
                            drawLine(
                                color = Color(0x222A2620),
                                start = Offset(0f, h - edgeHalf),
                                end = Offset(w, h - edgeHalf),
                                strokeWidth = edgeShadowStroke
                            )
                        }
                    }
            )

            // 2. Notebook-specific ruled/gridded canvas and interactive content
            pageContent()
        }
    }
}
