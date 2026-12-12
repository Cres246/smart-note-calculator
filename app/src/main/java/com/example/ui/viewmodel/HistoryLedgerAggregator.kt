package com.example.ui.viewmodel

import com.example.data.BackupJsonCodec
import com.example.data.HistoryCategory
import com.example.data.HistoryEntity
import com.example.data.HistoryGroupEntity
import com.example.data.HistoryGroupItemEntity
import com.example.data.LabelArchiveEntity
import com.example.domain.categorizer.CategoryCatalog
import com.example.domain.categorizer.CategoryMeta
import com.example.domain.categorizer.CategoryResult
import com.example.domain.categorizer.NoteCategorizerEngine
import com.example.domain.categorizer.NoteCategorizerNormalizer
import com.example.domain.math.ExprToken
import com.example.domain.math.NumberFormatter
import com.example.util.AppLocale
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure, Android-free history parsing, LRU caching, search, and aggregation engine shared across
 * History cards, Deleted cards, Auto-Categories, Groups, and the Label Archive.
 *
 * Keeps a single 4096-entry LRU cache per record so History, Search, Categories, and Label Archive
 * never re-parse the same `tokensJson` or re-run the categorizer redundantly, while remaining
 * directly unit-testable on the JVM.
 */
class HistoryLedgerAggregator(
    private val maxCacheEntries: Int = DEFAULT_CACHE_MAX_SIZE
) {
    internal data class CachedLabeledNumber(
        val label: String,
        val rawValue: String,
        val formattedValue: String,
        val detailNote: String,
        val category: CategoryMeta?
    )

    internal data class ParsedHistoryCacheEntry(
        val tokens: List<FormattedHistoryToken>,
        val hasAnyTokenLabel: Boolean,
        val detailNotesLine: String,
        val deletedPreviewLine: String,
        val extraSearchBlob: String,
        val primaryCategoryId: String,
        val primaryCategoryEmoji: String,
        val primaryCategoryColorArgb: Long,
        val primaryNoteLabel: String,
        val primaryCategory: CategoryMeta?,
        val labeledNumbers: List<CachedLabeledNumber>
    )

    private data class CachedParsedRecord(
        val tokensHash: Int,
        val tokensLen: Int,
        val titleHash: Int,
        val epoch: Int,
        val parsed: ParsedHistoryCacheEntry
    )

    private val cacheEpoch = AtomicInteger(1)
    private val cacheLock = Any()
    private val parsedCache = object : LinkedHashMap<Long, CachedParsedRecord>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, CachedParsedRecord>?): Boolean {
            return size > maxCacheEntries
        }
    }

    fun invalidateCache() {
        cacheEpoch.incrementAndGet()
        synchronized(cacheLock) {
            parsedCache.clear()
        }
    }

    internal fun cacheSize(): Int = synchronized(cacheLock) { parsedCache.size }

    fun resolveCategoryForLabel(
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

    internal fun getOrParse(
        entry: HistoryEntity,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean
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
                primaryNoteLabel = "",
                primaryCategory = null,
                labeledNumbers = emptyList()
            )
        }
        val tokensHash = entry.tokensJson.hashCode()
        val tokensLen = entry.tokensJson.length
        val titleHash = entry.title.hashCode()
        val epoch = cacheEpoch.get()
        synchronized(cacheLock) {
            val cached = parsedCache[entry.id]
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
        val labeledNums = ArrayList<CachedLabeledNumber>()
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
                        labeledNums.add(
                            CachedLabeledNumber(
                                label = tok.label,
                                rawValue = tok.rawValue,
                                formattedValue = pretty,
                                detailNote = tok.detailNote,
                                category = catMeta
                            )
                        )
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
            primaryNoteLabel = bestPrimaryLabel,
            primaryCategory = bestPrimaryCat,
            labeledNumbers = labeledNums
        )
        if (entry.id != 0L) {
            synchronized(cacheLock) {
                parsedCache[entry.id] = CachedParsedRecord(
                    tokensHash = tokensHash,
                    tokensLen = tokensLen,
                    titleHash = titleHash,
                    epoch = epoch,
                    parsed = built
                )
            }
        }
        return built
    }

    fun buildHistoryCardModel(
        entry: HistoryEntity,
        groupNames: List<String>,
        isTurkish: Boolean,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>
    ): HistoryCardUiModel {
        val parsed = getOrParse(entry, engine, overrides, isTurkish)
        val fmt = requireNotNull(if (isTurkish) CardDateFormatTr.get() else CardDateFormatEn.get())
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

    fun buildDeletedCardModel(
        entry: HistoryEntity,
        isTurkish: Boolean,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>
    ): DeletedHistoryCardUiModel {
        val parsed = getOrParse(entry, engine, overrides, isTurkish)
        val fmt = requireNotNull(if (isTurkish) CardDateFormatTr.get() else CardDateFormatEn.get())
        val createdLabel = fmt.format(Date(entry.createdAtMillis))
        val deletedLabel = entry.deletedAtMillis?.let { fmt.format(Date(it)) }
        return DeletedHistoryCardUiModel(
            entry = entry,
            createdLabel = createdLabel,
            deletedLabel = deletedLabel,
            previewLine = parsed.deletedPreviewLine
        )
    }

    fun matchesHistorySearch(
        item: HistoryEntity,
        query: String,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean
    ): Boolean {
        if (item.title.contains(query, ignoreCase = true) ||
            item.expressionPreview.contains(query, ignoreCase = true) ||
            item.displayResult.contains(query, ignoreCase = true) ||
            item.canonicalResult.contains(query, ignoreCase = true)
        ) {
            return true
        }
        if (item.category == HistoryCategory.CALC && item.tokensJson.length > 2) {
            val parsed = getOrParse(item, engine, overrides, isTurkish)
            if (parsed.extraSearchBlob.contains(query, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    /**
     * Checks whether [entry] belongs to [categoryId] using the shared LRU parsed cache
     * WITHOUT formatting dates or allocating a [HistoryCardUiModel] for non-matching rows.
     */
    fun entryMatchesCategory(
        entry: HistoryEntity,
        categoryId: String,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean
    ): Boolean {
        if (categoryId.isBlank() || entry.category != HistoryCategory.CALC) return false
        val parsed = getOrParse(entry, engine, overrides, isTurkish)
        if (parsed.primaryCategoryId == categoryId) return true
        for (tok in parsed.tokens) {
            if (tok is FormattedHistoryToken.NumberItem && tok.categoryId == categoryId) {
                return true
            }
        }
        return false
    }

    /**
     * Filters soft-deleted entries by optional text query and optional date filter (matching either
     * creation date or deletion date), reusing the shared LRU parsed cache.
     */
    fun filterDeletedEntries(
        entries: List<HistoryEntity>,
        query: String,
        dateFilter: HistoryDateFilter,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean,
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): List<HistoryEntity> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() && !dateFilter.isActive) return entries
        val cal = if (dateFilter.isActive) Calendar.getInstance(timeZone) else null
        return entries.filter { item ->
            val dateOk = cal == null || dateFilter.matchesDeletedEntry(
                createdAtMillis = item.createdAtMillis,
                deletedAtMillis = item.deletedAtMillis,
                reusableCal = cal
            )
            dateOk && (trimmed.isEmpty() || matchesHistorySearch(item, trimmed, engine, overrides, isTurkish))
        }
    }

    fun buildAutoCategorySummaries(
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
                val nextSum = agg.totalSum.add(bd, SUM_MC)
                if (NumberFormatter.isWithinExponentBounds(nextSum)) {
                    agg.totalSum = nextSum
                    agg.hasNumeric = true
                }
            }
        }

        for (entry in entries) {
            if (entry.category != HistoryCategory.CALC) continue
            val parsed = getOrParse(entry, engine, overrides, isTurkish)
            var foundLabeledToken = false
            for (item in parsed.labeledNumbers) {
                val cat = item.category ?: continue
                foundLabeledToken = true
                accumulate(cat, entry, item.rawValue, "${item.label} · ${item.formattedValue}")
            }
            if (!foundLabeledToken) {
                val titleCat = parsed.primaryCategory
                if (titleCat != null && entry.title.isNotBlank() &&
                    entry.title != "Hesaplama" && entry.title != "Calculation"
                ) {
                    accumulate(titleCat, entry, entry.canonicalResult, "${entry.title} = ${entry.displayResult}")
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

    fun buildHistoryGroupSummaries(
        groups: List<HistoryGroupEntity>,
        items: List<HistoryGroupItemEntity>,
        activeEntries: List<HistoryEntity>,
        query: String,
        dateFilter: HistoryDateFilter,
        engine: NoteCategorizerEngine,
        overrides: Map<String, String>,
        isTurkish: Boolean
    ): List<HistoryGroupSummary> {
        if (groups.isEmpty()) return emptyList()
        val entryByUuid = activeEntries.associateBy { it.uuid }
        val itemsByGroup = items.groupBy { it.groupUuid }
        val result = ArrayList<HistoryGroupSummary>(groups.size)
        val cal = if (dateFilter.isActive) Calendar.getInstance() else null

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
            if (dateFilter.isActive && cal != null) {
                val hasDateMatch = members.any { dateFilter.matchesTimestamp(it.createdAtMillis, cal) } ||
                    (members.isEmpty() && dateFilter.matchesTimestamp(group.createdAtMillis, cal))
                if (!hasDateMatch) continue
            }
            if (query.isNotEmpty()) {
                val groupMatches = group.name.contains(query, ignoreCase = true) ||
                    members.any {
                        (!dateFilter.isActive || cal == null || dateFilter.matchesTimestamp(it.createdAtMillis, cal)) &&
                            matchesHistorySearch(it, query, engine, overrides, isTurkish)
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
                        val nextSum = sum.add(bd, SUM_MC)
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

    fun buildLabelArchiveSummaries(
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

        // Scan history oldest -> newest reusing the LRU parsed cache (0 duplicate JSON decoding!)
        allEntries.asReversed().forEach { entry ->
            if (entry.category != HistoryCategory.CALC) return@forEach
            val parsed = getOrParse(entry, engine, overrides, isTurkish)
            parsed.labeledNumbers.forEach { token ->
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
                    val sum = agg.totalSum.add(bd, SUM_MC)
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

    companion object {
        private const val DEFAULT_CACHE_MAX_SIZE = 4096
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val SUM_MC = MathContext(64, RoundingMode.HALF_UP)
        private val CardDateFormatTr = ThreadLocal.withInitial {
            SimpleDateFormat("dd MMM · HH:mm", AppLocale.TURKISH)
        }
        private val CardDateFormatEn = ThreadLocal.withInitial {
            SimpleDateFormat("dd MMM · HH:mm", AppLocale.ENGLISH)
        }
    }
}
