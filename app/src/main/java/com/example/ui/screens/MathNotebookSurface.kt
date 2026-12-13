package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.math.DownloadErrorCode
import com.example.domain.math.DownloadTransferUnit
import com.example.domain.math.FileSizeUnit
import com.example.domain.math.NumberFormatter
import com.example.domain.math.ProportionErrorCode
import com.example.domain.math.ProportionMode
import com.example.domain.math.ProportionSolveTarget
import com.example.domain.math.SpeedUnit
import com.example.domain.math.UnitPriceCategory
import com.example.domain.math.UnitPriceErrorCode
import com.example.domain.math.UnitPriceUnit
import com.example.domain.math.UnitPriceWinner
import com.example.ui.components.PhotorealisticNotebookShell
import com.example.ui.components.appTapOrLongPress
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotebookRedRule
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TerracottaAccent
import com.example.ui.theme.UnitCheaperGreen
import com.example.ui.theme.UnitCheaperGreenWash
import com.example.ui.viewmodel.CalculatorUiState
import com.example.ui.viewmodel.MathNotebookUiState
import com.example.ui.viewmodel.toMathNotebookState
import com.example.util.AppLocale
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class MathFocusedSection { NONE, DOWNLOAD, PROPORTION, UNIT_PRICE }

private val SelectionBlue = Color(0xFF1A73E8)
private val PaperBlueSelectionColors = TextSelectionColors(
    handleColor = SelectionBlue,
    backgroundColor = SelectionBlue.copy(alpha = 0.30f)
)
private val GridInkBlue = Color(0xFF8AA4B8).copy(alpha = 0.44f)
private val GridHaloBlue = Color(0xFF8AA4B8).copy(alpha = 0.08f)
private val GridMajorBlue = Color(0xFF7B97AD).copy(alpha = 0.56f)
private val MarginHaloRed = NotebookRedRule.copy(alpha = 0.11f)
private val MarginRuleRed = NotebookRedRule.copy(alpha = 0.58f)
private val DividerDashColor = NotebookRedRule.copy(alpha = 0.56f)
private val DividerDashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
private val PropGuideDashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
private val TargetGridSquare = 24.dp

/**
 * Photorealistic Square-Grid Mathematics Notebook resting to the LEFT of the calculator on the desk.
 * - Clean, breathable, structured graph-paper hierarchy with exact 24dp integer-pixel squares.
 * - Every section, underline, divider, column edge, caption baseline, single letter (`A`, `B`, `C`),
 *   and editable number (`Dosya`, `Hız`, `İndirilen`, `A`, `B`, `C`, `Sonuç` — 1 digit per square)
 *   locks cleanly onto the notebook's graph grid.
 * - Section 1 (TOP): İndirme Hızı — compact quiet speed presets & units, prominent duration AND
 *   large, bold ETA finish time (`~14:35`).
 * - Section 2 (BOTTOM): Doğru / Ters Orantı — clean, spacious 2×2 matrix (`A`, `B`, `C` ↔ `Sonuç`).
 */
@Composable
fun MathNotebookSurface(
    state: CalculatorUiState,
    onReturnToCalculator: () -> Unit,
    onSelectProportionMode: (ProportionMode) -> Unit,
    onUpdateProportion: (a: String?, b: String?, c: String?, x: String?) -> Unit,
    onSendValueToCalc: (canonical: String, label: String, detail: String) -> Unit,
    onUpdateDownload: (
        totalSize: String?,
        sizeUnit: FileSizeUnit?,
        downloaded: String?,
        speed: String?,
        speedUnit: SpeedUnit?
    ) -> Unit,
    onSelectUnitPriceCategory: (UnitPriceCategory) -> Unit,
    onUpdateUnitPrice: (
        qtyA: String?,
        unitA: UnitPriceUnit?,
        priceA: String?,
        qtyB: String?,
        unitB: UnitPriceUnit?,
        priceB: String?
    ) -> Unit,
    modifier: Modifier = Modifier,
    isDeskPanning: Boolean = false,
    isSurfaceVisible: Boolean = true
) {
    MathNotebookSurface(
        state = state.toMathNotebookState(),
        onReturnToCalculator = onReturnToCalculator,
        onSelectProportionMode = onSelectProportionMode,
        onUpdateProportion = onUpdateProportion,
        onSendValueToCalc = onSendValueToCalc,
        onUpdateDownload = onUpdateDownload,
        onSelectUnitPriceCategory = onSelectUnitPriceCategory,
        onUpdateUnitPrice = onUpdateUnitPrice,
        modifier = modifier,
        isDeskPanning = isDeskPanning,
        isSurfaceVisible = isSurfaceVisible
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MathNotebookSurface(
    state: MathNotebookUiState,
    onReturnToCalculator: () -> Unit,
    onSelectProportionMode: (ProportionMode) -> Unit,
    onUpdateProportion: (a: String?, b: String?, c: String?, x: String?) -> Unit,
    onSendValueToCalc: (canonical: String, label: String, detail: String) -> Unit,
    onUpdateDownload: (
        totalSize: String?,
        sizeUnit: FileSizeUnit?,
        downloaded: String?,
        speed: String?,
        speedUnit: SpeedUnit?
    ) -> Unit,
    onSelectUnitPriceCategory: (UnitPriceCategory) -> Unit,
    onUpdateUnitPrice: (
        qtyA: String?,
        unitA: UnitPriceUnit?,
        priceA: String?,
        qtyB: String?,
        unitB: UnitPriceUnit?,
        priceB: String?
    ) -> Unit,
    modifier: Modifier = Modifier,
    isDeskPanning: Boolean = false,
    isSurfaceVisible: Boolean = true
) {
    val context = LocalContext.current
    val isTurkish = AppLocale.isTurkish(context)
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val longPressScope = rememberCoroutineScope()
    val clearFocusInteraction = remember { MutableInteractionSource() }
    var focusedSection by remember { mutableStateOf(MathFocusedSection.NONE) }
    var proportionSectionTopPx by remember { mutableIntStateOf(0) }
    var unitPriceSectionTopPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        PhotorealisticNotebookShell(
            contentDescription = stringResource(id = R.string.cd_math_notebook),
            isDeskPanning = isDeskPanning,
            isSurfaceVisible = isSurfaceVisible
        ) {
            // Exact even-pixel square pitch so full squares (1x) and half-squares (0.5x) never drift!
            val gridPxInt = ((with(density) { TargetGridSquare.toPx() }.roundToInt().coerceAtLeast(18)) / 2) * 2
            val halfGridPxInt = gridPxInt / 2
            val gridPx = gridPxInt.toFloat()
            fun squaresDp(count: Int): Dp = with(density) { (gridPxInt * count).toDp() }
            fun halfSquaresDp(count: Int): Dp = with(density) { (halfGridPxInt * count).toDp() }
            val gDp = squaresDp(1)
            val halfGDp = halfSquaresDp(1)

            // Exact IME overlap inside the notebook sheet: subtracts the outer Box's navigationBarsPadding +
            // 8dp vertical margin + PhotorealisticNotebookShell's 6dp bottom edge so the scrollable Column
            // terminates at the EXACT top edge of the keyboard with ZERO notebook texture overlapping bottom boxes!
            // Gated on `isSurfaceVisible` so opening the IME on Calculator/History never recomposes offscreen Math.
            val effectiveImeBottomPx = if (isSurfaceVisible) {
                val imeBottomPx = WindowInsets.ime.getBottom(density)
                val navBottomPx = WindowInsets.navigationBars.getBottom(density)
                val shellBottomExtraPx = with(density) { (8.dp + 6.dp).roundToPx() }
                (imeBottomPx - navBottomPx - shellBottomExtraPx).coerceAtLeast(0)
            } else {
                0
            }
            val effectiveImeBottomDp = with(density) { effectiveImeBottomPx.toDp() }
            val viewportHeightPx = constraints.maxHeight

            // Gently scroll Proportion (and Unit Price) upward once the keyboard opens so all fields in
            // the focused section remain comfortably visible and easy to select above the keyboard.
            LaunchedEffect(isSurfaceVisible, focusedSection, effectiveImeBottomPx) {
                if (!isSurfaceVisible || effectiveImeBottomPx <= gridPxInt * 2) return@LaunchedEffect
                delay(45L)
                val visibleHeightAboveIme = (viewportHeightPx - effectiveImeBottomPx).coerceAtLeast(gridPxInt * 8)
                when (focusedSection) {
                    MathFocusedSection.PROPORTION -> {
                        if (proportionSectionTopPx > 0) {
                            // Ensure the entire Proportion matrix (tabs + A/B + C/Sonuç = 10 squares) sits
                            // cleanly with 2 squares of breathing room above the keyboard (gentler shift up!).
                            val sectionBottomPx = proportionSectionTopPx + gridPxInt * 10
                            val desiredScroll = (sectionBottomPx - visibleHeightAboveIme + gridPxInt * 2)
                                .coerceIn(0, (proportionSectionTopPx - gridPxInt).coerceAtLeast(0))
                                .coerceIn(0, scrollState.maxValue)
                            if (scrollState.value < desiredScroll) {
                                scrollState.animateScrollTo(desiredScroll)
                            }
                        }
                    }
                    MathFocusedSection.UNIT_PRICE -> {
                        if (unitPriceSectionTopPx > 0) {
                            // Keep Unit Price header, Product A, Product B, and green result cleanly above IME
                            val sectionBottomPx = unitPriceSectionTopPx + gridPxInt * 12
                            val desiredScroll = (sectionBottomPx - visibleHeightAboveIme + gridPxInt)
                                .coerceIn(0, (unitPriceSectionTopPx - gridPxInt).coerceAtLeast(0))
                                .coerceIn(0, scrollState.maxValue)
                            if (scrollState.value < desiredScroll) {
                                scrollState.animateScrollTo(desiredScroll)
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // Left red vertical margin sits cleanly 1 square from the stitched spine edge.
            val minRightMarginPx = with(density) { 10.dp.roundToPx() }
            val availCols = ((constraints.maxWidth - gridPxInt - minRightMarginPx) / gridPxInt)
                .coerceAtLeast(9)
            val gapCols = 1
            val colCols = ((availCols - gapCols) / 2).coerceAtLeast(4)
            val totalGridCols = colCols * 2 + gapCols
            val colWidthDp = squaresDp(colCols)
            val gapWidthDp = squaresDp(gapCols)
            val contentWidthDp = squaresDp(totalGridCols)

            // Crisp zoomed-in 24dp offset-printed graph squares:
            // Split dynamic scroll-synced horizontal lines from static vertical lines + red margin
            // so vertical scrolling never redraws static vertical columns or red margin!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val strokePx = 0.78.dp.toPx()
                        val majorStrokePx = 0.96.dp.toPx()
                        val haloStrokePx = 1.9.dp.toPx()
                        onDrawBehind {
                            val scrollRowOffset = scrollState.value / gridPxInt
                            val scrollMod = (scrollState.value % gridPxInt).toFloat()
                            var y = -scrollMod
                            var rowIdx = scrollRowOffset
                            while (y <= size.height + 0.5f) {
                                if (y >= 0f) {
                                    val isMajor = rowIdx > 0 && rowIdx % 5 == 0
                                    drawLine(GridHaloBlue, Offset(0f, y), Offset(size.width, y), haloStrokePx)
                                    drawLine(
                                        color = if (isMajor) GridMajorBlue else GridInkBlue,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = if (isMajor) majorStrokePx else strokePx
                                    )
                                }
                                y += gridPx
                                rowIdx++
                            }
                        }
                    }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val strokePx = 0.78.dp.toPx()
                        val majorStrokePx = 0.96.dp.toPx()
                        val haloStrokePx = 1.9.dp.toPx()
                        val marginHaloPx = 2.6.dp.toPx()
                        val marginRulePx = 1.15.dp.toPx()
                        val marginX = gridPx
                        onDrawBehind {
                            var x = marginX
                            var colIdx = 0
                            while (x <= size.width + 0.5f) {
                                val isMajor = colIdx > 0 && colIdx % 5 == 0
                                drawLine(GridHaloBlue, Offset(x, 0f), Offset(x, size.height), haloStrokePx)
                                drawLine(
                                    color = if (isMajor) GridMajorBlue else GridInkBlue,
                                    start = Offset(x, 0f),
                                    end = Offset(x, size.height),
                                    strokeWidth = if (isMajor) majorStrokePx else strokePx
                                )
                                x += gridPx
                                colIdx++
                            }
                            drawLine(MarginHaloRed, Offset(marginX, 0f), Offset(marginX, size.height), marginHaloPx)
                            drawLine(MarginRuleRed, Offset(marginX, 0f), Offset(marginX, size.height), marginRulePx)
                        }
                    }
            )

            // Grid-locked orderly content (bottom padding matches exact keyboard top pixel — zero clipping!)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = effectiveImeBottomDp)
                    .verticalScroll(scrollState)
                    .clickable(
                        interactionSource = clearFocusInteraction,
                        indication = null,
                        onClick = { focusManager.clearFocus() }
                    )
                    .padding(start = gDp)
            ) {
                Column(modifier = Modifier.width(contentWidthDp)) {
                    // Row 0..1: Clean top margin
                    Spacer(modifier = Modifier.height(gDp))

                    // =================================================================
                    // SECTION 1 (TOP): İNDİRME HIZI
                    // =================================================================
                    // Row 1..2 (exact 1 square): Clean Title + "Hesap →"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gDp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(id = R.string.math_tab_download),
                            style = TextStyle(
                                fontFamily = EditorialFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                color = ForestInk,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 1.5.dp)
                        )

                        Row(
                            modifier = Modifier
                                .height(gDp)
                                .testTag("math_return_calc_button")
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onReturnToCalculator)
                                .padding(start = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = stringResource(id = R.string.math_back_short),
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FountainPenBlue,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = stringResource(id = R.string.cd_back_to_calc),
                                tint = FountainPenBlue,
                                modifier = Modifier
                                    .size(14.dp)
                                    .padding(bottom = 1.dp)
                            )
                        }
                    }

                    // Row 2..3: Clean 1-square breathing gap
                    Spacer(modifier = Modifier.height(gDp))

                    // Row 4..7 (exact 3 squares): Dosya & Hız — clean uncluttered captions + 1-digit-per-square values!
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(squaresDp(3)),
                        horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PaperNumberField(
                            caption = stringResource(id = R.string.math_field_file),
                            value = state.dlTotalSize,
                            onValueChange = { onUpdateDownload(it, null, null, null, null) },
                            testTag = "dl_input_size",
                            gridUnit = gDp,
                            halfGridUnit = halfGDp,
                            gridColumns = colCols,
                            captionColor = ForestInk,
                            inkColor = GraphiteInk,
                            underlineColor = ForestInk.copy(alpha = 0.48f),
                            allowNegative = false,
                            onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.DOWNLOAD },
                            modifier = Modifier.width(colWidthDp)
                        )

                        PaperNumberField(
                            caption = stringResource(id = R.string.math_field_speed),
                            value = state.dlSpeed,
                            onValueChange = { onUpdateDownload(null, null, null, it, null) },
                            testTag = "dl_input_speed",
                            gridUnit = gDp,
                            halfGridUnit = halfGDp,
                            gridColumns = colCols,
                            captionColor = FountainPenBlue,
                            inkColor = GraphiteInk,
                            underlineColor = FountainPenBlue.copy(alpha = 0.48f),
                            allowNegative = false,
                            onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.DOWNLOAD },
                            modifier = Modifier.width(colWidthDp)
                        )
                    }

                    // Row 7..8 (exact 1 square): Compact unit selectors tucked cleanly beneath each underline (zero clipping!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gDp),
                        horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier
                                .width(colWidthDp)
                                .height(gDp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.Top
                        ) {
                            FileSizeUnit.entries.forEach { unit ->
                                PaperSmallUnitChip(
                                    label = unit.label,
                                    rowHeight = gDp,
                                    selected = state.dlSizeUnit == unit,
                                    accent = ForestInk,
                                    onClick = {
                                        focusManager.clearFocus()
                                        onUpdateDownload(null, unit, null, null, null)
                                    },
                                    testTag = "dl_size_unit_${unit.label}"
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .width(colWidthDp)
                                .height(gDp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.Top
                        ) {
                            SpeedUnit.entries.forEach { unit ->
                                PaperSmallUnitChip(
                                    label = unit.label,
                                    rowHeight = gDp,
                                    selected = state.dlSpeedUnit == unit,
                                    accent = FountainPenBlue,
                                    onClick = {
                                        focusManager.clearFocus()
                                        onUpdateDownload(null, null, null, null, unit)
                                    },
                                    testTag = "dl_speed_unit_${unit.name}"
                                )
                            }
                        }
                    }

                    // Row 8..9 (exact 1 square): Compact İndirilen (left) + single converted speed equivalent (right)
                    val dl = state.downloadResult
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gDp),
                        horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .width(colWidthDp)
                                .height(gDp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.math_field_downloaded),
                                style = TextStyle(
                                    fontFamily = EditorialFontFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ForestInk.copy(alpha = 0.88f),
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            InlineGridPaperNumber(
                                value = state.dlDownloaded,
                                placeholder = "0",
                                unitSuffix = state.dlSizeUnit.label,
                                gridUnit = gDp,
                                halfGridUnit = halfGDp,
                                maxDigitCols = (colCols - 3).coerceAtLeast(2),
                                onValueChange = { onUpdateDownload(null, null, it, null, null) },
                                onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.DOWNLOAD },
                                testTag = "dl_input_downloaded",
                                modifier = Modifier
                                    .weight(1f)
                                    .height(gDp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(colWidthDp)
                                .height(gDp),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            if (dl.isValid) {
                                val convertedSpeed = if (
                                    state.dlSpeedUnit == SpeedUnit.MBPS_BYTE ||
                                    state.dlSpeedUnit == SpeedUnit.KBPS_BYTE
                                ) {
                                    "≡ ${dl.speedMbpsFormatted}"
                                } else {
                                    "≡ ${dl.speedMBpsFormatted}"
                                }
                                val speedTransferLabel = stringResource(id = R.string.math_speed_mbps_label)
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(4.dp))
                                        .appTapOrLongPress(
                                            key = Triple(dl.canonicalSpeedMBps, dl.speedMBpsFormatted, dl.speedMbpsFormatted),
                                            scope = longPressScope,
                                            onTap = { focusManager.clearFocus() },
                                            onLongPress = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onSendValueToCalc(
                                                    dl.canonicalSpeedMBps,
                                                    speedTransferLabel,
                                                    "${dl.speedMBpsFormatted} ≡ ${dl.speedMbpsFormatted}"
                                                )
                                            }
                                        )
                                        .padding(bottom = 2.dp),
                                    contentAlignment = Alignment.BottomEnd
                                ) {
                                    Text(
                                        text = convertedSpeed,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FountainPenBlue.copy(alpha = 0.86f),
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Row 9..12 (exact 3 squares): Prominent Download Result — Duration + BIG Finish Time (ETA)!
                    if (dl.isValid) {
                        val dlTransferLabel = when (dl.transferUnit) {
                            DownloadTransferUnit.SECONDS -> stringResource(id = R.string.dl_transfer_label_s)
                            DownloadTransferUnit.MINUTES -> stringResource(id = R.string.dl_transfer_label_m)
                            DownloadTransferUnit.HOURS -> stringResource(id = R.string.dl_transfer_label_h)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(squaresDp(3))
                                .clip(RoundedCornerShape(4.dp))
                                .appTapOrLongPress(
                                    key = Triple(dl.transferCanonicalValue, dlTransferLabel, dl.formattedDuration),
                                    scope = longPressScope,
                                    onTap = { focusManager.clearFocus() },
                                    onLongPress = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSendValueToCalc(
                                            dl.transferCanonicalValue,
                                            dlTransferLabel,
                                            "${dl.remainingSizeFormatted} @ ${dl.speedMbpsFormatted} · ${dl.formattedDuration}"
                                        )
                                    }
                                )
                                .drawBehind {
                                    val stroke = 1.6.dp.toPx()
                                    val y1 = size.height
                                    val y2 = y1 + 3.dp.toPx()
                                    val ink = ForestInk.copy(alpha = 0.65f)
                                    drawLine(ink, Offset(0f, y1), Offset(size.width, y1), stroke, StrokeCap.Round)
                                    drawLine(ink, Offset(0f, y2), Offset(size.width, y2), 1.2.dp.toPx(), StrokeCap.Round)
                                }
                        ) {
                            // Top 1 square: Clean breathing gap below "İndirilen"
                            Spacer(modifier = Modifier.height(gDp))

                            // Bottom 2 squares: "Süre" & "Bitiş" sit on the line immediately above the numbers (zero clipping for 27sp ETA)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(squaresDp(2))
                            ) {
                                // Square 2: Subtle captions resting cleanly above the horizontal grid line (clear of 'ş' descender)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(gDp)
                                        .align(Alignment.TopStart)
                                        .padding(bottom = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Text(
                                        text = if (state.dlDownloaded.isNotBlank()) {
                                            stringResource(id = R.string.math_label_duration_remaining, dl.remainingSizeFormatted)
                                        } else {
                                            stringResource(id = R.string.math_label_duration)
                                        },
                                        style = TextStyle(
                                            fontFamily = EditorialFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ForestInk.copy(alpha = 0.78f),
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(id = R.string.math_label_eta),
                                        style = TextStyle(
                                            fontFamily = EditorialFontFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = GraphiteMuted,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1
                                    )
                                }

                                // Square 3: Clear Duration (left) + Prominent Finish Time ETA (right) strictly inside the single bottom square
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(gDp)
                                        .align(Alignment.BottomStart)
                                        .padding(bottom = 1.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    val durationFontSize = when {
                                        dl.formattedDuration.length > 14 -> 13.5.sp
                                        dl.formattedDuration.length > 10 -> 15.sp
                                        else -> 16.5.sp
                                    }
                                    val etaText = "~${dl.etaClockFormatted}"
                                    val etaFontSize = if (etaText.length <= 7) 18.5.sp else 15.5.sp
                                    Text(
                                        text = dl.formattedDuration,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = durationFontSize,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.4).sp,
                                            color = ForestInk,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .padding(bottom = 0.5.dp)
                                            .testTag("dl_result_duration")
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = etaText,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = etaFontSize,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.3).sp,
                                            color = GraphiteInk,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.testTag("dl_result_eta")
                                    )
                                }
                            }
                        }
                    } else if (dl.errorCode != null || dl.errorMessage != null) {
                        val dlErrorText = when (dl.errorCode) {
                            DownloadErrorCode.SIZE_NEGATIVE -> stringResource(id = R.string.error_dl_size_negative)
                            DownloadErrorCode.SPEED_NON_POSITIVE -> stringResource(id = R.string.error_dl_speed_non_positive)
                            DownloadErrorCode.DOWNLOADED_INVALID -> stringResource(id = R.string.error_dl_downloaded_invalid)
                            DownloadErrorCode.DOWNLOADED_NEGATIVE -> stringResource(id = R.string.error_dl_downloaded_negative)
                            DownloadErrorCode.OVERFLOW -> stringResource(id = R.string.error_overflow)
                            null -> dl.errorMessage.orEmpty()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(squaresDp(2))
                                .padding(bottom = 2.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = dlErrorText,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TerracottaAccent,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Hand-drawn dashed red divider (1 full square below Download Result, 1 full square above Proportion tabs)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gDp)
                    ) {
                        drawLine(
                            color = DividerDashColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = DividerDashEffect
                        )
                    }

                    // =================================================================
                    // SECTION 2 (MIDDLE): DOĞRU / TERS ORANTI — Clean, orderly, breathable!
                    // =================================================================
                    // Exact 2 squares: 1 sq breathing space + Mode Tabs resting cleanly on the horizontal grid line
                    val directModeTitle = stringResource(id = R.string.math_prop_direct)
                    val inverseModeTitle = stringResource(id = R.string.math_prop_inverse)
                    val activePropModeTitle = if (state.proportionMode == ProportionMode.DIRECT) {
                        directModeTitle
                    } else {
                        inverseModeTitle
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(squaresDp(2))
                            .onGloballyPositioned { coords ->
                                proportionSectionTopPx = coords.positionInParent().y.roundToInt()
                            },
                        horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PaperInkTab(
                            label = directModeTitle,
                            selected = state.proportionMode == ProportionMode.DIRECT,
                            accent = FountainPenBlue,
                            height = squaresDp(2),
                            onClick = {
                                focusManager.clearFocus()
                                onSelectProportionMode(ProportionMode.DIRECT)
                            },
                            testTag = "prop_mode_direct",
                            modifier = Modifier.width(colWidthDp)
                        )
                        PaperInkTab(
                            label = inverseModeTitle,
                            selected = state.proportionMode == ProportionMode.INVERSE,
                            accent = TerracottaAccent,
                            height = squaresDp(2),
                            onClick = {
                                focusManager.clearFocus()
                                onSelectProportionMode(ProportionMode.INVERSE)
                            },
                            testTag = "prop_mode_inverse",
                            modifier = Modifier.width(colWidthDp)
                        )
                    }

                    // Row 15..16: Clean 1-square breathing gap
                    Spacer(modifier = Modifier.height(gDp))

                    // 2x2 Proportion Matrix — clean 1-letter-per-square (A, B, C) & 1-digit-per-square values!
                    val solvingX = state.proportionSolveTarget == ProportionSolveTarget.SOLVE_X
                    val solvingC = state.proportionSolveTarget == ProportionSolveTarget.SOLVE_C

                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Delicate fountain-pen cross (Direct) or parallel (Inverse) guide lines
                        Canvas(
                            modifier = Modifier
                                .matchParentSize()
                                .padding(horizontal = squaresDp(2), vertical = squaresDp(2))
                        ) {
                            val ink = if (state.proportionMode == ProportionMode.DIRECT) {
                                FountainPenBlue.copy(alpha = 0.40f)
                            } else {
                                TerracottaAccent.copy(alpha = 0.40f)
                            }
                            val guideStroke = 1.75.dp.toPx()
                            if (state.proportionMode == ProportionMode.DIRECT) {
                                drawLine(ink, Offset(0f, 0f), Offset(size.width, size.height), guideStroke, StrokeCap.Round, PropGuideDashEffect)
                                drawLine(ink, Offset(0f, size.height), Offset(size.width, 0f), guideStroke, StrokeCap.Round, PropGuideDashEffect)
                            } else {
                                drawLine(ink, Offset(0f, 4.dp.toPx()), Offset(size.width, 4.dp.toPx()), guideStroke, StrokeCap.Round, PropGuideDashEffect)
                                drawLine(ink, Offset(0f, size.height - 4.dp.toPx()), Offset(size.width, size.height - 4.dp.toPx()), guideStroke, StrokeCap.Round, PropGuideDashEffect)
                            }
                        }

                        Column {
                            // Top row: A & B (exact 3 squares tall)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(squaresDp(3)),
                                horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                PaperNumberField(
                                    caption = "A",
                                    value = state.propA,
                                    onValueChange = { onUpdateProportion(it, null, null, null) },
                                    testTag = "prop_input_a",
                                    gridUnit = gDp,
                                    halfGridUnit = halfGDp,
                                    gridColumns = colCols,
                                    captionColor = FountainPenBlue,
                                    inkColor = GraphiteInk,
                                    underlineColor = FountainPenBlue.copy(alpha = 0.48f),
                                    onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.PROPORTION },
                                    modifier = Modifier.width(colWidthDp)
                                )
                                PaperNumberField(
                                    caption = "B",
                                    value = state.propB,
                                    onValueChange = { onUpdateProportion(null, it, null, null) },
                                    testTag = "prop_input_b",
                                    gridUnit = gDp,
                                    halfGridUnit = halfGDp,
                                    gridColumns = colCols,
                                    captionColor = FountainPenBlue,
                                    inkColor = GraphiteInk,
                                    underlineColor = FountainPenBlue.copy(alpha = 0.48f),
                                    onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.PROPORTION },
                                    modifier = Modifier.width(colWidthDp)
                                )
                            }

                            // 1 exact square vertical breathing gap
                            Spacer(modifier = Modifier.height(gDp))

                            // Bottom row: C <-> Sonuç (exact 3 squares tall)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(squaresDp(3)),
                                horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                val canonicalC = if (solvingC) {
                                    if (state.proportionResult.isValid) state.proportionResult.canonicalX else null
                                } else {
                                    NumberFormatter.sanitizeToCanonical(state.propC)
                                }
                                val canonicalX = if (solvingX) {
                                    if (state.proportionResult.isValid) state.proportionResult.canonicalX else null
                                } else {
                                    NumberFormatter.sanitizeToCanonical(state.propX)
                                }

                                PaperNumberField(
                                    caption = "C",
                                    value = state.propC,
                                    onValueChange = { onUpdateProportion(null, null, it, null) },
                                    testTag = "prop_input_c",
                                    gridUnit = gDp,
                                    halfGridUnit = halfGDp,
                                    gridColumns = colCols,
                                    placeholder = if (solvingC) "—" else "0",
                                    captionColor = if (solvingC) TerracottaAccent else FountainPenBlue,
                                    inkColor = if (solvingC) TerracottaAccent else GraphiteInk,
                                    underlineColor = if (solvingC) {
                                        TerracottaAccent.copy(alpha = 0.78f)
                                    } else {
                                        FountainPenBlue.copy(alpha = 0.48f)
                                    },
                                    isComputedResult = solvingC,
                                    onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.PROPORTION },
                                    onLongPressValue = canonicalC?.let { valueToSend ->
                                        {
                                            onSendValueToCalc(
                                                valueToSend,
                                                activePropModeTitle,
                                                "${state.propA} → ${state.propB} | C ← ${state.propX}"
                                            )
                                        }
                                    },
                                    modifier = Modifier.width(colWidthDp)
                                )

                                PaperNumberField(
                                    caption = stringResource(id = R.string.math_prop_result),
                                    value = state.propX,
                                    onValueChange = { onUpdateProportion(null, null, null, it) },
                                    testTag = "prop_result_x",
                                    gridUnit = gDp,
                                    halfGridUnit = halfGDp,
                                    gridColumns = colCols,
                                    placeholder = if (solvingX) "—" else "0",
                                    captionColor = if (solvingX) TerracottaAccent else FountainPenBlue,
                                    inkColor = if (solvingX) TerracottaAccent else GraphiteInk,
                                    underlineColor = if (solvingX) {
                                        TerracottaAccent.copy(alpha = 0.78f)
                                    } else {
                                        FountainPenBlue.copy(alpha = 0.48f)
                                    },
                                    isComputedResult = solvingX,
                                    onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.PROPORTION },
                                    onLongPressValue = canonicalX?.let { valueToSend ->
                                        {
                                            onSendValueToCalc(
                                                valueToSend,
                                                activePropModeTitle,
                                                "${state.propA} → ${state.propB} | ${state.propC} → X"
                                            )
                                        }
                                    },
                                    modifier = Modifier.width(colWidthDp)
                                )
                            }
                        }
                    }

                    if (state.proportionResult.errorCode != null || state.proportionResult.errorMessage != null) {
                        val propErrorText = when (state.proportionResult.errorCode) {
                            ProportionErrorCode.A_ZERO -> stringResource(id = R.string.error_prop_a_zero)
                            ProportionErrorCode.B_ZERO -> stringResource(id = R.string.error_prop_b_zero)
                            ProportionErrorCode.C_ZERO -> stringResource(id = R.string.error_prop_c_zero)
                            ProportionErrorCode.RESULT_ZERO -> stringResource(id = R.string.error_prop_result_zero)
                            ProportionErrorCode.OVERFLOW -> stringResource(id = R.string.error_overflow)
                            null -> state.proportionResult.errorMessage.orEmpty()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(gDp)
                                .padding(bottom = 2.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = propErrorText,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TerracottaAccent,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Generous spacing so Unit Price sits comfortably further down and never crowds Proportion!
                    Spacer(modifier = Modifier.height(gDp))

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gDp)
                    ) {
                        drawLine(
                            color = DividerDashColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = DividerDashEffect
                        )
                    }

                    Spacer(modifier = Modifier.height(gDp))

                    // =================================================================
                    // SECTION 3 (BOTTOM): BİRİM FİYAT KIYASLAYICI
                    // =================================================================
                    val up = state.unitPriceResult
                    val currencySuffix = stringResource(id = R.string.math_up_currency_suffix)
                    val unitRateSuffix = if (currencySuffix.isNotEmpty()) {
                        " $currencySuffix/${up.baseUnitLabel}"
                    } else {
                        "/${up.baseUnitLabel}"
                    }
                    val aWins = up.isValid && up.winner == UnitPriceWinner.PRODUCT_A
                    val bWins = up.isValid && up.winner == UnitPriceWinner.PRODUCT_B

                    // Header row (exact 1 square): Title + measurement category tabs (kg · L · Adet)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gDp)
                            .onGloballyPositioned { coords ->
                                unitPriceSectionTopPx = coords.positionInParent().y.roundToInt()
                            },
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(id = R.string.math_unit_price_title),
                            style = TextStyle(
                                fontFamily = EditorialFontFamily,
                                fontSize = 19.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                                color = UnitCheaperGreen,
                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                            ),
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(bottom = 1.5.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(gDp)
                        ) {
                            val catSpecs = listOf(
                                Triple(UnitPriceCategory.WEIGHT, stringResource(id = R.string.math_up_cat_weight), "up_cat_weight"),
                                Triple(UnitPriceCategory.VOLUME, stringResource(id = R.string.math_up_cat_volume), "up_cat_volume"),
                                Triple(UnitPriceCategory.COUNT, stringResource(id = R.string.math_up_cat_count), "up_cat_count")
                            )
                            catSpecs.forEach { (cat, label, tag) ->
                                val selected = state.upCategory == cat
                                Box(
                                    modifier = Modifier
                                        .testTag(tag)
                                        .height(gDp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .clickable {
                                            focusManager.clearFocus()
                                            onSelectUnitPriceCategory(cat)
                                        }
                                        .drawBehind {
                                            if (selected) {
                                                drawLine(
                                                    color = UnitCheaperGreen,
                                                    start = Offset(0f, size.height),
                                                    end = Offset(size.width, size.height),
                                                    strokeWidth = 1.8.dp.toPx(),
                                                    cap = StrokeCap.Round
                                                )
                                            }
                                        }
                                        .padding(start = 3.dp, end = 3.dp, bottom = 2.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Text(
                                        text = label,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) UnitCheaperGreen else GraphiteMuted.copy(alpha = 0.68f),
                                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Clean 1-square breathing gap below Unit Price header (matching Download & Proportion)
                    Spacer(modifier = Modifier.height(gDp))

                    // Product A row (exact 2 squares: caption + unit toggle on line 1, grid-centered qty — price on line 2)
                    val availableUnits = state.upCategory.availableUnits()
                    val basePriceCaption = stringResource(id = R.string.math_up_price)
                    val priceCaption = if (currencySuffix.isNotEmpty()) {
                        "$basePriceCaption ($currencySuffix)"
                    } else {
                        basePriceCaption
                    }
                    val productALabel = stringResource(id = R.string.math_up_product_a)
                    val productBLabel = stringResource(id = R.string.math_up_product_b)

                    UnitPriceProductRow(
                        productLabel = if (aWins) "✓ $productALabel" else productALabel,
                        priceCaption = priceCaption,
                        qtyValue = state.upQtyA,
                        qtyUnit = state.upUnitA,
                        availableUnits = availableUnits,
                        priceValue = state.upPriceA,
                        isTurkish = isTurkish,
                        isWinner = aWins,
                        colWidthDp = colWidthDp,
                        gapWidthDp = gapWidthDp,
                        gridUnit = gDp,
                        halfGridUnit = halfGDp,
                        colCols = colCols,
                        qtyTestTag = "up_input_qty_a",
                        priceTestTag = "up_input_price_a",
                        unitTestTagPrefix = "up_unit_a",
                        onQtyChange = { onUpdateUnitPrice(it, null, null, null, null, null) },
                        onUnitSelect = { unit ->
                            focusManager.clearFocus()
                            onUpdateUnitPrice(null, unit, null, null, null, null)
                        },
                        onPriceChange = { onUpdateUnitPrice(null, null, it, null, null, null) },
                        onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.UNIT_PRICE }
                    )

                    // Clean 1-square vertical breathing gap between Product A and Product B
                    Spacer(modifier = Modifier.height(gDp))

                    // Product B row (exact 2 squares: caption + unit toggle on line 1, grid-centered qty — price on line 2)
                    UnitPriceProductRow(
                        productLabel = if (bWins) "✓ $productBLabel" else productBLabel,
                        priceCaption = priceCaption,
                        qtyValue = state.upQtyB,
                        qtyUnit = state.upUnitB,
                        availableUnits = availableUnits,
                        priceValue = state.upPriceB,
                        isTurkish = isTurkish,
                        isWinner = bWins,
                        colWidthDp = colWidthDp,
                        gapWidthDp = gapWidthDp,
                        gridUnit = gDp,
                        halfGridUnit = halfGDp,
                        colCols = colCols,
                        qtyTestTag = "up_input_qty_b",
                        priceTestTag = "up_input_price_b",
                        unitTestTagPrefix = "up_unit_b",
                        onQtyChange = { onUpdateUnitPrice(null, null, null, it, null, null) },
                        onUnitSelect = { unit ->
                            focusManager.clearFocus()
                            onUpdateUnitPrice(null, null, null, null, unit, null)
                        },
                        onPriceChange = { onUpdateUnitPrice(null, null, null, null, null, it) },
                        onFocusStateChanged = { if (it) focusedSection = MathFocusedSection.UNIT_PRICE }
                    )

                    // Unit Price Result Block (exact 3 squares: 1 sq breathing gap + 2 sq green-highlighted result)
                    if (up.isValid) {
                        val transferLabel = stringResource(id = R.string.math_up_transfer_label, up.baseUnitLabel)
                        val isEqual = up.winner == UnitPriceWinner.EQUAL
                        val accentRule = if (isEqual) FountainPenBlue else UnitCheaperGreen
                        val winnerBannerText = when (up.winner) {
                            UnitPriceWinner.PRODUCT_A -> stringResource(id = R.string.math_up_winner_a)
                            UnitPriceWinner.PRODUCT_B -> stringResource(id = R.string.math_up_winner_b)
                            UnitPriceWinner.EQUAL -> stringResource(id = R.string.math_up_equal)
                        }
                        val diffText = if (isEqual) {
                            "${up.unitPriceAFormatted}$unitRateSuffix"
                        } else {
                            "−${up.diffPerBaseUnitFormatted}$unitRateSuffix (%${up.savingsPercentFormatted})"
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(squaresDp(3))
                                .clip(RoundedCornerShape(4.dp))
                                .appTapOrLongPress(
                                    key = Triple(up.cheaperUnitPriceCanonical, transferLabel, unitRateSuffix),
                                    scope = longPressScope,
                                    onTap = { focusManager.clearFocus() },
                                    onLongPress = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSendValueToCalc(
                                            up.cheaperUnitPriceCanonical,
                                            transferLabel,
                                            "A: ${up.unitPriceAFormatted}$unitRateSuffix · B: ${up.unitPriceBFormatted}$unitRateSuffix"
                                        )
                                    }
                                )
                                .drawBehind {
                                    val stroke = 1.6.dp.toPx()
                                    val y1 = size.height
                                    val y2 = y1 + 3.dp.toPx()
                                    val ink = accentRule.copy(alpha = 0.72f)
                                    drawLine(ink, Offset(0f, y1), Offset(size.width, y1), stroke, StrokeCap.Round)
                                    drawLine(ink, Offset(0f, y2), Offset(size.width, y2), 1.2.dp.toPx(), StrokeCap.Round)
                                }
                        ) {
                            Spacer(modifier = Modifier.height(gDp))

                            // Square 1: Per-unit prices side-by-side aligned to left & right columns
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(gDp)
                                    .padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = "A: ${up.unitPriceAFormatted}$unitRateSuffix",
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (aWins) FontWeight.Bold else FontWeight.Medium,
                                        color = if (aWins) UnitCheaperGreen else GraphiteMuted,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(colWidthDp)
                                        .testTag("up_result_unit_a")
                                )
                                Text(
                                    text = "B: ${up.unitPriceBFormatted}$unitRateSuffix",
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (bWins) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = TextAlign.End,
                                        color = if (bWins) UnitCheaperGreen else GraphiteMuted,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .width(colWidthDp)
                                        .testTag("up_result_unit_b")
                                )
                            }

                            // Square 2: Green highlighted winner & exact per-unit + % difference
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(gDp)
                                    .background(if (isEqual) Color.Transparent else UnitCheaperGreenWash)
                                    .padding(start = 2.dp, end = 2.dp, bottom = 1.5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = if (isEqual) winnerBannerText else "✓ $winnerBannerText",
                                    style = TextStyle(
                                        fontFamily = EditorialFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp,
                                        color = accentRule,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("up_result_winner")
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val diffFontSize = when {
                                    diffText.length > 22 -> 10.sp
                                    diffText.length > 17 -> 11.sp
                                    else -> 12.sp
                                }
                                Text(
                                    text = diffText,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = diffFontSize,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.25).sp,
                                        color = accentRule,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("up_result_diff")
                                )
                            }
                        }
                    } else if (up.errorCode != null || up.errorMessage != null) {
                        val upErrorText = when (up.errorCode) {
                            UnitPriceErrorCode.QUANTITY_NON_POSITIVE -> stringResource(id = R.string.error_up_qty_non_positive)
                            UnitPriceErrorCode.PRICE_NEGATIVE -> stringResource(id = R.string.error_up_price_negative)
                            UnitPriceErrorCode.OVERFLOW -> stringResource(id = R.string.error_overflow)
                            null -> up.errorMessage.orEmpty()
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(squaresDp(2))
                                .padding(bottom = 2.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = upErrorText,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TerracottaAccent,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Generous 2-square bottom notebook margin so lower Unit Price rows scroll cleanly above IME
                    Spacer(modifier = Modifier.height(squaresDp(2)))
                }
            }
        }
    }
}

/**
 * Clean, grid-locked handwritten numeric field (exact height = 3 * gridUnit):
 * - Top 1 * gridUnit: Crisp caption (single letters `A`, `B`, `C` centered in square 0; words resting cleanly on the grid line) + optional compact unit selectors.
 * - Bottom 2 * gridUnit: Natural, non-spaced JetBrains Mono digits seated cleanly inside the single bottom grid square right above the fountain-pen underline.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PaperNumberField(
    caption: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    gridUnit: Dp,
    halfGridUnit: Dp,
    modifier: Modifier = Modifier,
    gridColumns: Int = 6,
    placeholder: String = "0",
    captionColor: Color = FountainPenBlue,
    inkColor: Color = GraphiteInk,
    underlineColor: Color = FountainPenBlue.copy(alpha = 0.48f),
    isComputedResult: Boolean = false,
    allowNegative: Boolean = true,
    headerTrailing: (@Composable () -> Unit)? = null,
    onFocusStateChanged: (Boolean) -> Unit = {},
    onLongPressValue: (() -> Unit)? = null
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val longPressScope = rememberCoroutineScope()
    val currentValue by rememberUpdatedState(value)
    val currentOnLongPressValue by rememberUpdatedState(onLongPressValue)

    var isFocused by remember { mutableStateOf(false) }
    var guardSelectAll by remember { mutableStateOf(false) }
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }

    LaunchedEffect(value) {
        if (value != textFieldValue.text) {
            textFieldValue = TextFieldValue(
                text = value,
                selection = if (isFocused) TextRange(0, value.length) else TextRange(value.length)
            )
        }
    }

    LaunchedEffect(guardSelectAll) {
        if (guardSelectAll) {
            delay(180L)
            guardSelectAll = false
        }
    }

    val unfocusedDisplay = remember(value) {
        if (value.isBlank()) {
            ""
        } else {
            val canonical = NumberFormatter.sanitizeToCanonical(value)
            if (canonical != null && !value.endsWith(".") && !value.endsWith(",")) {
                NumberFormatter.formatCanonicalForDisplay(canonical)
            } else {
                value
            }
        }
    }

    val displayedLength = if (isFocused) textFieldValue.text.length else unfocusedDisplay.length
    val numberFontSize = when {
        displayedLength <= 8 -> 17.5.sp
        displayedLength <= 12 -> 15.5.sp
        else -> 13.5.sp
    }

    Column(
        modifier = modifier
            .height(gridUnit * 3)
            .drawBehind {
                val strokeWidth = if (isFocused) 2.2.dp.toPx() else 1.5.dp.toPx()
                val lineColor = if (isFocused) SelectionBlue else underlineColor
                val y = size.height
                drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth, StrokeCap.Round)
                if (isComputedResult && !isFocused) {
                    val y2 = y + 3.2.dp.toPx()
                    drawLine(lineColor.copy(alpha = 0.80f), Offset(0f, y2), Offset(size.width, y2), 1.2.dp.toPx(), StrokeCap.Round)
                }
            }
    ) {
        // Top 1-square centered caption resting cleanly on the horizontal grid line
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridUnit),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            val isSingleLetter = caption.length == 1
            Box(
                modifier = (if (isSingleLetter) Modifier.width(gridUnit) else Modifier)
                    .height(gridUnit)
                    .padding(bottom = 2.dp)
                    .then(
                        if (onLongPressValue != null) {
                            Modifier.appTapOrLongPress(
                                key = Unit,
                                scope = longPressScope,
                                onTap = {
                                    if (!isFocused) {
                                        val v = currentValue
                                        textFieldValue = TextFieldValue(
                                            text = v,
                                            selection = TextRange(0, v.length)
                                        )
                                        guardSelectAll = v.isNotEmpty()
                                        focusRequester.requestFocus()
                                        keyboardController?.show()
                                    }
                                },
                                onLongPress = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    currentOnLongPressValue?.invoke()
                                }
                            )
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = caption,
                    style = TextStyle(
                        fontFamily = EditorialFontFamily,
                        fontSize = if (isSingleLetter) 16.sp else 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.15).sp,
                        color = if (isFocused) SelectionBlue else captionColor,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1
                )
            }
            headerTrailing?.invoke()
        }

        // Bottom 2-square touch zone with digits strictly contained inside the single bottom square closest to the underline!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridUnit * 2),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (!isFocused) {
                val cellColor = if (unfocusedDisplay.isEmpty()) {
                    GraphiteMuted.copy(alpha = 0.42f)
                } else {
                    inkColor
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridUnit)
                        .padding(bottom = 1.5.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = unfocusedDisplay.ifEmpty { placeholder },
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = numberFontSize,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = cellColor,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (textFieldValue.text.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridUnit)
                        .padding(bottom = 1.5.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = placeholder,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = GraphiteMuted.copy(alpha = 0.35f),
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            CompositionLocalProvider(LocalTextSelectionColors provides PaperBlueSelectionColors) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { next ->
                        val allowed = next.text.length <= 18 && next.text.all { ch ->
                            ch.isDigit() || ch == '.' || ch == ',' || (allowNegative && ch == '-')
                        }
                        if (!allowed) return@BasicTextField

                        if (guardSelectAll && next.text == textFieldValue.text) {
                            textFieldValue = next.copy(selection = TextRange(0, next.text.length))
                            return@BasicTextField
                        }

                        if (next.text != textFieldValue.text) {
                            guardSelectAll = false
                        }
                        textFieldValue = next
                        if (next.text != value) {
                            onValueChange(next.text)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    cursorBrush = SolidColor(if (isFocused) SelectionBlue else Color.Transparent),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = numberFontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = if (isFocused) inkColor else Color.Transparent,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 1.5.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focusState ->
                            val nowFocused = focusState.isFocused
                            if (nowFocused && !isFocused) {
                                textFieldValue = TextFieldValue(
                                    text = value,
                                    selection = TextRange(0, value.length)
                                )
                                guardSelectAll = value.isNotEmpty()
                            } else if (!nowFocused && isFocused) {
                                guardSelectAll = false
                            }
                            isFocused = nowFocused
                            onFocusStateChanged(nowFocused)
                        }
                        .testTag(testTag)
                )
            }

            if (!isFocused) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .then(
                            if (onLongPressValue != null) {
                                Modifier.appTapOrLongPress(
                                    key = Unit,
                                    scope = longPressScope,
                                    onTap = {
                                        val v = currentValue
                                        textFieldValue = TextFieldValue(
                                            text = v,
                                            selection = TextRange(0, v.length)
                                        )
                                        guardSelectAll = v.isNotEmpty()
                                        focusRequester.requestFocus()
                                        keyboardController?.show()
                                    },
                                    onLongPress = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        currentOnLongPressValue?.invoke()
                                    }
                                )
                            } else {
                                Modifier.clickable {
                                    val v = currentValue
                                    textFieldValue = TextFieldValue(
                                        text = v,
                                        selection = TextRange(0, v.length)
                                    )
                                    guardSelectAll = v.isNotEmpty()
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                }
                            }
                        )
                )
            }
        }
    }
}

@Composable
private fun PaperInkTab(
    label: String,
    selected: Boolean,
    accent: Color,
    height: Dp,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .testTag(testTag)
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .drawBehind {
                if (selected) {
                    drawLine(
                        color = accent,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            .padding(bottom = 2.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = EditorialFontFamily,
                fontSize = 16.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = (-0.2).sp,
                color = if (selected) accent else GraphiteMuted.copy(alpha = 0.68f),
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PaperSmallUnitChip(
    label: String,
    rowHeight: Dp,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .height(rowHeight)
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .drawBehind {
                if (selected) {
                    val underlineY = 15.dp.toPx().coerceAtMost(size.height - 2.dp.toPx())
                    drawLine(
                        color = accent,
                        start = Offset(0f, underlineY),
                        end = Offset(size.width, underlineY),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            .padding(top = 3.dp, start = 1.dp, end = 1.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else GraphiteMuted.copy(alpha = 0.62f),
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Grid-locked 2-square product comparison row (Product A or Product B) aligned to the exact
 * two-column geometry of Download Speed and Proportion above it.
 */
@Composable
private fun UnitPriceProductRow(
    productLabel: String,
    priceCaption: String,
    qtyValue: String,
    qtyUnit: UnitPriceUnit,
    availableUnits: List<UnitPriceUnit>,
    priceValue: String,
    isTurkish: Boolean,
    isWinner: Boolean,
    colWidthDp: Dp,
    gapWidthDp: Dp,
    gridUnit: Dp,
    halfGridUnit: Dp,
    colCols: Int,
    qtyTestTag: String,
    priceTestTag: String,
    unitTestTagPrefix: String,
    onQtyChange: (String) -> Unit,
    onUnitSelect: (UnitPriceUnit) -> Unit,
    onPriceChange: (String) -> Unit,
    onFocusStateChanged: (Boolean) -> Unit = {}
) {
    val labelColor = if (isWinner) UnitCheaperGreen else FountainPenBlue
    val lineAccent = if (isWinner) UnitCheaperGreen.copy(alpha = 0.72f) else FountainPenBlue.copy(alpha = 0.44f)
    val inkColor = if (isWinner) UnitCheaperGreen else GraphiteInk

    Column(modifier = Modifier.fillMaxWidth()) {
        // Line 1 (exact 1 square): Product label + inline unit toggle (left col) | Price caption (right col)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridUnit),
            horizontalArrangement = Arrangement.spacedBy(gapWidthDp),
            verticalAlignment = Alignment.Bottom
        ) {
            Row(
                modifier = Modifier
                    .width(colWidthDp)
                    .height(gridUnit),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = productLabel,
                    style = TextStyle(
                        fontFamily = EditorialFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (isWinner) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = (-0.15).sp,
                        color = labelColor,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(bottom = 2.dp)
                )
                if (availableUnits.size > 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.height(gridUnit)
                    ) {
                        availableUnits.forEach { unit ->
                            val selected = qtyUnit == unit
                            val uLabel = unit.shortLabel(isTurkish)
                            Box(
                                modifier = Modifier
                                    .testTag("${unitTestTagPrefix}_${unit.name}")
                                    .height(gridUnit)
                                    .clip(RoundedCornerShape(3.dp))
                                    .clickable { onUnitSelect(unit) }
                                    .drawBehind {
                                        if (selected) {
                                            drawLine(
                                                color = labelColor,
                                                start = Offset(0f, size.height - 1.dp.toPx()),
                                                end = Offset(size.width, size.height - 1.dp.toPx()),
                                                strokeWidth = 1.4.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                        }
                                    }
                                    .padding(start = 2.dp, end = 2.dp, bottom = 2.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Text(
                                    text = uLabel,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) labelColor else GraphiteMuted.copy(alpha = 0.62f),
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .width(colWidthDp)
                    .height(gridUnit)
                    .padding(bottom = 2.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = priceCaption,
                    style = TextStyle(
                        fontFamily = EditorialFontFamily,
                        fontSize = 14.sp,
                        fontWeight = if (isWinner) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isWinner) UnitCheaperGreen else GraphiteMuted,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1
                )
            }
        }

        // Line 2 (exact 1 square): Grid-centered Quantity input — Price input (no duplicate unit suffix!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridUnit),
            verticalAlignment = Alignment.Bottom
        ) {
            InlineGridPaperNumber(
                value = qtyValue,
                placeholder = "0",
                unitSuffix = "",
                gridUnit = gridUnit,
                halfGridUnit = halfGridUnit,
                maxDigitCols = colCols,
                onValueChange = onQtyChange,
                onFocusStateChanged = onFocusStateChanged,
                testTag = qtyTestTag,
                underlineColor = lineAccent,
                inkColor = inkColor,
                baseFontSize = 17.5.sp,
                modifier = Modifier
                    .width(colWidthDp)
                    .height(gridUnit)
            )
            Box(
                modifier = Modifier
                    .width(gapWidthDp)
                    .height(gridUnit)
                    .padding(bottom = 1.5.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Text(
                    text = "—",
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isWinner) UnitCheaperGreen.copy(alpha = 0.78f) else GraphiteMuted.copy(alpha = 0.65f),
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    maxLines = 1
                )
            }
            InlineGridPaperNumber(
                value = priceValue,
                placeholder = "0",
                unitSuffix = "",
                gridUnit = gridUnit,
                halfGridUnit = halfGridUnit,
                maxDigitCols = colCols,
                onValueChange = onPriceChange,
                onFocusStateChanged = onFocusStateChanged,
                testTag = priceTestTag,
                underlineColor = lineAccent,
                inkColor = inkColor,
                baseFontSize = 17.5.sp,
                modifier = Modifier
                    .width(colWidthDp)
                    .height(gridUnit)
            )
        }
    }
}

/**
 * Compact grid-aligned inline numeric input sitting cleanly on a single ruled row.
 */
@Composable
private fun InlineGridPaperNumber(
    value: String,
    placeholder: String,
    unitSuffix: String,
    gridUnit: Dp,
    halfGridUnit: Dp,
    maxDigitCols: Int,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    underlineColor: Color = ForestInk.copy(alpha = 0.42f),
    inkColor: Color = GraphiteInk,
    baseFontSize: TextUnit = 15.sp,
    onFocusStateChanged: (Boolean) -> Unit = {}
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var isFocused by remember { mutableStateOf(false) }
    var guardSelectAll by remember { mutableStateOf(false) }
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }

    LaunchedEffect(value) {
        if (value != textFieldValue.text) {
            textFieldValue = TextFieldValue(
                text = value,
                selection = if (isFocused) TextRange(0, value.length) else TextRange(value.length)
            )
        }
    }

    LaunchedEffect(guardSelectAll) {
        if (guardSelectAll) {
            delay(180L)
            guardSelectAll = false
        }
    }

    val inlineDisplay = remember(value) {
        if (value.isBlank()) {
            ""
        } else {
            val canonical = NumberFormatter.sanitizeToCanonical(value)
            if (canonical != null && !value.endsWith(".") && !value.endsWith(",")) {
                NumberFormatter.formatCanonicalForDisplay(canonical)
            } else {
                value
            }
        }
    }

    val displayedLen = if (isFocused) textFieldValue.text.length else inlineDisplay.length
    val effectiveFontSize = when {
        displayedLen > 11 -> 13.sp
        displayedLen > 8 -> 15.sp
        else -> baseFontSize
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier
            .drawBehind {
                val y = size.height
                drawLine(
                    color = if (isFocused) SelectionBlue else underlineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = if (isFocused) 2.2.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (!isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridUnit)
                        .padding(bottom = 1.5.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = inlineDisplay.ifEmpty { placeholder },
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = effectiveFontSize,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = if (inlineDisplay.isEmpty()) GraphiteMuted.copy(alpha = 0.45f) else inkColor,
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (textFieldValue.text.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridUnit)
                        .padding(bottom = 1.5.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = placeholder,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = effectiveFontSize,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = GraphiteMuted.copy(alpha = 0.38f),
                            platformStyle = PlatformTextStyle(includeFontPadding = false)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            CompositionLocalProvider(LocalTextSelectionColors provides PaperBlueSelectionColors) {
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { next ->
                        val allowed = next.text.length <= 12 && next.text.all { ch ->
                            ch.isDigit() || ch == '.' || ch == ','
                        }
                        if (!allowed) return@BasicTextField
                        if (guardSelectAll && next.text == textFieldValue.text) {
                            textFieldValue = next.copy(selection = TextRange(0, next.text.length))
                            return@BasicTextField
                        }
                        if (next.text != textFieldValue.text) {
                            guardSelectAll = false
                        }
                        textFieldValue = next
                        if (next.text != value) {
                            onValueChange(next.text)
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { focusManager.clearFocus() }
                    ),
                    cursorBrush = SolidColor(if (isFocused) SelectionBlue else Color.Transparent),
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = effectiveFontSize,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = if (isFocused) inkColor else Color.Transparent,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 1.5.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focusState ->
                            val nowFocused = focusState.isFocused
                            if (nowFocused && !isFocused) {
                                textFieldValue = TextFieldValue(
                                    text = value,
                                    selection = TextRange(0, value.length)
                                )
                                guardSelectAll = value.isNotEmpty()
                            } else if (!nowFocused && isFocused) {
                                guardSelectAll = false
                            }
                            isFocused = nowFocused
                            onFocusStateChanged(nowFocused)
                        }
                        .testTag(testTag)
                )
            }

            if (!isFocused) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable {
                            textFieldValue = TextFieldValue(
                                text = value,
                                selection = TextRange(0, value.length)
                            )
                            guardSelectAll = value.isNotEmpty()
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        }
                )
            }
        }

        if (unitSuffix.isNotEmpty()) {
            Text(
                text = unitSuffix,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GraphiteMuted,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                maxLines = 1,
                modifier = Modifier.padding(start = 3.dp, bottom = 1.5.dp)
            )
        }
    }
}
