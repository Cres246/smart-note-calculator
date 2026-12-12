package com.example

import com.example.data.HistoryCategory
import com.example.data.HistoryDao
import com.example.data.HistoryEntity
import com.example.data.HistoryGroupDao
import com.example.data.HistoryGroupEntity
import com.example.data.HistoryGroupItemEntity
import com.example.data.HistoryRepository
import com.example.data.LabelArchiveDao
import com.example.data.LabelArchiveEntity
import com.example.data.TransactionRunner
import com.example.data.UserCategoryOverrideDao
import com.example.data.UserCategoryOverrideEntity
import com.example.domain.math.ExprToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryRepositoryTest {

    private class CountingTransactionRunner : TransactionRunner {
        var transactionCount: Int = 0
        override suspend fun <T> runInTransaction(block: suspend () -> T): T {
            transactionCount++
            return block()
        }
    }

    private class FakeHistoryDao : HistoryDao {
        private var nextId = 1L
        private val rows = MutableStateFlow<List<HistoryEntity>>(emptyList())

        override fun getAllHistory(): Flow<List<HistoryEntity>> = rows
        override fun getActiveHistory(): Flow<List<HistoryEntity>> =
            rows.map { list -> list.filter { it.deletedAtMillis == null } }
        override fun getActiveHistoryWindow(limit: Int): Flow<List<HistoryEntity>> =
            rows.map { list -> list.filter { it.deletedAtMillis == null }.take(limit) }
        override fun getActiveHistoryByCreatedRange(startMillis: Long, endMillisExclusive: Long): Flow<List<HistoryEntity>> =
            rows.map { list ->
                list.filter {
                    it.deletedAtMillis == null &&
                        it.createdAtMillis >= startMillis &&
                        it.createdAtMillis < endMillisExclusive
                }
            }
        override fun getActiveHistoryCount(): Flow<Int> =
            rows.map { list -> list.count { it.deletedAtMillis == null } }
        override fun getActiveHistoryYears(): Flow<List<Int>> =
            rows.map { list ->
                val cal = java.util.Calendar.getInstance()
                list.filter { it.deletedAtMillis == null }.map {
                    cal.timeInMillis = it.createdAtMillis
                    cal.get(java.util.Calendar.YEAR)
                }.distinct()
            }
        override fun getDeletedHistory(): Flow<List<HistoryEntity>> =
            rows.map { list -> list.filter { it.deletedAtMillis != null } }
        override fun getDeletedHistoryWindow(limit: Int): Flow<List<HistoryEntity>> =
            rows.map { list -> list.filter { it.deletedAtMillis != null }.take(limit) }
        override fun getDeletedHistoryByDateRange(startMillis: Long, endMillisExclusive: Long): Flow<List<HistoryEntity>> =
            rows.map { list ->
                list.filter {
                    val del = it.deletedAtMillis ?: return@filter false
                    (it.createdAtMillis >= startMillis && it.createdAtMillis < endMillisExclusive) ||
                        (del >= startMillis && del < endMillisExclusive)
                }
            }
        override fun getDeletedHistoryCount(): Flow<Int> =
            rows.map { list -> list.count { it.deletedAtMillis != null } }
        override fun getDeletedHistoryYears(): Flow<List<Int>> =
            rows.map { list ->
                val cal = java.util.Calendar.getInstance()
                list.filter { it.deletedAtMillis != null }.flatMap {
                    val years = mutableListOf<Int>()
                    cal.timeInMillis = it.createdAtMillis
                    years.add(cal.get(java.util.Calendar.YEAR))
                    it.deletedAtMillis?.let { d ->
                        cal.timeInMillis = d
                        years.add(cal.get(java.util.Calendar.YEAR))
                    }
                    years
                }.distinct()
            }
        override suspend fun hasAnyHistory(): Boolean = rows.value.isNotEmpty()
        override suspend fun getAllHistorySnapshot(): List<HistoryEntity> = rows.value

        override suspend fun insertIfNew(entry: HistoryEntity): Long {
            if (rows.value.any { it.uuid == entry.uuid }) return -1L
            val id = if (entry.id > 0L) entry.id else nextId++
            rows.value = listOf(entry.copy(id = id)) + rows.value
            return id
        }

        override suspend fun updateTitle(id: Long, title: String) {
            rows.value = rows.value.map { if (it.id == id) it.copy(title = title) else it }
        }

        override suspend fun softDeleteEntry(id: Long, deletedAtMillis: Long) {
            rows.value = rows.value.map { if (it.id == id) it.copy(deletedAtMillis = deletedAtMillis) else it }
        }

        override suspend fun restoreEntry(id: Long) {
            rows.value = rows.value.map { if (it.id == id) it.copy(deletedAtMillis = null) else it }
        }

        override suspend fun updateCalculationRecord(
            id: Long,
            title: String,
            tokensJson: String,
            expressionPreview: String,
            canonicalResult: String,
            displayResult: String
        ) {
            rows.value = rows.value.map {
                if (it.id == id) {
                    it.copy(
                        title = title,
                        tokensJson = tokensJson,
                        expressionPreview = expressionPreview,
                        canonicalResult = canonicalResult,
                        displayResult = displayResult
                    )
                } else {
                    it
                }
            }
        }
    }

    private class FakeLabelArchiveDao : LabelArchiveDao {
        private var nextId = 1L
        private val rows = MutableStateFlow<List<LabelArchiveEntity>>(emptyList())

        override fun getAllLabels(): Flow<List<LabelArchiveEntity>> = rows
        override suspend fun getAllLabelsSnapshot(): List<LabelArchiveEntity> = rows.value
        override suspend fun findByNormalizedKey(normalizedKey: String): LabelArchiveEntity? =
            rows.value.firstOrNull { it.normalizedKey == normalizedKey }

        override suspend fun insertIfNew(entity: LabelArchiveEntity): Long {
            if (rows.value.any { it.normalizedKey == entity.normalizedKey }) return -1L
            val id = nextId++
            rows.value = rows.value + entity.copy(id = id)
            return id
        }

        override suspend fun updateExisting(
            normalizedKey: String,
            displayLabel: String,
            usageCount: Int,
            lastCanonicalAmount: String,
            lastDetailNote: String,
            lastUsedAtMillis: Long
        ) {
            rows.value = rows.value.map {
                if (it.normalizedKey == normalizedKey) {
                    it.copy(
                        displayLabel = displayLabel,
                        usageCount = usageCount,
                        lastCanonicalAmount = lastCanonicalAmount,
                        lastDetailNote = lastDetailNote,
                        lastUsedAtMillis = lastUsedAtMillis
                    )
                } else {
                    it
                }
            }
        }

        override suspend fun updateAssignedIconKey(normalizedKey: String, assignedIconKey: String) {
            rows.value = rows.value.map {
                if (it.normalizedKey == normalizedKey) it.copy(assignedIconKey = assignedIconKey) else it
            }
        }
    }

    private class FakeHistoryGroupDao : HistoryGroupDao {
        private var nextGroupId = 1L
        private var nextItemId = 1L
        private val groups = MutableStateFlow<List<HistoryGroupEntity>>(emptyList())
        private val items = MutableStateFlow<List<HistoryGroupItemEntity>>(emptyList())

        override fun getActiveGroups(): Flow<List<HistoryGroupEntity>> =
            groups.map { l -> l.filter { it.deletedAtMillis == null } }
        override suspend fun getActiveGroupsSnapshot(): List<HistoryGroupEntity> =
            groups.value.filter { it.deletedAtMillis == null }
        override suspend fun findGroupByUuid(uuid: String): HistoryGroupEntity? =
            groups.value.firstOrNull { it.uuid == uuid }
        override suspend fun insertGroupIfNew(group: HistoryGroupEntity): Long {
            if (groups.value.any { it.uuid == group.uuid }) return -1L
            val id = nextGroupId++
            groups.value = groups.value + group.copy(id = id)
            return id
        }
        override suspend fun updateGroupName(uuid: String, name: String) {
            groups.value = groups.value.map { if (it.uuid == uuid) it.copy(name = name, deletedAtMillis = null) else it }
        }
        override suspend fun softDeleteGroup(uuid: String, deletedAtMillis: Long) {
            groups.value = groups.value.map { if (it.uuid == uuid) it.copy(deletedAtMillis = deletedAtMillis) else it }
        }
        override fun getActiveGroupItems(): Flow<List<HistoryGroupItemEntity>> =
            items.map { l -> l.filter { it.removedAtMillis == null } }
        override suspend fun getActiveGroupItemsSnapshot(): List<HistoryGroupItemEntity> =
            items.value.filter { it.removedAtMillis == null }
        override suspend fun getActiveItemsForGroup(groupUuid: String): List<HistoryGroupItemEntity> =
            items.value.filter { it.groupUuid == groupUuid && it.removedAtMillis == null }
        override suspend fun findMembership(groupUuid: String, historyUuid: String): HistoryGroupItemEntity? =
            items.value.firstOrNull { it.groupUuid == groupUuid && it.historyUuid == historyUuid }
        override suspend fun insertMembershipIfNew(item: HistoryGroupItemEntity): Long {
            if (items.value.any { it.groupUuid == item.groupUuid && it.historyUuid == item.historyUuid }) return -1L
            val id = nextItemId++
            items.value = items.value + item.copy(id = id)
            return id
        }
        override suspend fun activateMembership(groupUuid: String, historyUuid: String, addedAtMillis: Long) {
            items.value = items.value.map {
                if (it.groupUuid == groupUuid && it.historyUuid == historyUuid) {
                    it.copy(removedAtMillis = null, addedAtMillis = addedAtMillis)
                } else {
                    it
                }
            }
        }
        override suspend fun deactivateMembership(groupUuid: String, historyUuid: String, removedAtMillis: Long) {
            items.value = items.value.map {
                if (it.groupUuid == groupUuid && it.historyUuid == historyUuid) {
                    it.copy(removedAtMillis = removedAtMillis)
                } else {
                    it
                }
            }
        }
    }

    private class FakeOverrideDao : UserCategoryOverrideDao {
        private val rows = MutableStateFlow<List<UserCategoryOverrideEntity>>(emptyList())
        override fun getActiveOverrides(): Flow<List<UserCategoryOverrideEntity>> =
            rows.map { l -> l.filter { it.isActive == 1 } }
        override suspend fun getActiveOverridesSnapshot(): List<UserCategoryOverrideEntity> =
            rows.value.filter { it.isActive == 1 }
        override suspend fun upsertOverride(entity: UserCategoryOverrideEntity) {
            rows.value = rows.value.filterNot { it.normalizedNote == entity.normalizedNote } + entity
        }
        override suspend fun deactivateAll(updatedAtMillis: Long) {
            rows.value = rows.value.map { it.copy(isActive = 0, updatedAtMillis = updatedAtMillis) }
        }
    }

    @Test
    fun exportAndImportPreserveHistoryGroupsLabelsAndCategoryOverridesAtomically() = runTest {
        val tx1 = CountingTransactionRunner()
        val repo1 = HistoryRepository(
            FakeHistoryDao(), FakeLabelArchiveDao(), FakeHistoryGroupDao(), FakeOverrideDao(), tx1
        )

        val rowId = repo1.upsertCalculation(
            existingId = null,
            tokens = listOf(ExprToken.NumberToken(1L, "750", label = "Ahmet", detailNote = "Doğum günü")),
            canonicalResult = "750"
        )
        assertNotNull(rowId)
        repo1.recordLabelUsage("Ahmet", "750", "Doğum günü")
        repo1.saveUserCategoryOverride("ahmet", "Ahmet", "gifts_family", nowMillis = 1795800270000L)

        val savedUuid = repo1.exportReadableText(isTurkish = true)
        assertTrue(savedUuid.contains("ÖZEL KATEGORİLER"))
        assertTrue(savedUuid.contains("~ ahmet => gifts_family"))

        // Import into a brand-new repository and verify atomicity + full restoration
        val tx2 = CountingTransactionRunner()
        val overrideDao2 = FakeOverrideDao()
        val repo2 = HistoryRepository(
            FakeHistoryDao(), FakeLabelArchiveDao(), FakeHistoryGroupDao(), overrideDao2, tx2
        )
        assertFalse(repo2.hasAnyPersistedData())

        val summary = repo2.importBackupAutoDetect(savedUuid)
        assertEquals(1, summary.importedCount)
        assertEquals(0, summary.skippedDuplicates)
        assertEquals(1, summary.importedOverridesCount)
        assertEquals(1, tx2.transactionCount)
        assertTrue(repo2.hasAnyPersistedData())

        val restoredOverrides = overrideDao2.getActiveOverridesSnapshot()
        assertEquals(1, restoredOverrides.size)
        assertEquals("ahmet", restoredOverrides[0].normalizedNote)
        assertEquals("gifts_family", restoredOverrides[0].categoryId)

        // Re-importing the exact same backup skips duplicates cleanly
        val secondSummary = repo2.importBackupAutoDetect(savedUuid)
        assertEquals(0, secondSummary.importedCount)
        assertEquals(1, secondSummary.skippedDuplicates)
    }

    @Test
    fun groupCreateAndUpdateExecuteAtomicallyAndSoftRemoveDeselectedItems() = runTest {
        val tx = CountingTransactionRunner()
        val groupDao = FakeHistoryGroupDao()
        val repo = HistoryRepository(
            FakeHistoryDao(), FakeLabelArchiveDao(), groupDao, FakeOverrideDao(), tx
        )

        val created = repo.createGroup("Aylık", listOf("u1", "u2"), nowMillis = 1000L)
        assertNotNull(created)
        assertEquals(1, tx.transactionCount)
        assertEquals(setOf("u1", "u2"), groupDao.getActiveItemsForGroup(created!!.uuid).map { it.historyUuid }.toSet())

        repo.updateGroup(created.uuid, "Aylık Sabit", setOf("u2", "u3"), nowMillis = 2000L)
        assertEquals(2, tx.transactionCount)
        assertEquals("Aylık Sabit", groupDao.findGroupByUuid(created.uuid)?.name)
        assertEquals(setOf("u2", "u3"), groupDao.getActiveItemsForGroup(created.uuid).map { it.historyUuid }.toSet())
        // Soft-removed u1 is still preserved in table with removedAtMillis != null (zero SQL DELETE!)
        assertEquals(2000L, groupDao.findMembership(created.uuid, "u1")?.removedAtMillis)
    }
}
