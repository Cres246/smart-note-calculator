package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.math.ExprToken
import com.example.domain.math.KeypadMode
import com.example.ui.components.CategoryPickerModal
import com.example.ui.components.PhotorealisticCalculator
import com.example.ui.components.TokenDetailPopover
import com.example.ui.theme.CeramicBodyTop
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.viewmodel.CalculatorViewModel
import com.example.ui.viewmodel.DeskZone
import com.example.ui.viewmodel.HistoryDateFilter
import com.example.ui.viewmodel.HistoryTab
import com.example.util.AppLocale
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private enum class DragAxis { NONE, HORIZONTAL, VERTICAL, SCIENTIFIC_FLIP }

private class OpenDocumentsBackupContract : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent {
        val intent = super.createIntent(context, input)
        intent.addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val docsUri = Uri.parse(
                "content://com.android.externalstorage.documents/document/primary%3ADocuments"
            )
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, docsUri)
        }
        return intent
    }
}

// Single unified calm accelerated desk glide (one constant speed for both swipe & button, zero elastic bounce):
private val DeskSingleGlideEasing = CubicBezierEasing(0.22f, 0.08f, 0.20f, 1.0f)
private const val FULL_DESK_GLIDE_MS = 540f
private const val MIN_DESK_GLIDE_MS = 260
private const val MIN_DESK_REBOUND_MS = 180
private const val MAX_DESK_REBOUND_MS = 320

/**
 * Spatial 2D Physical Studio Desk Workspace engineered for locked 120Hz fluidity:
 * - Zero per-frame recomposition during desk panning (`derivedStateOf` visibility gates +
 *   pure GPU RenderNode `graphicsLayer { translationX/Y }` instead of `Modifier.offset`).
 * - Undispatched `panX/panY.snapTo(...)` inside `PointerEventPass.Initial` eliminates input lag.
 * - Single calm accelerated glide speed across all transitions (both swipe & button navigation)
 *   with direction-tuned swipe sensitivity thresholds.
 * - Persistent `LazyListState` preserves the user's manually scrolled History position across
 *   Calculator <-> History visits, while auto-pinning to the newest bottom entry when already at bottom.
 */
@Composable
fun DeskWorkspaceScreen(
    viewModel: CalculatorViewModel
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTurkishLocale = AppLocale.isTurkish(context)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current

    // Auto-check Documents/ for newer external ledger .txt whenever returning to the app
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkLatestDocumentsBackup(notifyIfImported = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isTurkishLocale) {
        viewModel.refreshLocalizedOutputs(isTurkishLocale)
    }

    LaunchedEffect(state.statusBanner) {
        if (state.statusBanner != null) {
            delay(2600L)
            viewModel.clearStatusBanner()
        }
    }

    val detailToken = remember(state.tokens, state.detailTokenId) {
        state.tokens.filterIsInstance<ExprToken.NumberToken>().find { it.id == state.detailTokenId }
    }
    var lastDetailToken by remember { mutableStateOf<ExprToken.NumberToken?>(null) }
    if (detailToken != null) {
        lastDetailToken = detailToken
    }
    val currentDetailTokenId by rememberUpdatedState(state.detailTokenId)
    val currentEditingNoteTokenId by rememberUpdatedState(state.editingNoteTokenId)
    val currentShowLabelArchive by rememberUpdatedState(state.showLabelArchive)
    val currentShowDeletedHistory by rememberUpdatedState(state.showDeletedHistory)
    val currentShowGroupEditor by rememberUpdatedState(state.showGroupEditorModal)
    val currentAssigningEntryUuid by rememberUpdatedState(state.assigningEntryUuid)
    val currentCategoryPickerTarget by rememberUpdatedState(state.categoryPickerTarget)
    val currentHistoryTab by rememberUpdatedState(state.historyTab)
    val currentSelectedAutoCategoryId by rememberUpdatedState(state.selectedAutoCategoryId)
    val currentSelectedGroupUuid by rememberUpdatedState(state.selectedGroupUuid)
    val displayBoundsHolder = remember {
        object {
            var rect: Rect = Rect.Zero
            var backspaceExtensionRect: Rect = Rect.Zero
            var deskRootOffset: Offset = Offset.Zero
        }
    }
    val onDisplayBoundsChanged = remember(displayBoundsHolder) {
        { rect: Rect -> displayBoundsHolder.rect = rect }
    }
    val onBackspaceExtensionBoundsChanged = remember(displayBoundsHolder) {
        { rect: Rect -> displayBoundsHolder.backspaceExtensionRect = rect }
    }

    BackHandler(enabled = state.categoryPickerTarget != null) {
        viewModel.closeCategoryPicker()
    }

    BackHandler(enabled = state.categoryPickerTarget == null && state.showGroupEditorModal) {
        viewModel.closeGroupEditorModal()
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid != null
    ) {
        viewModel.closeAssignEntryModal()
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid == null &&
            state.showDeletedHistory
    ) {
        viewModel.closeDeletedHistory()
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid == null &&
            !state.showDeletedHistory &&
            state.showLabelArchive
    ) {
        viewModel.closeLabelArchive()
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid == null &&
            !state.showDeletedHistory &&
            !state.showLabelArchive &&
            (state.detailTokenId != null || state.editingNoteTokenId != null)
    ) {
        viewModel.dismissTokenPopovers()
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid == null &&
            !state.showDeletedHistory &&
            !state.showLabelArchive &&
            state.detailTokenId == null &&
            state.editingNoteTokenId == null &&
            state.activeZone == DeskZone.HISTORY_NOTEBOOK &&
            state.historyTab == HistoryTab.CATEGORIES &&
            state.selectedAutoCategoryId != null
    ) {
        viewModel.closeAutoCategoryDetail()
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid == null &&
            !state.showDeletedHistory &&
            !state.showLabelArchive &&
            state.detailTokenId == null &&
            state.editingNoteTokenId == null &&
            state.activeZone == DeskZone.HISTORY_NOTEBOOK &&
            state.historyTab == HistoryTab.GROUPS &&
            state.selectedGroupUuid != null
    ) {
        viewModel.closeHistoryGroupDetail()
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid == null &&
            !state.showDeletedHistory &&
            !state.showLabelArchive &&
            state.detailTokenId == null &&
            state.editingNoteTokenId == null &&
            state.activeZone == DeskZone.CALCULATOR &&
            state.keypadMode == KeypadMode.SCIENTIFIC
    ) {
        viewModel.setKeypadMode(KeypadMode.STANDARD)
    }

    BackHandler(
        enabled = state.categoryPickerTarget == null &&
            !state.showGroupEditorModal &&
            state.assigningEntryUuid == null &&
            !state.showDeletedHistory &&
            !state.showLabelArchive &&
            state.detailTokenId == null &&
            state.editingNoteTokenId == null &&
            state.activeZone != DeskZone.CALCULATOR &&
            !(state.activeZone == DeskZone.HISTORY_NOTEBOOK &&
                state.historyTab == HistoryTab.CATEGORIES &&
                state.selectedAutoCategoryId != null) &&
            !(state.activeZone == DeskZone.HISTORY_NOTEBOOK &&
                state.historyTab == HistoryTab.GROUPS &&
                state.selectedGroupUuid != null)
    ) {
        viewModel.setDeskZone(DeskZone.CALCULATOR)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val ledgerText = viewModel.buildReadableTextBackup()
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(ledgerText.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }.onSuccess {
                    viewModel.notifyMessage(context.getString(R.string.status_export_saved))
                }.onFailure { err ->
                    viewModel.notifyMessage(
                        context.getString(
                            R.string.status_export_failed,
                            err.message ?: context.getString(R.string.status_invalid_format)
                        )
                    )
                }
            }
        }
    }

    val onTriggerExportBackup = remember(exportBackupLauncher, isTurkishLocale) {
        {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            exportBackupLauncher.launch(
                com.example.data.DocumentsSyncManager.exportFileName(stamp, isTurkishLocale)
            )
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentsBackupContract()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            scope.launch {
                val rawText = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }.getOrNull()
                if (!rawText.isNullOrBlank()) {
                    viewModel.importBackupFromText(rawText, sourceUri = uri)
                } else {
                    viewModel.notifyMessage(context.getString(R.string.status_invalid_format))
                }
            }
        }
    }

    val onTriggerImportBackup = remember(importBackupLauncher) {
        {
            importBackupLauncher.launch(arrayOf("text/plain", "application/json", "*/*"))
        }
    }

    val onReturnToCalculatorFromHistory = remember(viewModel) {
        { viewModel.setDeskZone(DeskZone.CALCULATOR) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val panX = remember { Animatable(0f) }
        val panY = remember { Animatable(0f) }

        // Visibility gates wrapped in derivedStateOf so continuous 120Hz panX/panY changes
        // NEVER trigger recomposition of the DeskWorkspaceScreen or its 3 surfaces!
        val showCalculator by remember(widthPx, heightPx) {
            derivedStateOf { panX.value < widthPx * 0.995f && panY.value < heightPx * 0.995f }
        }
        val showMathNotebook by remember {
            derivedStateOf { panX.value > 0.5f }
        }
        val showHistoryNotebook by remember {
            derivedStateOf { panY.value > 0.5f }
        }

        // Persistent LazyListStates preserve the user's manually scrolled History position across
        // Calculator <-> History visits, while auto-pinning to the bottom when already at bottom.
        val historyListState = remember { LazyListState(0, 0) }
        val categoriesListState = remember { LazyListState(0, 0) }
        val categoryDetailListState = remember { LazyListState(0, 0) }
        val groupsListState = remember { LazyListState(0, 0) }
        val groupDetailListState = remember { LazyListState(0, 0) }
        val isHistoryAtBottom by remember {
            derivedStateOf {
                historyListState.firstVisibleItemIndex == 0 &&
                    historyListState.firstVisibleItemScrollOffset == 0
            }
        }
        val isCategoryDetailAtBottom by remember {
            derivedStateOf {
                categoryDetailListState.firstVisibleItemIndex == 0 &&
                    categoryDetailListState.firstVisibleItemScrollOffset == 0
            }
        }
        val isGroupDetailAtBottom by remember {
            derivedStateOf {
                groupDetailListState.firstVisibleItemIndex == 0 &&
                    groupDetailListState.firstVisibleItemScrollOffset == 0
            }
        }
        val currentActiveZone by rememberUpdatedState(state.activeZone)
        val currentKeypadMode by rememberUpdatedState(state.keypadMode)

        // History ALWAYS opens at the very bottom (newest entry, index 0 in reverseLayout = true).
        // The ONLY exception is when the user manually scrolled upward while inside History
        // and has not scrolled back down to the bottom yet.
        var userManuallyScrolledUpHistory by remember { mutableStateOf(false) }
        var userManuallyScrolledUpCategoryDetail by remember { mutableStateOf(false) }
        var userManuallyScrolledUpGroupDetail by remember { mutableStateOf(false) }

        LaunchedEffect(historyListState) {
            snapshotFlow {
                Triple(
                    currentActiveZone == DeskZone.HISTORY_NOTEBOOK,
                    historyListState.isScrollInProgress,
                    isHistoryAtBottom
                )
            }.collect { (inHistory, scrolling, atBottom) ->
                if (atBottom) {
                    userManuallyScrolledUpHistory = false
                } else if (inHistory && scrolling) {
                    userManuallyScrolledUpHistory = true
                }
            }
        }
        LaunchedEffect(categoryDetailListState) {
            snapshotFlow {
                Triple(
                    currentActiveZone == DeskZone.HISTORY_NOTEBOOK,
                    categoryDetailListState.isScrollInProgress,
                    isCategoryDetailAtBottom
                )
            }.collect { (inHistory, scrolling, atBottom) ->
                if (atBottom) {
                    userManuallyScrolledUpCategoryDetail = false
                } else if (inHistory && scrolling) {
                    userManuallyScrolledUpCategoryDetail = true
                }
            }
        }
        LaunchedEffect(groupDetailListState) {
            snapshotFlow {
                Triple(
                    currentActiveZone == DeskZone.HISTORY_NOTEBOOK,
                    groupDetailListState.isScrollInProgress,
                    isGroupDetailAtBottom
                )
            }.collect { (inHistory, scrolling, atBottom) ->
                if (atBottom) {
                    userManuallyScrolledUpGroupDetail = false
                } else if (inHistory && scrolling) {
                    userManuallyScrolledUpGroupDetail = true
                }
            }
        }
        LaunchedEffect(state.selectedAutoCategoryId) {
            userManuallyScrolledUpCategoryDetail = false
        }
        LaunchedEffect(state.selectedGroupUuid) {
            userManuallyScrolledUpGroupDetail = false
        }

        // Immediately snap to the newest bottom item whenever History becomes visible or a new
        // calculation shifts LazyColumn's key anchor away from index 0 (unless manually scrolled up).
        LaunchedEffect(showHistoryNotebook, state.activeZone, isHistoryAtBottom, userManuallyScrolledUpHistory) {
            if (showHistoryNotebook &&
                !userManuallyScrolledUpHistory &&
                !isHistoryAtBottom &&
                !historyListState.isScrollInProgress
            ) {
                historyListState.scrollToItem(0, 0)
            }
        }
        LaunchedEffect(showHistoryNotebook, state.activeZone, isCategoryDetailAtBottom, userManuallyScrolledUpCategoryDetail) {
            if (showHistoryNotebook &&
                !userManuallyScrolledUpCategoryDetail &&
                !isCategoryDetailAtBottom &&
                !categoryDetailListState.isScrollInProgress
            ) {
                categoryDetailListState.scrollToItem(0, 0)
            }
        }
        LaunchedEffect(showHistoryNotebook, state.activeZone, isGroupDetailAtBottom, userManuallyScrolledUpGroupDetail) {
            if (showHistoryNotebook &&
                !userManuallyScrolledUpGroupDetail &&
                !isGroupDetailAtBottom &&
                !groupDetailListState.isScrollInProgress
            ) {
                groupDetailListState.scrollToItem(0, 0)
            }
        }

        val currentHistoryListState by rememberUpdatedState(historyListState)
        val currentCategoriesListState by rememberUpdatedState(categoriesListState)
        val currentCategoryDetailListState by rememberUpdatedState(categoryDetailListState)
        val currentGroupsListState by rememberUpdatedState(groupsListState)
        val currentGroupDetailListState by rememberUpdatedState(groupDetailListState)
        val glideState = remember {
            object {
                var job: Job? = null
                var targetZone: DeskZone? = null
                fun cancel() {
                    job?.cancel()
                    job = null
                    targetZone = null
                }
            }
        }

        val startDeskGlide: (DeskZone, Boolean) -> Unit = remember(scope, panX, panY, widthPx, heightPx) {
            { targetZone: DeskZone, isRebound: Boolean ->
                val targetX = if (targetZone == DeskZone.MATH_NOTEBOOK) widthPx else 0f
                val targetY = if (targetZone == DeskZone.HISTORY_NOTEBOOK) heightPx else 0f
                glideState.job?.cancel()
                glideState.targetZone = targetZone
                glideState.job = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    val distX = abs(targetX - panX.value)
                    val distY = abs(targetY - panY.value)
                    val minDur = if (isRebound) MIN_DESK_REBOUND_MS else MIN_DESK_GLIDE_MS
                    val maxDur = if (isRebound) MAX_DESK_REBOUND_MS else FULL_DESK_GLIDE_MS.toInt()
                    val jobX = launch(start = CoroutineStart.UNDISPATCHED) {
                        if (distX <= 0.5f) {
                            panX.snapTo(targetX)
                        } else {
                            val durX = ((distX / widthPx).coerceIn(0f, 1f) * FULL_DESK_GLIDE_MS)
                                .roundToInt()
                                .coerceIn(minDur, maxDur)
                            panX.animateTo(
                                targetValue = targetX,
                                animationSpec = tween(durationMillis = durX, easing = DeskSingleGlideEasing)
                            )
                        }
                    }
                    val jobY = launch(start = CoroutineStart.UNDISPATCHED) {
                        if (distY <= 0.5f) {
                            panY.snapTo(targetY)
                        } else {
                            val durY = ((distY / heightPx).coerceIn(0f, 1f) * FULL_DESK_GLIDE_MS)
                                .roundToInt()
                                .coerceIn(minDur, maxDur)
                            panY.animateTo(
                                targetValue = targetY,
                                animationSpec = tween(durationMillis = durY, easing = DeskSingleGlideEasing)
                            )
                        }
                    }
                    jobX.join()
                    jobY.join()
                    if (glideState.targetZone == targetZone) {
                        glideState.targetZone = null
                    }
                }
            }
        }

        LaunchedEffect(state.activeZone) {
            if (state.activeZone != DeskZone.MATH_NOTEBOOK) {
                // Defer focus/IME teardown by one frame so frame 0 of the return glide starts with zero lag
                withFrameNanos { }
                focusManager.clearFocus(force = true)
            }
            if (state.activeZone == DeskZone.HISTORY_NOTEBOOK) {
                viewModel.checkLatestDocumentsBackup(notifyIfImported = true)
                if (!userManuallyScrolledUpHistory && (
                        currentHistoryListState.firstVisibleItemIndex != 0 ||
                            currentHistoryListState.firstVisibleItemScrollOffset != 0
                        )
                ) {
                    currentHistoryListState.scrollToItem(0, 0)
                }
                if (!userManuallyScrolledUpCategoryDetail && (
                        currentCategoryDetailListState.firstVisibleItemIndex != 0 ||
                            currentCategoryDetailListState.firstVisibleItemScrollOffset != 0
                        )
                ) {
                    currentCategoryDetailListState.scrollToItem(0, 0)
                }
                if (!userManuallyScrolledUpGroupDetail && (
                        currentGroupDetailListState.firstVisibleItemIndex != 0 ||
                            currentGroupDetailListState.firstVisibleItemScrollOffset != 0
                        )
                ) {
                    currentGroupDetailListState.scrollToItem(0, 0)
                }
            }
        }

        LaunchedEffect(state.activeZone, widthPx, heightPx) {
            val targetZone = state.activeZone
            val targetX = if (targetZone == DeskZone.MATH_NOTEBOOK) widthPx else 0f
            val targetY = if (targetZone == DeskZone.HISTORY_NOTEBOOK) heightPx else 0f
            // If the gesture release already launched the exact UNDISPATCHED glide to this zone, let it finish smoothly
            if (glideState.targetZone == targetZone && glideState.job?.isActive == true) {
                return@LaunchedEffect
            }
            if (abs(targetX - panX.value) <= 0.5f && abs(targetY - panY.value) <= 0.5f) {
                panX.snapTo(targetX)
                panY.snapTo(targetY)
                return@LaunchedEffect
            }
            startDeskGlide(targetZone, false)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    displayBoundsHolder.deskRootOffset = coords.positionInRoot()
                }
                .pointerInput(widthPx, heightPx) {
                    // Unified responsive sensitivity across ALL desk transitions & coin-flip scientific toggle:
                    val unifiedSlopPx = with(density) { 5.dp.toPx() }
                        .coerceAtMost(viewConfiguration.touchSlop)
                        .coerceAtLeast(8f)
                    val unifiedFlingVelPx = with(density) { 480.dp.toPx() }
                    val sciFlipCommitPx = widthPx * 0.135f
                    val sciFlipFlickDistPx = widthPx * 0.068f

                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        // While any modal, note editor, label archive, deleted history, group modal, or category picker is open, block desk swipes.
                        if (currentDetailTokenId != null ||
                            currentEditingNoteTokenId != null ||
                            currentShowLabelArchive ||
                            currentShowDeletedHistory ||
                            currentShowGroupEditor ||
                            currentAssigningEntryUuid != null ||
                            currentCategoryPickerTarget != null
                        ) {
                            return@awaitEachGesture
                        }
                        val activeZoneAtDown = currentActiveZone
                        val keypadModeAtDown = currentKeypadMode
                        val downInRoot = down.position + displayBoundsHolder.deskRootOffset
                        val startedAboveOrInsideLcd = activeZoneAtDown == DeskZone.CALCULATOR &&
                            (displayBoundsHolder.rect.isEmpty || downInRoot.y < displayBoundsHolder.rect.bottom)
                        val startedInBackspaceExt = activeZoneAtDown == DeskZone.CALCULATOR &&
                            displayBoundsHolder.backspaceExtensionRect.contains(downInRoot)
                        // On Calculator, horizontal & vertical desk swipes ONLY start below the bottom edge
                        // of the LCD screen — never from the CASIO top brow, the LCD, or the Backspace extension.
                        if (startedAboveOrInsideLcd || startedInBackspaceExt) {
                            return@awaitEachGesture
                        }
                        // Snapshot whether the active History list is ALREADY scrolled completely to its
                        // bottom edge at touch-down so returning to Calculator via swipe requires reaching bottom first.
                        fun isActiveHistoryAtBottom(): Boolean = when {
                            currentHistoryTab == HistoryTab.CATEGORIES && currentSelectedAutoCategoryId == null -> {
                                !currentCategoriesListState.canScrollForward
                            }
                            currentHistoryTab == HistoryTab.CATEGORIES && currentSelectedAutoCategoryId != null -> {
                                !currentCategoryDetailListState.canScrollBackward &&
                                    currentCategoryDetailListState.firstVisibleItemIndex == 0 &&
                                    currentCategoryDetailListState.firstVisibleItemScrollOffset == 0
                            }
                            currentHistoryTab == HistoryTab.GROUPS && currentSelectedGroupUuid == null -> {
                                !currentGroupsListState.canScrollForward
                            }
                            currentHistoryTab == HistoryTab.GROUPS && currentSelectedGroupUuid != null -> {
                                !currentGroupDetailListState.canScrollBackward &&
                                    currentGroupDetailListState.firstVisibleItemIndex == 0 &&
                                    currentGroupDetailListState.firstVisibleItemScrollOffset == 0
                            }
                            else -> {
                                !currentHistoryListState.canScrollBackward &&
                                    currentHistoryListState.firstVisibleItemIndex == 0 &&
                                    currentHistoryListState.firstVisibleItemScrollOffset == 0
                            }
                        }
                        val historyAtBottomOnDown = activeZoneAtDown == DeskZone.HISTORY_NOTEBOOK &&
                            isActiveHistoryAtBottom()
                        val slopPx = unifiedSlopPx
                        val pointerId = down.id
                        var totalDx = 0f
                        var totalDy = 0f
                        var axis = DragAxis.NONE
                        var cancelledGesture = false
                        var didTriggerSciFlip = false
                        var lastEventTimeMs = down.uptimeMillis
                        var smoothedVelX = 0f
                        var smoothedVelY = 0f

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                break
                            }

                            val delta = change.positionChange()
                            if (delta.x == 0f && delta.y == 0f) continue

                            val dtMs = (change.uptimeMillis - lastEventTimeMs).coerceAtLeast(1L)
                            lastEventTimeMs = change.uptimeMillis
                            val instVx = (delta.x / dtMs.toFloat()) * 1000f
                            val instVy = (delta.y / dtMs.toFloat()) * 1000f
                            smoothedVelX = smoothedVelX * 0.40f + instVx * 0.60f
                            smoothedVelY = smoothedVelY * 0.40f + instVy * 0.60f

                            totalDx += delta.x
                            totalDy += delta.y

                            var justLockedAxis = false
                            if (axis == DragAxis.NONE) {
                                val absX = abs(totalDx)
                                val absY = abs(totalDy)
                                if (absX > slopPx || absY > slopPx) {
                                    when (activeZoneAtDown) {
                                        DeskZone.CALCULATOR -> {
                                            if (absX > absY * 0.95f) {
                                                if (keypadModeAtDown == KeypadMode.STANDARD && totalDx > 0f) {
                                                    axis = DragAxis.HORIZONTAL
                                                    justLockedAxis = true
                                                } else if (keypadModeAtDown == KeypadMode.STANDARD && totalDx < 0f) {
                                                    axis = DragAxis.SCIENTIFIC_FLIP
                                                    justLockedAxis = true
                                                } else if (keypadModeAtDown == KeypadMode.SCIENTIFIC && totalDx > 0f) {
                                                    axis = DragAxis.SCIENTIFIC_FLIP
                                                    justLockedAxis = true
                                                } else {
                                                    cancelledGesture = true
                                                    break
                                                }
                                            } else if (absY > absX * 0.95f && totalDy > 0f) {
                                                axis = DragAxis.VERTICAL
                                                justLockedAxis = true
                                            } else {
                                                cancelledGesture = true
                                                break
                                            }
                                        }
                                        DeskZone.MATH_NOTEBOOK -> {
                                            if (absX > absY * 0.95f && totalDx < 0f) {
                                                axis = DragAxis.HORIZONTAL
                                                justLockedAxis = true
                                            } else if (absY > absX * 1.10f) {
                                                cancelledGesture = true
                                                break
                                            }
                                        }
                                        DeskZone.HISTORY_NOTEBOOK -> {
                                            if (absY > absX * 0.95f && totalDy < 0f) {
                                                if (historyAtBottomOnDown && isActiveHistoryAtBottom()) {
                                                    axis = DragAxis.VERTICAL
                                                    justLockedAxis = true
                                                } else {
                                                    cancelledGesture = true
                                                    break
                                                }
                                            } else if (absY > absX * 1.10f && totalDy > 0f) {
                                                cancelledGesture = true
                                                break
                                            }
                                        }
                                    }
                                    if (justLockedAxis && axis != DragAxis.SCIENTIFIC_FLIP) {
                                        glideState.cancel()
                                    }
                                }
                            }

                            if (axis == DragAxis.SCIENTIFIC_FLIP) {
                                change.consume()
                                if (!didTriggerSciFlip) {
                                    val targetReached = (keypadModeAtDown == KeypadMode.STANDARD && totalDx <= -sciFlipCommitPx) ||
                                        (keypadModeAtDown == KeypadMode.SCIENTIFIC && totalDx >= sciFlipCommitPx)
                                    if (targetReached) {
                                        didTriggerSciFlip = true
                                        viewModel.setKeypadMode(
                                            if (keypadModeAtDown == KeypadMode.STANDARD) {
                                                KeypadMode.SCIENTIFIC
                                            } else {
                                                KeypadMode.STANDARD
                                            }
                                        )
                                    }
                                }
                            } else if (axis == DragAxis.HORIZONTAL) {
                                change.consume()
                                val stepX = if (justLockedAxis) totalDx else delta.x
                                val nextX = (panX.value + stepX).coerceIn(0f, widthPx)
                                scope.launch(start = CoroutineStart.UNDISPATCHED) { panX.snapTo(nextX) }
                            } else if (axis == DragAxis.VERTICAL) {
                                change.consume()
                                val stepY = if (justLockedAxis) totalDy else delta.y
                                val nextY = (panY.value + stepY).coerceIn(0f, heightPx)
                                scope.launch(start = CoroutineStart.UNDISPATCHED) { panY.snapTo(nextY) }
                            }
                        }

                        if (!cancelledGesture && axis == DragAxis.SCIENTIFIC_FLIP) {
                            if (!didTriggerSciFlip) {
                                val flickCommit = (keypadModeAtDown == KeypadMode.STANDARD &&
                                    totalDx <= -sciFlipFlickDistPx && smoothedVelX <= -unifiedFlingVelPx) ||
                                    (keypadModeAtDown == KeypadMode.SCIENTIFIC &&
                                        totalDx >= sciFlipFlickDistPx && smoothedVelX >= unifiedFlingVelPx)
                                if (flickCommit) {
                                    viewModel.setKeypadMode(
                                        if (keypadModeAtDown == KeypadMode.STANDARD) {
                                            KeypadMode.SCIENTIFIC
                                        } else {
                                            KeypadMode.STANDARD
                                        }
                                    )
                                }
                            }
                        } else if (!cancelledGesture && axis != DragAxis.NONE) {
                            // Identical sensitivity across all 4 transitions (easier drag to open History & Math Notebook):
                            val commitFraction = 0.145f
                            val flickDistFraction = 0.068f
                            val commitX = widthPx * commitFraction
                            val flickDistX = widthPx * flickDistFraction
                            val commitY = heightPx * commitFraction
                            val flickDistY = heightPx * flickDistFraction

                            val nextZone = when (activeZoneAtDown) {
                                DeskZone.CALCULATOR -> when {
                                    axis == DragAxis.HORIZONTAL && (
                                        panX.value >= commitX ||
                                            (panX.value >= flickDistX && smoothedVelX >= unifiedFlingVelPx)
                                        ) -> DeskZone.MATH_NOTEBOOK
                                    axis == DragAxis.VERTICAL && (
                                        panY.value >= commitY ||
                                            (panY.value >= flickDistY && smoothedVelY >= unifiedFlingVelPx)
                                        ) -> DeskZone.HISTORY_NOTEBOOK
                                    else -> DeskZone.CALCULATOR
                                }
                                DeskZone.MATH_NOTEBOOK -> {
                                    val draggedBackX = widthPx - panX.value
                                    if (draggedBackX >= commitX ||
                                        (draggedBackX >= flickDistX && smoothedVelX <= -unifiedFlingVelPx)
                                    ) {
                                        DeskZone.CALCULATOR
                                    } else {
                                        DeskZone.MATH_NOTEBOOK
                                    }
                                }
                                DeskZone.HISTORY_NOTEBOOK -> {
                                    val draggedBackY = heightPx - panY.value
                                    if (draggedBackY >= commitY ||
                                        (draggedBackY >= flickDistY && smoothedVelY <= -unifiedFlingVelPx)
                                    ) {
                                        DeskZone.CALCULATOR
                                    } else {
                                        DeskZone.HISTORY_NOTEBOOK
                                    }
                                }
                            }

                            // Start the exact single-speed glide IMMEDIATELY on finger lift (0-frame lag),
                            // then sync ViewModel state without waiting for recomposition to begin motion.
                            val isRebound = nextZone == activeZoneAtDown
                            startDeskGlide(nextZone, isRebound)
                            if (nextZone != currentActiveZone) {
                                viewModel.setDeskZone(nextZone)
                            }
                        }
                    }
                }
        ) {
            // 1. CONTINUOUS PHOTOREALISTIC OAK WOOD DESK LOCKED 1:1 TO DESK PANNING
            val deskBitmap = ImageBitmap.imageResource(id = R.drawable.img_desk_light_oak)
            val deskCd = stringResource(id = R.string.cd_desk_surface)
            val deskBrush = remember(deskBitmap, widthPx, heightPx) {
                val shader = ImageShader(
                    image = deskBitmap,
                    tileModeX = TileMode.Mirror,
                    tileModeY = TileMode.Mirror
                )
                val scale = max(
                    widthPx / deskBitmap.width.toFloat(),
                    heightPx / deskBitmap.height.toFloat()
                )
                val dx = (widthPx - deskBitmap.width * scale) * 0.5f
                val dy = (heightPx - deskBitmap.height * scale) * 0.5f
                val matrix = Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(dx, dy)
                }
                shader.setLocalMatrix(matrix)
                ShaderBrush(shader)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = deskCd }
            ) {
                val tx = panX.value
                val ty = panY.value
                withTransform({ translate(left = tx, top = ty) }) {
                    drawRect(
                        brush = deskBrush,
                        topLeft = Offset(-tx, -ty),
                        size = size
                    )
                }
            }

            // 2. CENTER OF DESK: PHOTOREALISTIC 3D ALABASTER CALCULATOR (Pure GPU translation!)
            if (showCalculator) {
                PhotorealisticCalculator(
                    state = state,
                    onToggleLayout = viewModel::toggleLayoutMode,
                    onUndoClear = viewModel::onUndoClear,
                    onToggleFinger = viewModel::toggleFingerAnimation,
                    onOpenLabelArchive = viewModel::openLabelArchive,
                    onBackspace = viewModel::onBackspace,
                    onRemoveLastToken = viewModel::onRemoveLastToken,
                    onDigit = viewModel::onDigit,
                    onDecimal = viewModel::onDecimalPoint,
                    onOperator = viewModel::onOperator,
                    onParenthesis = viewModel::onParenthesis,
                    onToggleSign = viewModel::onToggleSign,
                    onClear = viewModel::onClearAll,
                    onEquals = viewModel::onEquals,
                    onToggleSecond = viewModel::toggleSecondMode,
                    onToggleAngleMode = viewModel::toggleAngleMode,
                    onToggleHyp = viewModel::toggleHypMode,
                    onScientificFunction = viewModel::onScientificFunction,
                    onConstant = viewModel::onConstant,
                    onAns = viewModel::onAns,
                    onRand = viewModel::onRand,
                    onMoveCursor = viewModel::onMoveCursor,
                    onTokenSingleTap = viewModel::onTokenSingleTap,
                    onTokenLongPress = viewModel::onTokenLongPress,
                    onDismissPopovers = viewModel::dismissTokenPopovers,
                    onLiveTokenAnnotation = viewModel::updateTokenAnnotationLive,
                    onSaveTokenAnnotation = viewModel::updateTokenAnnotation,
                    onOpenCategoryPicker = viewModel::openCategoryPicker,
                    onDisplayBoundsChanged = onDisplayBoundsChanged,
                    onBackspaceExtensionBoundsChanged = onBackspaceExtensionBoundsChanged,
                    modifier = Modifier.graphicsLayer {
                        translationX = panX.value
                        translationY = panY.value
                    }
                )
            }

            // 3. LEFT SIDE OF DESK: PHOTOREALISTIC SQUARE-GRID MATH NOTEBOOK (Pure GPU translation!)
            if (showMathNotebook) {
                MathNotebookSurface(
                    state = state,
                    onReturnToCalculator = {
                        focusManager.clearFocus(force = true)
                        viewModel.setDeskZone(DeskZone.CALCULATOR)
                    },
                    onSelectProportionMode = viewModel::setProportionMode,
                    onUpdateProportion = viewModel::updateProportionInputs,
                    onSendValueToCalc = { canonical, label, detail ->
                        focusManager.clearFocus(force = true)
                        viewModel.insertCanonicalIntoCalculator(
                            rawCanonical = canonical,
                            label = label,
                            detail = detail,
                            bannerMessage = context.getString(R.string.status_transferred_to_calc)
                        )
                    },
                    onUpdateDownload = viewModel::updateDownloadInputs,
                    onSelectUnitPriceCategory = viewModel::setUnitPriceCategory,
                    onUpdateUnitPrice = viewModel::updateUnitPriceInputs,
                    modifier = Modifier.graphicsLayer {
                        translationX = panX.value - widthPx
                    }
                )
            }

            // 4. UPPER SIDE OF DESK: PHOTOREALISTIC LINED LEDGER HISTORY NOTEBOOK (Pure GPU translation!)
            if (showHistoryNotebook) {
                HistoryNotebookHost(
                    viewModel = viewModel,
                    searchQuery = state.historySearchQuery,
                    dateFilter = state.historyDateFilter,
                    activeTab = state.historyTab,
                    selectedAutoCategoryId = state.selectedAutoCategoryId,
                    selectedGroupUuid = state.selectedGroupUuid,
                    documentSyncLocation = state.documentSyncLocation,
                    onExportBackup = onTriggerExportBackup,
                    onImportBackup = onTriggerImportBackup,
                    onReturnToCalculator = onReturnToCalculatorFromHistory,
                    isHistoryActive = state.activeZone == DeskZone.HISTORY_NOTEBOOK,
                    listState = historyListState,
                    categoriesListState = categoriesListState,
                    categoryDetailListState = categoryDetailListState,
                    groupsListState = groupsListState,
                    groupDetailListState = groupDetailListState,
                    modifier = Modifier.graphicsLayer {
                        translationY = panY.value - heightPx
                    }
                )
            }

            // 5. FULL-SCREEN MODAL NOTE DETAIL OVERLAY
            AnimatedVisibility(
                visible = detailToken != null,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(110)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x2E14161A))
                        .then(
                            if (detailToken != null) {
                                Modifier.pointerInput(Unit) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        down.consume()
                                        val up = waitForUpOrCancellation()
                                        up?.consume()
                                        viewModel.dismissTokenPopovers()
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 72.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    (detailToken ?: lastDetailToken)?.let { token ->
                        TokenDetailPopover(
                            token = token,
                            onTapCategory = { noteLabel, currentCatId, tokId ->
                                viewModel.dismissTokenPopovers()
                                viewModel.openCategoryPicker(noteLabel, currentCatId, tokId)
                            },
                            modifier = Modifier.widthIn(max = 460.dp)
                        )
                    }
                }
            }

            // 6. DEDICATED PERMANENT LABEL ARCHIVE MODAL ("İsim Arşivi")
            AnimatedVisibility(
                visible = state.showLabelArchive,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.fillMaxSize()
            ) {
                LabelArchiveHost(viewModel = viewModel)
            }

            // 6b. DEDICATED DELETED NOTES RECOVERY MODAL ("Silinen Notlar")
            AnimatedVisibility(
                visible = state.showDeletedHistory,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.fillMaxSize()
            ) {
                DeletedHistoryHost(
                    viewModel = viewModel,
                    searchQuery = state.deletedSearchQuery,
                    dateFilter = state.deletedDateFilter
                )
            }

            // 6c. DEDICATED GROUP CREATE / EDIT MODAL ("Yeni Grup" / "Grubu Düzenle")
            AnimatedVisibility(
                visible = state.showGroupEditorModal,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.fillMaxSize()
            ) {
                HistoryGroupEditorHost(
                    viewModel = viewModel,
                    editingGroupUuid = state.editingGroupUuid,
                    preselectedHistoryUuid = state.preselectedGroupEntryUuid
                )
            }

            // 6d. QUICK ASSIGN NOTE TO GROUPS MODAL
            AnimatedVisibility(
                visible = state.assigningEntryUuid != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.fillMaxSize()
            ) {
                state.assigningEntryUuid?.let { entryUuid ->
                    AssignNoteToGroupHost(
                        viewModel = viewModel,
                        historyUuid = entryUuid
                    )
                }
            }

            // 6e. 19-CATEGORY PICKER & PERSONAL LEARNING MODAL (Always topmost modal!)
            AnimatedVisibility(
                visible = state.categoryPickerTarget != null,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(110)),
                modifier = Modifier.fillMaxSize()
            ) {
                state.categoryPickerTarget?.let { target ->
                    CategoryPickerHost(
                        viewModel = viewModel,
                        noteLabel = target.noteLabel,
                        currentCategoryId = target.currentCategoryId
                    )
                }
            }

            // 7. FLOATING FEEDBACK BANNER
            AnimatedVisibility(
                visible = state.statusBanner != null,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CeramicBodyTop,
                    shadowElevation = 8.dp,
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = FountainPenBlue.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(50)
                    )
                ) {
                    Text(
                        text = state.statusBanner.orEmpty(),
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GraphiteInk,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryNotebookHost(
    viewModel: CalculatorViewModel,
    searchQuery: String,
    dateFilter: HistoryDateFilter,
    activeTab: HistoryTab,
    selectedAutoCategoryId: String?,
    selectedGroupUuid: String?,
    documentSyncLocation: String,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onReturnToCalculator: () -> Unit,
    isHistoryActive: Boolean,
    listState: LazyListState,
    categoriesListState: LazyListState,
    categoryDetailListState: LazyListState,
    groupsListState: LazyListState,
    groupDetailListState: LazyListState,
    modifier: Modifier = Modifier
) {
    val historyCardModels by viewModel.historyCardModels.collectAsStateWithLifecycle()
    val hasMoreHistoryEntries by viewModel.hasMoreHistoryEntries.collectAsStateWithLifecycle()
    val deletedCount by viewModel.deletedHistoryCount.collectAsStateWithLifecycle()
    val groupsCount by viewModel.activeGroupsCount.collectAsStateWithLifecycle()
    val autoCategoriesBox: com.example.ui.viewmodel.ImmutableListBox<com.example.ui.viewmodel.AutoCategorySummary> =
        if (activeTab == HistoryTab.CATEGORIES) {
            viewModel.autoCategorySummariesBox.collectAsStateWithLifecycle().value
        } else {
            com.example.ui.viewmodel.ImmutableListBox()
        }
    val selectedAutoCategoryCardModels: com.example.ui.viewmodel.ImmutableListBox<com.example.ui.viewmodel.HistoryCardUiModel> =
        if (activeTab == HistoryTab.CATEGORIES && selectedAutoCategoryId != null) {
            viewModel.selectedAutoCategoryCardModels.collectAsStateWithLifecycle().value
        } else {
            com.example.ui.viewmodel.ImmutableListBox()
        }
    val hasMoreCategoryEntries: Boolean =
        if (activeTab == HistoryTab.CATEGORIES && selectedAutoCategoryId != null) {
            viewModel.hasMoreCategoryEntries.collectAsStateWithLifecycle().value
        } else {
            false
        }
    val groupsBox: com.example.ui.viewmodel.ImmutableListBox<com.example.ui.viewmodel.HistoryGroupSummary> =
        if (activeTab == HistoryTab.GROUPS) {
            viewModel.historyGroupSummariesBox.collectAsStateWithLifecycle().value
        } else {
            com.example.ui.viewmodel.ImmutableListBox()
        }
    val selectedGroupCardModels: com.example.ui.viewmodel.ImmutableListBox<com.example.ui.viewmodel.HistoryCardUiModel> =
        if (activeTab == HistoryTab.GROUPS && selectedGroupUuid != null) {
            viewModel.selectedGroupCardModels.collectAsStateWithLifecycle().value
        } else {
            com.example.ui.viewmodel.ImmutableListBox()
        }
    val hasMoreGroupEntries: Boolean =
        if (activeTab == HistoryTab.GROUPS && selectedGroupUuid != null) {
            viewModel.hasMoreGroupEntries.collectAsStateWithLifecycle().value
        } else {
            false
        }
    val availableYears by viewModel.availableHistoryYears.collectAsStateWithLifecycle()
    val selectedAutoCategory = remember(autoCategoriesBox, selectedAutoCategoryId) {
        if (selectedAutoCategoryId == null) {
            null
        } else {
            autoCategoriesBox.items.firstOrNull { it.category.id == selectedAutoCategoryId }
        }
    }
    val selectedGroup = remember(groupsBox, selectedGroupUuid) {
        if (selectedGroupUuid == null) null else groupsBox.items.firstOrNull { it.group.uuid == selectedGroupUuid }
    }
    val onOpenCreateGroup = remember(viewModel) { { viewModel.openCreateGroupModal() } }
    val onAssignEntry = remember(viewModel) {
        { entry: com.example.data.HistoryEntity -> viewModel.openAssignEntryToGroupsModal(entry.uuid) }
    }
    val onRemoveEntryFromGroup = remember(viewModel) {
        { gUuid: String, entry: com.example.data.HistoryEntity -> viewModel.removeEntryFromGroup(gUuid, entry.uuid) }
    }

    HistoryNotebookSurface(
        entriesBox = historyCardModels,
        autoCategoriesBox = autoCategoriesBox,
        selectedAutoCategory = selectedAutoCategory,
        selectedAutoCategoryEntriesBox = selectedAutoCategoryCardModels,
        groupsBox = groupsBox,
        groupsCount = groupsCount,
        selectedGroup = selectedGroup,
        selectedGroupEntriesBox = selectedGroupCardModels,
        activeTab = activeTab,
        deletedCount = deletedCount,
        documentSyncLocation = documentSyncLocation,
        searchQuery = searchQuery,
        dateFilter = dateFilter,
        availableYears = availableYears,
        onSearchChange = viewModel::updateHistorySearch,
        onUpdateDateFilter = viewModel::updateHistoryDateFilter,
        onClearDateFilter = viewModel::clearHistoryDateFilter,
        onSelectTab = viewModel::selectHistoryTab,
        onOpenAutoCategory = viewModel::openAutoCategory,
        onCloseAutoCategoryDetail = viewModel::closeAutoCategoryDetail,
        onOpenCreateGroup = onOpenCreateGroup,
        onOpenGroup = viewModel::openHistoryGroup,
        onCloseGroupDetail = viewModel::closeHistoryGroupDetail,
        onEditGroup = viewModel::openEditGroupModal,
        onDeleteGroup = viewModel::softDeleteHistoryGroup,
        onAssignEntryToGroups = onAssignEntry,
        onRemoveEntryFromGroup = onRemoveEntryFromGroup,
        onSelectEntry = viewModel::loadFullHistoryCalculation,
        onDeleteEntry = viewModel::softDeleteHistoryEntry,
        onOpenDeletedHistory = viewModel::openDeletedHistory,
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup,
        onReturnToCalculator = onReturnToCalculator,
        isHistoryActive = isHistoryActive,
        hasMoreEntries = hasMoreHistoryEntries,
        onLoadMoreEntries = viewModel::loadMoreHistory,
        hasMoreCategoryEntries = hasMoreCategoryEntries,
        onLoadMoreCategoryEntries = viewModel::loadMoreCategoryDetail,
        hasMoreGroupEntries = hasMoreGroupEntries,
        onLoadMoreGroupEntries = viewModel::loadMoreGroupDetail,
        listState = listState,
        categoriesListState = categoriesListState,
        categoryDetailListState = categoryDetailListState,
        groupsListState = groupsListState,
        groupDetailListState = groupDetailListState,
        modifier = modifier
    )
}

@Composable
private fun HistoryGroupEditorHost(
    viewModel: CalculatorViewModel,
    editingGroupUuid: String?,
    preselectedHistoryUuid: String?
) {
    val allActiveEntries by viewModel.allActiveHistoryEntries.collectAsStateWithLifecycle()
    val groups by viewModel.historyGroupSummaries.collectAsStateWithLifecycle()
    val editingGroup = remember(groups, editingGroupUuid) {
        if (editingGroupUuid == null) null else groups.firstOrNull { it.group.uuid == editingGroupUuid }
    }
    HistoryGroupEditorModal(
        editingGroup = editingGroup,
        allActiveEntries = allActiveEntries,
        onSave = viewModel::saveHistoryGroup,
        onDismiss = viewModel::closeGroupEditorModal,
        preselectedHistoryUuid = preselectedHistoryUuid
    )
}

@Composable
private fun AssignNoteToGroupHost(
    viewModel: CalculatorViewModel,
    historyUuid: String
) {
    val groups by viewModel.historyGroupSummaries.collectAsStateWithLifecycle()
    val entryGroupUuidsMap by viewModel.entryGroupUuidsMap.collectAsStateWithLifecycle()
    val assignedUuids = entryGroupUuidsMap[historyUuid].orEmpty()
    AssignNoteToGroupModal(
        historyUuid = historyUuid,
        groups = groups,
        assignedGroupUuids = assignedUuids,
        onToggleMembership = viewModel::toggleEntryGroupMembership,
        onCreateNewGroup = { viewModel.openCreateGroupModal(preselectedEntryUuid = historyUuid) },
        onDismiss = viewModel::closeAssignEntryModal
    )
}

@Composable
private fun LabelArchiveHost(viewModel: CalculatorViewModel) {
    val labelArchiveItems by viewModel.labelArchiveItems.collectAsStateWithLifecycle()
    val learnedOverrideCount by viewModel.learnedOverrideCount.collectAsStateWithLifecycle()
    val onChangeCategory = remember(viewModel) {
        { label: String, currentCategoryId: String ->
            viewModel.openCategoryPicker(label, currentCategoryId, tokenId = null)
        }
    }
    LabelArchiveModal(
        items = labelArchiveItems,
        learnedOverrideCount = learnedOverrideCount,
        onSelectLabel = viewModel::openHistoryFilteredByLabel,
        onChangeCategory = onChangeCategory,
        onResetLearnedCategories = viewModel::resetLearnedCategories,
        onDismiss = viewModel::closeLabelArchive
    )
}

@Composable
private fun CategoryPickerHost(
    viewModel: CalculatorViewModel,
    noteLabel: String,
    currentCategoryId: String
) {
    val categories by viewModel.availableCategories.collectAsStateWithLifecycle()
    CategoryPickerModal(
        noteLabel = noteLabel,
        currentCategoryId = currentCategoryId,
        categories = categories,
        onSelectCategory = viewModel::selectLearnedCategory,
        onDismiss = viewModel::closeCategoryPicker
    )
}

@Composable
private fun DeletedHistoryHost(
    viewModel: CalculatorViewModel,
    searchQuery: String,
    dateFilter: HistoryDateFilter
) {
    val deletedCardModels by viewModel.deletedHistoryCardModels.collectAsStateWithLifecycle()
    val matchingDeletedCount by viewModel.filteredDeletedHistoryCount.collectAsStateWithLifecycle()
    val hasMoreDeletedEntries by viewModel.hasMoreDeletedEntries.collectAsStateWithLifecycle()
    val availableDeletedYears by viewModel.availableDeletedYears.collectAsStateWithLifecycle()
    DeletedHistoryModal(
        entriesBox = deletedCardModels,
        totalDeletedCount = matchingDeletedCount,
        searchQuery = searchQuery,
        dateFilter = dateFilter,
        availableYears = availableDeletedYears,
        onSearchChange = viewModel::updateDeletedSearch,
        onUpdateDateFilter = viewModel::updateDeletedDateFilter,
        onClearDateFilter = viewModel::clearDeletedDateFilter,
        hasMoreEntries = hasMoreDeletedEntries,
        onLoadMoreEntries = viewModel::loadMoreDeleted,
        onRestoreEntry = viewModel::restoreHistoryEntry,
        onDismiss = viewModel::closeDeletedHistory
    )
}
