package com.example.data

import androidx.room.withTransaction
import com.example.domain.math.ExprToken
import com.example.domain.math.MathEngine
import com.example.domain.math.NumberFormatter
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Abstraction for atomic database transactions so [HistoryRepository] executes inside Room's
 * real SQLite transaction on Android while remaining directly unit-testable with fake DAOs on JVM.
 */
interface TransactionRunner {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
}

object DirectTransactionRunner : TransactionRunner {
    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
}

class RoomTransactionRunner(private val database: AppDatabase) : TransactionRunner {
    override suspend fun <T> runInTransaction(block: suspend () -> T): T =
        database.withTransaction { block() }
}

data class BackupImportSummary(
    val importedCount: Int,
    val skippedDuplicates: Int,
    val importedOverridesCount: Int = 0
)

class HistoryRepository(
    private val historyDao: HistoryDao,
    private val labelArchiveDao: LabelArchiveDao,
    private val historyGroupDao: HistoryGroupDao,
    private val userCategoryOverrideDao: UserCategoryOverrideDao,
    private val transactionRunner: TransactionRunner = DirectTransactionRunner
) {

    val allHistory: Flow<List<HistoryEntity>> = historyDao.getAllHistory()
    val activeHistory: Flow<List<HistoryEntity>> = historyDao.getActiveHistory()
    val activeHistoryCount: Flow<Int> = historyDao.getActiveHistoryCount()
    val activeHistoryYears: Flow<List<Int>> = historyDao.getActiveHistoryYears()
    val deletedHistory: Flow<List<HistoryEntity>> = historyDao.getDeletedHistory()
    val deletedHistoryCount: Flow<Int> = historyDao.getDeletedHistoryCount()
    val deletedHistoryYears: Flow<List<Int>> = historyDao.getDeletedHistoryYears()
    val allLabels: Flow<List<LabelArchiveEntity>> = labelArchiveDao.getAllLabels()
    val activeGroups: Flow<List<HistoryGroupEntity>> = historyGroupDao.getActiveGroups()
    val activeGroupItems: Flow<List<HistoryGroupItemEntity>> = historyGroupDao.getActiveGroupItems()
    val activeCategoryOverrides: Flow<List<UserCategoryOverrideEntity>> =
        userCategoryOverrideDao.getActiveOverrides()

    fun activeHistoryWindow(limit: Int): Flow<List<HistoryEntity>> =
        historyDao.getActiveHistoryWindow(limit.coerceAtLeast(1))

    fun activeHistoryByCreatedRange(startMillis: Long, endMillisExclusive: Long): Flow<List<HistoryEntity>> =
        historyDao.getActiveHistoryByCreatedRange(startMillis, endMillisExclusive)

    fun deletedHistoryWindow(limit: Int): Flow<List<HistoryEntity>> =
        historyDao.getDeletedHistoryWindow(limit.coerceAtLeast(1))

    fun deletedHistoryByDateRange(startMillis: Long, endMillisExclusive: Long): Flow<List<HistoryEntity>> =
        historyDao.getDeletedHistoryByDateRange(startMillis, endMillisExclusive)

    suspend fun getActiveCategoryOverridesSnapshot(): List<UserCategoryOverrideEntity> =
        userCategoryOverrideDao.getActiveOverridesSnapshot()

    suspend fun saveUserCategoryOverride(
        normalizedNote: String,
        rawDisplayLabel: String,
        categoryId: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (normalizedNote.isBlank() || categoryId.isBlank()) return
        transactionRunner.runInTransaction {
            userCategoryOverrideDao.upsertOverride(
                UserCategoryOverrideEntity(
                    normalizedNote = normalizedNote,
                    categoryId = categoryId,
                    updatedAtMillis = nowMillis,
                    isActive = 1
                )
            )
            val archiveKey = LabelArchiveEntity.normalizeKey(rawDisplayLabel)
            if (archiveKey.isNotBlank()) {
                labelArchiveDao.updateAssignedIconKey(archiveKey, categoryId)
            }
        }
    }

    suspend fun resetUserCategoryOverrides(nowMillis: Long = System.currentTimeMillis()) {
        userCategoryOverrideDao.deactivateAll(nowMillis)
    }

    suspend fun hasAnyHistory(): Boolean = historyDao.hasAnyHistory()

    suspend fun hasAnyPersistedData(): Boolean =
        historyDao.hasAnyHistory() ||
            labelArchiveDao.getAllLabelsSnapshot().isNotEmpty() ||
            historyGroupDao.getActiveGroupsSnapshot().isNotEmpty() ||
            userCategoryOverrideDao.getActiveOverridesSnapshot().isNotEmpty()

    fun buildAutoTitle(
        tokens: List<ExprToken>,
        customTitle: String = "",
        defaultTitle: String = "Hesaplama"
    ): String {
        if (customTitle.isNotBlank()) return customTitle.trim()
        val labeledTokens = tokens.filterIsInstance<ExprToken.NumberToken>()
            .mapNotNull { it.label.trim().takeIf(String::isNotBlank) }
        return if (labeledTokens.isNotEmpty()) {
            labeledTokens.take(3).joinToString(" · ")
        } else {
            defaultTitle
        }
    }

    suspend fun upsertCalculation(
        existingId: Long?,
        tokens: List<ExprToken>,
        canonicalResult: String,
        customTitle: String = "",
        defaultTitle: String = "Hesaplama"
    ): Long? {
        if (tokens.isEmpty() || canonicalResult.isBlank()) return existingId
        val autoTitle = buildAutoTitle(tokens, customTitle, defaultTitle)
        val tokensJson = BackupJsonCodec.encodeTokens(tokens)
        val expressionPreview = MathEngine.buildExpressionPreview(tokens)
        val displayResult = NumberFormatter.formatCanonicalForDisplay(canonicalResult)

        if (existingId != null && existingId > 0L) {
            historyDao.updateCalculationRecord(
                id = existingId,
                title = autoTitle,
                tokensJson = tokensJson,
                expressionPreview = expressionPreview,
                canonicalResult = canonicalResult,
                displayResult = displayResult
            )
            return existingId
        }

        val entry = HistoryEntity(
            uuid = UUID.randomUUID().toString(),
            category = HistoryCategory.CALC,
            title = autoTitle,
            tokensJson = tokensJson,
            expressionPreview = expressionPreview,
            canonicalResult = canonicalResult,
            displayResult = displayResult,
            createdAtMillis = System.currentTimeMillis()
        )
        val rowId = historyDao.insertIfNew(entry)
        return if (rowId > 0L) rowId else null
    }

    suspend fun updateTitle(id: Long, newTitle: String) {
        historyDao.updateTitle(id, newTitle.trim())
    }

    suspend fun softDeleteEntry(id: Long, deletedAtMillis: Long = System.currentTimeMillis()) {
        historyDao.softDeleteEntry(id, deletedAtMillis)
    }

    suspend fun restoreEntry(id: Long) {
        historyDao.restoreEntry(id)
    }

    suspend fun createGroup(
        name: String,
        historyUuids: Collection<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): HistoryGroupEntity? {
        val cleaned = name.trim().replace(WHITESPACE_REGEX, " ")
        if (cleaned.isEmpty()) return null
        return transactionRunner.runInTransaction {
            val group = HistoryGroupEntity(
                uuid = UUID.randomUUID().toString(),
                name = cleaned,
                createdAtMillis = nowMillis
            )
            val rowId = historyGroupDao.insertGroupIfNew(group)
            if (rowId <= 0L) return@runInTransaction null
            historyUuids.distinct().forEach { hUuid ->
                if (hUuid.isNotBlank()) {
                    setEntryGroupMembership(group.uuid, hUuid, isMember = true, nowMillis = nowMillis)
                }
            }
            group.copy(id = rowId)
        }
    }

    suspend fun updateGroup(
        groupUuid: String,
        newName: String,
        selectedHistoryUuids: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val cleaned = newName.trim().replace(WHITESPACE_REGEX, " ")
        if (cleaned.isEmpty()) return
        transactionRunner.runInTransaction {
            historyGroupDao.updateGroupName(groupUuid, cleaned)
            val existingActive = historyGroupDao.getActiveItemsForGroup(groupUuid)
                .map { it.historyUuid }
                .toSet()
            // Activate newly selected items
            for (uuid in selectedHistoryUuids) {
                if (uuid.isNotBlank() && uuid !in existingActive) {
                    setEntryGroupMembership(groupUuid, uuid, isMember = true, nowMillis = nowMillis)
                }
            }
            // Soft-remove deselected items (never deletes the note itself!)
            for (uuid in existingActive) {
                if (uuid !in selectedHistoryUuids) {
                    historyGroupDao.deactivateMembership(groupUuid, uuid, nowMillis)
                }
            }
        }
    }

    suspend fun setEntryGroupMembership(
        groupUuid: String,
        historyUuid: String,
        isMember: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        if (groupUuid.isBlank() || historyUuid.isBlank()) return
        if (isMember) {
            val existing = historyGroupDao.findMembership(groupUuid, historyUuid)
            if (existing == null) {
                historyGroupDao.insertMembershipIfNew(
                    HistoryGroupItemEntity(
                        groupUuid = groupUuid,
                        historyUuid = historyUuid,
                        addedAtMillis = nowMillis,
                        removedAtMillis = null
                    )
                )
            } else if (existing.removedAtMillis != null) {
                historyGroupDao.activateMembership(groupUuid, historyUuid, nowMillis)
            }
        } else {
            historyGroupDao.deactivateMembership(groupUuid, historyUuid, nowMillis)
        }
    }

    suspend fun softDeleteGroup(groupUuid: String, deletedAtMillis: Long = System.currentTimeMillis()) {
        historyGroupDao.softDeleteGroup(groupUuid, deletedAtMillis)
    }

    /**
     * Permanently archives a label written above a number into `label_archive`.
     * Updates usage metadata in place when the same normalized label already exists.
     */
    suspend fun recordLabelUsage(
        rawLabel: String,
        canonicalAmount: String = "",
        detailNote: String = "",
        timestampMillis: Long = System.currentTimeMillis(),
        incrementUsage: Boolean = true
    ) {
        val cleaned = rawLabel.trim().replace(WHITESPACE_REGEX, " ")
        if (cleaned.isEmpty()) return
        val normalizedKey = LabelArchiveEntity.normalizeKey(cleaned)
        val safeCanonical = if (canonicalAmount.isNotBlank()) {
            NumberFormatter.sanitizeToCanonical(canonicalAmount) ?: ""
        } else {
            ""
        }
        val cleanedDetail = detailNote.trim()

        val existing = labelArchiveDao.findByNormalizedKey(normalizedKey)
        if (existing == null) {
            labelArchiveDao.insertIfNew(
                LabelArchiveEntity(
                    normalizedKey = normalizedKey,
                    displayLabel = cleaned,
                    assignedIconKey = "",
                    usageCount = 1,
                    lastCanonicalAmount = safeCanonical,
                    lastDetailNote = cleanedDetail,
                    firstUsedAtMillis = timestampMillis,
                    lastUsedAtMillis = timestampMillis
                )
            )
        } else {
            val nextCount = if (incrementUsage) existing.usageCount + 1 else existing.usageCount
            val newestTime = maxOf(existing.lastUsedAtMillis, timestampMillis)
            val useNewMetadata = timestampMillis >= existing.lastUsedAtMillis
            labelArchiveDao.updateExisting(
                normalizedKey = normalizedKey,
                displayLabel = if (useNewMetadata) cleaned else existing.displayLabel,
                usageCount = nextCount,
                lastCanonicalAmount = if (useNewMetadata && safeCanonical.isNotBlank()) {
                    safeCanonical
                } else {
                    existing.lastCanonicalAmount
                },
                lastDetailNote = if (useNewMetadata && cleanedDetail.isNotBlank()) {
                    cleanedDetail
                } else {
                    existing.lastDetailNote
                },
                lastUsedAtMillis = newestTime
            )
        }
    }

    /**
     * Ensures any labels already present in `calculation_history` prior to migration 1->2
     * are indexed into `label_archive` once on startup.
     */
    suspend fun backfillLabelsFromHistory() {
        val allEntries = historyDao.getAllHistorySnapshot()
        if (allEntries.isEmpty()) return
        val grouped = LinkedHashMap<String, LabelArchiveEntity>()
        // Process oldest -> newest so lastUsed/lastAmount reflect the most recent entry
        allEntries.asReversed().forEach { entry ->
            if (entry.category != HistoryCategory.CALC) return@forEach
            val tokens = BackupJsonCodec.decodeTokens(entry.tokensJson)
            tokens.filterIsInstance<ExprToken.NumberToken>().forEach { num ->
                val cleaned = num.label.trim().replace(WHITESPACE_REGEX, " ")
                if (cleaned.isEmpty()) return@forEach
                val key = LabelArchiveEntity.normalizeKey(cleaned)
                val safeAmt = NumberFormatter.sanitizeToCanonical(num.rawValue) ?: ""
                val prev = grouped[key]
                if (prev == null) {
                    grouped[key] = LabelArchiveEntity(
                        normalizedKey = key,
                        displayLabel = cleaned,
                        assignedIconKey = "",
                        usageCount = 1,
                        lastCanonicalAmount = safeAmt,
                        lastDetailNote = num.detailNote.trim(),
                        firstUsedAtMillis = entry.createdAtMillis,
                        lastUsedAtMillis = entry.createdAtMillis
                    )
                } else {
                    grouped[key] = prev.copy(
                        displayLabel = cleaned,
                        usageCount = prev.usageCount + 1,
                        lastCanonicalAmount = safeAmt.ifBlank { prev.lastCanonicalAmount },
                        lastDetailNote = num.detailNote.trim().ifBlank { prev.lastDetailNote },
                        lastUsedAtMillis = maxOf(prev.lastUsedAtMillis, entry.createdAtMillis)
                    )
                }
            }
        }
        if (grouped.isEmpty()) return
        transactionRunner.runInTransaction {
            grouped.values.forEach { entity ->
                // insertIfNew preserves any already-existing archive entries without overwriting counts
                labelArchiveDao.insertIfNew(entity)
            }
        }
    }

    suspend fun exportReadableText(isTurkish: Boolean = true): String {
        val entries = historyDao.getAllHistorySnapshot()
        val labels = labelArchiveDao.getAllLabelsSnapshot()
        val groups = historyGroupDao.getActiveGroupsSnapshot()
        val groupItems = historyGroupDao.getActiveGroupItemsSnapshot()
        val overrides = userCategoryOverrideDao.getActiveOverridesSnapshot()
        return HistoryTextCodec.encodeLedgerText(
            entries = entries,
            labels = labels,
            isTurkish = isTurkish,
            groups = groups,
            groupItems = groupItems,
            categoryOverrides = overrides
        )
    }

    /**
     * Automatically detects whether [rawContent] is our human-readable plain-text ledger
     * (`NotluHesap_Gecmis.txt`) or legacy JSON backup and merges all records, groups, labels,
     * and learned category overrides atomically and losslessly.
     */
    suspend fun importBackupAutoDetect(rawContent: String): BackupImportSummary {
        return if (HistoryTextCodec.isJsonBackup(rawContent)) {
            val entries = BackupJsonCodec.decodeBackup(rawContent)
            mergeImportedRecords(entries, emptyList(), emptyList(), emptyList(), emptyList())
        } else {
            val decoded = HistoryTextCodec.decodeLedgerText(rawContent)
            mergeImportedRecords(
                entries = decoded.entries,
                archivedLabels = decoded.archivedLabels,
                groups = decoded.groups,
                groupItems = decoded.groupItems,
                categoryOverrides = decoded.categoryOverrides
            )
        }
    }

    private suspend fun mergeImportedRecords(
        entries: List<HistoryEntity>,
        archivedLabels: List<LabelArchiveEntity>,
        groups: List<HistoryGroupEntity>,
        groupItems: List<HistoryGroupItemEntity>,
        categoryOverrides: List<UserCategoryOverrideEntity>
    ): BackupImportSummary = transactionRunner.runInTransaction {
        var imported = 0
        var skipped = 0
        for (entry in entries) {
            val rowId = historyDao.insertIfNew(entry)
            if (rowId == -1L) {
                skipped++
            } else {
                imported++
                if (entry.category == HistoryCategory.CALC) {
                    val tokens = BackupJsonCodec.decodeTokens(entry.tokensJson)
                    tokens.filterIsInstance<ExprToken.NumberToken>().forEach { num ->
                        if (num.label.isNotBlank()) {
                            recordLabelUsage(
                                rawLabel = num.label,
                                canonicalAmount = num.rawValue,
                                detailNote = num.detailNote,
                                timestampMillis = entry.createdAtMillis,
                                incrementUsage = true
                            )
                        }
                    }
                }
            }
        }
        // Also merge any standalone labels from the text file's İSİM ARŞİVİ footer
        for (label in archivedLabels) {
            if (label.displayLabel.isNotBlank()) {
                val existing = labelArchiveDao.findByNormalizedKey(label.normalizedKey)
                if (existing == null) {
                    labelArchiveDao.insertIfNew(label)
                }
            }
        }
        // Merge groups and group memberships losslessly
        for (group in groups) {
            if (group.name.isNotBlank()) {
                historyGroupDao.insertGroupIfNew(group)
            }
        }
        for (item in groupItems) {
            if (item.groupUuid.isNotBlank() && item.historyUuid.isNotBlank()) {
                historyGroupDao.insertMembershipIfNew(item)
            }
        }
        // Merge learned custom category overrides losslessly (preserving newer local overrides)
        var importedOverrides = 0
        if (categoryOverrides.isNotEmpty()) {
            val existingByNote = userCategoryOverrideDao.getActiveOverridesSnapshot()
                .associateBy { it.normalizedNote }
            for (override in categoryOverrides) {
                if (override.normalizedNote.isBlank() || override.categoryId.isBlank()) continue
                val existing = existingByNote[override.normalizedNote]
                if (existing == null || override.updatedAtMillis >= existing.updatedAtMillis) {
                    userCategoryOverrideDao.upsertOverride(override.copy(isActive = 1))
                    labelArchiveDao.updateAssignedIconKey(override.normalizedNote, override.categoryId)
                    importedOverrides++
                }
            }
        }
        BackupImportSummary(
            importedCount = imported,
            skippedDuplicates = skipped,
            importedOverridesCount = importedOverrides
        )
    }

    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
