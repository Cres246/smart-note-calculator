package com.example

import com.example.data.BackupJsonCodec
import com.example.data.HistoryCategory
import com.example.data.HistoryEntity
import com.example.data.HistoryGroupEntity
import com.example.data.HistoryGroupItemEntity
import com.example.data.LabelArchiveEntity
import com.example.domain.categorizer.NoteCategorizerLoader
import com.example.domain.math.ExprToken
import com.example.domain.math.MathOp
import com.example.ui.viewmodel.HistoryDateFilter
import com.example.ui.viewmodel.HistoryLedgerAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HistoryLedgerAggregatorTest {

    private val engine by lazy {
        val dir = listOf(
            File("src/main/assets/categorizer"),
            File("app/src/main/assets/categorizer")
        ).first { it.isDirectory }
        NoteCategorizerLoader.loadFromDirectory(dir)
    }

    @Test
    fun lruCacheSharesParsedEntriesAcrossCardsSearchCategoriesAndLabelArchive() {
        val aggregator = HistoryLedgerAggregator(maxCacheEntries = 64)
        val tokens1 = listOf<ExprToken>(
            ExprToken.NumberToken(1L, "12000", label = "Kira", detailNote = "Ev kirası"),
            ExprToken.OperatorToken(2L, MathOp.ADD),
            ExprToken.NumberToken(3L, "450.5", label = "Süt", detailNote = "Market")
        )
        val entry1 = HistoryEntity(
            id = 101L,
            uuid = "u-101",
            category = HistoryCategory.CALC,
            title = "Kira · Süt",
            tokensJson = BackupJsonCodec.encodeTokens(tokens1),
            expressionPreview = "Kira: 12000 + Süt: 450.5",
            canonicalResult = "12450.5",
            displayResult = "12\u202F450.5",
            createdAtMillis = 1795800000000L
        )
        val entry2 = HistoryEntity(
            id = 102L,
            uuid = "u-102",
            category = HistoryCategory.CALC,
            title = "Süt",
            tokensJson = BackupJsonCodec.encodeTokens(listOf(ExprToken.NumberToken(4L, "149.5", label = "Süt"))),
            expressionPreview = "Süt: 149.5",
            canonicalResult = "149.5",
            displayResult = "149.5",
            createdAtMillis = 1795800060000L
        )

        val card = aggregator.buildHistoryCardModel(entry1, listOf("Aylık"), isTurkish = true, engine = engine, overrides = emptyMap())
        assertEquals("housing", card.primaryCategoryId)
        assertEquals("Aylık", card.groupBadgeText)
        assertTrue(card.detailNotesLine.contains("Ev kirası"))
        assertEquals(1, aggregator.cacheSize())

        // Cached search matches category name, detail note, and raw value
        assertTrue(aggregator.matchesHistorySearch(entry1, "Ev kirası", engine, emptyMap(), isTurkish = true))
        assertTrue(aggregator.matchesHistorySearch(entry1, "Market & Manav", engine, emptyMap(), isTurkish = true))
        assertFalse(aggregator.matchesHistorySearch(entry1, "uçak bileti", engine, emptyMap(), isTurkish = true))

        // Auto-categories aggregate BigDecimal totals across both entries
        val cats = aggregator.buildAutoCategorySummaries(listOf(entry2, entry1), isTurkish = true, engine = engine, overrides = emptyMap())
        val groceries = cats.first { it.category.id == "groceries" }
        assertEquals(2, groceries.noteCount)
        assertEquals("600", groceries.totalCanonicalAmount)

        // Label archive sums Süt across both entries (450.5 + 149.5 = 600)
        val archive = aggregator.buildLabelArchiveSummaries(
            archivedLabels = emptyList<LabelArchiveEntity>(),
            allEntries = listOf(entry2, entry1),
            engine = engine,
            overrides = emptyMap(),
            isTurkish = true
        )
        val sut = archive.first { it.displayLabel == "Süt" }
        assertEquals(2, sut.occurrenceCount)
        assertEquals("600", sut.totalCanonicalAmount)
        assertEquals("groceries", sut.categoryId)

        // User override flips category immediately after cache invalidation
        val overrides = mapOf("sut" to "health")
        aggregator.invalidateCache()
        assertEquals(0, aggregator.cacheSize())
        val overriddenCard = aggregator.buildHistoryCardModel(entry2, emptyList(), isTurkish = true, engine = engine, overrides = overrides)
        assertEquals("health", overriddenCard.primaryCategoryId)
    }

    @Test
    fun groupSummariesComputeExactBigDecimalTotalAndFilterByQuery() {
        val aggregator = HistoryLedgerAggregator()
        val e1 = HistoryEntity(1L, "u1", HistoryCategory.CALC, "Kira", "[]", "100", "100.25", "100.25", 1795800000000L)
        val e2 = HistoryEntity(2L, "u2", HistoryCategory.CALC, "Su", "[]", "50", "50.75", "50.75", 1795800060000L)
        val group = HistoryGroupEntity(1L, "g1", "Ev Giderleri", 1795800000000L)
        val links = listOf(
            HistoryGroupItemEntity(1L, "g1", "u1", 1795800000000L),
            HistoryGroupItemEntity(2L, "g1", "u2", 1795800060000L)
        )
        val summaries = aggregator.buildHistoryGroupSummaries(
            groups = listOf(group),
            items = links,
            activeEntries = listOf(e2, e1),
            query = "",
            dateFilter = HistoryDateFilter(),
            engine = engine,
            overrides = emptyMap(),
            isTurkish = true
        )
        assertEquals(1, summaries.size)
        assertEquals(2, summaries[0].noteCount)
        assertEquals("151", summaries[0].totalCanonicalAmount)
    }

    @Test
    fun filterDeletedEntriesSupportsTextCategoryAndCreatedOrDeletedDateMatching() {
        val aggregator = HistoryLedgerAggregator(maxCacheEntries = 64)
        val utc = java.util.TimeZone.getTimeZone("UTC")
        fun utcMillis(y: Int, m: Int, d: Int): Long = java.util.Calendar.getInstance(utc).apply {
            clear()
            set(y, m - 1, d, 12, 0, 0)
        }.timeInMillis

        val delRent = HistoryEntity(
            id = 201L,
            uuid = "del-201",
            category = HistoryCategory.CALC,
            title = "Kira",
            tokensJson = BackupJsonCodec.encodeTokens(
                listOf(ExprToken.NumberToken(1L, "15000", label = "Kira", detailNote = "Ev sahibi"))
            ),
            expressionPreview = "Kira: 15000",
            canonicalResult = "15000",
            displayResult = "15\u202F000",
            createdAtMillis = utcMillis(2026, 4, 1),
            deletedAtMillis = utcMillis(2026, 6, 15)
        )
        val delMilk = HistoryEntity(
            id = 202L,
            uuid = "del-202",
            category = HistoryCategory.CALC,
            title = "Süt",
            tokensJson = BackupJsonCodec.encodeTokens(
                listOf(ExprToken.NumberToken(2L, "120", label = "Süt", detailNote = "Günlük market"))
            ),
            expressionPreview = "Süt: 120",
            canonicalResult = "120",
            displayResult = "120",
            createdAtMillis = utcMillis(2026, 5, 20),
            deletedAtMillis = utcMillis(2026, 5, 21)
        )
        val allDeleted = listOf(delRent, delMilk)

        // Text search on detail note & auto-category
        val byDetail = aggregator.filterDeletedEntries(allDeleted, "Ev sahibi", HistoryDateFilter(), engine, emptyMap(), true, utc)
        assertEquals(listOf(delRent), byDetail)

        val byCategory = aggregator.filterDeletedEntries(allDeleted, "Market & Manav", HistoryDateFilter(), engine, emptyMap(), true, utc)
        assertEquals(listOf(delMilk), byCategory)

        // Date search matches creation date (April 1) AND deletion date (June 15)
        val byCreatedDate = aggregator.filterDeletedEntries(
            allDeleted, "", HistoryDateFilter(year = 2026, month = 4, day = 1), engine, emptyMap(), true, utc
        )
        assertEquals(listOf(delRent), byCreatedDate)

        val byDeletedDate = aggregator.filterDeletedEntries(
            allDeleted, "", HistoryDateFilter(year = 2026, month = 6, day = 15), engine, emptyMap(), true, utc
        )
        assertEquals(listOf(delRent), byDeletedDate)

        // Combined text + date search
        val combinedNoMatch = aggregator.filterDeletedEntries(
            allDeleted, "Süt", HistoryDateFilter(year = 2026, month = 6), engine, emptyMap(), true, utc
        )
        assertTrue(combinedNoMatch.isEmpty())

        // Zero-card-allocation category matcher
        assertTrue(aggregator.entryMatchesCategory(delRent, "housing", engine, emptyMap(), true))
        assertFalse(aggregator.entryMatchesCategory(delRent, "groceries", engine, emptyMap(), true))
        assertTrue(aggregator.entryMatchesCategory(delMilk, "groceries", engine, emptyMap(), true))
    }
}
