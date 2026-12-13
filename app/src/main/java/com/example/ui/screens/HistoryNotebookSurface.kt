package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.HistoryEntity
import com.example.domain.math.NumberFormatter
import com.example.ui.components.PhotorealisticNotebookShell
import com.example.ui.theme.EditorialFontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.FountainPenBlue
import com.example.ui.theme.GraphiteInk
import com.example.ui.theme.GraphiteMuted
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NotebookRedRule
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.TerracottaAccent
import com.example.ui.viewmodel.AutoCategorySummary
import com.example.ui.viewmodel.HistoryCardUiModel
import com.example.ui.viewmodel.HistoryDateFilter
import com.example.ui.viewmodel.HistoryGroupSummary
import com.example.ui.viewmodel.HistoryTab
import com.example.ui.viewmodel.ImmutableListBox
import com.example.util.AppLocale
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val PaperTabWash = Color(0x38FFFFFF)
private val PaperTabHairline = Color(0x4A6D665B)
private val LedgerRuleBlue = Color(0xFF8AA4B8).copy(alpha = 0.44f)
private val LedgerHaloBlue = Color(0xFF8AA4B8).copy(alpha = 0.08f)
private val LedgerMarginHaloRed = NotebookRedRule.copy(alpha = 0.11f)
private val LedgerMarginRuleRed = NotebookRedRule.copy(alpha = 0.56f)
private val TargetLedgerLine = 24.dp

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
    groupsCount: Int = groupsBox.items.size,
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
    isDeskPanning: Boolean = false,
    isSurfaceVisible: Boolean = true,
    hasMoreEntries: Boolean = false,
    onLoadMoreEntries: () -> Unit = {},
    hasMoreCategoryEntries: Boolean = false,
    onLoadMoreCategoryEntries: () -> Unit = {},
    hasMoreGroupEntries: Boolean = false,
    onLoadMoreGroupEntries: () -> Unit = {},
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

    // Seamlessly expand progressive history windows as the user scrolls toward older entries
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

    val shouldLoadMoreCategoryEntries by remember(
        showingCategoryDetail,
        hasMoreCategoryEntries,
        selectedAutoCategoryEntries.size,
        categoryDetailListState
    ) {
        derivedStateOf {
            if (!showingCategoryDetail || !hasMoreCategoryEntries || selectedAutoCategoryEntries.isEmpty()) {
                false
            } else {
                val lastVisible = categoryDetailListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= (selectedAutoCategoryEntries.size - 24).coerceAtLeast(0)
            }
        }
    }
    LaunchedEffect(shouldLoadMoreCategoryEntries, selectedAutoCategoryEntries.size) {
        if (shouldLoadMoreCategoryEntries) {
            onLoadMoreCategoryEntries()
        }
    }

    val shouldLoadMoreGroupEntries by remember(
        showingGroupDetail,
        hasMoreGroupEntries,
        selectedGroupEntries.size,
        groupDetailListState
    ) {
        derivedStateOf {
            if (!showingGroupDetail || !hasMoreGroupEntries || selectedGroupEntries.isEmpty()) {
                false
            } else {
                val lastVisible = groupDetailListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                lastVisible >= (selectedGroupEntries.size - 24).coerceAtLeast(0)
            }
        }
    }
    LaunchedEffect(shouldLoadMoreGroupEntries, selectedGroupEntries.size) {
        if (shouldLoadMoreGroupEntries) {
            onLoadMoreGroupEntries()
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
            contentDescription = stringResource(id = R.string.cd_history_notebook),
            isDeskPanning = isDeskPanning,
            isSurfaceVisible = isSurfaceVisible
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
                        val groupsTabLabel = if (groupsCount > 0) {
                            stringResource(id = R.string.history_tab_groups_count, groupsCount)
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
                                            onAssignGroup = onAssignEntryToGroups,
                                            onDeleteEntry = onDeleteEntry,
                                            isRemoveFromGroupMode = false,
                                            gestureScope = coroutineScope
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
                                            onAssignGroup = onAssignEntryToGroups,
                                            onDeleteEntry = onRemoveFromThisGroup,
                                            isRemoveFromGroupMode = true,
                                            gestureScope = coroutineScope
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
                                            onAssignGroup = onAssignEntryToGroups,
                                            onDeleteEntry = onDeleteEntry,
                                            isRemoveFromGroupMode = false,
                                            gestureScope = coroutineScope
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
