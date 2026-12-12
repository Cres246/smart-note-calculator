package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppDatabase
import com.example.data.BackupJsonCodec
import com.example.data.DocumentSyncResult
import com.example.data.DocumentsSyncManager
import com.example.data.HistoryCategory
import com.example.data.HistoryEntity
import com.example.data.HistoryGroupEntity
import com.example.data.HistoryGroupItemEntity
import com.example.data.HistoryRepository
import com.example.data.HistoryTextCodec
import com.example.data.LabelArchiveEntity
import com.example.data.WorkspacePreferences
import com.example.domain.categorizer.CategoryCatalog
import com.example.domain.categorizer.CategoryMeta
import com.example.domain.categorizer.CategoryResult
import com.example.domain.categorizer.NoteCategorizerEngine
import com.example.domain.categorizer.NoteCategorizerLoader
import com.example.domain.categorizer.NoteCategorizerNormalizer
import com.example.domain.math.AngleMode
import com.example.domain.math.BigRational
import com.example.domain.math.CalculatorInputReducer
import com.example.domain.math.DeskMathCalculators
import com.example.domain.math.DisplayLayoutMode
import com.example.domain.math.DownloadCalculation
import com.example.domain.math.EvalResult
import com.example.domain.math.ExprCursor
import com.example.domain.math.ExprToken
import com.example.domain.math.FileSizeUnit
import com.example.domain.math.KeypadMode
import com.example.domain.math.MathConst
import com.example.domain.math.MathEngine
import com.example.domain.math.MathFunc
import com.example.domain.math.MathOp
import com.example.domain.math.NumberFormatter
import com.example.domain.math.ProportionCalculation
import com.example.domain.math.ProportionMode
import com.example.domain.math.ProportionSolveTarget
import com.example.domain.math.SpeedUnit
import com.example.domain.math.UnitPriceCategory
import com.example.domain.math.UnitPriceComparison
import com.example.domain.math.UnitPriceUnit
import com.example.util.AppLocale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@Immutable
data class HistoryDateFilter(
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null
) {
    val isActive: Boolean get() = year != null || month != null || day != null

    fun matchesTimestamp(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        if (!isActive) return true
        return matchesTimestamp(timestampMillis, Calendar.getInstance(timeZone))
    }

    fun matchesTimestamp(
        timestampMillis: Long,
        reusableCal: Calendar
    ): Boolean {
        if (!isActive) return true
        reusableCal.timeInMillis = timestampMillis
        if (year != null && reusableCal.get(Calendar.YEAR) != year) return false
        if (month != null && (reusableCal.get(Calendar.MONTH) + 1) != month) return false
        if (day != null && reusableCal.get(Calendar.DAY_OF_MONTH) != day) return false
        return true
    }

    companion object {
        const val BASE_HISTORY_YEAR = 2026

        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        /**
         * Returns the exact number of calendar days for [month] (1..12) in [year].
         * Handles 31-day months, 30-day months, and February 28/29 leap-year rules accurately
         * for 2026 (28 days) and all subsequent years (e.g. 2028 = 29 days).
         */
        fun maxDaysInMonth(
            year: Int?,
            month: Int?,
            currentSystemYear: Int = Calendar.getInstance().get(Calendar.YEAR)
        ): Int {
            if (month == null || month !in 1..12) return 31
            return when (month) {
                4, 6, 9, 11 -> 30
                2 -> {
                    val effectiveYear = year ?: maxOf(BASE_HISTORY_YEAR, currentSystemYear)
                    if (isLeapYear(effectiveYear)) 29 else 28
                }
                else -> 31
            }
        }

        /**
         * Builds the selectable year chips starting strictly from [baseYear] (2026) up to
         * the device's current system clock year, automatically adding 2027, 2028, ... as years progress,
         * plus any saved history entry years >= [baseYear].
         */
        fun buildAvailableYears(
            currentSystemYear: Int = Calendar.getInstance().get(Calendar.YEAR),
            entryYears: Collection<Int> = emptyList(),
            baseYear: Int = BASE_HISTORY_YEAR
        ): List<Int> {
            val topYear = maxOf(baseYear, currentSystemYear)
            val yearSet = LinkedHashSet<Int>()
            for (y in topYear downTo baseYear) {
                yearSet.add(y)
            }
            for (y in entryYears) {
                if (y >= baseYear) {
                    yearSet.add(y)
                }
            }
            return yearSet.sortedDescending()
        }
    }
}

@Immutable
data class ImmutableListBox<T>(
    val items: List<T> = emptyList()
)

@Immutable
sealed class FormattedHistoryToken {
    @Immutable
    data class NumberItem(
        val formattedValue: String,
        val label: String,
        val categoryId: String = "",
        val categoryEmoji: String = ""
    ) : FormattedHistoryToken()

    @Immutable
    data class OperatorItem(val symbol: String) : FormattedHistoryToken()

    @Immutable
    data class ParenItem(val symbol: String) : FormattedHistoryToken()
}

@Immutable
data class HistoryCardUiModel(
    val entry: HistoryEntity,
    val dateLabel: String,
    val groupBadgeText: String,
    val hasGroups: Boolean,
    val tokens: List<FormattedHistoryToken>,
    val hasAnyTokenLabel: Boolean,
    val detailNotesLine: String,
    val primaryCategoryId: String = "",
    val primaryCategoryEmoji: String = "",
    val primaryCategoryColorArgb: Long = 0L,
    val primaryNoteLabel: String = ""
)

@Immutable
data class DeletedHistoryCardUiModel(
    val entry: HistoryEntity,
    val createdLabel: String,
    val deletedLabel: String?,
    val previewLine: String
)

@Immutable
data class LabelArchiveSummary(
    val normalizedKey: String,
    val displayLabel: String,
    val assignedIconKey: String = "",
    val categoryId: String = CategoryCatalog.OTHER_ID,
    val categoryEmoji: String = CategoryCatalog.OTHER.emoji,
    val categoryColorArgb: Long = CategoryCatalog.OTHER.colorArgb,
    val isUserOverridden: Boolean = false,
    val occurrenceCount: Int = 1,
    val totalCanonicalAmount: String = "",
    val lastCanonicalAmount: String = "",
    val lastDetailNote: String = "",
    val lastUsedAtMillis: Long = 0L
)

@Immutable
data class AutoCategorySummary(
    val category: CategoryMeta,
    val noteCount: Int,
    val totalCanonicalAmount: String,
    val latestNotePreview: String,
    val latestActivityMillis: Long
)

@Immutable
data class CategoryPickerTarget(
    val noteLabel: String,
    val currentCategoryId: String,
    val tokenId: Long? = null
)

@Immutable
data class HistoryGroupSummary(
    val group: HistoryGroupEntity,
    val noteCount: Int,
    val memberUuids: Set<String>,
    val totalCanonicalAmount: String,
    val latestNotePreview: String,
    val latestActivityMillis: Long
)

enum class HistoryTab {
    ALL_NOTES,
    CATEGORIES,
    GROUPS
}

enum class DeskZone {
    CALCULATOR,
    MATH_NOTEBOOK,
    HISTORY_NOTEBOOK
}

@Immutable
data class CalculatorUiState(
    val activeZone: DeskZone = DeskZone.CALCULATOR,
    val tokens: List<ExprToken> = emptyList(),
    val liveResult: EvalResult = EvalResult.Empty,
    val justEvaluated: Boolean = false,
    val cursor: ExprCursor? = null,
    val canUndoClear: Boolean = false,
    val layoutMode: DisplayLayoutMode = DisplayLayoutMode.SMART_FLOW,
    val detailTokenId: Long? = null,
    val editingNoteTokenId: Long? = null,
    val fingerAnimationEnabled: Boolean = true,
    // Scientific keypad mode (in-place coin-flip) & angle/hyperbolic modifiers
    val keypadMode: KeypadMode = KeypadMode.STANDARD,
    val isSecondMode: Boolean = false,
    val angleMode: AngleMode = AngleMode.DEG,
    val isHypMode: Boolean = false,
    val hasAnsMemory: Boolean = false,
    // Math Notebook: Ratio / Proportion (bidirectional C <-> X)
    val proportionMode: ProportionMode = ProportionMode.DIRECT,
    val proportionSolveTarget: ProportionSolveTarget = ProportionSolveTarget.SOLVE_X,
    val propA: String = "100",
    val propB: String = "250",
    val propC: String = "40",
    val propX: String = "100",
    val proportionResult: ProportionCalculation = DeskMathCalculators.solveProportion(
        ProportionMode.DIRECT, "100", "250", "40"
    ),
    // Math Notebook: Download Speed & ETA (default 10 GB)
    val dlTotalSize: String = "10",
    val dlSizeUnit: FileSizeUnit = FileSizeUnit.GB,
    val dlDownloaded: String = "",
    val dlSpeed: String = "100",
    val dlSpeedUnit: SpeedUnit = SpeedUnit.MBPS_BIT,
    val downloadResult: DownloadCalculation = DeskMathCalculators.calculateDownload(
        "10", FileSizeUnit.GB, "", "100", SpeedUnit.MBPS_BIT
    ),
    // Math Notebook: Unit Price Comparator (default example: 350 gr — 89 vs 850 gr — 205)
    val upCategory: UnitPriceCategory = UnitPriceCategory.WEIGHT,
    val upQtyA: String = "350",
    val upUnitA: UnitPriceUnit = UnitPriceUnit.GRAM,
    val upPriceA: String = "89",
    val upQtyB: String = "850",
    val upUnitB: UnitPriceUnit = UnitPriceUnit.GRAM,
    val upPriceB: String = "205",
    val unitPriceResult: UnitPriceComparison = DeskMathCalculators.compareUnitPrices(
        UnitPriceCategory.WEIGHT, "350", UnitPriceUnit.GRAM, "89", "850", UnitPriceUnit.GRAM, "205"
    ),
    // History Notebook search, date filter, tabs, categories, groups, deleted notes modal, sync status, label archive & feedback
    val historySearchQuery: String = "",
    val historyDateFilter: HistoryDateFilter = HistoryDateFilter(),
    val historyTab: HistoryTab = HistoryTab.ALL_NOTES,
    val selectedAutoCategoryId: String? = null,
    val selectedGroupUuid: String? = null,
    val showGroupEditorModal: Boolean = false,
    val editingGroupUuid: String? = null,
    val preselectedGroupEntryUuid: String? = null,
    val assigningEntryUuid: String? = null,
    val showLabelArchive: Boolean = false,
    val showDeletedHistory: Boolean = false,
    val categoryPickerTarget: CategoryPickerTarget? = null,
    val documentSyncLocation: String = DocumentsSyncManager.PUBLIC_LOCATION_LABEL,
    val lastDocumentSyncMillis: Long? = null,
    val statusBanner: String? = null
)

class CalculatorViewModel(application: Application) : AndroidViewModel(application) {

    private val database: AppDatabase = AppDatabase.getInstance(application)
    private val repository: HistoryRepository = HistoryRepository(
        database.historyDao(),
        database.labelArchiveDao(),
        database.historyGroupDao(),
        database.userCategoryOverrideDao()
    )
    private val documentsSyncManager: DocumentsSyncManager = DocumentsSyncManager(application)
    private val workspacePreferences: WorkspacePreferences = WorkspacePreferences(application)

    private fun isAppTurkish(): Boolean = AppLocale.isTurkish(getApplication<Application>())
    private fun appStr(@StringRes resId: Int, vararg args: Any): String =
        getApplication<Application>().getString(resId, *args)

    private val tokenIdGen = AtomicLong(1L)
    private val sessionIdGen = AtomicLong(1L)
    private var currentSessionId: Long = sessionIdGen.getAndIncrement()
    private val sessionHistoryIds = ConcurrentHashMap<Long, Long>()
    private val historySyncMutex = Mutex()
    private val labelArchiveMutex = Mutex()
    private val archivedTokenLabelKeys = ConcurrentHashMap<String, String>()
    private var pendingLabelArchiveJob: Job? = null
    private var pendingLabelSnapshot: PendingLabelRecord? = null
    private var pendingTypingSyncJob: Job? = null
    private var pendingTypingSyncSnapshot: Triple<Long, List<ExprToken>, String?>? = null
    private var pendingDraftPersistJob: Job? = null
    @Volatile
    private var lastEvaluatedSnapshotTokens: List<ExprToken> = emptyList()
    @Volatile
    private var lastAnswerCanonical: String = "0"
    @Volatile
    private var lastAnswerExact: BigDecimal? = null
    @Volatile
    private var lastAnswerRational: BigRational? = null
    @Volatile
    private var lastAnswerApprox: Boolean = false
    private var lastClearedSnapshot: ClearedDraftSnapshot? = null

    private data class ClearedDraftSnapshot(
        val tokens: List<ExprToken>,
        val justEvaluated: Boolean,
        val linkedHistoryId: Long?,
        val evaluatedSnapshotTokens: List<ExprToken> = emptyList()
    )

    private data class PendingLabelRecord(
        val tokenKey: String,
        val label: String,
        val canonicalAmount: String,
        val detailNote: String
    )

    private val _uiState = MutableStateFlow(buildInitialUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    private fun reindexToken(token: ExprToken): ExprToken = when (token) {
        is ExprToken.NumberToken -> token.copy(id = nextId())
        is ExprToken.OperatorToken -> token.copy(id = nextId())
        is ExprToken.ParenToken -> token.copy(id = nextId())
        is ExprToken.FunctionToken -> token.copy(id = nextId())
        is ExprToken.ConstantToken -> token.copy(id = nextId())
    }

    private fun buildInitialUiState(): CalculatorUiState {
        val saved = workspacePreferences.load()
        val restoredTokens = if (saved.calcTokensJson.isNotBlank()) {
            BackupJsonCodec.decodeTokens(saved.calcTokensJson).map(::reindexToken)
        } else {
            emptyList()
        }
        val restoredLiveResult = if (restoredTokens.isEmpty()) {
            EvalResult.Empty
        } else {
            MathEngine.evaluate(restoredTokens, allowIncompletePreview = true)
        }
        if (restoredLiveResult is EvalResult.Success) {
            lastAnswerCanonical = restoredLiveResult.canonical
            lastAnswerExact = restoredLiveResult.value
            lastAnswerRational = restoredLiveResult.exactRational
            lastAnswerApprox = restoredLiveResult.isApproximate
        }
        val tr = isAppTurkish()
        val propResult = when (saved.proportionSolveTarget) {
            ProportionSolveTarget.SOLVE_X -> DeskMathCalculators.solveProportion(
                saved.proportionMode, saved.propA, saved.propB, saved.propC, isTurkish = tr
            )
            ProportionSolveTarget.SOLVE_C -> DeskMathCalculators.solveProportionForC(
                saved.proportionMode, saved.propA, saved.propB, saved.propX, isTurkish = tr
            )
        }
        val resolvedPropC = if (saved.proportionSolveTarget == ProportionSolveTarget.SOLVE_C) {
            if (propResult.isValid) propResult.canonicalX else ""
        } else {
            saved.propC
        }
        val resolvedPropX = if (saved.proportionSolveTarget == ProportionSolveTarget.SOLVE_X) {
            if (propResult.isValid) propResult.canonicalX else ""
        } else {
            saved.propX
        }
        val dlResult = DeskMathCalculators.calculateDownload(
            saved.dlTotalSize,
            saved.dlSizeUnit,
            saved.dlDownloaded,
            saved.dlSpeed,
            saved.dlSpeedUnit,
            isTurkish = tr
        )
        val safeUpUnitA = if (saved.upUnitA.category == saved.upCategory) saved.upUnitA else saved.upCategory.defaultUnit()
        val safeUpUnitB = if (saved.upUnitB.category == saved.upCategory) saved.upUnitB else saved.upCategory.defaultUnit()
        val upResult = DeskMathCalculators.compareUnitPrices(
            category = saved.upCategory,
            rawQtyA = saved.upQtyA,
            unitA = safeUpUnitA,
            rawPriceA = saved.upPriceA,
            rawQtyB = saved.upQtyB,
            unitB = safeUpUnitB,
            rawPriceB = saved.upPriceB,
            isTurkish = tr
        )
        val restoredClearedTokens = if (saved.clearedTokensJson.isNotBlank()) {
            BackupJsonCodec.decodeTokens(saved.clearedTokensJson).map(::reindexToken)
        } else {
            emptyList()
        }
        if (restoredClearedTokens.isNotEmpty()) {
            lastClearedSnapshot = ClearedDraftSnapshot(
                tokens = restoredClearedTokens,
                justEvaluated = saved.clearedJustEvaluated,
                linkedHistoryId = null
            )
        }
        val restoredHasAns = restoredLiveResult is EvalResult.Success &&
            restoredLiveResult.canonical.isNotBlank() &&
            restoredLiveResult.canonical != "0"
        return CalculatorUiState(
            tokens = restoredTokens,
            liveResult = restoredLiveResult,
            justEvaluated = saved.calcJustEvaluated && restoredTokens.isNotEmpty(),
            cursor = null,
            canUndoClear = lastClearedSnapshot != null,
            layoutMode = saved.layoutMode,
            fingerAnimationEnabled = saved.fingerAnimationEnabled,
            hasAnsMemory = restoredHasAns,
            proportionMode = saved.proportionMode,
            proportionSolveTarget = saved.proportionSolveTarget,
            propA = saved.propA,
            propB = saved.propB,
            propC = resolvedPropC,
            propX = resolvedPropX,
            proportionResult = propResult,
            dlTotalSize = saved.dlTotalSize,
            dlSizeUnit = saved.dlSizeUnit,
            dlDownloaded = saved.dlDownloaded,
            dlSpeed = saved.dlSpeed,
            dlSpeedUnit = saved.dlSpeedUnit,
            downloadResult = dlResult,
            upCategory = saved.upCategory,
            upQtyA = saved.upQtyA,
            upUnitA = safeUpUnitA,
            upPriceA = saved.upPriceA,
            upQtyB = saved.upQtyB,
            upUnitB = safeUpUnitB,
            upPriceB = saved.upPriceB,
            unitPriceResult = upResult
        )
    }

    private fun persistCalculatorDraft(immediate: Boolean = false) {
        val current = _uiState.value
        val tokensSnapshot = current.tokens
        val justEvaluatedSnapshot = current.justEvaluated
        pendingDraftPersistJob?.cancel()
        pendingDraftPersistJob = viewModelScope.launch(Dispatchers.IO) {
            if (!immediate) {
                delay(180L)
            }
            workspacePreferences.saveCalculatorDraft(tokensSnapshot, justEvaluatedSnapshot)
        }
    }

    override fun onCleared() {
        pendingDraftPersistJob?.cancel()
        pendingDraftPersistJob = null
        val current = _uiState.value
        workspacePreferences.saveCalculatorDraft(current.tokens, current.justEvaluated)
        super.onCleared()
    }

    @OptIn(FlowPreview::class)
    private val searchQueryFlow = _uiState
        .map { it.historySearchQuery.trim() }
        .distinctUntilChanged()
        .debounce { query -> if (query.isEmpty()) 0L else 120L }

    private val dateFilterFlow = _uiState
        .map { it.historyDateFilter }
        .distinctUntilChanged()

    private val selectedGroupUuidFlow = _uiState
        .map { it.selectedGroupUuid }
        .distinctUntilChanged()

    // Progressive windowing limits keep History & Deleted modals instantaneous even at 10,000+ entries
    private val _historyVisibleLimit = MutableStateFlow(HISTORY_PAGE_SIZE)
    private val _deletedVisibleLimit = MutableStateFlow(DELETED_PAGE_SIZE)

    fun loadMoreHistory() {
        _historyVisibleLimit.update { (it + HISTORY_PAGE_SIZE).coerceAtMost(Int.MAX_VALUE / 2) }
    }

    fun loadMoreDeleted() {
        _deletedVisibleLimit.update { (it + DELETED_PAGE_SIZE).coerceAtMost(Int.MAX_VALUE / 2) }
    }

    val allActiveHistoryEntries: StateFlow<List<HistoryEntity>> =
        repository.activeHistory.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val availableHistoryYears: StateFlow<List<Int>> =
        repository.activeHistory
            .map { entries ->
                val cal = Calendar.getInstance()
                val currentYear = cal.get(Calendar.YEAR)
                val entryYears = entries.map { entry ->
                    cal.timeInMillis = entry.createdAtMillis
                    cal.get(Calendar.YEAR)
                }
                HistoryDateFilter.buildAvailableYears(
                    currentSystemYear = currentYear,
                    entryYears = entryYears
                )
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = HistoryDateFilter.buildAvailableYears()
            )

    val historyEntries: StateFlow<List<HistoryEntity>> =
        combine(
            repository.activeHistory,
            searchQueryFlow,
            dateFilterFlow
        ) { active, q, dateFilter ->
            if (q.isEmpty() && !dateFilter.isActive) {
                active
            } else {
                val cal = Calendar.getInstance()
                active.filter { item ->
                    dateFilter.matchesTimestamp(item.createdAtMillis, cal) &&
                        (q.isEmpty() || matchesHistorySearch(item, q))
                }
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val historyGroupSummaries: StateFlow<List<HistoryGroupSummary>> =
        combine(
            repository.activeGroups,
            repository.activeGroupItems,
            repository.activeHistory,
            searchQueryFlow,
            dateFilterFlow
        ) { groups, items, activeEntries, q, dateFilter ->
            buildHistoryGroupSummaries(groups, items, activeEntries, q, dateFilter)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    val entryGroupNamesMap: StateFlow<Map<String, List<String>>> =
        combine(
            repository.activeGroups,
            repository.activeGroupItems
        ) { groups, items ->
            if (groups.isEmpty() || items.isEmpty()) {
                emptyMap()
            } else {
                val nameByUuid = groups.associateBy({ it.uuid }, { it.name })
                val map = LinkedHashMap<String, MutableList<String>>()
                items.forEach { link ->
                    val gName = nameByUuid[link.groupUuid] ?: return@forEach
                    val list = map.getOrPut(link.historyUuid) { mutableListOf() }
                    if (gName !in list) list.add(gName)
                }
                map
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyMap()
            )

    val entryGroupUuidsMap: StateFlow<Map<String, Set<String>>> =
        combine(
            repository.activeGroups,
            repository.activeGroupItems
        ) { groups, items ->
            if (groups.isEmpty() || items.isEmpty()) {
                emptyMap()
            } else {
                val activeUuids = groups.map { it.uuid }.toHashSet()
                val map = LinkedHashMap<String, MutableSet<String>>()
                items.forEach { link ->
                    if (link.groupUuid in activeUuids) {
                        map.getOrPut(link.historyUuid) { LinkedHashSet() }.add(link.groupUuid)
                    }
                }
                map
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyMap()
            )

    val selectedGroupEntries: StateFlow<List<HistoryEntity>> =
        combine(
            repository.activeHistory,
            repository.activeGroupItems,
            selectedGroupUuidFlow,
            searchQueryFlow,
            dateFilterFlow
        ) { activeEntries, items, groupUuid, q, dateFilter ->
            if (groupUuid.isNullOrBlank()) {
                emptyList()
            } else {
                val memberUuids = items.asSequence()
                    .filter { it.groupUuid == groupUuid }
                    .map { it.historyUuid }
                    .toHashSet()
                if (memberUuids.isEmpty()) {
                    emptyList()
                } else {
                    val cal = Calendar.getInstance()
                    activeEntries.filter { entry ->
                        entry.uuid in memberUuids &&
                            dateFilter.matchesTimestamp(entry.createdAtMillis, cal) &&
                            (q.isEmpty() || matchesHistorySearch(entry, q))
                    }
                }
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    private val _isTurkishFlow = MutableStateFlow(isAppTurkish())
    private val _categorizerEngine = MutableStateFlow(NoteCategorizerEngine.EMPTY)
    private val initialDocumentsCheckDone = CompletableDeferred<Unit>()
    private val autoImportMutex = Mutex()
    private val parsedCacheEpoch = AtomicInteger(1)
    private val parsedTokensCacheLock = Any()
    private val parsedTokensCache = object : LinkedHashMap<Long, CachedParsedRecord>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, CachedParsedRecord>?): Boolean {
            return size > PARSED_CACHE_MAX_SIZE
        }
    }
    private var pendingCategorizeJob: Job? = null

    private fun invalidateParsedHistoryCache() {
        parsedCacheEpoch.incrementAndGet()
        synchronized(parsedTokensCacheLock) {
            parsedTokensCache.clear()
        }
    }

    val availableCategories: StateFlow<List<CategoryMeta>> =
        _categorizerEngine
            .map { it.categories }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = CategoryCatalog.DEFAULT_CATEGORIES
            )

    private val userCategoryOverridesFlow: StateFlow<Map<String, String>> =
        repository.activeCategoryOverrides
            .map { list ->
                if (list.isEmpty()) {
                    emptyMap()
                } else {
                    LinkedHashMap<String, String>(list.size).apply {
                        for (item in list) {
                            put(item.normalizedNote, item.categoryId)
                        }
                    }
                }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = emptyMap()
            )

    val learnedOverrideCount: StateFlow<Int> =
        userCategoryOverridesFlow
            .map { it.size }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0
            )

    private val selectedAutoCategoryIdFlow = _uiState
        .map { it.selectedAutoCategoryId }
        .distinctUntilChanged()

    private data class CachedParsedRecord(
        val tokensHash: Int,
        val tokensLen: Int,
        val titleHash: Int,
        val epoch: Int,
        val parsed: ParsedHistoryCacheEntry
    )

    private data class ParsedHistoryCacheEntry(
        val tokens: List<FormattedHistoryToken>,
        val hasAnyTokenLabel: Boolean,
        val detailNotesLine: String,
        val deletedPreviewLine: String,
        val extraSearchBlob: String,
        val primaryCategoryId: String,
        val primaryCategoryEmoji: String,
        val primaryCategoryColorArgb: Long,
        val primaryNoteLabel: String
    )

    private fun resolveCategoryForLabel(
        rawLabel: String,
        savedCategoryId: String,
        isUserOverridden: Boolean,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean
    ): CategoryResult? {
        if (rawLabel.isBlank()) return null
        val normalized = NoteCategorizerNormalizer.normalize(rawLabel)
        if (NoteCategorizerNormalizer.isBlankOrNumericOnly(normalized)) return null
        val learnedId = overrides[normalized]
        if (learnedId != null) {
            return CategoryResult(
                category = engine.categoryForId(learnedId),
                isUserOverridden = true,
                matchedLayer = 0
            )
        }
        if (isUserOverridden && savedCategoryId.isNotEmpty()) {
            return CategoryResult(
                category = engine.categoryForId(savedCategoryId),
                isUserOverridden = true,
                matchedLayer = 0
            )
        }
        val activeLang = if (isTurkish) "tr" else "en"
        return engine.categorizeOrNull(rawLabel, activeLang, overrides)
    }

    private fun getOrParseHistoryCache(
        entry: HistoryEntity,
        engine: NoteCategorizerEngine = _categorizerEngine.value,
        overrides: Map<String, String> = userCategoryOverridesFlow.value,
        isTurkish: Boolean = _isTurkishFlow.value
    ): ParsedHistoryCacheEntry {
        if (entry.category != HistoryCategory.CALC || entry.tokensJson.length <= 2) {
            return ParsedHistoryCacheEntry(
                tokens = emptyList(),
                hasAnyTokenLabel = false,
                detailNotesLine = "",
                deletedPreviewLine = entry.expressionPreview,
                extraSearchBlob = "",
                primaryCategoryId = "",
                primaryCategoryEmoji = "",
                primaryCategoryColorArgb = 0L,
                primaryNoteLabel = ""
            )
        }
        val tokensHash = entry.tokensJson.hashCode()
        val tokensLen = entry.tokensJson.length
        val titleHash = entry.title.hashCode()
        val epoch = parsedCacheEpoch.get()
        synchronized(parsedTokensCacheLock) {
            val cached = parsedTokensCache[entry.id]
            if (cached != null &&
                cached.tokensHash == tokensHash &&
                cached.tokensLen == tokensLen &&
                cached.titleHash == titleHash &&
                cached.epoch == epoch
            ) {
                return cached.parsed
            }
        }
        val decoded = BackupJsonCodec.decodeTokens(entry.tokensJson)
        val formatted = ArrayList<FormattedHistoryToken>(decoded.size)
        var hasLabel = false
        var bestPrimaryCat: CategoryMeta? = null
        var bestPrimaryLabel = ""
        val details = StringBuilder()
        val preview = StringBuilder()
        val searchBlob = StringBuilder()
        for (idx in decoded.indices) {
            when (val tok = decoded[idx]) {
                is ExprToken.NumberToken -> {
                    val pretty = NumberFormatter.formatCanonicalForDisplay(tok.rawValue)
                    val catRes = if (tok.label.isNotBlank()) {
                        hasLabel = true
                        resolveCategoryForLabel(
                            rawLabel = tok.label,
                            savedCategoryId = tok.categoryId,
                            isUserOverridden = tok.isUserOverridden,
                            engine = engine,
                            overrides = overrides,
                            isTurkish = isTurkish
                        )
                    } else {
                        null
                    }
                    val catMeta = catRes?.category
                    if (catMeta != null) {
                        if (bestPrimaryCat == null || catMeta.priority > bestPrimaryCat.priority) {
                            bestPrimaryCat = catMeta
                            bestPrimaryLabel = tok.label.trim()
                        }
                        searchBlob.append(' ').append(catMeta.nameTr).append(' ').append(catMeta.nameEn)
                    }
                    if (tok.label.isNotBlank()) {
                        searchBlob.append(' ').append(tok.label)
                    }
                    if (tok.detailNote.isNotBlank()) {
                        searchBlob.append(' ').append(tok.detailNote)
                    }
                    if (tok.rawValue.isNotBlank()) {
                        searchBlob.append(' ').append(tok.rawValue)
                    }
                    formatted.add(
                        FormattedHistoryToken.NumberItem(
                            formattedValue = pretty,
                            label = tok.label,
                            categoryId = catMeta?.id.orEmpty(),
                            categoryEmoji = catMeta?.emoji.orEmpty()
                        )
                    )
                    if (tok.detailNote.isNotBlank()) {
                        if (details.isNotEmpty()) details.append(" · ")
                        val prefix = tok.label.ifBlank { pretty }
                        details.append(prefix).append(": ").append(tok.detailNote)
                    }
                    if (preview.isNotEmpty()) preview.append(' ')
                    if (tok.label.isNotBlank()) {
                        preview.append(tok.label).append(": ").append(pretty)
                    } else {
                        preview.append(pretty)
                    }
                }
                is ExprToken.OperatorToken -> {
                    formatted.add(FormattedHistoryToken.OperatorItem(tok.op.symbol))
                    if (preview.isNotEmpty()) preview.append(' ')
                    preview.append(tok.op.symbol)
                }
                is ExprToken.ParenToken -> {
                    val sym = if (tok.isOpen) "(" else ")"
                    formatted.add(FormattedHistoryToken.ParenItem(sym))
                    if (preview.isNotEmpty()) preview.append(' ')
                    preview.append(sym)
                }
                is ExprToken.FunctionToken -> {
                    formatted.add(FormattedHistoryToken.OperatorItem(tok.func.symbol))
                    if (preview.isNotEmpty()) preview.append(' ')
                    preview.append(tok.func.symbol)
                }
                is ExprToken.ConstantToken -> {
                    formatted.add(FormattedHistoryToken.OperatorItem(tok.constant.symbol))
                    if (preview.isNotEmpty()) preview.append(' ')
                    preview.append(tok.constant.symbol)
                }
            }
        }
        // Fallback: if entry has a custom title (e.g. from '=' annotation) but no labeled token
        if (bestPrimaryCat == null && entry.title.isNotBlank() &&
            entry.title != "Hesaplama" && entry.title != "Calculation"
        ) {
            val titleCat = resolveCategoryForLabel(
                rawLabel = entry.title,
                savedCategoryId = "",
                isUserOverridden = false,
                engine = engine,
                overrides = overrides,
                isTurkish = isTurkish
            )?.category
            if (titleCat != null) {
                bestPrimaryCat = titleCat
                bestPrimaryLabel = entry.title.trim()
                searchBlob.append(' ').append(titleCat.nameTr).append(' ').append(titleCat.nameEn)
            }
        }
        val built = ParsedHistoryCacheEntry(
            tokens = formatted,
            hasAnyTokenLabel = hasLabel,
            detailNotesLine = details.toString(),
            deletedPreviewLine = if (preview.isNotEmpty()) preview.toString() else entry.expressionPreview,
            extraSearchBlob = searchBlob.toString(),
            primaryCategoryId = bestPrimaryCat?.id.orEmpty(),
            primaryCategoryEmoji = bestPrimaryCat?.emoji.orEmpty(),
            primaryCategoryColorArgb = bestPrimaryCat?.colorArgb ?: 0L,
            primaryNoteLabel = bestPrimaryLabel
        )
        synchronized(parsedTokensCacheLock) {
            parsedTokensCache[entry.id] = CachedParsedRecord(
                tokensHash = tokensHash,
                tokensLen = tokensLen,
                titleHash = titleHash,
                epoch = epoch,
                parsed = built
            )
        }
        return built
    }

    private fun buildHistoryCardModel(
        entry: HistoryEntity,
        groupNames: List<String>,
        isTurkish: Boolean,
        engine: NoteCategorizerEngine = _categorizerEngine.value,
        overrides: Map<String, String> = userCategoryOverridesFlow.value
    ): HistoryCardUiModel {
        val parsed = getOrParseHistoryCache(entry, engine, overrides, isTurkish)
        val fmt = if (isTurkish) CardDateFormatTr.get()!! else CardDateFormatEn.get()!!
        val dateLabel = fmt.format(Date(entry.createdAtMillis))
        val groupBadge = when {
            groupNames.isEmpty() -> ""
            groupNames.size == 1 -> groupNames.first()
            else -> "${groupNames.first()} +${groupNames.size - 1}"
        }
        return HistoryCardUiModel(
            entry = entry,
            dateLabel = dateLabel,
            groupBadgeText = groupBadge,
            hasGroups = groupNames.isNotEmpty(),
            tokens = parsed.tokens,
            hasAnyTokenLabel = parsed.hasAnyTokenLabel,
            detailNotesLine = parsed.detailNotesLine,
            primaryCategoryId = parsed.primaryCategoryId,
            primaryCategoryEmoji = parsed.primaryCategoryEmoji,
            primaryCategoryColorArgb = parsed.primaryCategoryColorArgb,
            primaryNoteLabel = parsed.primaryNoteLabel
        )
    }

    private fun buildDeletedCardModel(
        entry: HistoryEntity,
        isTurkish: Boolean
    ): DeletedHistoryCardUiModel {
        val parsed = getOrParseHistoryCache(entry, isTurkish = isTurkish)
        val fmt = if (isTurkish) CardDateFormatTr.get()!! else CardDateFormatEn.get()!!
        val createdLabel = fmt.format(Date(entry.createdAtMillis))
        val deletedLabel = entry.deletedAtMillis?.let { fmt.format(Date(it)) }
        return DeletedHistoryCardUiModel(
            entry = entry,
            createdLabel = createdLabel,
            deletedLabel = deletedLabel,
            previewLine = parsed.deletedPreviewLine
        )
    }

    val historyCardModels: StateFlow<ImmutableListBox<HistoryCardUiModel>> =
        combine(
            historyEntries,
            _historyVisibleLimit,
            entryGroupNamesMap,
            _isTurkishFlow,
            _categorizerEngine,
            userCategoryOverridesFlow
        ) { args ->
            @Suppress("UNCHECKED_CAST")
            val entries = args[0] as List<HistoryEntity>
            val limit = args[1] as Int
            @Suppress("UNCHECKED_CAST")
            val groupMap = args[2] as Map<String, List<String>>
            val isTr = args[3] as Boolean
            val engine = args[4] as NoteCategorizerEngine
            @Suppress("UNCHECKED_CAST")
            val overrides = args[5] as Map<String, String>
            val windowSize = minOf(entries.size, limit)
            val result = ArrayList<HistoryCardUiModel>(windowSize)
            for (i in 0 until windowSize) {
                val entry = entries[i]
                result.add(buildHistoryCardModel(entry, groupMap[entry.uuid].orEmpty(), isTr, engine, overrides))
            }
            ImmutableListBox(result)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ImmutableListBox()
            )

    val hasMoreHistoryEntries: StateFlow<Boolean> =
        combine(historyEntries, _historyVisibleLimit) { entries, limit ->
            entries.size > limit
        }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false
            )

    val selectedGroupCardModels: StateFlow<ImmutableListBox<HistoryCardUiModel>> =
        combine(
            selectedGroupEntries,
            _isTurkishFlow,
            _categorizerEngine,
            userCategoryOverridesFlow
        ) { entries, isTr, engine, overrides ->
            ImmutableListBox(
                entries.map { entry ->
                    buildHistoryCardModel(entry, emptyList(), isTr, engine, overrides)
                }
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ImmutableListBox()
            )

    val autoCategorySummariesBox: StateFlow<ImmutableListBox<AutoCategorySummary>> =
        combine(
            historyEntries,
            _isTurkishFlow,
            _categorizerEngine,
            userCategoryOverridesFlow
        ) { entries, isTr, engine, overrides ->
            ImmutableListBox(buildAutoCategorySummaries(entries, isTr, engine, overrides))
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ImmutableListBox()
            )

    val selectedAutoCategoryCardModels: StateFlow<ImmutableListBox<HistoryCardUiModel>> =
        combine(
            historyEntries,
            selectedAutoCategoryIdFlow,
            entryGroupNamesMap,
            _isTurkishFlow,
            _categorizerEngine,
            userCategoryOverridesFlow
        ) { args ->
            @Suppress("UNCHECKED_CAST")
            val entries = args[0] as List<HistoryEntity>
            val selectedCatId = args[1] as String?
            @Suppress("UNCHECKED_CAST")
            val groupMap = args[2] as Map<String, List<String>>
            val isTr = args[3] as Boolean
            val engine = args[4] as NoteCategorizerEngine
            @Suppress("UNCHECKED_CAST")
            val overrides = args[5] as Map<String, String>
            if (selectedCatId.isNullOrBlank()) {
                ImmutableListBox()
            } else {
                val matched = ArrayList<HistoryCardUiModel>()
                for (entry in entries) {
                    val model = buildHistoryCardModel(entry, groupMap[entry.uuid].orEmpty(), isTr, engine, overrides)
                    val hasMatchingToken = model.tokens.any { tok ->
                        tok is FormattedHistoryToken.NumberItem && tok.categoryId == selectedCatId
                    }
                    if (hasMatchingToken || model.primaryCategoryId == selectedCatId) {
                        matched.add(model)
                    }
                }
                ImmutableListBox(matched)
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ImmutableListBox()
            )

    val historyGroupSummariesBox: StateFlow<ImmutableListBox<HistoryGroupSummary>> =
        historyGroupSummaries
            .map { ImmutableListBox(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ImmutableListBox()
            )

    val deletedHistoryEntries: StateFlow<List<HistoryEntity>> =
        repository.deletedHistory.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val deletedHistoryCardModels: StateFlow<ImmutableListBox<DeletedHistoryCardUiModel>> =
        combine(
            repository.deletedHistory,
            _deletedVisibleLimit,
            _isTurkishFlow
        ) { entries, limit, isTr ->
            val windowSize = minOf(entries.size, limit)
            val result = ArrayList<DeletedHistoryCardUiModel>(windowSize)
            for (i in 0 until windowSize) {
                result.add(buildDeletedCardModel(entries[i], isTr))
            }
            ImmutableListBox(result)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = ImmutableListBox()
            )

    val hasMoreDeletedEntries: StateFlow<Boolean> =
        combine(repository.deletedHistoryCount, _deletedVisibleLimit) { totalCount, limit ->
            totalCount > limit
        }
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = false
            )

    val deletedHistoryCount: StateFlow<Int> =
        repository.deletedHistoryCount
            .distinctUntilChanged()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0
            )

    val totalHistoryCount: StateFlow<Int> = repository.activeHistory
        .map { it.size }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    /**
     * Combines the undeletable `label_archive` table with live BigDecimal spending totals
     * and offline auto-categorized emojis/colors across active `calculation_history` records.
     */
    val labelArchiveItems: StateFlow<List<LabelArchiveSummary>> =
        combine(
            repository.allLabels,
            repository.activeHistory,
            _categorizerEngine,
            userCategoryOverridesFlow,
            _isTurkishFlow
        ) { archivedLabels, activeEntries, engine, overrides, isTr ->
            buildLabelArchiveSummaries(archivedLabels, activeEntries, engine, overrides, isTr)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    init {
        // Load modular JSON dictionary packs asynchronously on Dispatchers.Default (0ms UI thread block)
        viewModelScope.launch(Dispatchers.Default) {
            val loaded = NoteCategorizerLoader.loadFromAssets(getApplication<Application>())
            _categorizerEngine.value = loaded
            invalidateParsedHistoryCache()
            refreshActiveTokenCategories(loaded, userCategoryOverridesFlow.value, _isTurkishFlow.value)
        }
        // Keep active LCD token categories synchronized whenever learned overrides change
        viewModelScope.launch(Dispatchers.Default) {
            userCategoryOverridesFlow.collectLatest { overrides ->
                invalidateParsedHistoryCache()
                refreshActiveTokenCategories(_categorizerEngine.value, overrides, _isTurkishFlow.value)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // First auto-discover & merge the most recent ledger .txt in Documents/
                // BEFORE write-sync starts, so an external or post-reinstall ledger is never overwritten.
                performAutoImportLatestDocumentsLedger(notifyIfImported = false)
                repository.backfillLabelsFromHistory()
            } finally {
                initialDocumentsCheckDone.complete(Unit)
            }
        }
        // Continuous zero-permission auto-sync to single Documents/NotluHesap_Gecmis.txt file
        viewModelScope.launch {
            initialDocumentsCheckDone.await()
            combine(
                repository.allHistory,
                repository.allLabels,
                repository.activeGroups,
                repository.activeGroupItems
            ) { entries, labels, groups, groupItems ->
                SyncPayload(entries, labels, groups, groupItems)
            }.collectLatest { payload ->
                if (payload.entries.isEmpty() && payload.labels.isEmpty() && payload.groups.isEmpty()) {
                    return@collectLatest
                }
                val totalCount = payload.entries.size
                val adaptiveDelayMs = when {
                    totalCount > 1000 -> 1500L
                    totalCount > 200 -> 900L
                    else -> 450L
                }
                delay(adaptiveDelayMs)
                val readableText = withContext(Dispatchers.Default) {
                    HistoryTextCodec.encodeLedgerText(
                        entries = payload.entries,
                        labels = payload.labels,
                        isTurkish = isAppTurkish(),
                        groups = payload.groups,
                        groupItems = payload.groupItems
                    )
                }
                val result = withContext(Dispatchers.IO) {
                    documentsSyncManager.syncLedgerText(readableText)
                }
                when (result) {
                    is DocumentSyncResult.Success -> {
                        _uiState.update {
                            it.copy(
                                documentSyncLocation = result.locationLabel,
                                lastDocumentSyncMillis = result.syncedAtMillis
                            )
                        }
                    }
                    is DocumentSyncResult.Failure -> Unit
                }
            }
        }
    }

    private fun refreshActiveTokenCategories(
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean
    ) {
        _uiState.update { state ->
            if (state.tokens.isEmpty()) return@update state
            var changed = false
            val updated = state.tokens.map { tok ->
                if (tok is ExprToken.NumberToken && tok.label.isNotBlank()) {
                    val res = resolveCategoryForLabel(
                        rawLabel = tok.label,
                        savedCategoryId = tok.categoryId,
                        isUserOverridden = tok.isUserOverridden,
                        engine = engine,
                        overrides = overrides,
                        isTurkish = isTurkish
                    )
                    val nextId = res?.category?.id.orEmpty()
                    val nextOverridden = res?.isUserOverridden ?: false
                    if (tok.categoryId != nextId || tok.isUserOverridden != nextOverridden) {
                        changed = true
                        tok.copy(categoryId = nextId, isUserOverridden = nextOverridden)
                    } else {
                        tok
                    }
                } else {
                    tok
                }
            }
            if (changed) state.copy(tokens = updated) else state
        }
    }

    /**
     * Automatically checks `Documents/` for a newer or externally updated `NotluHesap_Gecmis*.txt`
     * file and merges any unseen records/groups/labels cleanly without user intervention.
     */
    fun checkLatestDocumentsBackup(notifyIfImported: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            initialDocumentsCheckDone.await()
            performAutoImportLatestDocumentsLedger(notifyIfImported = notifyIfImported)
        }
    }

    /**
     * Imports a user-selected backup `.txt` / `.json` file (e.g. from SAF `Documents/` picker
     * after an offline APK uninstall + reinstall on Android 11+) and remembers its URI for future checks.
     */
    fun importBackupFromText(rawContent: String, sourceUri: Uri? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            autoImportMutex.withLock {
                runCatching {
                    val summary = repository.importBackupAutoDetect(rawContent)
                    repository.backfillLabelsFromHistory()
                    if (sourceUri != null && (summary.importedCount > 0 || summary.skippedDuplicates > 0)) {
                        documentsSyncManager.rememberSafBackupUri(sourceUri)
                    }
                    if (summary.importedCount > 0) {
                        documentsSyncManager.markImportedHash(DocumentsSyncManager.computeContentHash(rawContent))
                        showBanner(appStr(R.string.status_imported_only, summary.importedCount))
                    } else if (summary.skippedDuplicates > 0) {
                        showBanner(appStr(R.string.status_imported_only, summary.skippedDuplicates))
                    } else {
                        showBanner(appStr(R.string.status_invalid_format))
                    }
                }.onFailure {
                    showBanner(appStr(R.string.status_invalid_format))
                }
            }
        }
    }

    private suspend fun performAutoImportLatestDocumentsLedger(notifyIfImported: Boolean) {
        autoImportMutex.withLock {
            runCatching {
                val latest = documentsSyncManager.readLatestLedgerText()
                val dbHasDataBefore = repository.hasAnyPersistedData()

                // 1. If a readable ledger file exists in Documents/:
                //    - After "Clear Data" (Room DB empty), ALWAYS reload all history/groups/labels from it.
                //    - Otherwise, merge whenever the external file changed since our last sync/import.
                if (latest != null) {
                    val lastSyncedHash = documentsSyncManager.getLastKnownSyncedHash()
                    val lastImportedHash = documentsSyncManager.getLastImportedHash()
                    val shouldImport = !dbHasDataBefore ||
                        (latest.contentHash != lastSyncedHash && latest.contentHash != lastImportedHash)
                    if (shouldImport) {
                        val summary = repository.importBackupAutoDetect(latest.content)
                        repository.backfillLabelsFromHistory()
                        if (summary.importedCount > 0 || summary.skippedDuplicates > 0) {
                            documentsSyncManager.markImportedHash(latest.contentHash)
                        }
                        if (summary.importedCount > 0 && (notifyIfImported || !dbHasDataBefore)) {
                            showBanner(appStr(R.string.status_imported_only, summary.importedCount))
                        }
                    }
                }

                // 2. If Documents/NotluHesap_Gecmis.txt is missing/deleted on app open or resume,
                //    immediately recreate it from the in-app Room database.
                val hasLivePublicFile = documentsSyncManager.hasLiveDocumentsLedgerFile()
                if (!hasLivePublicFile && repository.hasAnyPersistedData()) {
                    val readableText = repository.exportReadableText(isTurkish = isAppTurkish())
                    val result = documentsSyncManager.syncLedgerText(readableText)
                    if (result is DocumentSyncResult.Success) {
                        _uiState.update {
                            it.copy(
                                documentSyncLocation = result.locationLabel,
                                lastDocumentSyncMillis = result.syncedAtMillis
                            )
                        }
                    }
                }
            }
        }
    }

    private data class SyncPayload(
        val entries: List<HistoryEntity>,
        val labels: List<LabelArchiveEntity>,
        val groups: List<HistoryGroupEntity>,
        val groupItems: List<HistoryGroupItemEntity>
    )

    private fun matchesHistorySearch(item: HistoryEntity, query: String): Boolean {
        if (item.title.contains(query, ignoreCase = true) ||
            item.expressionPreview.contains(query, ignoreCase = true) ||
            item.displayResult.contains(query, ignoreCase = true) ||
            item.canonicalResult.contains(query, ignoreCase = true)
        ) {
            return true
        }
        if (item.category == HistoryCategory.CALC && item.tokensJson.length > 2) {
            val parsed = getOrParseHistoryCache(item)
            if (parsed.extraSearchBlob.contains(query, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private fun buildAutoCategorySummaries(
        entries: List<HistoryEntity>,
        isTurkish: Boolean,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>
    ): List<AutoCategorySummary> {
        if (entries.isEmpty()) return emptyList()
        data class MutableCatAgg(
            val category: CategoryMeta,
            val entryUuids: HashSet<String> = HashSet(),
            var totalSum: BigDecimal = BigDecimal.ZERO,
            var hasNumeric: Boolean = false,
            var latestMillis: Long = Long.MIN_VALUE,
            var latestPreview: String = ""
        )

        val map = LinkedHashMap<String, MutableCatAgg>()

        fun accumulate(
            cat: CategoryMeta,
            entry: HistoryEntity,
            canonicalAmount: String,
            previewText: String
        ) {
            val agg = map.getOrPut(cat.id) { MutableCatAgg(cat) }
            agg.entryUuids.add(entry.uuid)
            if (entry.createdAtMillis > agg.latestMillis) {
                agg.latestMillis = entry.createdAtMillis
                agg.latestPreview = previewText
            }
            val bd = canonicalAmount.toBigDecimalOrNull()
            if (bd != null && NumberFormatter.isWithinExponentBounds(bd)) {
                val nextSum = agg.totalSum.add(bd, LABEL_SUM_MC)
                if (NumberFormatter.isWithinExponentBounds(nextSum)) {
                    agg.totalSum = nextSum
                    agg.hasNumeric = true
                }
            }
        }

        for (entry in entries) {
            if (entry.category != HistoryCategory.CALC) continue
            val decoded = BackupJsonCodec.decodeTokens(entry.tokensJson)
            var foundLabeledToken = false
            for (tok in decoded) {
                if (tok is ExprToken.NumberToken && tok.label.isNotBlank()) {
                    val cat = resolveCategoryForLabel(
                        rawLabel = tok.label,
                        savedCategoryId = tok.categoryId,
                        isUserOverridden = tok.isUserOverridden,
                        engine = engine,
                        overrides = overrides,
                        isTurkish = isTurkish
                    )?.category ?: continue
                    foundLabeledToken = true
                    val pretty = NumberFormatter.formatCanonicalForDisplay(tok.rawValue)
                    accumulate(cat, entry, tok.rawValue, "${tok.label} · $pretty")
                }
            }
            if (!foundLabeledToken && entry.title.isNotBlank() &&
                entry.title != "Hesaplama" && entry.title != "Calculation"
            ) {
                val cat = resolveCategoryForLabel(
                    rawLabel = entry.title,
                    savedCategoryId = "",
                    isUserOverridden = false,
                    engine = engine,
                    overrides = overrides,
                    isTurkish = isTurkish
                )?.category
                if (cat != null) {
                    accumulate(cat, entry, entry.canonicalResult, "${entry.title} = ${entry.displayResult}")
                }
            }
        }

        return map.values.map { agg ->
            AutoCategorySummary(
                category = agg.category,
                noteCount = agg.entryUuids.size,
                totalCanonicalAmount = if (agg.hasNumeric) NumberFormatter.toCanonical(agg.totalSum) else "",
                latestNotePreview = agg.latestPreview,
                latestActivityMillis = if (agg.latestMillis == Long.MIN_VALUE) 0L else agg.latestMillis
            )
        }.sortedWith(
            compareByDescending<AutoCategorySummary> { it.noteCount }
                .thenByDescending { it.latestActivityMillis }
        )
    }

    private fun buildHistoryGroupSummaries(
        groups: List<HistoryGroupEntity>,
        items: List<HistoryGroupItemEntity>,
        activeEntries: List<HistoryEntity>,
        query: String,
        dateFilter: HistoryDateFilter
    ): List<HistoryGroupSummary> {
        if (groups.isEmpty()) return emptyList()
        val entryByUuid = activeEntries.associateBy { it.uuid }
        val itemsByGroup = items.groupBy { it.groupUuid }
        val result = ArrayList<HistoryGroupSummary>(groups.size)

        for (group in groups) {
            val links = itemsByGroup[group.uuid].orEmpty()
            val members = ArrayList<HistoryEntity>(links.size)
            val memberUuids = LinkedHashSet<String>(links.size)
            for (link in links) {
                val entry = entryByUuid[link.historyUuid]
                if (entry != null) {
                    members.add(entry)
                    memberUuids.add(entry.uuid)
                }
            }
            val cal = if (dateFilter.isActive) Calendar.getInstance() else null
            if (dateFilter.isActive && cal != null) {
                val hasDateMatch = members.any { dateFilter.matchesTimestamp(it.createdAtMillis, cal) } ||
                    (members.isEmpty() && dateFilter.matchesTimestamp(group.createdAtMillis, cal))
                if (!hasDateMatch) continue
            }
            if (query.isNotEmpty()) {
                val groupMatches = group.name.contains(query, ignoreCase = true) ||
                    members.any {
                        (!dateFilter.isActive || cal == null || dateFilter.matchesTimestamp(it.createdAtMillis, cal)) &&
                            matchesHistorySearch(it, query)
                    }
                if (!groupMatches) continue
            }

            var sum = BigDecimal.ZERO
            var hasNumeric = false
            var latestMillis = group.createdAtMillis
            var latestPreview = ""
            var latestEntryTime = Long.MIN_VALUE

            for (entry in members) {
                if (entry.createdAtMillis > latestMillis) {
                    latestMillis = entry.createdAtMillis
                }
                if (entry.createdAtMillis > latestEntryTime) {
                    latestEntryTime = entry.createdAtMillis
                    latestPreview = if (entry.title.isNotBlank() &&
                        entry.title != "Hesaplama" &&
                        entry.title != "Calculation"
                    ) {
                        "${entry.title} = ${entry.displayResult}"
                    } else {
                        "${entry.expressionPreview} = ${entry.displayResult}"
                    }
                }
                if (entry.category != HistoryCategory.DOWNLOAD && entry.canonicalResult.isNotBlank()) {
                    val bd = entry.canonicalResult.toBigDecimalOrNull()
                    if (bd != null && NumberFormatter.isWithinExponentBounds(bd)) {
                        val nextSum = sum.add(bd, LABEL_SUM_MC)
                        if (NumberFormatter.isWithinExponentBounds(nextSum)) {
                            sum = nextSum
                            hasNumeric = true
                        }
                    }
                }
            }

            result.add(
                HistoryGroupSummary(
                    group = group,
                    noteCount = members.size,
                    memberUuids = memberUuids,
                    totalCanonicalAmount = if (hasNumeric) NumberFormatter.toCanonical(sum) else "",
                    latestNotePreview = latestPreview,
                    latestActivityMillis = latestMillis
                )
            )
        }
        return result
    }

    private fun buildLabelArchiveSummaries(
        archivedLabels: List<LabelArchiveEntity>,
        allEntries: List<HistoryEntity>,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean
    ): List<LabelArchiveSummary> {
        data class MutableAgg(
            val normalizedKey: String,
            var displayLabel: String,
            var assignedIconKey: String,
            var countFromHistory: Int = 0,
            var archivedCount: Int = 0,
            var totalSum: BigDecimal = BigDecimal.ZERO,
            var hasNumericAmount: Boolean = false,
            var lastCanonicalAmount: String = "",
            var lastDetailNote: String = "",
            var lastUsedAtMillis: Long = 0L
        )

        val map = LinkedHashMap<String, MutableAgg>()
        archivedLabels.forEach { entity ->
            map[entity.normalizedKey] = MutableAgg(
                normalizedKey = entity.normalizedKey,
                displayLabel = entity.displayLabel,
                assignedIconKey = entity.assignedIconKey,
                archivedCount = entity.usageCount,
                lastCanonicalAmount = entity.lastCanonicalAmount,
                lastDetailNote = entity.lastDetailNote,
                lastUsedAtMillis = entity.lastUsedAtMillis
            )
        }

        // Scan history oldest -> newest so sums and latest values are exact
        allEntries.asReversed().forEach { entry ->
            if (entry.category != HistoryCategory.CALC) return@forEach
            val tokens = BackupJsonCodec.decodeTokens(entry.tokensJson)
            tokens.filterIsInstance<ExprToken.NumberToken>().forEach { token ->
                val cleaned = token.label.trim().replace(WHITESPACE_REGEX, " ")
                if (cleaned.isEmpty()) return@forEach
                val key = LabelArchiveEntity.normalizeKey(cleaned)
                val agg = map.getOrPut(key) {
                    MutableAgg(
                        normalizedKey = key,
                        displayLabel = cleaned,
                        assignedIconKey = ""
                    )
                }
                agg.countFromHistory++
                val bd = token.rawValue.toBigDecimalOrNull()
                if (bd != null && NumberFormatter.isWithinExponentBounds(bd)) {
                    val sum = agg.totalSum.add(bd, LABEL_SUM_MC)
                    if (NumberFormatter.isWithinExponentBounds(sum)) {
                        agg.totalSum = sum
                        agg.hasNumericAmount = true
                    }
                }
                if (entry.createdAtMillis >= agg.lastUsedAtMillis) {
                    agg.displayLabel = cleaned
                    agg.lastUsedAtMillis = entry.createdAtMillis
                    val canonical = NumberFormatter.sanitizeToCanonical(token.rawValue)
                    if (canonical != null) {
                        agg.lastCanonicalAmount = canonical
                    }
                    if (token.detailNote.isNotBlank()) {
                        agg.lastDetailNote = token.detailNote.trim()
                    }
                }
            }
        }

        return map.values.map { agg ->
            val totalStr = if (agg.hasNumericAmount) {
                NumberFormatter.toCanonical(agg.totalSum)
            } else {
                agg.lastCanonicalAmount
            }
            val catRes = resolveCategoryForLabel(
                rawLabel = agg.displayLabel,
                savedCategoryId = agg.assignedIconKey,
                isUserOverridden = false,
                engine = engine,
                overrides = overrides,
                isTurkish = isTurkish
            )
            val catMeta = catRes?.category ?: CategoryCatalog.OTHER
            LabelArchiveSummary(
                normalizedKey = agg.normalizedKey,
                displayLabel = agg.displayLabel,
                assignedIconKey = agg.assignedIconKey,
                categoryId = catMeta.id,
                categoryEmoji = catMeta.emoji,
                categoryColorArgb = catMeta.colorArgb,
                isUserOverridden = catRes?.isUserOverridden ?: false,
                occurrenceCount = maxOf(agg.countFromHistory, agg.archivedCount, 1),
                totalCanonicalAmount = totalStr,
                lastCanonicalAmount = agg.lastCanonicalAmount,
                lastDetailNote = agg.lastDetailNote,
                lastUsedAtMillis = agg.lastUsedAtMillis
            )
        }.sortedByDescending { it.lastUsedAtMillis }
    }

    private fun nextId(): Long = tokenIdGen.getAndIncrement()

    // --- Desk Spatial Navigation & Label Archive Menu ---

    fun setDeskZone(zone: DeskZone) {
        flushPendingLabelArchive()
        flushPendingTypingSync()
        persistCalculatorDraft(immediate = true)
        if (zone == DeskZone.HISTORY_NOTEBOOK) {
            checkLatestDocumentsBackup(notifyIfImported = true)
        }
        _uiState.update { state ->
            val refreshedDl = if (zone == DeskZone.MATH_NOTEBOOK) {
                DeskMathCalculators.calculateDownload(
                    state.dlTotalSize,
                    state.dlSizeUnit,
                    state.dlDownloaded,
                    state.dlSpeed,
                    state.dlSpeedUnit,
                    isTurkish = isAppTurkish()
                )
            } else {
                state.downloadResult
            }
            state.copy(
                activeZone = zone,
                downloadResult = refreshedDl,
                detailTokenId = null,
                editingNoteTokenId = null,
                showLabelArchive = false,
                showDeletedHistory = false,
                showGroupEditorModal = false,
                editingGroupUuid = null,
                preselectedGroupEntryUuid = null,
                assigningEntryUuid = null,
                categoryPickerTarget = null
            )
        }
    }

    fun openLabelArchive() {
        flushPendingLabelArchive()
        _uiState.update {
            it.copy(
                showLabelArchive = true,
                showDeletedHistory = false,
                detailTokenId = null,
                editingNoteTokenId = null
            )
        }
    }

    fun closeLabelArchive() {
        _uiState.update { it.copy(showLabelArchive = false) }
    }

    fun openDeletedHistory() {
        _deletedVisibleLimit.value = DELETED_PAGE_SIZE
        _uiState.update {
            it.copy(
                showDeletedHistory = true,
                showLabelArchive = false,
                detailTokenId = null,
                editingNoteTokenId = null
            )
        }
    }

    fun closeDeletedHistory() {
        _uiState.update { it.copy(showDeletedHistory = false) }
    }

    fun openHistoryFilteredByLabel(label: String) {
        _uiState.update {
            it.copy(
                showLabelArchive = false,
                historySearchQuery = label,
                historyDateFilter = HistoryDateFilter(),
                historyTab = HistoryTab.ALL_NOTES,
                selectedGroupUuid = null,
                activeZone = DeskZone.HISTORY_NOTEBOOK,
                detailTokenId = null,
                editingNoteTokenId = null
            )
        }
    }

    fun toggleLayoutMode() {
        _uiState.update {
            val next = if (it.layoutMode == DisplayLayoutMode.SMART_FLOW) {
                DisplayLayoutMode.LEDGER_LIST
            } else {
                DisplayLayoutMode.SMART_FLOW
            }
            it.copy(layoutMode = next)
        }
        val current = _uiState.value
        workspacePreferences.saveUiPrefs(current.layoutMode, current.fingerAnimationEnabled)
    }

    fun toggleFingerAnimation() {
        _uiState.update { it.copy(fingerAnimationEnabled = !it.fingerAnimationEnabled) }
        val current = _uiState.value
        workspacePreferences.saveUiPrefs(current.layoutMode, current.fingerAnimationEnabled)
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun notifyMessage(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    private fun showBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    // --- Calculator Keypad Input (delegated to pure CalculatorInputReducer) ---

    private fun CalculatorUiState.toReducerState() = CalculatorInputReducer.State(
        tokens = tokens,
        liveResult = liveResult,
        justEvaluated = justEvaluated,
        cursor = cursor,
        angleMode = angleMode
    )

    private fun CalculatorUiState.applyReducerState(reduced: CalculatorInputReducer.State) = copy(
        tokens = reduced.tokens,
        liveResult = reduced.liveResult,
        justEvaluated = reduced.justEvaluated,
        cursor = reduced.cursor,
        angleMode = reduced.angleMode
    )

    private fun startFreshSession() {
        currentSessionId = sessionIdGen.getAndIncrement()
        lastEvaluatedSnapshotTokens = emptyList()
        if (sessionHistoryIds.size > 64) {
            val oldest = sessionHistoryIds.keys.sorted().take(sessionHistoryIds.size - 32)
            oldest.forEach { sessionHistoryIds.remove(it) }
        }
    }

    private fun resolveCanonicalForSync(tokens: List<ExprToken>, fallbackTokenId: Long? = null): String {
        val eval = MathEngine.evaluate(
            tokens = tokens,
            allowIncompletePreview = true,
            angleMode = _uiState.value.angleMode
        )
        if (eval is EvalResult.Success && eval.canonical.isNotBlank()) {
            return eval.canonical
        }
        val fallbackNumber = tokens.filterIsInstance<ExprToken.NumberToken>()
            .firstOrNull { it.id == fallbackTokenId }
            ?: tokens.filterIsInstance<ExprToken.NumberToken>().lastOrNull()
        return fallbackNumber?.rawValue?.let { NumberFormatter.sanitizeToCanonical(it) } ?: "0"
    }

    private fun syncSessionToHistory(
        sessionId: Long,
        tokens: List<ExprToken>,
        canonicalOverride: String? = null,
        fallbackTokenId: Long? = null
    ) {
        if (tokens.isEmpty()) return
        pendingTypingSyncJob?.cancel()
        pendingTypingSyncJob = null
        pendingTypingSyncSnapshot = null
        viewModelScope.launch(Dispatchers.IO) {
            val canonical = canonicalOverride ?: resolveCanonicalForSync(tokens, fallbackTokenId)
            historySyncMutex.withLock {
                val existingId = sessionHistoryIds[sessionId]
                val savedId = repository.upsertCalculation(
                    existingId = existingId,
                    tokens = tokens,
                    canonicalResult = canonical,
                    defaultTitle = appStr(R.string.history_default_title)
                )
                if (savedId != null) {
                    sessionHistoryIds[sessionId] = savedId
                }
            }
        }
    }

    private fun flushPendingTypingSync() {
        pendingTypingSyncJob?.cancel()
        pendingTypingSyncJob = null
        val snapshot = pendingTypingSyncSnapshot ?: return
        pendingTypingSyncSnapshot = null
        val (sessionId, tokens, precomputedCanonical) = snapshot
        if (tokens.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val canonical = precomputedCanonical ?: resolveCanonicalForSync(tokens)
            historySyncMutex.withLock {
                val existingId = sessionHistoryIds[sessionId]
                val savedId = repository.upsertCalculation(
                    existingId = existingId,
                    tokens = tokens,
                    canonicalResult = canonical,
                    defaultTitle = appStr(R.string.history_default_title)
                )
                if (savedId != null) {
                    sessionHistoryIds[sessionId] = savedId
                }
            }
        }
    }

    private fun syncActiveSessionIfLinked(tokens: List<ExprToken>, liveResult: EvalResult = _uiState.value.liveResult) {
        val sessionId = currentSessionId
        if (tokens.isEmpty()) {
            // Never delete an already persisted entry; simply detach to a fresh session.
            if (sessionHistoryIds.containsKey(sessionId)) {
                pendingTypingSyncJob?.cancel()
                pendingTypingSyncJob = null
                pendingTypingSyncSnapshot = null
                startFreshSession()
            }
            return
        }
        if (sessionHistoryIds.containsKey(sessionId)) {
            val precomputedCanonical = (liveResult as? EvalResult.Success)?.canonical
            val snapshot = Triple(sessionId, tokens, precomputedCanonical)
            pendingTypingSyncSnapshot = snapshot
            pendingTypingSyncJob?.cancel()
            pendingTypingSyncJob = viewModelScope.launch(Dispatchers.IO) {
                delay(140L)
                val canonical = precomputedCanonical ?: resolveCanonicalForSync(tokens)
                historySyncMutex.withLock {
                    val existingId = sessionHistoryIds[sessionId]
                    val savedId = repository.upsertCalculation(
                        existingId = existingId,
                        tokens = tokens,
                        canonicalResult = canonical,
                        defaultTitle = appStr(R.string.history_default_title)
                    )
                    if (savedId != null) {
                        sessionHistoryIds[sessionId] = savedId
                    }
                }
                if (pendingTypingSyncSnapshot === snapshot) {
                    pendingTypingSyncSnapshot = null
                }
            }
        }
    }

    fun onMoveCursor(cursor: ExprCursor) {
        if (_uiState.value.editingNoteTokenId != null) {
            _uiState.update { state ->
                state.copy(
                    detailTokenId = null,
                    editingNoteTokenId = null,
                    cursor = null
                )
            }
            return
        }
        if (_uiState.value.justEvaluated) {
            startFreshSession()
        }
        _uiState.update { state ->
            val updated = CalculatorInputReducer.setCursor(state.toReducerState(), cursor)
            state.applyReducerState(updated).copy(
                detailTokenId = null,
                editingNoteTokenId = null
            )
        }
    }

    fun onDigit(digit: String) {
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onDigit(state.toReducerState(), digit, ::nextId))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onDecimalPoint() {
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onDecimalPoint(state.toReducerState(), ::nextId))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onOperator(op: MathOp) {
        flushPendingLabelArchive()
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onOperator(state.toReducerState(), op, ::nextId))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onParenthesis() {
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onParenthesis(state.toReducerState(), ::nextId))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onToggleSign() {
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onToggleSign(state.toReducerState(), ::nextId))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onBackspace() {
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onBackspace(state.toReducerState()))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onRemoveLastToken() {
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onRemoveLastToken(state.toReducerState()))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun setKeypadMode(mode: KeypadMode) {
        _uiState.update { state ->
            if (state.keypadMode == mode) {
                state
            } else {
                state.copy(
                    keypadMode = mode,
                    isSecondMode = if (mode == KeypadMode.STANDARD) false else state.isSecondMode,
                    isHypMode = if (mode == KeypadMode.STANDARD) false else state.isHypMode
                )
            }
        }
    }

    fun toggleSecondMode() {
        _uiState.update { state ->
            state.copy(isSecondMode = !state.isSecondMode)
        }
    }

    fun toggleAngleMode() {
        _uiState.update { state ->
            val nextMode = if (state.angleMode == AngleMode.DEG) AngleMode.RAD else AngleMode.DEG
            state.applyReducerState(CalculatorInputReducer.setAngleMode(state.toReducerState(), nextMode))
        }
    }

    fun toggleHypMode() {
        _uiState.update { state ->
            state.copy(isHypMode = !state.isHypMode)
        }
    }

    fun onScientificFunction(func: MathFunc) {
        flushPendingLabelArchive()
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onFunction(state.toReducerState(), func, ::nextId))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onConstant(constant: MathConst) {
        flushPendingLabelArchive()
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        _uiState.update { state ->
            state.applyReducerState(CalculatorInputReducer.onConstant(state.toReducerState(), constant, ::nextId))
                .copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onAns() {
        flushPendingLabelArchive()
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        val ansCanon = lastAnswerCanonical.ifBlank { "0" }
        _uiState.update { state ->
            state.applyReducerState(
                CalculatorInputReducer.onInsertScientificNumber(
                    state = state.toReducerState(),
                    rawCanonical = ansCanon,
                    nextId = ::nextId,
                    exactValue = lastAnswerExact,
                    exactRational = lastAnswerRational,
                    isApproximate = lastAnswerApprox
                )
            ).copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onRand() {
        flushPendingLabelArchive()
        if (_uiState.value.justEvaluated && _uiState.value.cursor == null) {
            startFreshSession()
        }
        val randVal = kotlin.random.Random.nextDouble()
        val randCanon = BigDecimal.valueOf(randVal)
            .setScale(6, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
        _uiState.update { state ->
            state.applyReducerState(
                CalculatorInputReducer.onInsertScientificNumber(
                    state = state.toReducerState(),
                    rawCanonical = randCanon,
                    nextId = ::nextId
                )
            ).copy(editingNoteTokenId = null, detailTokenId = null)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    fun onClearAll() {
        flushPendingLabelArchive()
        flushPendingTypingSync()
        val current = _uiState.value
        val wasEmpty = current.tokens.isEmpty()
        if (!wasEmpty) {
            val linkedId = sessionHistoryIds[currentSessionId]
            lastClearedSnapshot = ClearedDraftSnapshot(
                tokens = current.tokens,
                justEvaluated = current.justEvaluated,
                linkedHistoryId = linkedId,
                evaluatedSnapshotTokens = lastEvaluatedSnapshotTokens
            )
            workspacePreferences.saveClearedSnapshot(current.tokens, current.justEvaluated)
        } else {
            // Pressing C when no numbers are on screen also clears Ans memory so MEM / active modes cancel cleanly
            lastAnswerCanonical = "0"
            lastAnswerExact = null
            lastAnswerRational = null
            lastAnswerApprox = false
        }
        startFreshSession()
        _uiState.update {
            it.applyReducerState(CalculatorInputReducer.onClearAll(AngleMode.DEG)).copy(
                isSecondMode = false,
                isHypMode = false,
                hasAnsMemory = if (wasEmpty) false else it.hasAnsMemory,
                detailTokenId = null,
                editingNoteTokenId = null,
                canUndoClear = lastClearedSnapshot != null
            )
        }
        persistCalculatorDraft(immediate = true)
    }

    fun onUndoClear() {
        val snapshot = lastClearedSnapshot ?: return
        flushPendingLabelArchive()
        flushPendingTypingSync()
        lastClearedSnapshot = null
        workspacePreferences.saveClearedSnapshot(emptyList(), false)
        startFreshSession()
        if (snapshot.linkedHistoryId != null) {
            sessionHistoryIds[currentSessionId] = snapshot.linkedHistoryId
        }
        lastEvaluatedSnapshotTokens = snapshot.evaluatedSnapshotTokens
        _uiState.update { state ->
            recomputeState(
                state.copy(
                    detailTokenId = null,
                    editingNoteTokenId = null,
                    cursor = null,
                    canUndoClear = false
                ),
                snapshot.tokens,
                justEvaluated = snapshot.justEvaluated
            )
        }
        persistCalculatorDraft(immediate = true)
    }

    fun onEquals() {
        flushPendingLabelArchive()
        val state = _uiState.value
        val sessionId = currentSessionId
        when (val outcome = CalculatorInputReducer.onEquals(
            state = state.toReducerState(),
            nextId = ::nextId,
            resultNotePrefix = appStr(R.string.prefix_result)
        )) {
            is CalculatorInputReducer.EqualsOutcome.Evaluated -> {
                lastAnswerCanonical = outcome.evalResult.canonical
                lastAnswerExact = outcome.evalResult.value
                lastAnswerRational = outcome.evalResult.exactRational
                lastAnswerApprox = outcome.evalResult.isApproximate
                if (outcome.shouldRecordHistory) {
                    lastEvaluatedSnapshotTokens = outcome.snapshotTokens
                    syncSessionToHistory(
                        sessionId = sessionId,
                        tokens = outcome.snapshotTokens,
                        canonicalOverride = outcome.evalResult.canonical
                    )
                    archiveAllLabeledTokens(sessionId, outcome.snapshotTokens)
                }
                _uiState.update {
                    it.applyReducerState(outcome.newState).copy(
                        hasAnsMemory = outcome.evalResult.canonical.isNotBlank() &&
                            outcome.evalResult.canonical != "0",
                        detailTokenId = null,
                        editingNoteTokenId = null
                    )
                }
                persistCalculatorDraft(immediate = true)
            }
            is CalculatorInputReducer.EqualsOutcome.Failed -> {
                _uiState.update { it.copy(liveResult = outcome.error) }
            }
            CalculatorInputReducer.EqualsOutcome.Ignored -> Unit
        }
    }

    // --- Number Token Annotation Interactions (Single Tap Detail & Long Press Direct Keyboard Edit) ---

    fun onTokenSingleTap(tokenId: Long) {
        _uiState.update { state ->
            val toggle = if (state.detailTokenId == tokenId) null else tokenId
            state.copy(
                detailTokenId = toggle,
                editingNoteTokenId = null
            )
        }
    }

    fun onTokenLongPress(tokenId: Long) {
        _uiState.update { state ->
            state.copy(
                editingNoteTokenId = tokenId,
                detailTokenId = null,
                // Automatically shift cursor to the right end the instant note editing opens
                // so subsequent +/-/×/÷ taps never split the number.
                cursor = null
            )
        }
    }

    fun dismissTokenPopovers() {
        _uiState.update { state ->
            state.copy(
                detailTokenId = null,
                editingNoteTokenId = null,
                cursor = if (state.editingNoteTokenId != null) null else state.cursor
            )
        }
    }

    private fun scheduleDebouncedLabelArchive(
        tokenKey: String,
        label: String,
        canonicalAmount: String,
        detailNote: String
    ) {
        pendingLabelArchiveJob?.cancel()
        val cleaned = label.trim()
        if (cleaned.isEmpty()) {
            pendingLabelSnapshot = null
            return
        }
        val snapshot = PendingLabelRecord(tokenKey, cleaned, canonicalAmount, detailNote)
        pendingLabelSnapshot = snapshot
        pendingLabelArchiveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(1100L)
            commitLabelArchiveRecord(snapshot)
            if (pendingLabelSnapshot === snapshot) {
                pendingLabelSnapshot = null
            }
        }
    }

    private fun flushPendingLabelArchive() {
        pendingLabelArchiveJob?.cancel()
        pendingLabelArchiveJob = null
        val snapshot = pendingLabelSnapshot ?: return
        pendingLabelSnapshot = null
        viewModelScope.launch(Dispatchers.IO) {
            commitLabelArchiveRecord(snapshot)
        }
    }

    private suspend fun commitLabelArchiveRecord(record: PendingLabelRecord) {
        labelArchiveMutex.withLock {
            val normalizedKey = LabelArchiveEntity.normalizeKey(record.label)
            if (normalizedKey.isEmpty()) return
            val alreadyRecordedKey = archivedTokenLabelKeys[record.tokenKey]
            val isNewForThisToken = alreadyRecordedKey != normalizedKey
            repository.recordLabelUsage(
                rawLabel = record.label,
                canonicalAmount = record.canonicalAmount,
                detailNote = record.detailNote,
                incrementUsage = isNewForThisToken
            )
            archivedTokenLabelKeys[record.tokenKey] = normalizedKey
            if (archivedTokenLabelKeys.size > 256) {
                archivedTokenLabelKeys.clear()
            }
        }
    }

    private fun archiveAllLabeledTokens(sessionId: Long, tokens: List<ExprToken>) {
        val labeled = tokens.filterIsInstance<ExprToken.NumberToken>()
            .filter { it.label.isNotBlank() }
        if (labeled.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            labeled.forEach { num ->
                commitLabelArchiveRecord(
                    PendingLabelRecord(
                        tokenKey = "$sessionId:${num.id}",
                        label = num.label,
                        canonicalAmount = num.rawValue,
                        detailNote = num.detailNote
                    )
                )
            }
        }
    }

    /**
     * Immediately persists every label/note edit to both the calculator display and the permanent
     * Room history ledger in place — without requiring '=' and without creating duplicate cards.
     * Also permanently archives the finalized label name into `label_archive`.
     */
    fun updateTokenAnnotationLive(tokenId: Long, label: String, detailNote: String) {
        applyTokenAnnotation(tokenId = tokenId, label = label, detailNote = detailNote, closeEditor = false)
    }

    fun updateTokenAnnotation(tokenId: Long, label: String, detailNote: String) {
        applyTokenAnnotation(tokenId = tokenId, label = label, detailNote = detailNote, closeEditor = true)
    }

    private fun applyTokenAnnotation(
        tokenId: Long,
        label: String,
        detailNote: String,
        closeEditor: Boolean
    ) {
        val trimmedLabel = label.trim()
        val trimmedDetail = detailNote.trim()
        val sessionId = currentSessionId
        val wasJustEvaluated = _uiState.value.justEvaluated

        var updatedTokens: List<ExprToken> = emptyList()
        var targetTokenRawValue = ""
        var labelChanged = false
        var previousCategoryId = ""
        var previousUserOverridden = false

        val engine = _categorizerEngine.value
        val overrides = userCategoryOverridesFlow.value
        val isTr = _isTurkishFlow.value

        _uiState.update { state ->
            val updated = state.tokens.map { token ->
                if (token is ExprToken.NumberToken && token.id == tokenId) {
                    targetTokenRawValue = token.rawValue
                    labelChanged = token.label != trimmedLabel
                    previousCategoryId = token.categoryId
                    previousUserOverridden = token.isUserOverridden

                    val nextCatPair: Pair<String, Boolean> = when {
                        trimmedLabel.isBlank() -> "" to false
                        !labelChanged && token.isUserOverridden && token.categoryId.isNotEmpty() -> {
                            token.categoryId to true
                        }
                        closeEditor -> {
                            val res = resolveCategoryForLabel(
                                rawLabel = trimmedLabel,
                                savedCategoryId = if (labelChanged) "" else token.categoryId,
                                isUserOverridden = if (labelChanged) false else token.isUserOverridden,
                                engine = engine,
                                overrides = overrides,
                                isTurkish = isTr
                            )
                            (res?.category?.id.orEmpty()) to (res?.isUserOverridden ?: false)
                        }
                        else -> {
                            // Live typing: keep previous category until the 100ms debounced job resolves
                            // unless the user already has an exact personal override match.
                            val norm = NoteCategorizerNormalizer.normalize(trimmedLabel)
                            val learned = overrides[norm]
                            if (learned != null) {
                                learned to true
                            } else if (labelChanged) {
                                token.categoryId to false
                            } else {
                                token.categoryId to token.isUserOverridden
                            }
                        }
                    }

                    token.copy(
                        label = trimmedLabel,
                        detailNote = trimmedDetail,
                        categoryId = nextCatPair.first,
                        isUserOverridden = nextCatPair.second
                    )
                } else {
                    token
                }
            }
            updatedTokens = updated
            state.copy(
                tokens = updated,
                editingNoteTokenId = if (closeEditor) null else state.editingNoteTokenId,
                cursor = null
            )
        }

        if (updatedTokens.isEmpty()) return

        // Spec Section 6.4: 100ms debounced live auto-categorization while typing; immediate on blur/save
        pendingCategorizeJob?.cancel()
        pendingCategorizeJob = null
        if (!closeEditor && trimmedLabel.isNotBlank() && (labelChanged || !previousUserOverridden)) {
            pendingCategorizeJob = viewModelScope.launch(Dispatchers.Default) {
                delay(100L)
                val res = resolveCategoryForLabel(
                    rawLabel = trimmedLabel,
                    savedCategoryId = if (labelChanged) "" else previousCategoryId,
                    isUserOverridden = if (labelChanged) false else previousUserOverridden,
                    engine = _categorizerEngine.value,
                    overrides = userCategoryOverridesFlow.value,
                    isTurkish = _isTurkishFlow.value
                )
                val nextId = res?.category?.id.orEmpty()
                val nextOverridden = res?.isUserOverridden ?: false
                _uiState.update { state ->
                    var changed = false
                    val refreshed = state.tokens.map { tok ->
                        if (tok is ExprToken.NumberToken && tok.id == tokenId && tok.label == trimmedLabel) {
                            if (tok.categoryId != nextId || tok.isUserOverridden != nextOverridden) {
                                changed = true
                                tok.copy(categoryId = nextId, isUserOverridden = nextOverridden)
                            } else {
                                tok
                            }
                        } else {
                            tok
                        }
                    }
                    if (changed) state.copy(tokens = refreshed) else state
                }
            }
        }

        persistCalculatorDraft(immediate = closeEditor)

        // Archive the label name permanently into `label_archive` (debounced while typing to avoid
        // partial-prefix spam, flushed immediately when the editor closes).
        val tokenKey = "$sessionId:$tokenId"
        if (closeEditor) {
            pendingLabelArchiveJob?.cancel()
            pendingLabelArchiveJob = null
            pendingLabelSnapshot = null
            if (trimmedLabel.isNotBlank()) {
                val record = PendingLabelRecord(tokenKey, trimmedLabel, targetTokenRawValue, trimmedDetail)
                viewModelScope.launch(Dispatchers.IO) { commitLabelArchiveRecord(record) }
            }
        } else {
            scheduleDebouncedLabelArchive(tokenKey, trimmedLabel, targetTokenRawValue, trimmedDetail)
        }

        // Keep Room History clean: brand-new calculations are only archived when '=' is pressed.
        // If this session is ALREADY linked to an archived History entry (just evaluated with '=',
        // or loaded back from History), update that existing entry in place without creating duplicates.
        if (wasJustEvaluated) {
            val evaluatedSnapshot = lastEvaluatedSnapshotTokens
            val singleNumberResult = evaluatedSnapshot.size == 1 && evaluatedSnapshot.first() is ExprToken.NumberToken
            val resolvedToken = updatedTokens.filterIsInstance<ExprToken.NumberToken>().firstOrNull { it.id == tokenId }
            viewModelScope.launch(Dispatchers.IO) {
                historySyncMutex.withLock {
                    val existingId = sessionHistoryIds[sessionId]
                    if (existingId != null) {
                        if (singleNumberResult) {
                            val updatedSingle = listOf(
                                (evaluatedSnapshot.first() as ExprToken.NumberToken).copy(
                                    label = trimmedLabel,
                                    detailNote = trimmedDetail,
                                    categoryId = resolvedToken?.categoryId.orEmpty(),
                                    isUserOverridden = resolvedToken?.isUserOverridden ?: false
                                )
                            )
                            lastEvaluatedSnapshotTokens = updatedSingle
                            val canonical = resolveCanonicalForSync(updatedSingle, tokenId)
                            repository.upsertCalculation(
                                existingId = existingId,
                                tokens = updatedSingle,
                                canonicalResult = canonical,
                                defaultTitle = appStr(R.string.history_default_title)
                            )
                        } else {
                            val resolvedTitle = trimmedLabel.ifBlank {
                                repository.buildAutoTitle(
                                    tokens = evaluatedSnapshot,
                                    defaultTitle = appStr(R.string.history_default_title)
                                )
                            }
                            repository.updateTitle(existingId, resolvedTitle)
                        }
                    }
                }
            }
            return
        }

        // Only sync to Room if this expression is already linked to a saved History record.
        if (sessionHistoryIds.containsKey(sessionId)) {
            syncSessionToHistory(
                sessionId = sessionId,
                tokens = updatedTokens,
                fallbackTokenId = tokenId
            )
        }
    }

    fun updateTokenNumberValue(tokenId: Long, rawInput: String) {
        if (_uiState.value.justEvaluated) {
            startFreshSession()
        }
        _uiState.update { state ->
            val updated = CalculatorInputReducer.updateTokenNumberValue(
                state.toReducerState(), tokenId, rawInput
            ) ?: return@update state
            state.applyReducerState(updated)
        }
        persistCalculatorDraft()
        syncActiveSessionIfLinked(_uiState.value.tokens)
    }

    /**
     * Safely inserts a canonical numeric value (from History or Ratio notebook) into the main calculator.
     * NEVER parses formatted display strings — strictly enforces canonical dot-decimal format so
     * commas and dots can never get confused!
     */
    fun insertCanonicalIntoCalculator(
        rawCanonical: String,
        label: String = "",
        detail: String = "",
        bannerMessage: String? = null
    ) {
        if (_uiState.value.justEvaluated) {
            startFreshSession()
        }
        var rejected = false
        _uiState.update { state ->
            val updated = CalculatorInputReducer.insertCanonical(
                state = state.toReducerState(),
                rawCanonical = rawCanonical,
                label = label,
                detail = detail,
                nextId = ::nextId
            )
            if (updated == null) {
                rejected = true
                state
            } else {
                state.applyReducerState(updated).copy(
                    activeZone = DeskZone.CALCULATOR,
                    detailTokenId = null,
                    editingNoteTokenId = null,
                    statusBanner = bannerMessage ?: state.statusBanner
                )
            }
        }
        if (rejected) {
            showBanner(appStr(R.string.status_no_numeric_result))
        } else {
            persistCalculatorDraft()
            syncActiveSessionIfLinked(_uiState.value.tokens)
        }
    }

    /**
     * Loads a full annotated historical calculation back onto the calculator screen for inspection/editing.
     * Always starts a fresh unlinked session so editing the expression and pressing '=' saves a brand-new
     * separate history record without ever overwriting the original historical entry.
     */
    fun loadFullHistoryCalculation(entry: HistoryEntity) {
        val decoded = BackupJsonCodec.decodeTokens(entry.tokensJson)
        if (decoded.isEmpty()) {
            insertCanonicalIntoCalculator(entry.canonicalResult, entry.title, entry.expressionPreview)
            return
        }
        val reindexed = decoded.map(::reindexToken)
        startFreshSession()
        _uiState.update { state ->
            recomputeState(
                state.copy(
                    activeZone = DeskZone.CALCULATOR,
                    detailTokenId = null,
                    editingNoteTokenId = null,
                    cursor = null
                ),
                reindexed,
                justEvaluated = false
            )
        }
        refreshActiveTokenCategories(_categorizerEngine.value, userCategoryOverridesFlow.value, _isTurkishFlow.value)
        persistCalculatorDraft(immediate = true)
    }

    // --- Math Notebook: Proportion & Download ---

    fun refreshLocalizedOutputs(isTurkish: Boolean) {
        val changedLang = _isTurkishFlow.value != isTurkish
        _isTurkishFlow.value = isTurkish
        if (changedLang) {
            invalidateParsedHistoryCache()
            refreshActiveTokenCategories(_categorizerEngine.value, userCategoryOverridesFlow.value, isTurkish)
        }
        _uiState.update { state ->
            val propRes = when (state.proportionSolveTarget) {
                ProportionSolveTarget.SOLVE_X -> DeskMathCalculators.solveProportion(
                    state.proportionMode, state.propA, state.propB, state.propC, isTurkish = isTurkish
                )
                ProportionSolveTarget.SOLVE_C -> DeskMathCalculators.solveProportionForC(
                    state.proportionMode, state.propA, state.propB, state.propX, isTurkish = isTurkish
                )
            }
            val dlRes = DeskMathCalculators.calculateDownload(
                state.dlTotalSize,
                state.dlSizeUnit,
                state.dlDownloaded,
                state.dlSpeed,
                state.dlSpeedUnit,
                isTurkish = isTurkish
            )
            val upRes = DeskMathCalculators.compareUnitPrices(
                category = state.upCategory,
                rawQtyA = state.upQtyA,
                unitA = state.upUnitA,
                rawPriceA = state.upPriceA,
                rawQtyB = state.upQtyB,
                unitB = state.upUnitB,
                rawPriceB = state.upPriceB,
                isTurkish = isTurkish
            )
            state.copy(
                proportionResult = propRes,
                downloadResult = dlRes,
                unitPriceResult = upRes
            )
        }
    }

    fun setProportionMode(mode: ProportionMode) {
        val tr = isAppTurkish()
        _uiState.update { state ->
            when (state.proportionSolveTarget) {
                ProportionSolveTarget.SOLVE_X -> {
                    val res = DeskMathCalculators.solveProportion(mode, state.propA, state.propB, state.propC, isTurkish = tr)
                    state.copy(
                        proportionMode = mode,
                        propX = if (res.isValid) res.canonicalX else "",
                        proportionResult = res
                    )
                }
                ProportionSolveTarget.SOLVE_C -> {
                    val res = DeskMathCalculators.solveProportionForC(mode, state.propA, state.propB, state.propX, isTurkish = tr)
                    state.copy(
                        proportionMode = mode,
                        propC = if (res.isValid) res.canonicalX else "",
                        proportionResult = res
                    )
                }
            }
        }
        val current = _uiState.value
        workspacePreferences.saveProportion(
            mode = current.proportionMode,
            solveTarget = current.proportionSolveTarget,
            a = current.propA,
            b = current.propB,
            c = current.propC,
            x = current.propX
        )
    }

    fun updateProportionInputs(
        a: String? = null,
        b: String? = null,
        c: String? = null,
        x: String? = null
    ) {
        val tr = isAppTurkish()
        _uiState.update { state ->
            val newA = a ?: state.propA
            val newB = b ?: state.propB
            val target = when {
                x != null -> ProportionSolveTarget.SOLVE_C
                c != null -> ProportionSolveTarget.SOLVE_X
                else -> state.proportionSolveTarget
            }
            when (target) {
                ProportionSolveTarget.SOLVE_X -> {
                    val newC = c ?: state.propC
                    val res = DeskMathCalculators.solveProportion(state.proportionMode, newA, newB, newC, isTurkish = tr)
                    state.copy(
                        proportionSolveTarget = target,
                        propA = newA,
                        propB = newB,
                        propC = newC,
                        propX = if (res.isValid) res.canonicalX else "",
                        proportionResult = res
                    )
                }
                ProportionSolveTarget.SOLVE_C -> {
                    val newX = x ?: state.propX
                    val res = DeskMathCalculators.solveProportionForC(state.proportionMode, newA, newB, newX, isTurkish = tr)
                    state.copy(
                        proportionSolveTarget = target,
                        propA = newA,
                        propB = newB,
                        propC = if (res.isValid) res.canonicalX else "",
                        propX = newX,
                        proportionResult = res
                    )
                }
            }
        }
        val current = _uiState.value
        workspacePreferences.saveProportion(
            mode = current.proportionMode,
            solveTarget = current.proportionSolveTarget,
            a = current.propA,
            b = current.propB,
            c = current.propC,
            x = current.propX
        )
    }

    fun updateDownloadInputs(
        totalSize: String? = null,
        sizeUnit: FileSizeUnit? = null,
        downloaded: String? = null,
        speed: String? = null,
        speedUnit: SpeedUnit? = null
    ) {
        val tr = isAppTurkish()
        _uiState.update { state ->
            val newTotal = totalSize ?: state.dlTotalSize
            val newSizeUnit = sizeUnit ?: state.dlSizeUnit
            val newDownloaded = downloaded ?: state.dlDownloaded
            val newSpeed = speed ?: state.dlSpeed
            val newSpeedUnit = speedUnit ?: state.dlSpeedUnit
            state.copy(
                dlTotalSize = newTotal,
                dlSizeUnit = newSizeUnit,
                dlDownloaded = newDownloaded,
                dlSpeed = newSpeed,
                dlSpeedUnit = newSpeedUnit,
                downloadResult = DeskMathCalculators.calculateDownload(
                    newTotal, newSizeUnit, newDownloaded, newSpeed, newSpeedUnit, isTurkish = tr
                )
            )
        }
        val current = _uiState.value
        workspacePreferences.saveDownload(
            totalSize = current.dlTotalSize,
            sizeUnit = current.dlSizeUnit,
            downloaded = current.dlDownloaded,
            speed = current.dlSpeed,
            speedUnit = current.dlSpeedUnit
        )
    }

    fun setUnitPriceCategory(category: UnitPriceCategory) {
        val tr = isAppTurkish()
        _uiState.update { state ->
            if (state.upCategory == category) return@update state
            val defaultUnit = category.defaultUnit()
            val res = DeskMathCalculators.compareUnitPrices(
                category = category,
                rawQtyA = state.upQtyA,
                unitA = defaultUnit,
                rawPriceA = state.upPriceA,
                rawQtyB = state.upQtyB,
                unitB = defaultUnit,
                rawPriceB = state.upPriceB,
                isTurkish = tr
            )
            state.copy(
                upCategory = category,
                upUnitA = defaultUnit,
                upUnitB = defaultUnit,
                unitPriceResult = res
            )
        }
        val current = _uiState.value
        workspacePreferences.saveUnitPrice(
            category = current.upCategory,
            qtyA = current.upQtyA,
            unitA = current.upUnitA,
            priceA = current.upPriceA,
            qtyB = current.upQtyB,
            unitB = current.upUnitB,
            priceB = current.upPriceB
        )
    }

    fun updateUnitPriceInputs(
        qtyA: String? = null,
        unitA: UnitPriceUnit? = null,
        priceA: String? = null,
        qtyB: String? = null,
        unitB: UnitPriceUnit? = null,
        priceB: String? = null
    ) {
        val tr = isAppTurkish()
        _uiState.update { state ->
            val newQtyA = qtyA ?: state.upQtyA
            val newUnitA = unitA ?: state.upUnitA
            val newPriceA = priceA ?: state.upPriceA
            val newQtyB = qtyB ?: state.upQtyB
            val newUnitB = unitB ?: state.upUnitB
            val newPriceB = priceB ?: state.upPriceB
            val res = DeskMathCalculators.compareUnitPrices(
                category = state.upCategory,
                rawQtyA = newQtyA,
                unitA = newUnitA,
                rawPriceA = newPriceA,
                rawQtyB = newQtyB,
                unitB = newUnitB,
                rawPriceB = newPriceB,
                isTurkish = tr
            )
            state.copy(
                upQtyA = newQtyA,
                upUnitA = newUnitA,
                upPriceA = newPriceA,
                upQtyB = newQtyB,
                upUnitB = newUnitB,
                upPriceB = newPriceB,
                unitPriceResult = res
            )
        }
        val current = _uiState.value
        workspacePreferences.saveUnitPrice(
            category = current.upCategory,
            qtyA = current.upQtyA,
            unitA = current.upUnitA,
            priceA = current.upPriceA,
            qtyB = current.upQtyB,
            unitB = current.upUnitB,
            priceB = current.upPriceB
        )
    }

    // --- Auto-Categorizer Picker & Personal Learning Dictionary ---

    fun openCategoryPicker(noteLabel: String, currentCategoryId: String, tokenId: Long? = null) {
        val cleaned = noteLabel.trim()
        if (cleaned.isEmpty()) return
        val resolvedCurrent = currentCategoryId.ifBlank {
            resolveCategoryForLabel(
                rawLabel = cleaned,
                savedCategoryId = "",
                isUserOverridden = false,
                engine = _categorizerEngine.value,
                overrides = userCategoryOverridesFlow.value,
                isTurkish = _isTurkishFlow.value
            )?.category?.id ?: CategoryCatalog.OTHER_ID
        }
        _uiState.update {
            it.copy(
                categoryPickerTarget = CategoryPickerTarget(
                    noteLabel = cleaned,
                    currentCategoryId = resolvedCurrent,
                    tokenId = tokenId
                )
            )
        }
    }

    fun closeCategoryPicker() {
        _uiState.update { it.copy(categoryPickerTarget = null) }
    }

    fun selectLearnedCategory(category: CategoryMeta) {
        val target = _uiState.value.categoryPickerTarget ?: return
        val normalizedNote = NoteCategorizerNormalizer.normalize(target.noteLabel)
        val sessionId = currentSessionId
        var updatedTokens: List<ExprToken> = emptyList()
        var activeTokensChanged = false

        _uiState.update { state ->
            val nextTokens = state.tokens.map { tok ->
                if (tok is ExprToken.NumberToken && tok.label.isNotBlank()) {
                    val matchesTarget = (target.tokenId != null && tok.id == target.tokenId) ||
                        (normalizedNote.isNotEmpty() &&
                            NoteCategorizerNormalizer.normalize(tok.label) == normalizedNote)
                    if (matchesTarget) {
                        activeTokensChanged = true
                        tok.copy(categoryId = category.id, isUserOverridden = true)
                    } else {
                        tok
                    }
                } else {
                    tok
                }
            }
            updatedTokens = nextTokens
            state.copy(
                tokens = if (activeTokensChanged) nextTokens else state.tokens,
                categoryPickerTarget = null
            )
        }

        if (activeTokensChanged) {
            persistCalculatorDraft(immediate = true)
            if (sessionHistoryIds.containsKey(sessionId)) {
                syncSessionToHistory(sessionId = sessionId, tokens = updatedTokens)
            }
        }

        invalidateParsedHistoryCache()
        val learnedName = category.displayName(isAppTurkish())
        showBanner(appStr(R.string.status_category_learned, category.emoji, learnedName))

        if (normalizedNote.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.saveUserCategoryOverride(
                    normalizedNote = normalizedNote,
                    rawDisplayLabel = target.noteLabel,
                    categoryId = category.id
                )
            }
        }
    }

    fun resetLearnedCategories() {
        invalidateParsedHistoryCache()
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetUserCategoryOverrides()
        }
        val engine = _categorizerEngine.value
        val isTr = _isTurkishFlow.value
        _uiState.update { state ->
            val refreshed = state.tokens.map { tok ->
                if (tok is ExprToken.NumberToken && tok.label.isNotBlank()) {
                    val res = resolveCategoryForLabel(
                        rawLabel = tok.label,
                        savedCategoryId = "",
                        isUserOverridden = false,
                        engine = engine,
                        overrides = emptyMap(),
                        isTurkish = isTr
                    )
                    tok.copy(
                        categoryId = res?.category?.id.orEmpty(),
                        isUserOverridden = false
                    )
                } else {
                    tok
                }
            }
            state.copy(tokens = refreshed)
        }
        persistCalculatorDraft(immediate = true)
        showBanner(appStr(R.string.status_learned_categories_reset))
    }

    // --- History Search, Tabs, Categories, Groups & Backup ---

    fun selectHistoryTab(tab: HistoryTab) {
        _uiState.update { state ->
            state.copy(
                historyTab = tab,
                selectedAutoCategoryId = if (tab != HistoryTab.CATEGORIES) null else state.selectedAutoCategoryId,
                selectedGroupUuid = if (tab != HistoryTab.GROUPS) null else state.selectedGroupUuid
            )
        }
    }

    fun openAutoCategory(categoryId: String) {
        _uiState.update {
            it.copy(
                historyTab = HistoryTab.CATEGORIES,
                selectedAutoCategoryId = categoryId
            )
        }
    }

    fun closeAutoCategoryDetail() {
        _uiState.update { it.copy(selectedAutoCategoryId = null) }
    }

    fun openHistoryGroup(groupUuid: String) {
        _uiState.update {
            it.copy(
                historyTab = HistoryTab.GROUPS,
                selectedGroupUuid = groupUuid
            )
        }
    }

    fun closeHistoryGroupDetail() {
        _uiState.update { it.copy(selectedGroupUuid = null) }
    }

    fun openCreateGroupModal(preselectedEntryUuid: String? = null) {
        _uiState.update {
            it.copy(
                showGroupEditorModal = true,
                editingGroupUuid = null,
                preselectedGroupEntryUuid = preselectedEntryUuid,
                assigningEntryUuid = null,
                showDeletedHistory = false,
                showLabelArchive = false
            )
        }
    }

    fun openEditGroupModal(groupUuid: String) {
        _uiState.update {
            it.copy(
                showGroupEditorModal = true,
                editingGroupUuid = groupUuid,
                preselectedGroupEntryUuid = null,
                assigningEntryUuid = null
            )
        }
    }

    fun closeGroupEditorModal() {
        _uiState.update {
            it.copy(
                showGroupEditorModal = false,
                editingGroupUuid = null,
                preselectedGroupEntryUuid = null
            )
        }
    }

    fun openAssignEntryToGroupsModal(historyUuid: String) {
        _uiState.update {
            it.copy(
                assigningEntryUuid = historyUuid,
                showGroupEditorModal = false,
                editingGroupUuid = null
            )
        }
    }

    fun closeAssignEntryModal() {
        _uiState.update { it.copy(assigningEntryUuid = null) }
    }

    fun saveHistoryGroup(
        editingGroupUuid: String?,
        name: String,
        selectedHistoryUuids: Set<String>
    ) {
        val cleanedName = name.trim()
        if (cleanedName.isEmpty()) return
        closeGroupEditorModal()
        viewModelScope.launch(Dispatchers.IO) {
            if (editingGroupUuid.isNullOrBlank()) {
                val created = repository.createGroup(cleanedName, selectedHistoryUuids)
                if (created != null) {
                    _uiState.update {
                        it.copy(
                            historyTab = HistoryTab.GROUPS,
                            selectedGroupUuid = created.uuid,
                            statusBanner = appStr(R.string.status_group_created)
                        )
                    }
                }
            } else {
                repository.updateGroup(editingGroupUuid, cleanedName, selectedHistoryUuids)
                showBanner(appStr(R.string.status_group_updated))
            }
        }
    }

    fun toggleEntryGroupMembership(groupUuid: String, historyUuid: String, isMember: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setEntryGroupMembership(groupUuid, historyUuid, isMember)
        }
    }

    fun removeEntryFromGroup(groupUuid: String, historyUuid: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setEntryGroupMembership(groupUuid, historyUuid, isMember = false)
        }
    }

    fun softDeleteHistoryGroup(groupUuid: String) {
        _uiState.update { state ->
            if (state.selectedGroupUuid == groupUuid) {
                state.copy(selectedGroupUuid = null)
            } else {
                state
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.softDeleteGroup(groupUuid)
            showBanner(appStr(R.string.status_group_removed))
        }
    }

    fun updateHistorySearch(query: String) {
        _historyVisibleLimit.value = HISTORY_PAGE_SIZE
        _uiState.update { it.copy(historySearchQuery = query) }
    }

    fun updateHistoryDateFilter(filter: HistoryDateFilter) {
        _historyVisibleLimit.value = HISTORY_PAGE_SIZE
        _uiState.update { it.copy(historyDateFilter = filter) }
    }

    fun clearHistoryDateFilter() {
        _historyVisibleLimit.value = HISTORY_PAGE_SIZE
        _uiState.update { it.copy(historyDateFilter = HistoryDateFilter()) }
    }

    fun softDeleteHistoryEntry(entry: HistoryEntity) {
        // Detach any active editing session linked to this entry so future edits create a fresh record
        val matchedSessions = sessionHistoryIds.entries
            .filter { it.value == entry.id }
            .map { it.key }
        matchedSessions.forEach { sessionHistoryIds.remove(it) }

        viewModelScope.launch(Dispatchers.IO) {
            historySyncMutex.withLock {
                repository.softDeleteEntry(entry.id)
            }
            showBanner(appStr(R.string.status_moved_to_deleted))
        }
    }

    fun restoreHistoryEntry(entry: HistoryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            historySyncMutex.withLock {
                repository.restoreEntry(entry.id)
            }
            showBanner(appStr(R.string.status_restored_to_history))
        }
    }

    suspend fun buildReadableTextBackup(): String =
        repository.exportReadableText(isTurkish = isAppTurkish())

    private fun recomputeState(
        state: CalculatorUiState,
        tokens: List<ExprToken>,
        justEvaluated: Boolean
    ): CalculatorUiState {
        val result = MathEngine.evaluate(
            tokens = tokens,
            allowIncompletePreview = true,
            angleMode = state.angleMode
        )
        return state.copy(
            tokens = tokens,
            liveResult = result,
            justEvaluated = justEvaluated
        )
    }

    companion object {
        private const val PARSED_CACHE_MAX_SIZE = 4096
        private const val HISTORY_PAGE_SIZE = 120
        private const val DELETED_PAGE_SIZE = 100
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val LABEL_SUM_MC = MathContext(64, RoundingMode.HALF_UP)
        private val CardDateFormatTr = ThreadLocal.withInitial {
            SimpleDateFormat("dd MMM · HH:mm", AppLocale.TURKISH)
        }
        private val CardDateFormatEn = ThreadLocal.withInitial {
            SimpleDateFormat("dd MMM · HH:mm", AppLocale.ENGLISH)
        }
    }
}
