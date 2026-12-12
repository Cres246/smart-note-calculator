package com.example.ui.screens

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.HistoryCategory
import com.example.data.HistoryEntity
import com.example.domain.math.NumberFormatter
import com.example.ui.components.PhotorealisticNotebookShell
import com.example.ui.components.appTapOrLongPress
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LabelInkDark
import com.example.ui.theme.NotebookRedRule
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TerracottaAccent
import com.example.ui.viewmodel.AutoCategorySummary
import com.example.ui.viewmodel.FormattedHistoryToken
import com.example.ui.viewmodel.HistoryCardUiModel
import com.example.ui.viewmodel.HistoryDateFilter
import com.example.ui.viewmodel.HistoryGroupSummary
import com.example.ui.viewmodel.HistoryTab
import com.example.ui.viewmodel.ImmutableListBox
import com.example.util.AppLocale
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt

// Two-layer feathered bright-white ruled notebook cards: balanced crisp white concentrated
// through the card center with gentle paper translucency, tapering softly toward the edges
// and dissolving deeply near the corners & ruled lines so the blue lines stay prominent.
private val WhiterCardOuterTint = Color(0xAAFFFFFF)
private val WhiterCardCoreTint = Color(0xE2FFFFFF)
private val PaperTabWash = Color(0x38FFFFFF)
private val PaperTabHairline = Color(0x4A6D665B)
private val LedgerRuleBlue = Color(0xFF8AA4B8).copy(alpha = 0.44f)
private val LedgerHaloBlue = Color(0xFF8AA4B8).copy(alpha = 0.08f)
private val LedgerMarginHaloRed = NotebookRedRule.copy(alpha = 0.11f)
private val LedgerMarginRuleRed = NotebookRedRule.copy(alpha = 0.56f)
private val TargetLedgerLine = 24.dp

private val SlipCornerShape = RoundedCornerShape(2.5.dp)
private val SmallTabShape = RoundedCornerShape(3.dp)
private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

private val HeaderTitleStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 21.5.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.35).sp,
    color = FountainPenBlue,
    platformStyle = NoFontPadding
)
private val AutoSaveNoticeStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 9.5.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = (-0.15).sp,
    color = GraphiteMuted.copy(alpha = 0.88f),
    platformStyle = NoFontPadding
)
private val CompactHeaderBtnStyleBlue = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 10.5.sp,
    fontWeight = FontWeight.SemiBold,
    color = FountainPenBlue,
    platformStyle = NoFontPadding
)
private val CompactHeaderBtnStyleForest = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 10.5.sp,
    fontWeight = FontWeight.SemiBold,
    color = ForestInk,
    platformStyle = NoFontPadding
)
private val CompactHeaderBtnStyleMuted = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 10.5.sp,
    fontWeight = FontWeight.SemiBold,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val CompactHeaderBtnStyleTerracotta = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 10.5.sp,
    fontWeight = FontWeight.SemiBold,
    color = TerracottaAccent,
    platformStyle = NoFontPadding
)
private val SearchPlaceholderStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 14.5.sp,
    color = GraphiteMuted.copy(alpha = 0.65f),
    platformStyle = NoFontPadding
)
private val SearchInputStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 13.5.sp,
    color = GraphiteInk,
    platformStyle = NoFontPadding
)
private val ReturnBarTextStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 14.5.sp,
    fontWeight = FontWeight.SemiBold,
    color = FountainPenBlue,
    platformStyle = NoFontPadding
)
private val EmptyPlaceholderStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 19.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = (-0.2).sp,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val CardTitleTextStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 14.5.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.15).sp,
    color = LabelInkDark,
    platformStyle = NoFontPadding
)
private val CardDateTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val TokenLabelTextStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 13.5.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.1).sp,
    color = LabelInkDark,
    platformStyle = NoFontPadding
)
private val TokenNumberTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 13.5.sp,
    fontWeight = FontWeight.Medium,
    color = GraphiteInk,
    platformStyle = NoFontPadding
)
private val TokenOperatorTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 14.sp,
    fontWeight = FontWeight.Bold,
    color = TerracottaAccent,
    platformStyle = NoFontPadding
)
private val TokenParenTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 14.sp,
    color = FountainPenBlue,
    platformStyle = NoFontPadding
)
private val TokenDetailNoteTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 11.5.sp,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val CardEqTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 16.5.sp,
    fontWeight = FontWeight.Bold,
    color = TerracottaAccent,
    platformStyle = NoFontPadding
)
private val CardResultTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 16.5.sp,
    fontWeight = FontWeight.Bold,
    color = GraphiteInk,
    platformStyle = NoFontPadding
)
private val SpanNumberStyle = SpanStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 13.5.sp,
    fontWeight = FontWeight.Medium,
    color = GraphiteInk
)
private val SpanOperatorStyle = SpanStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 14.sp,
    fontWeight = FontWeight.Bold,
    color = TerracottaAccent
)
private val SpanParenStyle = SpanStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 14.sp,
    color = FountainPenBlue
)

private val GroupTitleTextStyle = TextStyle(
    fontFamily = EditorialFontFamily,
    fontSize = 15.5.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.2).sp,
    color = LabelInkDark,
    platformStyle = NoFontPadding
)
private val GroupCountBadgeTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 9.5.sp,
    fontWeight = FontWeight.SemiBold,
    color = ForestInk,
    platformStyle = NoFontPadding
)
private val GroupPreviewTextStyle = TextStyle(
    fontFamily = PlusJakartaFontFamily,
    fontSize = 11.5.sp,
    color = GraphiteMuted,
    platformStyle = NoFontPadding
)
private val GroupSumPrefixStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 15.sp,
    fontWeight = FontWeight.Bold,
    color = ForestInk,
    platformStyle = NoFontPadding
)
private val GroupSumValueStyle = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 15.5.sp,
    fontWeight = FontWeight.Bold,
    color = GraphiteInk,
    platformStyle = NoFontPadding
)

/**
 * Top-anchored line-grid snap: rounds measured height up to an exact integer multiple of [linePx]
 * and places content at y = 0 (never half-line centered) so internal rows remain pixel-locked to
 * the notebook's ruled lines.
 */
private fun Modifier.snapHeightToLineGridTop(linePx: Int): Modifier = this.layout { measurable, constraints ->
    val safeStep = linePx.coerceAtLeast(1)
    val placeable = measurable.measure(constraints)
    val snappedHeight = (((placeable.height + safeStep - 1) / safeStep) * safeStep)
        .coerceAtLeast(safeStep)
        .coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, snappedHeight) {
        placeable.placeRelative(0, 0)
    }
}

/**
 * Photorealistic Lined Ledger Notebook resting ABOVE the calculator on the studio desk.
 *
 * Key Guarantees:
 * - Permanent archive with reversible soft-delete & recovery modal (`Silinenler`).
 * - Brighter whitish archival paper texture preserving the genuine cotton-fiber grain & stitched spine.
 * - Spacious 7-line header (`Hesap Defteri` raised 1 line higher onto Line 2, `Yedek Al` stacked
 *   directly above `Silinenler`, automatic latest `.txt` discovery with no Restore/Share clutter).
 * - Locked 120Hz scrolling: off-main-thread pre-parsed models, isolated scroll-synced rules,
 *   GPU RenderNode per card, and single-Text AnnotatedString fast path for unlabeled entries.
 */
@Composable
fun HistoryNotebookSurface(
    entriesBox: ImmutableListBox<HistoryCardUiModel>,
    autoCategoriesBox: ImmutableListBox<AutoCategorySummary> = ImmutableListBox(),
    selectedAutoCategory: AutoCategorySummary? = null,
    selectedAutoCategoryEntriesBox: ImmutableListBox<HistoryCardUiModel> = ImmutableListBox(),
    groupsBox: ImmutableListBox<HistoryGroupSummary>,
    selectedGroup: HistoryGroupSummary?,
    selectedGroupEntriesBox: ImmutableListBox<HistoryCardUiModel>,
    activeTab: HistoryTab,
    deletedCount: Int,
    documentSyncLocation: String,
    searchQuery: String,
    dateFilter: HistoryDateFilter = HistoryDateFilter(),
    availableYears: List<Int> = emptyList(),
    onSearchChange: (String) -> Unit,
    onUpdateDateFilter: (HistoryDateFilter) -> Unit = {},
    onClearDateFilter: () -> Unit = {},
    onSelectTab: (HistoryTab) -> Unit,
    onOpenAutoCategory: (categoryId: String) -> Unit = {},
    onCloseAutoCategoryDetail: () -> Unit = {},
    onChangeNoteCategory: (noteLabel: String, currentCategoryId: String) -> Unit = { _, _ -> },
    onOpenCreateGroup: () -> Unit,
    onOpenGroup: (groupUuid: String) -> Unit,
    onCloseGroupDetail: () -> Unit,
    onEditGroup: (groupUuid: String) -> Unit,
    onDeleteGroup: (groupUuid: String) -> Unit,
    onAssignEntryToGroups: (entry: HistoryEntity) -> Unit,
    onRemoveEntryFromGroup: (groupUuid: String, entry: HistoryEntity) -> Unit,
    onSelectEntry: (entry: HistoryEntity) -> Unit,
    onDeleteEntry: (entry: HistoryEntity) -> Unit,
    onOpenDeletedHistory: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: (() -> Unit)? = null,
    onReturnToCalculator: () -> Unit,
    isHistoryActive: Boolean = true,
    hasMoreEntries: Boolean = false,
    onLoadMoreEntries: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    categoriesListState: LazyListState = rememberLazyListState(),
    categoryDetailListState: LazyListState = rememberLazyListState(),
    groupsListState: LazyListState = rememberLazyListState(),
    groupDetailListState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val entries = entriesBox.items
    val autoCategories = autoCategoriesBox.items
    val selectedAutoCategoryEntries = selectedAutoCategoryEntriesBox.items
    val groups = groupsBox.items
    val selectedGroupEntries = selectedGroupEntriesBox.items
    val density = LocalDensity.current
    val context = LocalContext.current
    val isTurkish = AppLocale.isTurkish(context)
    val coroutineScope = rememberCoroutineScope()
    val showingCategoryDetail = activeTab == HistoryTab.CATEGORIES && selectedAutoCategory != null
    val showingCategoriesOverview = activeTab == HistoryTab.CATEGORIES && selectedAutoCategory == null
    val showingGroupDetail = activeTab == HistoryTab.GROUPS && selectedGroup != null
    val showingGroupsOverview = activeTab == HistoryTab.GROUPS && selectedGroup == null

    var isSearchFocused by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    var expandedDetailEntryIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var leftHistorySinceExpand by remember { mutableStateOf(false) }
    LaunchedEffect(isHistoryActive) {
        if (!isHistoryActive) {
            if (expandedDetailEntryIds.isNotEmpty()) {
                leftHistorySinceExpand = true
            }
        } else if (leftHistorySinceExpand) {
            expandedDetailEntryIds = emptySet()
            leftHistorySinceExpand = false
        }
    }
    val onExpandCardDetail = remember {
        { entryId: Long ->
            expandedDetailEntryIds = expandedDetailEntryIds + entryId
        }
    }

    // Scroll back to newest bottom item ONLY when the user actively changes search/date filters,
    // never on initial mount — preserving manual scroll position across Calculator <-> History visits!
    var appliedFilterKey by remember { mutableStateOf(Pair(searchQuery, dateFilter)) }
    LaunchedEffect(searchQuery, dateFilter) {
        val currentKey = Pair(searchQuery, dateFilter)
        if (currentKey != appliedFilterKey) {
            appliedFilterKey = currentKey
            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                listState.scrollToItem(0, 0)
            }
            if (categoryDetailListState.firstVisibleItemIndex != 0 || categoryDetailListState.firstVisibleItemScrollOffset != 0) {
                categoryDetailListState.scrollToItem(0, 0)
            }
            if (groupDetailListState.firstVisibleItemIndex != 0 || groupDetailListState.firstVisibleItemScrollOffset != 0) {
                groupDetailListState.scrollToItem(0, 0)
            }
        }
    }

    // Seamlessly expand progressive history window as the user scrolls toward older entries
    // so even 10,000+ accumulated records stay locked at 120Hz with instant opening.
    val shouldLoadMoreEntries by remember(hasMoreEntries, entries.size, listState) {
        derivedStateOf {
            if (!hasMoreEntries || entries.isEmpty()) {
                false
            } else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= (entries.size - 24).coerceAtLeast(0)
            }
        }
    }
    LaunchedEffect(shouldLoadMoreEntries, entries.size) {
        if (shouldLoadMoreEntries) {
            onLoadMoreEntries()
        }
    }

    val showScrollToBottom by remember(
        showingCategoriesOverview,
        showingCategoryDetail,
        showingGroupsOverview,
        showingGroupDetail,
        listState,
        categoryDetailListState,
        groupDetailListState
    ) {
        derivedStateOf {
            when {
                showingCategoriesOverview || showingGroupsOverview -> false
                showingCategoryDetail -> {
                    categoryDetailListState.firstVisibleItemIndex > 0 ||
                        categoryDetailListState.firstVisibleItemScrollOffset > 0
                }
                showingGroupDetail -> {
                    groupDetailListState.firstVisibleItemIndex > 0 ||
                        groupDetailListState.firstVisibleItemScrollOffset > 0
                }
                else -> {
                    listState.firstVisibleItemIndex > 0 ||
                        listState.firstVisibleItemScrollOffset > 0
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        PhotorealisticNotebookShell(
            contentDescription = stringResource(id = R.string.cd_history_notebook)
        ) {
            // Exact integer-pixel ruled line pitch so every slip, button, text, and number snaps with 0px drift!
            val linePxInt = with(density) { TargetLedgerLine.toPx() }.roundToInt().coerceAtLeast(18)
            val linePx = linePxInt.toFloat()
            fun linesDp(count: Int): Dp = with(density) { (linePxInt * count).toDp() }
            val lineDp = linesDp(1)
            val twoLinesDp = linesDp(2)
            val threeLinesDp = linesDp(3)
            val lineSp = with(density) { linePxInt.toSp() }

            // Compact, spacious vertical rhythm in exact whole lines (7 header lines):
            // Lines 0..3: Header block (Left: `Hesap Defteri` on Line 2 + `Otomatik kayıt...` on Line 2..3;
            //             Right: `Yedek Al` shifted 1 line down onto Line 1..2 + `Silinenler` on Line 2..3) (3)
            // Lines 3..5: Tabs (`Tüm Notlar` | `Kategoriler` | `Gruplar`) + minimalist `+` create-group icon (2)
            // Lines 5..7: Search row (with inline `Tarih gir` / date filter) OR open Category/Group Detail bar (2)
            // -> 7 lines above list; bottom return bar = 2 lines below list -> total fixed = 9 lines
            val headerLines = 7
            val footerLines = 2
            val totalWholeLines = (constraints.maxHeight / linePxInt).coerceAtLeast(headerLines + footerLines + 4)
            val listLines = (totalWholeLines - headerLines - footerLines).coerceAtLeast(4)
            val listHeightDp = linesDp(listLines)
            val listTopPx = headerLines * linePx
            val listBottomPx = (headerLines + listLines) * linePx

            // Static ruled lines (clean single rules for header + footer + vertical red margin) cached once per size!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val ruleStroke = 0.78.dp.toPx()
                        val haloStroke = 1.9.dp.toPx()
                        val marginHaloStroke = 2.6.dp.toPx()
                        val marginStroke = 1.15.dp.toPx()
                        val marginX = linePx
                        onDrawBehind {
                            var yTop = linePx
                            while (yTop <= listTopPx + 0.5f) {
                                drawLine(LedgerHaloBlue, Offset(0f, yTop), Offset(size.width, yTop), haloStroke)
                                drawLine(LedgerRuleBlue, Offset(0f, yTop), Offset(size.width, yTop), ruleStroke)
                                yTop += linePx
                            }
                            var yBottom = listBottomPx
                            while (yBottom <= size.height + 0.5f) {
                                drawLine(LedgerHaloBlue, Offset(0f, yBottom), Offset(size.width, yBottom), haloStroke)
                                drawLine(LedgerRuleBlue, Offset(0f, yBottom), Offset(size.width, yBottom), ruleStroke)
                                yBottom += linePx
                            }
                            drawLine(LedgerMarginHaloRed, Offset(marginX, 0f), Offset(marginX, size.height), marginHaloStroke)
                            drawLine(LedgerMarginRuleRed, Offset(marginX, 0f), Offset(marginX, size.height), marginStroke)
                        }
                    }
            )

            // Isolated scroll-synced ruled lines inside the active LazyColumn viewport ONLY!
            HistoryScrollSyncedRules(
                showingCategoriesOverview = showingCategoriesOverview,
                showingCategoryDetail = showingCategoryDetail,
                showingGroupsOverview = showingGroupsOverview,
                showingGroupDetail = showingGroupDetail,
                hasEntries = entries.isNotEmpty(),
                hasCategories = autoCategories.isNotEmpty(),
                hasSelectedCategoryEntries = selectedAutoCategoryEntries.isNotEmpty(),
                hasGroups = groups.isNotEmpty(),
                hasSelectedGroupEntries = selectedGroupEntries.isNotEmpty(),
                listState = listState,
                categoriesListState = categoriesListState,
                categoryDetailListState = categoryDetailListState,
                groupsListState = groupsListState,
                groupDetailListState = groupDetailListState,
                linePxInt = linePxInt,
                linePx = linePx,
                listTopPx = listTopPx,
                listBottomPx = listBottomPx
            )

            // 3. Line-locked archival ledger layout
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = lineDp + 6.dp, end = 14.dp)
            ) {
                // Header block: exact 3 lines tall (lines 0..3), cleanly aligned to the 24dp ledger grid.
                // Lines 0..2: `Hesap Defteri` on left + side-by-side `Yedek Al` & `Yedek Yükle` pills on right.
                // Line 2..3: `Otomatik kayıt...` across full available width on left + `Silinenler` flush-right.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(threeLinesDp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(twoLinesDp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_title),
                            style = HeaderTitleStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 2.dp, end = 6.dp)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            // `Yedek Al` (Save readable backup copy)
                            Box(
                                modifier = Modifier
                                    .height(lineDp)
                                    .padding(top = 2.dp, bottom = 1.dp)
                                    .clip(SmallTabShape)
                                    .background(PaperTabWash)
                                    .border(0.75.dp, PaperTabHairline, SmallTabShape)
                                    .drawBehind {
                                        drawLine(
                                            color = FountainPenBlue.copy(alpha = 0.46f),
                                            start = Offset(4.dp.toPx(), size.height - 0.8.dp.toPx()),
                                            end = Offset(size.width - 4.dp.toPx(), size.height - 0.8.dp.toPx()),
                                            strokeWidth = 1.15.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    .clickable(onClick = onExportBackup)
                                    .padding(horizontal = 6.5.dp)
                                    .testTag("history_export_backup_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudDownload,
                                        contentDescription = stringResource(id = R.string.history_tool_export),
                                        tint = FountainPenBlue.copy(alpha = 0.88f),
                                        modifier = Modifier.size(11.5.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.5.dp))
                                    Text(
                                        text = stringResource(id = R.string.history_tool_export),
                                        style = CompactHeaderBtnStyleBlue,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            // `Yedek Yükle` (Opens directly inside Documents/ to restore backup)
                            if (onImportBackup != null) {
                                Box(
                                    modifier = Modifier
                                        .height(lineDp)
                                        .padding(top = 2.dp, bottom = 1.dp)
                                        .clip(SmallTabShape)
                                        .background(PaperTabWash)
                                        .border(0.75.dp, PaperTabHairline, SmallTabShape)
                                        .drawBehind {
                                            drawLine(
                                                color = ForestInk.copy(alpha = 0.46f),
                                                start = Offset(4.dp.toPx(), size.height - 0.8.dp.toPx()),
                                                end = Offset(size.width - 4.dp.toPx(), size.height - 0.8.dp.toPx()),
                                                strokeWidth = 1.15.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                        }
                                        .clickable(onClick = onImportBackup)
                                        .padding(horizontal = 6.5.dp)
                                        .testTag("history_import_backup_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudUpload,
                                            contentDescription = stringResource(id = R.string.history_tool_import),
                                            tint = ForestInk.copy(alpha = 0.88f),
                                            modifier = Modifier.size(11.5.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.5.dp))
                                        Text(
                                            text = stringResource(id = R.string.history_tool_import),
                                            style = CompactHeaderBtnStyleForest,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Line 2..3: Auto-save status on left + `Silinenler` flush-right
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(lineDp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(bottom = 2.5.dp, end = 8.dp)
                                .testTag("history_autosave_notice"),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = ForestInk.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .size(10.5.dp)
                                    .padding(bottom = 1.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(id = R.string.history_autosave_info, documentSyncLocation),
                                style = AutoSaveNoticeStyle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(lineDp)
                                .padding(top = 1.dp)
                                .clip(SmallTabShape)
                                .background(PaperTabWash)
                                .border(
                                    width = 0.8.dp,
                                    color = if (deletedCount > 0) {
                                        TerracottaAccent.copy(alpha = 0.45f)
                                    } else {
                                        PaperTabHairline
                                    },
                                    shape = SmallTabShape
                                )
                                .clickable(onClick = onOpenDeletedHistory)
                                .padding(horizontal = 7.dp)
                                .testTag("history_deleted_menu_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.RestoreFromTrash,
                                    contentDescription = stringResource(id = R.string.cd_deleted_notes_menu),
                                    tint = if (deletedCount > 0) TerracottaAccent else GraphiteMuted,
                                    modifier = Modifier.size(11.5.dp)
                                )
                                Spacer(modifier = Modifier.width(3.5.dp))
                                Text(
                                    text = if (deletedCount > 0) {
                                        stringResource(id = R.string.history_deleted_button_count, deletedCount)
                                    } else {
                                        stringResource(id = R.string.history_deleted_button)
                                    },
                                    style = if (deletedCount > 0) {
                                        CompactHeaderBtnStyleTerracotta
                                    } else {
                                        CompactHeaderBtnStyleMuted
                                    },
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Single Tab Bar (`Tüm Notlar` | `Kategoriler` | `Gruplar`) + Minimalist `+` Create-Group Icon:
                // exact 2 lines tall (lines 3..5), visual elements strictly locked to line 4..5!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(twoLinesDp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val allSelected = activeTab == HistoryTab.ALL_NOTES
                        val categoriesSelected = activeTab == HistoryTab.CATEGORIES
                        val groupsSelected = activeTab == HistoryTab.GROUPS
                        val groupsTabLabel = if (groups.isNotEmpty()) {
                            stringResource(id = R.string.history_tab_groups_count, groups.size)
                        } else {
                            stringResource(id = R.string.history_tab_groups)
                        }

                        LedgerSectionTab(
                            label = stringResource(id = R.string.history_tab_all),
                            selected = allSelected,
                            lineDp = lineDp,
                            onClick = { onSelectTab(HistoryTab.ALL_NOTES) },
                            testTag = "history_tab_all_notes"
                        )
                        LedgerSectionTab(
                            label = stringResource(id = R.string.history_tab_categories),
                            selected = categoriesSelected,
                            lineDp = lineDp,
                            onClick = { onSelectTab(HistoryTab.CATEGORIES) },
                            testTag = "history_tab_categories"
                        )
                        LedgerSectionTab(
                            label = groupsTabLabel,
                            selected = groupsSelected,
                            lineDp = lineDp,
                            onClick = { onSelectTab(HistoryTab.GROUPS) },
                            testTag = "history_tab_groups"
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Minimalist `+` icon button aligned strictly to the notebook rule
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable(onClick = onOpenCreateGroup)
                            .testTag("history_create_group_button"),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .width(lineDp + 8.dp)
                                .height(lineDp)
                                .clip(SmallTabShape)
                                .background(PaperTabWash)
                                .border(0.85.dp, FountainPenBlue.copy(alpha = 0.48f), SmallTabShape)
                                .drawBehind {
                                    drawLine(
                                        color = FountainPenBlue.copy(alpha = 0.55f),
                                        start = Offset(4.dp.toPx(), size.height - 0.8.dp.toPx()),
                                        end = Offset(size.width - 4.dp.toPx(), size.height - 0.8.dp.toPx()),
                                        strokeWidth = 1.3.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(id = R.string.cd_create_group),
                                tint = FountainPenBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Lines 5..7 (exact 2 lines): Category Detail bar OR Group Detail bar OR underlined Search row!
                if (activeTab == HistoryTab.CATEGORIES && selectedAutoCategory != null) {
                    val catAccent = Color(selectedAutoCategory.category.colorArgb)
                    val totalText = remember(selectedAutoCategory.totalCanonicalAmount) {
                        if (selectedAutoCategory.totalCanonicalAmount.isNotBlank()) {
                            "Σ ${NumberFormatter.formatCanonicalForDisplay(selectedAutoCategory.totalCanonicalAmount)}"
                        } else {
                            ""
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(twoLinesDp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(lineDp)
                                .drawBehind {
                                    drawLine(
                                        color = catAccent.copy(alpha = 0.50f),
                                        start = Offset(0f, size.height - 0.6.dp.toPx()),
                                        end = Offset(size.width, size.height - 0.6.dp.toPx()),
                                        strokeWidth = 1.2.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                },
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(bottom = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .clip(SmallTabShape)
                                        .clickable(onClick = onCloseAutoCategoryDetail)
                                        .testTag("history_category_back_button")
                                        .padding(end = 6.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = stringResource(id = R.string.history_category_back),
                                        tint = FountainPenBlue,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .padding(bottom = 1.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(id = R.string.history_category_back),
                                        style = TextStyle(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FountainPenBlue,
                                            platformStyle = NoFontPadding
                                        ),
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "·",
                                    style = TextStyle(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = GraphiteMuted,
                                        platformStyle = NoFontPadding
                                    ),
                                    modifier = Modifier.padding(end = 5.dp)
                                )
                                Text(
                                    text = "${selectedAutoCategory.category.emoji} ${selectedAutoCategory.category.displayName(isTurkish)}",
                                    style = TextStyle(
                                        fontFamily = EditorialFontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = catAccent,
                                        platformStyle = NoFontPadding
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            if (totalText.isNotBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = totalText,
                                    style = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = GraphiteInk,
                                        platformStyle = NoFontPadding
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }
                    }
                } else if (activeTab == HistoryTab.GROUPS && selectedGroup != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(twoLinesDp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(lineDp)
                                .drawBehind {
                                    drawLine(
                                        color = ForestInk.copy(alpha = 0.45f),
                                        start = Offset(0f, size.height - 0.6.dp.toPx()),
                                        end = Offset(size.width, size.height - 0.6.dp.toPx()),
                                        strokeWidth = 1.15.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                },
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(bottom = 2.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .clip(SmallTabShape)
                                        .clickable(onClick = onCloseGroupDetail)
                                        .testTag("history_group_back_button")
                                        .padding(end = 6.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = stringResource(id = R.string.history_group_back),
                                        tint = FountainPenBlue,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .padding(bottom = 1.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = stringResource(id = R.string.history_group_back),
                                        style = TextStyle(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FountainPenBlue,
                                            platformStyle = NoFontPadding
                                        ),
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = "·",
                                    style = TextStyle(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 12.sp,
                                        color = GraphiteMuted,
                                        platformStyle = NoFontPadding
                                    ),
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                                Text(
                                    text = selectedGroup.group.name,
                                    style = TextStyle(
                                        fontFamily = EditorialFontFamily,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ForestInk,
                                        platformStyle = NoFontPadding
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(lineDp)
                                        .clip(SmallTabShape)
                                        .clickable { onEditGroup(selectedGroup.group.uuid) }
                                        .testTag("history_group_detail_edit_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(id = R.string.cd_edit_group),
                                        tint = FountainPenBlue,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(lineDp)
                                        .clip(SmallTabShape)
                                        .clickable { onDeleteGroup(selectedGroup.group.uuid) }
                                        .testTag("history_group_detail_delete_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(id = R.string.cd_delete_group),
                                        tint = GraphiteMuted.copy(alpha = 0.78f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(twoLinesDp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(lineDp)
                                .clip(SmallTabShape)
                                .background(Color(0x22FFFFFF))
                                .drawBehind {
                                    drawLine(
                                        color = FountainPenBlue.copy(alpha = 0.48f),
                                        start = Offset(0f, size.height - 0.6.dp.toPx()),
                                        end = Offset(size.width, size.height - 0.6.dp.toPx()),
                                        strokeWidth = 1.15.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                }
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = stringResource(id = R.string.cd_search_history),
                                tint = GraphiteMuted.copy(alpha = 0.80f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(bottom = 2.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(id = R.string.history_search_placeholder),
                                        style = SearchPlaceholderStyle,
                                        maxLines = 1
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchChange,
                                    singleLine = true,
                                    cursorBrush = SolidColor(FountainPenBlue),
                                    textStyle = SearchInputStyle,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { isSearchFocused = it.isFocused }
                                        .testTag("history_search_input")
                                )
                            }

                            // Always-visible subtle inline Date Filter trigger on the right side of the search bar
                            // (styled like the "Ara..." placeholder, or switches to active date chip when selected)
                            if (dateFilter.isActive) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(SmallTabShape)
                                        .background(FountainPenBlue.copy(alpha = 0.11f))
                                        .border(0.7.dp, FountainPenBlue.copy(alpha = 0.35f), SmallTabShape)
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = formatDateFilterSummary(dateFilter, isTurkish),
                                        style = TextStyle(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FountainPenBlue,
                                            platformStyle = NoFontPadding
                                        ),
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clickable { showDatePickerDialog = true }
                                            .testTag("history_date_filter_active_chip")
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(id = R.string.cd_clear_date_filter),
                                        tint = FountainPenBlue.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clickable(onClick = onClearDateFilter)
                                            .testTag("history_date_filter_clear")
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.history_date_filter_hint),
                                    style = TextStyle(
                                        fontFamily = EditorialFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = GraphiteMuted.copy(alpha = 0.62f),
                                        platformStyle = NoFontPadding
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(SmallTabShape)
                                        .clickable { showDatePickerDialog = true }
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                        .testTag("history_date_filter_trigger")
                                )
                            }
                        }
                    }
                }

                // Hoist string resources once outside LazyColumn items to avoid per-card lookups
                val badgeCalc = stringResource(id = R.string.history_badge_calc)
                val badgeProp = stringResource(id = R.string.history_badge_proportion)
                val badgeDl = stringResource(id = R.string.history_badge_download)
                val cdAssignGroup = stringResource(id = R.string.cd_assign_group)
                val cdDeleteNote = stringResource(id = R.string.cd_delete_note)
                val cdRemoveFromGroup = stringResource(id = R.string.cd_remove_from_group)
                val cdEditGroup = stringResource(id = R.string.cd_edit_group)
                val cdDeleteGroup = stringResource(id = R.string.cd_delete_group)
                val hasActiveFilter = searchQuery.isNotBlank() || dateFilter.isActive

                // Permanent History Ledger List / Categories / Groups: exact integer multiple of linePxInt!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(listHeightDp)
                ) {
                    when {
                        showingCategoriesOverview -> {
                            if (autoCategories.isEmpty()) {
                                LedgerEmptyPlaceholder(
                                    message = if (!hasActiveFilter) {
                                        stringResource(id = R.string.history_categories_empty)
                                    } else {
                                        stringResource(id = R.string.history_no_matches)
                                    },
                                    listLines = listLines,
                                    listHeightDp = listHeightDp,
                                    lineDp = lineDp
                                )
                            } else {
                                LazyColumn(
                                    state = categoriesListState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("history_categories_list"),
                                    contentPadding = PaddingValues(vertical = lineDp),
                                    verticalArrangement = Arrangement.spacedBy(lineDp)
                                ) {
                                    items(
                                        items = autoCategories,
                                        key = { it.category.id },
                                        contentType = { "auto_category_card" }
                                    ) { summary ->
                                        LedgerAutoCategoryCard(
                                            summary = summary,
                                            isTurkish = isTurkish,
                                            lineDp = lineDp,
                                            linePx = linePxInt,
                                            onOpenCategory = onOpenAutoCategory
                                        )
                                    }
                                }
                            }
                        }
                        showingCategoryDetail -> {
                            if (selectedAutoCategoryEntries.isEmpty()) {
                                LedgerEmptyPlaceholder(
                                    message = stringResource(id = R.string.history_no_matches),
                                    listLines = listLines,
                                    listHeightDp = listHeightDp,
                                    lineDp = lineDp
                                )
                            } else {
                                LazyColumn(
                                    state = categoryDetailListState,
                                    reverseLayout = true,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("history_category_detail_list"),
                                    contentPadding = PaddingValues(vertical = lineDp),
                                    verticalArrangement = Arrangement.spacedBy(lineDp)
                                ) {
                                    items(
                                        items = selectedAutoCategoryEntries,
                                        key = { it.entry.id },
                                        contentType = { if (it.hasAnyTokenLabel) "cat_card_labeled" else "cat_card_plain" }
                                    ) { model ->
                                        LedgerHistoryCard(
                                            model = model,
                                            isDetailExpanded = model.entry.id in expandedDetailEntryIds,
                                            onExpandDetail = onExpandCardDetail,
                                            lineDp = lineDp,
                                            twoLinesDp = twoLinesDp,
                                            linePx = linePxInt,
                                            lineSp = lineSp,
                                            badgeCalc = badgeCalc,
                                            badgeProp = badgeProp,
                                            badgeDl = badgeDl,
                                            cdAssignGroup = cdAssignGroup,
                                            cdDeleteOrRemove = cdDeleteNote,
                                            onTapEntry = onSelectEntry,
                                            onChangeCategory = onChangeNoteCategory,
                                            onAssignGroup = onAssignEntryToGroups,
                                            onDeleteEntry = onDeleteEntry,
                                            isRemoveFromGroupMode = false
                                        )
                                    }
                                }
                            }
                        }
                        showingGroupsOverview -> {
                            if (groups.isEmpty()) {
                                LedgerEmptyPlaceholder(
                                    message = if (!hasActiveFilter) {
                                        stringResource(id = R.string.history_groups_empty)
                                    } else {
                                        stringResource(id = R.string.history_no_matches)
                                    },
                                    listLines = listLines,
                                    listHeightDp = listHeightDp,
                                    lineDp = lineDp
                                )
                            } else {
                                LazyColumn(
                                    state = groupsListState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("history_groups_list"),
                                    contentPadding = PaddingValues(vertical = lineDp),
                                    verticalArrangement = Arrangement.spacedBy(lineDp)
                                ) {
                                    items(
                                        items = groups,
                                        key = { it.group.uuid },
                                        contentType = { "group_card" }
                                    ) { summary ->
                                        LedgerGroupCard(
                                            summary = summary,
                                            lineDp = lineDp,
                                            linePx = linePxInt,
                                            cdEditGroup = cdEditGroup,
                                            cdDeleteGroup = cdDeleteGroup,
                                            onOpenGroup = onOpenGroup,
                                            onEditGroup = onEditGroup,
                                            onDeleteGroup = onDeleteGroup
                                        )
                                    }
                                }
                            }
                        }
                        activeTab == HistoryTab.GROUPS && selectedGroup != null -> {
                            if (selectedGroupEntries.isEmpty()) {
                                LedgerEmptyPlaceholder(
                                    message = if (!hasActiveFilter) {
                                        stringResource(id = R.string.history_group_empty_detail)
                                    } else {
                                        stringResource(id = R.string.history_no_matches)
                                    },
                                    listLines = listLines,
                                    listHeightDp = listHeightDp,
                                    lineDp = lineDp
                                )
                            } else {
                                val activeGroupUuid = selectedGroup.group.uuid
                                val onRemoveFromThisGroup = remember(activeGroupUuid, onRemoveEntryFromGroup) {
                                    { entry: HistoryEntity -> onRemoveEntryFromGroup(activeGroupUuid, entry) }
                                }
                                LazyColumn(
                                    state = groupDetailListState,
                                    reverseLayout = true,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("history_group_detail_list"),
                                    contentPadding = PaddingValues(vertical = lineDp),
                                    verticalArrangement = Arrangement.spacedBy(lineDp)
                                ) {
                                    items(
                                        items = selectedGroupEntries,
                                        key = { it.entry.id },
                                        contentType = { if (it.hasAnyTokenLabel) "grp_card_labeled" else "grp_card_plain" }
                                    ) { model ->
                                        LedgerHistoryCard(
                                            model = model,
                                            isDetailExpanded = model.entry.id in expandedDetailEntryIds,
                                            onExpandDetail = onExpandCardDetail,
                                            lineDp = lineDp,
                                            twoLinesDp = twoLinesDp,
                                            linePx = linePxInt,
                                            lineSp = lineSp,
                                            badgeCalc = badgeCalc,
                                            badgeProp = badgeProp,
                                            badgeDl = badgeDl,
                                            cdAssignGroup = cdAssignGroup,
                                            cdDeleteOrRemove = cdRemoveFromGroup,
                                            onTapEntry = onSelectEntry,
                                            onChangeCategory = onChangeNoteCategory,
                                            onAssignGroup = onAssignEntryToGroups,
                                            onDeleteEntry = onRemoveFromThisGroup,
                                            isRemoveFromGroupMode = true
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            if (entries.isEmpty()) {
                                LedgerEmptyPlaceholder(
                                    message = if (!hasActiveFilter) {
                                        stringResource(id = R.string.history_empty)
                                    } else {
                                        stringResource(id = R.string.history_no_matches)
                                    },
                                    listLines = listLines,
                                    listHeightDp = listHeightDp,
                                    lineDp = lineDp,
                                    actionLabel = if (!hasActiveFilter && onImportBackup != null) {
                                        stringResource(id = R.string.history_restore_from_documents)
                                    } else {
                                        null
                                    },
                                    onActionClick = if (!hasActiveFilter) onImportBackup else null
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    reverseLayout = true,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("history_ledger_list"),
                                    contentPadding = PaddingValues(vertical = lineDp),
                                    verticalArrangement = Arrangement.spacedBy(lineDp)
                                ) {
                                    items(
                                        items = entries,
                                        key = { it.entry.id },
                                        contentType = { if (it.hasAnyTokenLabel) "history_card_labeled" else "history_card_plain" }
                                    ) { model ->
                                        LedgerHistoryCard(
                                            model = model,
                                            isDetailExpanded = model.entry.id in expandedDetailEntryIds,
                                            onExpandDetail = onExpandCardDetail,
                                            lineDp = lineDp,
                                            twoLinesDp = twoLinesDp,
                                            linePx = linePxInt,
                                            lineSp = lineSp,
                                            badgeCalc = badgeCalc,
                                            badgeProp = badgeProp,
                                            badgeDl = badgeDl,
                                            cdAssignGroup = cdAssignGroup,
                                            cdDeleteOrRemove = cdDeleteNote,
                                            onTapEntry = onSelectEntry,
                                            onChangeCategory = onChangeNoteCategory,
                                            onAssignGroup = onAssignEntryToGroups,
                                            onDeleteEntry = onDeleteEntry,
                                            isRemoveFromGroupMode = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating Scroll-to-Bottom stationery button (appears ONLY when user scrolled up)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollToBottom,
                        enter = fadeIn(tween(140)),
                        exit = fadeOut(tween(110)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 4.dp, bottom = 8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xECFAF8F3),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(38.dp)
                                .border(1.dp, FountainPenBlue.copy(alpha = 0.50f), CircleShape)
                                .clip(CircleShape)
                                .clickable {
                                    coroutineScope.launch {
                                        when {
                                            showingCategoryDetail -> categoryDetailListState.animateScrollToItem(0, 0)
                                            showingGroupDetail -> groupDetailListState.animateScrollToItem(0, 0)
                                            else -> listState.animateScrollToItem(0, 0)
                                        }
                                    }
                                }
                                .testTag("history_scroll_to_bottom_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = stringResource(id = R.string.cd_scroll_to_bottom),
                                    tint = FountainPenBlue,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Desk Edge Return Ink Tab: exact 2 lines tall (48dp touch area),
                // visual tab strictly locked to the bottom ruled row!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(twoLinesDp)
                        .clickable(onClick = onReturnToCalculator)
                        .testTag("history_return_calc_button"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(lineDp)
                            .clip(SmallTabShape)
                            .background(PaperTabWash)
                            .drawBehind {
                                drawLine(
                                    color = PaperTabHairline,
                                    start = Offset(0f, 0.5.dp.toPx()),
                                    end = Offset(size.width, 0.5.dp.toPx()),
                                    strokeWidth = 0.85.dp.toPx()
                                )
                                drawLine(
                                    color = FountainPenBlue.copy(alpha = 0.46f),
                                    start = Offset(0f, size.height - 0.6.dp.toPx()),
                                    end = Offset(size.width, size.height - 0.6.dp.toPx()),
                                    strokeWidth = 1.15.dp.toPx()
                                )
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowUp,
                            contentDescription = stringResource(id = R.string.cd_back_to_calc),
                            tint = FountainPenBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(id = R.string.history_back_button),
                            style = ReturnBarTextStyle,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (showDatePickerDialog) {
        HistoryDateFilterDialog(
            initialFilter = dateFilter,
            availableYears = availableYears,
            isTurkish = isTurkish,
            onApply = { newFilter ->
                onUpdateDateFilter(newFilter)
                showDatePickerDialog = false
            },
            onClear = {
                onClearDateFilter()
                showDatePickerDialog = false
            },
            onDismiss = { showDatePickerDialog = false }
        )
    }
}

@Composable
private fun HistoryScrollSyncedRules(
    showingCategoriesOverview: Boolean,
    showingCategoryDetail: Boolean,
    showingGroupsOverview: Boolean,
    showingGroupDetail: Boolean,
    hasEntries: Boolean,
    hasCategories: Boolean,
    hasSelectedCategoryEntries: Boolean,
    hasGroups: Boolean,
    hasSelectedGroupEntries: Boolean,
    listState: LazyListState,
    categoriesListState: LazyListState,
    categoryDetailListState: LazyListState,
    groupsListState: LazyListState,
    groupDetailListState: LazyListState,
    linePxInt: Int,
    linePx: Float,
    listTopPx: Float,
    listBottomPx: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val ruleStroke = 0.78.dp.toPx()
        val haloStroke = 1.9.dp.toPx()
        clipRect(left = 0f, top = listTopPx, right = size.width, bottom = listBottomPx) {
            val scrollPhase = when {
                showingCategoriesOverview -> {
                    if (!hasCategories) 0f else -(categoriesListState.firstVisibleItemScrollOffset % linePxInt).toFloat()
                }
                showingCategoryDetail -> {
                    if (!hasSelectedCategoryEntries) 0f else (categoryDetailListState.firstVisibleItemScrollOffset % linePxInt).toFloat()
                }
                showingGroupsOverview -> {
                    if (!hasGroups) 0f else -(groupsListState.firstVisibleItemScrollOffset % linePxInt).toFloat()
                }
                showingGroupDetail -> {
                    if (!hasSelectedGroupEntries) 0f else (groupDetailListState.firstVisibleItemScrollOffset % linePxInt).toFloat()
                }
                else -> {
                    if (!hasEntries) 0f else (listState.firstVisibleItemScrollOffset % linePxInt).toFloat()
                }
            }
            var yList = listTopPx + scrollPhase - linePx
            while (yList <= listBottomPx + linePx) {
                if (yList > listTopPx && yList < listBottomPx) {
                    drawLine(LedgerHaloBlue, Offset(0f, yList), Offset(size.width, yList), haloStroke)
                    drawLine(LedgerRuleBlue, Offset(0f, yList), Offset(size.width, yList), ruleStroke)
                }
                yList += linePx
            }
        }
    }
}

@Composable
private fun LedgerEmptyPlaceholder(
    message: String,
    listLines: Int,
    listHeightDp: Dp,
    lineDp: Dp,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val emptyTopLines = ((listLines - if (actionLabel != null) 3 else 1) / 2).coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(listHeightDp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(lineDp * emptyTopLines))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(lineDp)
                .padding(bottom = 2.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Text(
                text = message,
                style = EmptyPlaceholderStyle,
                maxLines = 1
            )
        }
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(lineDp))
            Box(
                modifier = Modifier
                    .height(lineDp)
                    .clip(SmallTabShape)
                    .background(PaperTabWash)
                    .border(0.8.dp, FountainPenBlue.copy(alpha = 0.42f), SmallTabShape)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 12.dp)
                    .testTag("history_empty_restore_backup_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = CompactHeaderBtnStyleBlue,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LedgerSectionTab(
    label: String,
    selected: Boolean,
    lineDp: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.BottomStart
    ) {
        Box(
            modifier = Modifier
                .height(lineDp)
                .drawBehind {
                    if (selected) {
                        drawLine(
                            color = FountainPenBlue,
                            start = Offset(0f, size.height - 0.8.dp.toPx()),
                            end = Offset(size.width, size.height - 0.8.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                .padding(bottom = 2.5.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = EditorialFontFamily,
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = (-0.2).sp,
                    color = if (selected) FountainPenBlue else GraphiteMuted.copy(alpha = 0.72f),
                    platformStyle = NoFontPadding
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Borderless bright-white ruled notebook card modifier (`drawWithCache`, 0 per-frame allocations):
 * stacks two softly feathered concentric white washes so the center is noticeably brighter while
 * the edges and corners near the ruled lines fade deeply into the paper, letting the notebook's
 * blue ruled lines stand out cleanly.
 */
private fun Modifier.whiterRuledPaperCard(linePx: Int): Modifier = this.drawWithCache {
    val ruleStrokePx = 0.85.dp.toPx()
    val haloStrokePx = 1.9.dp.toPx()
    val step = linePx.coerceAtLeast(1).toFloat()

    // Outer gentle fade: wide soft dissolve near corners and top/bottom ruled lines
    val outerInsetX = 4.8.dp.toPx()
    val outerInsetY = 5.8.dp.toPx()
    val outerCornerPx = 15.dp.toPx()
    val outerWhitePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = WhiterCardOuterTint.toArgb()
        maskFilter = BlurMaskFilter(10.5.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }

    // Inner bright core: clean soft white center with gentle translucency so the notebook grain breathes through
    val coreInsetX = 10.dp.toPx()
    val coreInsetY = 7.5.dp.toPx()
    val coreCornerPx = 16.dp.toPx()
    val coreWhitePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        color = WhiterCardCoreTint.toArgb()
        maskFilter = BlurMaskFilter(9.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }

    // Feathered horizontal blue rule overlay keeping lines crisp across the bright white center
    // and merging invisibly into the real background lines at the faded edges
    val cardRuleBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF8AA4B8).copy(alpha = 0.02f),
            0.09f to Color(0xFF8AA4B8).copy(alpha = 0.47f),
            0.91f to Color(0xFF8AA4B8).copy(alpha = 0.47f),
            1.00f to Color(0xFF8AA4B8).copy(alpha = 0.02f)
        )
    )
    val cardHaloBrush = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF8AA4B8).copy(alpha = 0.01f),
            0.09f to Color(0xFF8AA4B8).copy(alpha = 0.085f),
            0.91f to Color(0xFF8AA4B8).copy(alpha = 0.085f),
            1.00f to Color(0xFF8AA4B8).copy(alpha = 0.01f)
        )
    )

    onDrawBehind {
        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            if (size.width > outerInsetX * 2f && size.height > outerInsetY * 2f) {
                nc.drawRoundRect(
                    outerInsetX,
                    outerInsetY,
                    size.width - outerInsetX,
                    size.height - outerInsetY,
                    outerCornerPx,
                    outerCornerPx,
                    outerWhitePaint
                )
            }
            if (size.width > coreInsetX * 2f && size.height > coreInsetY * 2f) {
                nc.drawRoundRect(
                    coreInsetX,
                    coreInsetY,
                    size.width - coreInsetX,
                    size.height - coreInsetY,
                    coreCornerPx,
                    coreCornerPx,
                    coreWhitePaint
                )
            }
        }
        var y = step
        while (y < size.height - 0.5f) {
            drawLine(
                brush = cardHaloBrush,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = haloStrokePx
            )
            drawLine(
                brush = cardRuleBrush,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = ruleStrokePx
            )
            y += step
        }
    }
}

@Composable
private fun LedgerGroupCard(
    summary: HistoryGroupSummary,
    lineDp: Dp,
    linePx: Int,
    cdEditGroup: String,
    cdDeleteGroup: String,
    onOpenGroup: (String) -> Unit,
    onEditGroup: (String) -> Unit,
    onDeleteGroup: (String) -> Unit
) {
    val groupUuid = summary.group.uuid
    val countLabel = if (summary.noteCount == 1) {
        stringResource(id = R.string.history_group_note_count_one)
    } else {
        stringResource(id = R.string.history_group_note_count, summary.noteCount)
    }
    val totalDisplay = remember(summary.totalCanonicalAmount) {
        if (summary.totalCanonicalAmount.isNotBlank()) {
            NumberFormatter.formatCanonicalForDisplay(summary.totalCanonicalAmount)
        } else {
            ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .snapHeightToLineGridTop(linePx)
            .whiterRuledPaperCard(linePx = linePx)
            .clip(SlipCornerShape)
            .testTag("history_group_card_$groupUuid")
            .clickable { onOpenGroup(groupUuid) }
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp)) {
            // Line 1: Folder icon + Group Name + Note count + Edit/Delete icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(bottom = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = ForestInk,
                        modifier = Modifier
                            .size(14.dp)
                            .padding(bottom = 1.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = summary.group.name,
                        style = GroupTitleTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(SmallTabShape)
                            .background(ForestInk.copy(alpha = 0.08f))
                            .border(0.7.dp, ForestInk.copy(alpha = 0.40f), SmallTabShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = countLabel,
                            style = GroupCountBadgeTextStyle,
                            maxLines = 1
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(lineDp)
                            .clip(SmallTabShape)
                            .clickable { onEditGroup(groupUuid) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = cdEditGroup,
                            tint = FountainPenBlue.copy(alpha = 0.80f),
                            modifier = Modifier.size(13.5.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(lineDp)
                            .clip(SmallTabShape)
                            .clickable { onDeleteGroup(groupUuid) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = cdDeleteGroup,
                            tint = GraphiteMuted.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Line 2 (optional): Latest note preview
            if (summary.latestNotePreview.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 2.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text(
                        text = summary.latestNotePreview,
                        style = GroupPreviewTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bottom Line (optional): Exact BigDecimal total sum of all notes in group
            if (totalDisplay.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 1.5.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "Σ = ",
                        style = GroupSumPrefixStyle,
                        maxLines = 1
                    )
                    Text(
                        text = totalDisplay,
                        style = GroupSumValueStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerAutoCategoryCard(
    summary: AutoCategorySummary,
    isTurkish: Boolean,
    lineDp: Dp,
    linePx: Int,
    onOpenCategory: (String) -> Unit
) {
    val cat = summary.category
    val accentColor = Color(cat.colorArgb)
    val countLabel = if (summary.noteCount == 1) {
        stringResource(id = R.string.history_group_note_count_one)
    } else {
        stringResource(id = R.string.history_group_note_count, summary.noteCount)
    }
    val totalDisplay = remember(summary.totalCanonicalAmount) {
        if (summary.totalCanonicalAmount.isNotBlank()) {
            NumberFormatter.formatCanonicalForDisplay(summary.totalCanonicalAmount)
        } else {
            ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .snapHeightToLineGridTop(linePx)
            .whiterRuledPaperCard(linePx = linePx)
            .clip(SlipCornerShape)
            .testTag("history_category_card_${cat.id}")
            .clickable { onOpenCategory(cat.id) }
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(bottom = 2.dp)
                ) {
                    Text(
                        text = cat.emoji,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = cat.displayName(isTurkish),
                        style = GroupTitleTextStyle.copy(color = accentColor),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(SmallTabShape)
                            .background(accentColor.copy(alpha = 0.09f))
                            .border(0.7.dp, accentColor.copy(alpha = 0.42f), SmallTabShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = countLabel,
                            style = GroupCountBadgeTextStyle.copy(color = accentColor),
                            maxLines = 1
                        )
                    }
                }
            }

            if (summary.latestNotePreview.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 2.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Text(
                        text = summary.latestNotePreview,
                        style = GroupPreviewTextStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (totalDisplay.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(lineDp)
                        .padding(bottom = 1.5.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "Σ = ",
                        style = GroupSumPrefixStyle.copy(color = accentColor),
                        maxLines = 1
                    )
                    Text(
                        text = totalDisplay,
                        style = GroupSumValueStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LedgerHistoryCard(
    model: HistoryCardUiModel,
    isDetailExpanded: Boolean,
    onExpandDetail: (Long) -> Unit,
    lineDp: Dp,
    twoLinesDp: Dp,
    linePx: Int,
    lineSp: TextUnit,
    badgeCalc: String,
    badgeProp: String,
    badgeDl: String,
    cdAssignGroup: String,
    cdDeleteOrRemove: String,
    onTapEntry: (HistoryEntity) -> Unit,
    onChangeCategory: (noteLabel: String, currentCategoryId: String) -> Unit = { _, _ -> },
    onAssignGroup: (HistoryEntity) -> Unit,
    onDeleteEntry: (HistoryEntity) -> Unit,
    isRemoveFromGroupMode: Boolean
) {
    val entry = model.entry
    val (categoryBadge, badgeColor) = when (entry.category) {
        HistoryCategory.PROPORTION -> Pair(badgeProp, FountainPenBlue)
        HistoryCategory.DOWNLOAD -> Pair(badgeDl, ForestInk)
        else -> Pair(badgeCalc, TerracottaAccent)
    }
    val hasPrimaryCategory = model.primaryCategoryEmoji.isNotBlank() && model.primaryNoteLabel.isNotBlank()
    val stripeAccent = if (hasPrimaryCategory && model.primaryCategoryColorArgb != 0L) {
        Color(model.primaryCategoryColorArgb)
    } else {
        badgeColor
    }

    val cardGestureScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    // Softly feathered bright-white ruled notebook paper card locked to exact 24dp ruled lines.
    // Tap loads into calculator; unified 150ms long-press reveals calculation details persistently
    // until returning to the calculator and reopening History.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .snapHeightToLineGridTop(linePx)
            .whiterRuledPaperCard(linePx = linePx)
            .clip(SlipCornerShape)
            .testTag("history_entry_${entry.id}")
            .appTapOrLongPress(
                key = entry.id,
                scope = cardGestureScope,
                onTap = { onTapEntry(entry) },
                onLongPress = {
                    if (model.detailNotesLine.isNotBlank()) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onExpandDetail(entry.id)
                    }
                },
                onLongPressRelease = null
            )
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 6.dp)) {
            // Line 1: Category Emoji (tappable to correct & learn) + Stamp + Title + Timestamp + Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(bottom = 2.dp)
                ) {
                    if (hasPrimaryCategory) {
                        Box(
                            modifier = Modifier
                                .clip(SmallTabShape)
                                .background(stripeAccent.copy(alpha = 0.12f))
                                .border(0.7.dp, stripeAccent.copy(alpha = 0.45f), SmallTabShape)
                                .clickable {
                                    onChangeCategory(model.primaryNoteLabel, model.primaryCategoryId)
                                }
                                .padding(horizontal = 4.dp, vertical = 0.5.dp)
                                .testTag("history_entry_emoji_${entry.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = model.primaryCategoryEmoji,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(SmallTabShape)
                                .background(badgeColor.copy(alpha = 0.06f))
                                .border(0.7.dp, badgeColor.copy(alpha = 0.42f), SmallTabShape)
                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = categoryBadge,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeColor,
                                    platformStyle = NoFontPadding
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    if (model.hasGroups) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .clip(SmallTabShape)
                                .background(ForestInk.copy(alpha = 0.08f))
                                .border(0.65.dp, ForestInk.copy(alpha = 0.38f), SmallTabShape)
                                .padding(horizontal = 4.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = model.groupBadgeText,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ForestInk,
                                    platformStyle = NoFontPadding
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (entry.title.isNotBlank() && entry.title != "Hesaplama" && entry.title != "Calculation") {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = entry.title,
                            style = CardTitleTextStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = model.dateLabel,
                        style = CardDateTextStyle,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 2.5.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    if (!isRemoveFromGroupMode) {
                        Box(
                            modifier = Modifier
                                .size(lineDp)
                                .clip(SmallTabShape)
                                .clickable { onAssignGroup(entry) }
                                .testTag("history_assign_group_${entry.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CreateNewFolder,
                                contentDescription = cdAssignGroup,
                                tint = if (model.hasGroups) ForestInk else FountainPenBlue.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(lineDp)
                            .clip(SmallTabShape)
                            .clickable { onDeleteEntry(entry) }
                            .testTag("history_delete_${entry.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRemoveFromGroupMode) Icons.Outlined.Close else Icons.Outlined.DeleteOutline,
                            contentDescription = cdDeleteOrRemove,
                            tint = GraphiteMuted.copy(alpha = 0.72f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Middle block: Pre-formatted tokens preview locked to 24dp ruled lines
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .snapHeightToLineGridTop(linePx),
                contentAlignment = Alignment.TopStart
            ) {
                if (model.tokens.isNotEmpty() && !model.hasAnyTokenLabel) {
                    // Ultra-fast single-Text path for unlabeled expressions (identical typography & colors,
                    // eliminates 15–30 nested FlowRow/Box composables per card!)
                    val inlineAnnotated = remember(model.tokens) {
                        buildAnnotatedString {
                            model.tokens.forEachIndexed { idx, tok ->
                                if (idx > 0) append(" ")
                                when (tok) {
                                    is FormattedHistoryToken.NumberItem -> {
                                        withStyle(SpanNumberStyle) { append(tok.formattedValue) }
                                    }
                                    is FormattedHistoryToken.OperatorItem -> {
                                        withStyle(SpanOperatorStyle) { append(tok.symbol) }
                                    }
                                    is FormattedHistoryToken.ParenItem -> {
                                        withStyle(SpanParenStyle) { append(tok.symbol) }
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = inlineAnnotated,
                        style = TextStyle(
                            lineHeight = lineSp,
                            platformStyle = NoFontPadding
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                } else if (model.tokens.isNotEmpty()) {
                    // Two-line-per-token FlowRow when any number carries an editorial label above it
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        model.tokens.forEach { token ->
                            when (token) {
                                is FormattedHistoryToken.NumberItem -> {
                                    Column(
                                        modifier = Modifier.height(twoLinesDp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .height(lineDp)
                                                .then(
                                                    if (token.label.isNotBlank()) {
                                                        Modifier
                                                            .clip(SmallTabShape)
                                                            .clickable {
                                                                onChangeCategory(token.label, token.categoryId)
                                                            }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(bottom = 2.dp),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            if (token.label.isNotBlank()) {
                                                val displayLabel = if (token.categoryEmoji.isNotEmpty()) {
                                                    "${token.categoryEmoji} ${token.label}"
                                                } else {
                                                    token.label
                                                }
                                                Text(
                                                    text = displayLabel,
                                                    style = TokenLabelTextStyle,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .height(lineDp)
                                                .padding(bottom = 2.dp),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            Text(
                                                text = token.formattedValue,
                                                style = TokenNumberTextStyle,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                is FormattedHistoryToken.OperatorItem -> {
                                    Box(
                                        modifier = Modifier
                                            .height(twoLinesDp)
                                            .padding(bottom = 2.dp),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Text(
                                            text = token.symbol,
                                            style = TokenOperatorTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                }
                                is FormattedHistoryToken.ParenItem -> {
                                    Box(
                                        modifier = Modifier
                                            .height(twoLinesDp)
                                            .padding(bottom = 2.dp),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Text(
                                            text = token.symbol,
                                            style = TokenParenTextStyle,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = entry.expressionPreview,
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = lineSp,
                            color = GraphiteMuted,
                            platformStyle = NoFontPadding
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Calculation-detail notes row: revealed persistently on unified 150ms long-press
            // until returning to the calculator and reopening History; wraps completely with zero ellipsis.
            if (isDetailExpanded && model.detailNotesLine.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .snapHeightToLineGridTop(linePx),
                    contentAlignment = Alignment.TopStart
                ) {
                    Text(
                        text = model.detailNotesLine,
                        style = TokenDetailNoteTextStyle.copy(lineHeight = lineSp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp, bottom = 2.dp)
                    )
                }
            }

            // Bottom Line: Result Row (exact 1 ruled line, digits resting right on bottom rule)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(lineDp)
                    .padding(bottom = 1.5.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "= ",
                    style = CardEqTextStyle,
                    maxLines = 1
                )
                Text(
                    text = entry.displayResult,
                    style = CardResultTextStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val MONTHS_SHORT_TR = arrayOf(
    "Oca", "Şub", "Mar", "Nis", "May", "Haz",
    "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara"
)
private val MONTHS_SHORT_EN = arrayOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

private fun formatDateFilterSummary(filter: HistoryDateFilter, isTurkish: Boolean): String {
    val months = if (isTurkish) MONTHS_SHORT_TR else MONTHS_SHORT_EN
    val monthText = filter.month?.takeIf { it in 1..12 }?.let { months[it - 1] }
    val dayText = filter.day?.takeIf { it in 1..31 }?.toString()
    val yearText = filter.year?.toString()
    return buildList {
        if (dayText != null) add(dayText)
        if (monthText != null) add(monthText)
        if (yearText != null) add(yearText)
    }.joinToString(" ")
}

@Composable
private fun HistoryDateFilterDialog(
    initialFilter: HistoryDateFilter,
    availableYears: List<Int>,
    isTurkish: Boolean,
    onApply: (HistoryDateFilter) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedYear by remember(initialFilter) { mutableStateOf(initialFilter.year) }
    var selectedMonth by remember(initialFilter) { mutableStateOf(initialFilter.month) }
    var selectedDay by remember(initialFilter) { mutableStateOf(initialFilter.day) }

    val currentSystemYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val years = remember(availableYears, currentSystemYear) {
        if (availableYears.isNotEmpty()) {
            availableYears
        } else {
            HistoryDateFilter.buildAvailableYears(currentSystemYear = currentSystemYear)
        }
    }
    val months = if (isTurkish) MONTHS_SHORT_TR else MONTHS_SHORT_EN
    val maxDays = HistoryDateFilter.maxDaysInMonth(
        year = selectedYear,
        month = selectedMonth,
        currentSystemYear = currentSystemYear
    )
    LaunchedEffect(maxDays) {
        if (selectedDay != null && selectedDay!! > maxDays) {
            selectedDay = maxDays
        }
    }
    val clampedDay = selectedDay?.coerceAtMost(maxDays)
    val draftFilter = HistoryDateFilter(year = selectedYear, month = selectedMonth, day = clampedDay)
    val anyLabel = stringResource(id = R.string.history_date_any)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFFAF8F3),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .border(1.dp, PaperTabHairline, RoundedCornerShape(10.dp))
                .testTag("history_date_filter_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.history_date_filter_title),
                            style = TextStyle(
                                fontFamily = EditorialFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = FountainPenBlue,
                                platformStyle = NoFontPadding
                            ),
                            maxLines = 1
                        )
                        if (draftFilter.isActive) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatDateFilterSummary(draftFilter, isTurkish),
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ForestInk,
                                    platformStyle = NoFontPadding
                                ),
                                maxLines = 1
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = GraphiteMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // 1. Year selector (optional — works standalone!)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = stringResource(id = R.string.history_date_year),
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GraphiteMuted,
                            platformStyle = NoFontPadding
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DatePickerChip(
                            label = anyLabel,
                            selected = selectedYear == null,
                            onClick = { selectedYear = null },
                            testTag = "date_year_any"
                        )
                        years.forEach { y ->
                            DatePickerChip(
                                label = y.toString(),
                                selected = selectedYear == y,
                                onClick = { selectedYear = if (selectedYear == y) null else y },
                                testTag = "date_year_$y"
                            )
                        }
                    }
                }

                // 2. Month selector (optional — works standalone or with year!)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_month),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GraphiteMuted,
                                platformStyle = NoFontPadding
                            )
                        )
                        if (selectedMonth != null) {
                            Text(
                                text = anyLabel,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FountainPenBlue.copy(alpha = 0.80f),
                                    platformStyle = NoFontPadding
                                ),
                                modifier = Modifier
                                    .clip(SmallTabShape)
                                    .clickable { selectedMonth = null }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (row in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                for (col in 0 until 4) {
                                    val m = row * 4 + col + 1
                                    DatePickerChip(
                                        label = months[m - 1],
                                        selected = selectedMonth == m,
                                        onClick = { selectedMonth = if (selectedMonth == m) null else m },
                                        testTag = "date_month_$m",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Day selector (optional — works standalone or with month/year!)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_day),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GraphiteMuted,
                                platformStyle = NoFontPadding
                            )
                        )
                        if (selectedDay != null) {
                            Text(
                                text = anyLabel,
                                style = TextStyle(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FountainPenBlue.copy(alpha = 0.80f),
                                    platformStyle = NoFontPadding
                                ),
                                modifier = Modifier
                                    .clip(SmallTabShape)
                                    .clickable { selectedDay = null }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val rows = (maxDays + 6) / 7
                        for (r in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (c in 0 until 7) {
                                    val d = r * 7 + c + 1
                                    if (d <= maxDays) {
                                        DatePickerChip(
                                            label = d.toString(),
                                            selected = selectedDay == d,
                                            compact = true,
                                            onClick = { selectedDay = if (selectedDay == d) null else d },
                                            testTag = "date_day_$d",
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Footer actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(SmallTabShape)
                            .border(0.8.dp, PaperTabHairline, SmallTabShape)
                            .clickable(onClick = onClear)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("history_date_dialog_clear"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_clear),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = GraphiteMuted,
                                platformStyle = NoFontPadding
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(SmallTabShape)
                            .background(FountainPenBlue)
                            .clickable { onApply(draftFilter) }
                            .padding(horizontal = 18.dp, vertical = 7.dp)
                            .testTag("history_date_dialog_apply"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.history_date_apply),
                            style = TextStyle(
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                platformStyle = NoFontPadding
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DatePickerChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(SmallTabShape)
            .background(
                if (selected) FountainPenBlue.copy(alpha = 0.14f) else Color(0x70FFFFFF)
            )
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) FountainPenBlue.copy(alpha = 0.70f) else PaperTabHairline,
                shape = SmallTabShape
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (compact) 2.dp else 8.dp,
                vertical = if (compact) 5.dp else 6.dp
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = if (compact) JetBrainsMonoFontFamily else PlusJakartaFontFamily,
                fontSize = if (compact) 11.sp else 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) FountainPenBlue else GraphiteInk,
                platformStyle = NoFontPadding
            ),
            maxLines = 1
        )
    }
}

