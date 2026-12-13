package com.example

import com.example.data.BackupJsonCodec
import com.example.data.HistoryCategory
import com.example.data.HistoryEntity
import com.example.data.HistoryGroupEntity
import com.example.data.HistoryGroupItemEntity
import com.example.data.HistoryTextCodec
import com.example.data.LabelArchiveEntity
import com.example.domain.math.ExprToken
import com.example.domain.math.MathOp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTextCodecTest {

    @Test
    fun roundTripPreservesComplexAnnotatedExpressionAndSpecialCharacters() {
        val originalTokens = listOf<ExprToken>(
            ExprToken.ParenToken(id = 1, isOpen = true),
            ExprToken.NumberToken(
                id = 2,
                rawValue = "12500.75",
                label = "Kira [Ev: A]",
                detailNote = "Mayıs ayı ev kirası\nAidat hariç (ek: 150)"
            ),
            ExprToken.OperatorToken(id = 3, op = MathOp.ADD),
            ExprToken.NumberToken(
                id = 4,
                rawValue = "845.5",
                label = "Market",
                detailNote = "Migros alışverişi"
            ),
            ExprToken.OperatorToken(id = 5, op = MathOp.SUB),
            ExprToken.NumberToken(
                id = 6,
                rawValue = "120",
                label = "Market",
                detailNote = "İade düşüldü"
            ),
            ExprToken.ParenToken(id = 7, isOpen = false),
            ExprToken.OperatorToken(id = 8, op = MathOp.MUL),
            ExprToken.NumberToken(id = 9, rawValue = "2", label = "", detailNote = "Katsayı"),
            ExprToken.OperatorToken(id = 10, op = MathOp.ADD),
            ExprToken.NumberToken(id = 11, rawValue = "-50.25", label = "İndirim \\ Kupon", detailNote = "")
        )

        val timestamp = 1795800270000L
        val calcEntry = HistoryEntity(
            id = 10L,
            uuid = "550e8400-e29b-41d4-a716-446655440000",
            category = HistoryCategory.CALC,
            title = "Kira [Ev: A] · Market",
            tokensJson = BackupJsonCodec.encodeTokens(originalTokens),
            expressionPreview = "preview",
            canonicalResult = "26402.25",
            displayResult = "26\u202F402.25",
            createdAtMillis = timestamp
        )

        val proportionEntry = HistoryEntity(
            id = 11L,
            uuid = "550e8400-e29b-41d4-a716-446655440001",
            category = HistoryCategory.PROPORTION,
            title = "Doğru Orantı",
            tokensJson = "[]",
            expressionPreview = "100 → 250 | 40 → X",
            canonicalResult = "100",
            displayResult = "100",
            createdAtMillis = timestamp - 60_000L
        )

        val downloadEntry = HistoryEntity(
            id = 12L,
            uuid = "550e8400-e29b-41d4-a716-446655440002",
            category = HistoryCategory.DOWNLOAD,
            title = "İndirme Süresi (10 GB)",
            tokensJson = "[]",
            expressionPreview = "10 GB @ 100 Mbps",
            canonicalResult = "858.99",
            displayResult = "14 dk 18 sn (Bitiş ~20:15)",
            createdAtMillis = timestamp - 120_000L
        )

        val labels = listOf(
            LabelArchiveEntity(
                normalizedKey = LabelArchiveEntity.normalizeKey("Kira [Ev: A]"),
                displayLabel = "Kira [Ev: A]",
                assignedIconKey = "",
                usageCount = 3,
                lastCanonicalAmount = "12500.75",
                lastDetailNote = "Mayıs | Ev sahibi",
                firstUsedAtMillis = timestamp - 10_000L,
                lastUsedAtMillis = timestamp
            ),
            LabelArchiveEntity(
                normalizedKey = LabelArchiveEntity.normalizeKey("Market"),
                displayLabel = "Market",
                assignedIconKey = "",
                usageCount = 7,
                lastCanonicalAmount = "845.5",
                lastDetailNote = "Migros alışverişi",
                firstUsedAtMillis = timestamp - 20_000L,
                lastUsedAtMillis = timestamp
            )
        )

        val exportedText = HistoryTextCodec.encodeLedgerText(
            entries = listOf(calcEntry, proportionEntry, downloadEntry),
            labels = labels,
            exportedAtMillis = timestamp
        )

        assertFalse(HistoryTextCodec.isJsonBackup(exportedText))
        assertTrue(exportedText.contains("NOTLU HESAP — KALICI GEÇMİŞ DEFTERİ"))
        assertTrue(exportedText.contains("İSİM ARŞİVİ"))

        val decoded = HistoryTextCodec.decodeLedgerText(exportedText)
        assertEquals(3, decoded.entries.size)
        assertEquals(2, decoded.archivedLabels.size)

        // Verify CALC entry tokens & exact labels/notes/numbers
        val decodedCalc = decoded.entries[0]
        assertEquals(calcEntry.uuid, decodedCalc.uuid)
        assertEquals(HistoryCategory.CALC, decodedCalc.category)
        assertEquals(calcEntry.title, decodedCalc.title)
        assertEquals("26402.25", decodedCalc.canonicalResult)
        assertEquals(timestamp / 1000L, decodedCalc.createdAtMillis / 1000L)

        val decodedTokens = BackupJsonCodec.decodeTokens(decodedCalc.tokensJson)
        assertEquals(originalTokens.size, decodedTokens.size)
        originalTokens.forEachIndexed { idx, expected ->
            val actual = decodedTokens[idx]
            when (expected) {
                is ExprToken.NumberToken -> {
                    val actNum = actual as ExprToken.NumberToken
                    assertEquals("rawValue at $idx", expected.rawValue, actNum.rawValue)
                    assertEquals("label at $idx", expected.label, actNum.label)
                    assertEquals("detailNote at $idx", expected.detailNote, actNum.detailNote)
                }
                is ExprToken.OperatorToken -> {
                    val actOp = actual as ExprToken.OperatorToken
                    assertEquals("op at $idx", expected.op, actOp.op)
                }
                is ExprToken.ParenToken -> {
                    val actParen = actual as ExprToken.ParenToken
                    assertEquals("paren at $idx", expected.isOpen, actParen.isOpen)
                }
                is ExprToken.FunctionToken -> {
                    val actFunc = actual as ExprToken.FunctionToken
                    assertEquals("func at $idx", expected.func, actFunc.func)
                }
                is ExprToken.ConstantToken -> {
                    val actConst = actual as ExprToken.ConstantToken
                    assertEquals("const at $idx", expected.constant, actConst.constant)
                }
            }
        }

        // Verify PROPORTION & DOWNLOAD entries
        val decodedProp = decoded.entries[1]
        assertEquals(HistoryCategory.PROPORTION, decodedProp.category)
        assertEquals("100", decodedProp.canonicalResult)
        assertEquals(proportionEntry.uuid, decodedProp.uuid)

        val decodedDl = decoded.entries[2]
        assertEquals(HistoryCategory.DOWNLOAD, decodedDl.category)
        assertEquals("858.99", decodedDl.canonicalResult)
        assertEquals("14 dk 18 sn (Bitiş ~20:15)", decodedDl.displayResult)
        assertEquals(downloadEntry.uuid, decodedDl.uuid)

        // Verify Label Archive footer including '|' inside note
        assertEquals("Kira [Ev: A]", decoded.archivedLabels[0].displayLabel)
        assertEquals(3, decoded.archivedLabels[0].usageCount)
        assertEquals("12500.75", decoded.archivedLabels[0].lastCanonicalAmount)
        assertEquals("Mayıs | Ev sahibi", decoded.archivedLabels[0].lastDetailNote)
    }

    @Test
    fun parsesHandEditedPlainTextWithoutUuidOrOrdinals() {
        val handEdited = """
            ------------------------------------------------------------
            [28.11.2026 14:30] | Hesap | Kahve ve Yemek
            İfade : [Kahve: 145.50] + [Öğle Yemeği: 320]
            Notlar:
              • Kahve (145.50): Filtre kahve
              • Öğle Yemeği (320): Izgara tavuk
            Sonuç : = 465.5
            ------------------------------------------------------------
        """.trimIndent()

        val decoded = HistoryTextCodec.decodeLedgerText(handEdited)
        assertEquals(1, decoded.entries.size)
        val entry = decoded.entries[0]
        assertEquals("465.5", entry.canonicalResult)
        assertTrue(entry.uuid.isNotBlank())

        val tokens = BackupJsonCodec.decodeTokens(entry.tokensJson)
        val numbers = tokens.filterIsInstance<ExprToken.NumberToken>()
        assertEquals(2, numbers.size)
        assertEquals("Kahve", numbers[0].label)
        assertEquals("145.5", numbers[0].rawValue)
        assertEquals("Filtre kahve", numbers[0].detailNote)
        assertEquals("Öğle Yemeği", numbers[1].label)
        assertEquals("320", numbers[1].rawValue)
        assertEquals("Izgara tavuk", numbers[1].detailNote)
    }

    @Test
    fun detectsJsonVsPlainTextAccurately() {
        assertTrue(HistoryTextCodec.isJsonBackup("  \n {\"schemaVersion\":1,\"entries\":[]}"))
        assertTrue(HistoryTextCodec.isJsonBackup("\uFEFF{\"entries\":[]}"))
        assertFalse(HistoryTextCodec.isJsonBackup("====================================\nNOTLU HESAP"))
    }

    @Test
    fun roundTripPreservesDeletedNotesInDedicatedFooterSection() {
        val createdAt = 1795800270000L
        val deletedAt = createdAt + 95_000L

        val activeTokens = listOf<ExprToken>(
            ExprToken.NumberToken(id = 1, rawValue = "500", label = "Market", detailNote = "Haftalık")
        )
        val deletedTokens = listOf<ExprToken>(
            ExprToken.NumberToken(id = 1, rawValue = "1200", label = "Fatura", detailNote = "Yanlış girildi"),
            ExprToken.OperatorToken(id = 2, op = MathOp.ADD),
            ExprToken.NumberToken(id = 3, rawValue = "300", label = "Su", detailNote = "")
        )

        val activeEntry = HistoryEntity(
            id = 1L,
            uuid = "11111111-1111-4111-8111-111111111111",
            category = HistoryCategory.CALC,
            title = "Market",
            tokensJson = BackupJsonCodec.encodeTokens(activeTokens),
            expressionPreview = "500",
            canonicalResult = "500",
            displayResult = "500",
            createdAtMillis = createdAt,
            deletedAtMillis = null
        )
        val deletedEntry = HistoryEntity(
            id = 2L,
            uuid = "22222222-2222-4222-8222-222222222222",
            category = HistoryCategory.CALC,
            title = "Fatura · Su",
            tokensJson = BackupJsonCodec.encodeTokens(deletedTokens),
            expressionPreview = "1200 + 300",
            canonicalResult = "1500",
            displayResult = "1\u202F500",
            createdAtMillis = createdAt - 30_000L,
            deletedAtMillis = deletedAt
        )

        val exportedText = HistoryTextCodec.encodeLedgerText(
            entries = listOf(activeEntry, deletedEntry),
            labels = emptyList(),
            exportedAtMillis = deletedAt
        )

        val activeIdx = exportedText.indexOf(activeEntry.uuid)
        val deletedHeaderIdx = exportedText.indexOf("SİLİNEN NOTLAR VE KAYITLAR")
        val deletedEntryIdx = exportedText.indexOf(deletedEntry.uuid)
        assertTrue(activeIdx >= 0)
        assertTrue("Deleted section must appear after active entries", deletedHeaderIdx > activeIdx)
        assertTrue("Deleted entry must appear inside deleted footer section", deletedEntryIdx > deletedHeaderIdx)
        assertTrue(exportedText.contains("Silindi:"))

        val decoded = HistoryTextCodec.decodeLedgerText(exportedText)
        assertEquals(2, decoded.entries.size)
        val decodedActive = decoded.entries.first { it.uuid == activeEntry.uuid }
        val decodedDeleted = decoded.entries.first { it.uuid == deletedEntry.uuid }
        assertEquals(null, decodedActive.deletedAtMillis)
        assertTrue(decodedDeleted.deletedAtMillis != null)
        assertEquals(deletedAt / 1000L, decodedDeleted.deletedAtMillis!! / 1000L)
        assertEquals("1500", decodedDeleted.canonicalResult)

        // Also verify JSON backup round-trip preserves deletedAtMillis
        val json = BackupJsonCodec.encodeBackup(listOf(activeEntry, deletedEntry), deletedAt)
        val fromJson = BackupJsonCodec.decodeBackup(json)
        assertEquals(null, fromJson.first { it.uuid == activeEntry.uuid }.deletedAtMillis)
        assertEquals(deletedAt, fromJson.first { it.uuid == deletedEntry.uuid }.deletedAtMillis)
    }

    @Test
    fun roundTripPreservesNegativeExponentScientificNotationAndDetailNotes() {
        val tokens = listOf<ExprToken>(
            ExprToken.NumberToken(id = 1, rawValue = "1E-10", label = "Mikro", detailNote = "Çok küçük değer"),
            ExprToken.OperatorToken(id = 2, op = MathOp.ADD),
            ExprToken.NumberToken(id = 3, rawValue = "-2.5E-12", label = "", detailNote = "Sapma"),
            ExprToken.OperatorToken(id = 4, op = MathOp.MUL),
            ExprToken.NumberToken(id = 5, rawValue = "1E+18", label = "Ölçek", detailNote = "")
        )
        val entry = HistoryEntity(
            id = 50L,
            uuid = "33333333-3333-4333-8333-333333333333",
            category = HistoryCategory.CALC,
            title = "Bilimsel Hesap",
            tokensJson = BackupJsonCodec.encodeTokens(tokens),
            expressionPreview = "preview",
            canonicalResult = "-2500000",
            displayResult = "−2\u202F500\u202F000",
            createdAtMillis = 1795800270000L
        )
        val exported = HistoryTextCodec.encodeLedgerText(listOf(entry), emptyList())
        val decoded = HistoryTextCodec.decodeLedgerText(exported)
        assertEquals(1, decoded.entries.size)
        val restoredTokens = BackupJsonCodec.decodeTokens(decoded.entries[0].tokensJson)
        val nums = restoredTokens.filterIsInstance<ExprToken.NumberToken>()
        assertEquals(3, nums.size)
        assertEquals("1E-10", nums[0].rawValue)
        assertEquals("Çok küçük değer", nums[0].detailNote)
        assertEquals("-2.5E-12", nums[1].rawValue)
        assertEquals("Sapma", nums[1].detailNote)
        assertEquals("1E+18", nums[2].rawValue)
    }

    @Test
    fun englishLedgerRoundTripAndHandEditedEnglishTextParseLosslessly() {
        val createdAt = 1795800270000L
        val deletedAt = createdAt + 45_000L
        val tokens = listOf<ExprToken>(
            ExprToken.NumberToken(id = 1, rawValue = "1250.75", label = "Rent", detailNote = "May apartment rent"),
            ExprToken.OperatorToken(id = 2, op = MathOp.ADD),
            ExprToken.NumberToken(id = 3, rawValue = "89.25", label = "Power", detailNote = "")
        )
        val activeEntry = HistoryEntity(
            id = 1L,
            uuid = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
            category = HistoryCategory.CALC,
            title = "Rent · Power",
            tokensJson = BackupJsonCodec.encodeTokens(tokens),
            expressionPreview = "1250.75 + 89.25",
            canonicalResult = "1340",
            displayResult = "1\u202F340",
            createdAtMillis = createdAt
        )
        val deletedEntry = HistoryEntity(
            id = 2L,
            uuid = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
            category = HistoryCategory.PROPORTION,
            title = "Direct Ratio",
            tokensJson = "[]",
            expressionPreview = "100 → 250 | 40 → X",
            canonicalResult = "100",
            displayResult = "100",
            createdAtMillis = createdAt - 60_000L,
            deletedAtMillis = deletedAt
        )
        val labels = listOf(
            LabelArchiveEntity(
                normalizedKey = LabelArchiveEntity.normalizeKey("Rent"),
                displayLabel = "Rent",
                assignedIconKey = "",
                usageCount = 4,
                lastCanonicalAmount = "1250.75",
                lastDetailNote = "May apartment rent",
                firstUsedAtMillis = createdAt - 10_000L,
                lastUsedAtMillis = createdAt
            )
        )

        val englishText = HistoryTextCodec.encodeLedgerText(
            entries = listOf(activeEntry, deletedEntry),
            labels = labels,
            exportedAtMillis = deletedAt,
            isTurkish = false
        )
        assertTrue(englishText.contains("CALCULATOR — PERMANENT HISTORY LEDGER"))
        assertTrue(englishText.contains("LABEL ARCHIVE"))
        assertTrue(englishText.contains("DELETED NOTES & RECORDS"))
        assertTrue(englishText.contains("Expr  :"))
        assertTrue(englishText.contains("Result:"))
        assertTrue(englishText.contains("Deleted:"))

        val decoded = HistoryTextCodec.decodeLedgerText(englishText)
        assertEquals(2, decoded.entries.size)
        assertEquals(1, decoded.archivedLabels.size)
        val decActive = decoded.entries.first { it.uuid == activeEntry.uuid }
        val decDeleted = decoded.entries.first { it.uuid == deletedEntry.uuid }
        assertEquals("1340", decActive.canonicalResult)
        assertEquals(null, decActive.deletedAtMillis)
        assertEquals(HistoryCategory.PROPORTION, decDeleted.category)
        assertEquals("100", decDeleted.canonicalResult)
        assertTrue(decDeleted.deletedAtMillis != null)

        val handEditedEnglish = """
            ------------------------------------------------------------
            [28.11.2026 14:30] | Calc | Coffee and Lunch
            Expr  : [Coffee: 5.50] + [Lunch: 18]
            Notes :
              • Coffee (5.50): Filter coffee
              • Lunch (18): Grilled chicken
            Result: = 23.5
            ------------------------------------------------------------
        """.trimIndent()

        val decodedHand = HistoryTextCodec.decodeLedgerText(handEditedEnglish)
        assertEquals(1, decodedHand.entries.size)
        assertEquals("23.5", decodedHand.entries[0].canonicalResult)
        val nums = BackupJsonCodec.decodeTokens(decodedHand.entries[0].tokensJson)
            .filterIsInstance<ExprToken.NumberToken>()
        assertEquals(2, nums.size)
        assertEquals("Coffee", nums[0].label)
        assertEquals("5.5", nums[0].rawValue)
        assertEquals("Filter coffee", nums[0].detailNote)
        assertEquals("Lunch", nums[1].label)
        assertEquals("18", nums[1].rawValue)
        assertEquals("Grilled chicken", nums[1].detailNote)
    }

    @Test
    fun roundTripPreservesAdjacentNumbersAnd16DigitIntegersLosslessly() {
        val tokens = listOf<ExprToken>(
            ExprToken.NumberToken(id = 1, rawValue = "10", label = "", detailNote = ""),
            ExprToken.NumberToken(id = 2, rawValue = "20", label = "", detailNote = ""),
            ExprToken.OperatorToken(id = 3, op = MathOp.ADD),
            ExprToken.NumberToken(id = 4, rawValue = "1234567890123456", label = "IBAN Tutarı", detailNote = "Tam 16 hane")
        )
        val entry = HistoryEntity(
            id = 77L,
            uuid = "77777777-7777-4777-8777-777777777777",
            category = HistoryCategory.CALC,
            title = "IBAN Tutarı",
            tokensJson = BackupJsonCodec.encodeTokens(tokens),
            expressionPreview = "10 × 20 + 1234567890123456",
            canonicalResult = "1234567890123656",
            displayResult = "1\u202F234\u202F567\u202F890\u202F123\u202F656",
            createdAtMillis = 1795800270000L
        )
        val exported = HistoryTextCodec.encodeLedgerText(listOf(entry), emptyList())
        assertTrue("Adjacent numbers must emit explicit ×: $exported", exported.contains("10 × 20"))

        val decoded = HistoryTextCodec.decodeLedgerText(exported)
        assertEquals(1, decoded.entries.size)
        val restored = BackupJsonCodec.decodeTokens(decoded.entries[0].tokensJson)
        val restoredNums = restored.filterIsInstance<ExprToken.NumberToken>()
        assertEquals(listOf("10", "20", "1234567890123456"), restoredNums.map { it.rawValue })
        assertEquals("Tam 16 hane", restoredNums[2].detailNote)
        assertEquals("1234567890123656", decoded.entries[0].canonicalResult)
    }

    @Test
    fun roundTripPreservesHistoryGroupsAndMultiGroupMembershipsInTurkishAndEnglish() {
        val ts = 1795800270000L
        val e1 = HistoryEntity(
            id = 1L,
            uuid = "11111111-1111-4111-8111-111111111111",
            category = HistoryCategory.CALC,
            title = "Kira",
            tokensJson = BackupJsonCodec.encodeTokens(listOf(ExprToken.NumberToken(1L, "15000", "Kira"))),
            expressionPreview = "Kira(15 000)",
            canonicalResult = "15000",
            displayResult = "15\u202F000",
            createdAtMillis = ts
        )
        val e2 = HistoryEntity(
            id = 2L,
            uuid = "22222222-2222-4222-8222-222222222222",
            category = HistoryCategory.CALC,
            title = "Market",
            tokensJson = BackupJsonCodec.encodeTokens(listOf(ExprToken.NumberToken(2L, "1250.5", "Market"))),
            expressionPreview = "Market(1 250.5)",
            canonicalResult = "1250.5",
            displayResult = "1\u202F250.5",
            createdAtMillis = ts - 60_000L
        )
        val g1 = HistoryGroupEntity(
            id = 1L,
            uuid = "aaaaaaaa-0000-4000-8000-000000000001",
            name = "Ev | Sabit Giderler",
            createdAtMillis = ts
        )
        val g2 = HistoryGroupEntity(
            id = 2L,
            uuid = "aaaaaaaa-0000-4000-8000-000000000002",
            name = "Aralık",
            createdAtMillis = ts - 30_000L
        )
        val items = listOf(
            HistoryGroupItemEntity(id = 1L, groupUuid = g1.uuid, historyUuid = e1.uuid, addedAtMillis = ts),
            HistoryGroupItemEntity(id = 2L, groupUuid = g2.uuid, historyUuid = e1.uuid, addedAtMillis = ts),
            HistoryGroupItemEntity(id = 3L, groupUuid = g2.uuid, historyUuid = e2.uuid, addedAtMillis = ts)
        )

        // Turkish round-trip
        val trText = HistoryTextCodec.encodeLedgerText(
            entries = listOf(e1, e2),
            labels = emptyList(),
            exportedAtMillis = ts,
            isTurkish = true,
            groups = listOf(g1, g2),
            groupItems = items
        )
        assertTrue(trText.contains("GRUPLAR (2 GRUP)"))
        val decodedTr = HistoryTextCodec.decodeLedgerText(trText)
        assertEquals(2, decodedTr.entries.size)
        assertEquals(2, decodedTr.groups.size)
        assertEquals(3, decodedTr.groupItems.size)
        assertEquals("Ev | Sabit Giderler", decodedTr.groups[0].name)
        assertEquals(g1.uuid, decodedTr.groups[0].uuid)
        assertEquals("Aralık", decodedTr.groups[1].name)
        assertEquals(
            setOf(e1.uuid, e2.uuid),
            decodedTr.groupItems.filter { it.groupUuid == g2.uuid }.map { it.historyUuid }.toSet()
        )

        // English round-trip
        val enText = HistoryTextCodec.encodeLedgerText(
            entries = listOf(e1, e2),
            labels = emptyList(),
            exportedAtMillis = ts,
            isTurkish = false,
            groups = listOf(g1, g2),
            groupItems = items
        )
        assertTrue(enText.contains("GROUPS (2 GROUPS)"))
        val decodedEn = HistoryTextCodec.decodeLedgerText(enText)
        assertEquals(2, decodedEn.groups.size)
        assertEquals(3, decodedEn.groupItems.size)
        assertEquals("Ev | Sabit Giderler", decodedEn.groups[0].name)
    }

    @Test
    fun roundTripPreservesScientificFunctionsConstantsAndOperatorsInTextBackup() {
        val sciTokens = listOf<ExprToken>(
            ExprToken.FunctionToken(1L, com.example.domain.math.MathFunc.SIN),
            ExprToken.ParenToken(2L, true),
            ExprToken.NumberToken(3L, "30"),
            ExprToken.ParenToken(4L, false),
            ExprToken.OperatorToken(5L, MathOp.ADD),
            ExprToken.NumberToken(6L, "2"),
            ExprToken.OperatorToken(7L, MathOp.POW),
            ExprToken.NumberToken(8L, "3"),
            ExprToken.OperatorToken(9L, MathOp.ADD),
            ExprToken.ConstantToken(10L, com.example.domain.math.MathConst.PI)
        )
        val entry = HistoryEntity(
            id = 10L,
            uuid = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
            category = HistoryCategory.CALC,
            title = "Bilimsel",
            tokensJson = BackupJsonCodec.encodeTokens(sciTokens),
            expressionPreview = "sin(30) + 2 ^ 3 + π",
            canonicalResult = "11.64159265359",
            displayResult = "11.64159265359",
            createdAtMillis = 1795800270000L
        )
        val txt = HistoryTextCodec.encodeLedgerText(
            entries = listOf(entry),
            labels = emptyList(),
            exportedAtMillis = 1795800270000L,
            isTurkish = true
        )
        val decoded = HistoryTextCodec.decodeLedgerText(txt)
        assertEquals(1, decoded.entries.size)
        val reparsed = BackupJsonCodec.decodeTokens(decoded.entries[0].tokensJson)
        assertEquals(sciTokens.size, reparsed.size)
        assertTrue(reparsed[0] is ExprToken.FunctionToken)
        assertEquals(com.example.domain.math.MathFunc.SIN, (reparsed[0] as ExprToken.FunctionToken).func)
        assertEquals(MathOp.POW, (reparsed[6] as ExprToken.OperatorToken).op)
        assertEquals(com.example.domain.math.MathConst.PI, (reparsed[9] as ExprToken.ConstantToken).constant)
    }

    @Test
    fun roundTripPreservesCustomCategoryOverridesInBothTurkishAndEnglish() {
        val ts = 1795800270000L
        val overrides = listOf(
            com.example.data.UserCategoryOverrideEntity(
                normalizedNote = "ornek",
                categoryId = "gifts_family",
                updatedAtMillis = ts,
                isActive = 1
            ),
            com.example.data.UserCategoryOverrideEntity(
                normalizedNote = "ozel harcama",
                categoryId = "finance",
                updatedAtMillis = ts - 60_000L,
                isActive = 1
            ),
            com.example.data.UserCategoryOverrideEntity(
                normalizedNote = "inactive_should_skip",
                categoryId = "other",
                updatedAtMillis = ts,
                isActive = 0
            )
        )

        val trText = HistoryTextCodec.encodeLedgerText(
            entries = emptyList(),
            labels = emptyList(),
            exportedAtMillis = ts,
            isTurkish = true,
            categoryOverrides = overrides
        )
        assertTrue(trText.contains("ÖZEL KATEGORİLER (2 KATEGORİ)"))
        assertFalse(trText.contains("inactive_should_skip"))
        val decodedTr = HistoryTextCodec.decodeLedgerText(trText)
        assertEquals(2, decodedTr.categoryOverrides.size)
        assertEquals("ornek", decodedTr.categoryOverrides[0].normalizedNote)
        assertEquals("gifts_family", decodedTr.categoryOverrides[0].categoryId)
        assertEquals("ozel harcama", decodedTr.categoryOverrides[1].normalizedNote)
        assertEquals("finance", decodedTr.categoryOverrides[1].categoryId)

        val enText = HistoryTextCodec.encodeLedgerText(
            entries = emptyList(),
            labels = emptyList(),
            exportedAtMillis = ts,
            isTurkish = false,
            categoryOverrides = overrides
        )
        assertTrue(enText.contains("CUSTOM CATEGORIES (2 OVERRIDES)"))
        val decodedEn = HistoryTextCodec.decodeLedgerText(enText)
        assertEquals(2, decodedEn.categoryOverrides.size)
        assertEquals("gifts_family", decodedEn.categoryOverrides[0].categoryId)
    }

    @Test
    fun localizedFilenamesAndGenericTitlesAdaptCleanlyBetweenEnglishAndTurkish() {
        assertEquals("NotluHesap_Gecmis.txt", com.example.data.DocumentsSyncManager.syncFileName(isTurkish = true))
        assertEquals("NoteCalculator_History.txt", com.example.data.DocumentsSyncManager.syncFileName(isTurkish = false))
        assertEquals("Documents/NotluHesap_Gecmis.txt", com.example.data.DocumentsSyncManager.publicLocationLabel(isTurkish = true))
        assertEquals("Documents/NoteCalculator_History.txt", com.example.data.DocumentsSyncManager.publicLocationLabel(isTurkish = false))
        assertEquals("NotluHesap_Gecmis_20261212_1500.txt", com.example.data.DocumentsSyncManager.exportFileName("20261212_1500", isTurkish = true))
        assertEquals("NoteCalculator_History_20261212_1500.txt", com.example.data.DocumentsSyncManager.exportFileName("20261212_1500", isTurkish = false))

        // Cross-language file discovery recognizes BOTH TR and EN primary, indexed, and timestamped backups
        assertTrue(com.example.data.DocumentsSyncManager.isLedgerFileName("NotluHesap_Gecmis.txt"))
        assertTrue(com.example.data.DocumentsSyncManager.isLedgerFileName("NotluHesap_Gecmis_20261212_1500.txt"))
        assertTrue(com.example.data.DocumentsSyncManager.isLedgerFileName("NoteCalculator_History.txt"))
        assertTrue(com.example.data.DocumentsSyncManager.isLedgerFileName("NoteCalculator_History_20261212_1500.txt"))
        assertFalse(com.example.data.DocumentsSyncManager.isLedgerFileName("random_notes.txt"))
        assertTrue(com.example.data.DocumentsSyncManager.isPrimaryOrIndexedSyncFileName("NoteCalculator_History (1).txt"))
        assertTrue(com.example.data.DocumentsSyncManager.isPrimaryOrIndexedSyncFileName("NotluHesap_Gecmis (2).txt"))
        assertFalse(com.example.data.DocumentsSyncManager.isPrimaryOrIndexedSyncFileName("NoteCalculator_History_20261212_1500.txt"))

        // Generic "Hesaplama" stored in Room exports as "Calculation" in English (and vice versa)
        val trUntitled = HistoryEntity(
            id = 1L,
            uuid = "eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee",
            category = HistoryCategory.CALC,
            title = "Hesaplama",
            tokensJson = BackupJsonCodec.encodeTokens(listOf(ExprToken.NumberToken(1L, "42"))),
            expressionPreview = "42",
            canonicalResult = "42",
            displayResult = "42",
            createdAtMillis = 1795800270000L
        )
        val enExport = HistoryTextCodec.encodeLedgerText(listOf(trUntitled), isTurkish = false)
        assertTrue(enExport.contains("| Calc | Calculation"))
        assertFalse(enExport.contains("Hesaplama"))

        val enUntitled = trUntitled.copy(title = "Calculation")
        val trExport = HistoryTextCodec.encodeLedgerText(listOf(enUntitled), isTurkish = true)
        assertTrue(trExport.contains("| Hesap | Hesaplama"))
        assertFalse(trExport.contains("| Calculation"))
    }
}
