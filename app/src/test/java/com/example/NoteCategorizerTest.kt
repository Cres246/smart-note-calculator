package com.example

import com.example.data.BackupJsonCodec
import com.example.domain.categorizer.CategoryCatalog
import com.example.domain.categorizer.NoteCategorizerEngine
import com.example.domain.categorizer.NoteCategorizerLoader
import com.example.domain.categorizer.NoteCategorizerNormalizer
import com.example.domain.math.ExprToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * Full verification suite for the offline bilingual (TR/EN) auto-categorizer engine,
 * covering all 28 mandatory specification scenarios plus modular pack extensibility,
 * sub-millisecond performance, and BackupJsonCodec round-trip preservation.
 */
class NoteCategorizerTest {

    companion object {
        private lateinit var engine: NoteCategorizerEngine

        @BeforeClass
        @JvmStatic
        fun setUpEngine() {
            val candidates = listOf(
                File("src/main/assets/categorizer"),
                File("app/src/main/assets/categorizer")
            )
            val assetsDir = candidates.firstOrNull { it.isDirectory }
                ?: error("Could not locate assets/categorizer directory from ${File(".").absolutePath}")
            engine = NoteCategorizerLoader.loadFromDirectory(assetsDir)
        }
    }

    private fun assertCat(
        rawNote: String,
        lang: String,
        expectedCategoryId: String,
        expectedEmoji: String,
        overrides: Map<String, String> = emptyMap()
    ) {
        val result = engine.categorize(rawNote, activeLang = lang, userOverrides = overrides)
        assertEquals("Category mismatch for '$rawNote' ($lang)", expectedCategoryId, result.category.id)
        assertEquals("Emoji mismatch for '$rawNote' ($lang)", expectedEmoji, result.category.emoji)
    }

    @Test
    fun scenario01_basicTurkishStem() {
        assertCat("elma", "tr", "groceries", "🛒")
    }

    @Test
    fun scenario02_turkishSuffixPrefixMatch() {
        assertCat("elmaları aldım", "tr", "groceries", "🛒")
    }

    @Test
    fun scenario03_exactBeatsPrefix_elmasVsElma() {
        assertCat("elmas yüzük", "tr", "shopping", "🛍️")
        assertCat("elmas", "tr", "shopping", "🛍️")
    }

    @Test
    fun scenario04_shortWordExactMatch_su() {
        assertCat("su", "tr", "groceries", "🛒")
    }

    @Test
    fun scenario05_phraseAndPriority_suFaturasi() {
        assertCat("su faturası", "tr", "bills", "🧾")
    }

    @Test
    fun scenario06_noFalseSubstringCollision_internetVsEt() {
        assertCat("internet", "tr", "bills", "🧾")
    }

    @Test
    fun scenario07_turkishAsciiFoldingAndCase_dogalgaz() {
        assertCat("DOĞALGAZ", "tr", "bills", "🧾")
        assertCat("dogalgaz", "tr", "bills", "🧾")
    }

    @Test
    fun scenario08_apostropheSplitAndShortBrand_bim() {
        assertCat("BİM'den aldım", "tr", "groceries", "🛒")
    }

    @Test
    fun scenario09_longBrandPrefixMatch_migros() {
        assertCat("Migrostan alışveriş", "tr", "groceries", "🛒")
    }

    @Test
    fun scenario10_billsPrefix_elektrik() {
        assertCat("elektrik", "tr", "bills", "🧾")
    }

    @Test
    fun scenario11_exactBeatsPrefix_elektrikciVsElektrik() {
        assertCat("elektrikçi", "tr", "home_repair", "🛠️")
    }

    @Test
    fun scenario12_asciiFoldNoCollision_muzVsMuze() {
        assertCat("muz", "tr", "groceries", "🛒")
        assertCat("müze", "tr", "entertainment", "🎬")
    }

    @Test
    fun scenario13_exactNoPrefixLeak_biraVsBiraz() {
        assertCat("bira", "tr", "dining", "🍔")
        assertCat("biraz", "tr", "other", "📌")
    }

    @Test
    fun scenario14_asciiFoldNoCollision_disciVsDisari() {
        assertCat("dişçi", "tr", "health", "💊")
        assertCat("dışarı", "tr", "other", "📌")
    }

    @Test
    fun scenario15_phraseBeatsSingleWord_armutVsArmutNakliye() {
        assertCat("armut", "tr", "groceries", "🛒")
        assertCat("armut nakliye", "tr", "housing", "🏠")
    }

    @Test
    fun scenario16_activeLangPriorityTr_hat() {
        assertCat("hat", "tr", "bills", "🧾")
    }

    @Test
    fun scenario17_activeLangPriorityEn_hat() {
        assertCat("hat", "en", "shopping", "🛍️")
    }

    @Test
    fun scenario18_secondaryLangFallback_coffeeInTr() {
        assertCat("coffee", "tr", "dining", "🍔")
    }

    @Test
    fun scenario19_secondaryLangFallback_kiraInEn() {
        assertCat("kira", "en", "housing", "🏠")
    }

    @Test
    fun scenario20_exactNoPrefixLeak_taxVsTaxi() {
        assertCat("tax", "en", "finance", "💳")
        assertCat("taxi", "en", "transport", "🚗")
    }

    @Test
    fun scenario21_exactNoPrefixLeak_plumVsPlumber() {
        assertCat("plum", "en", "groceries", "🛒")
        assertCat("plumber", "en", "home_repair", "🛠️")
    }

    @Test
    fun scenario22_phraseBeatsExact_gasVsGasBill() {
        assertCat("gas", "en", "transport", "🚗")
        assertCat("gas bill", "en", "bills", "🧾")
    }

    @Test
    fun scenario23_multiWordBrandBeatsPrefix_appleVsAppleStore() {
        assertCat("apple", "en", "groceries", "🛒")
        assertCat("apple store", "en", "tech", "💻")
    }

    @Test
    fun scenario24_apostropheDualIndexing_mcdonalds() {
        assertCat("McDonald's", "en", "dining", "🍔")
        assertCat("mcdonalds", "en", "dining", "🍔")
    }

    @Test
    fun scenario25_hyphenDualIndexing_wifi() {
        assertCat("Wi-Fi", "en", "bills", "🧾")
        assertCat("wifi", "en", "bills", "🧾")
    }

    @Test
    fun scenario26_updatedLipstickEmoji_parfum() {
        assertCat("parfüm", "tr", "personal_care", "💄")
    }

    @Test
    fun scenario27_preCleanupPatchesVerified_harclikAndBurs() {
        assertCat("harçlık", "tr", "gifts_family", "🎁")
        assertCat("burs", "tr", "income", "💰")
    }

    @Test
    fun scenario28_personalLearningOverrideWins() {
        val norm = NoteCategorizerNormalizer.normalize("Ahmet")
        val overrides = mapOf(norm to "gifts_family")
        val res = engine.categorize("Ahmet", activeLang = "tr", userOverrides = overrides)
        assertEquals("gifts_family", res.category.id)
        assertEquals("🎁", res.category.emoji)
        assertTrue(res.isUserOverridden)
    }

    @Test
    fun blankAndNumericOnlyNotesReturnNullFromCategorizeOrNull() {
        assertNull(engine.categorizeOrNull("", "tr"))
        assertNull(engine.categorizeOrNull("   ", "tr"))
        assertNull(engine.categorizeOrNull("12500", "tr"))
        assertNull(engine.categorizeOrNull("12 500.75", "tr"))
        assertEquals(CategoryCatalog.OTHER_ID, engine.categorize("12500", "tr").category.id)
    }

    @Test
    fun ampersandBrandsStaySpacedAndNeverJoinIntoFalseMatches() {
        assertCat("H&M", "tr", "shopping", "🛍️")
        assertCat("D&R", "tr", "education", "📚")
        // 'dr' must NOT collide with D&R; doctor/dr belongs to health
        assertCat("dr", "en", "health", "💊")
    }

    @Test
    fun modularPackMergingSupportsFutureExpansionPacksWithoutCodeChange() {
        val pack07 = """
            {
              "packId": "pack_07_custom_extension",
              "version": "1.0",
              "entries": [
                {
                  "categoryId": "travel",
                  "phrases": { "tr": ["uzay kapsülü"], "en": ["orbital shuttle"] },
                  "prefix": { "tr": [], "en": [] },
                  "exact": { "tr": ["zepelin"], "en": ["zeppelins"] },
                  "brands": ["SpaceXJet"]
                }
              ]
            }
        """.trimIndent()
        val customEngine = NoteCategorizerEngine.buildFromJsonStrings(
            categoriesJson = null,
            packJsons = listOf(pack07)
        )
        assertEquals("travel", customEngine.categorize("uzay kapsülü bileti", "tr").category.id)
        assertEquals("travel", customEngine.categorize("zepelin", "tr").category.id)
        assertEquals("travel", customEngine.categorize("spacexjetten aldım", "tr").category.id)
        assertEquals("✈️", customEngine.categorize("orbital shuttle", "en").category.emoji)
    }

    @Test
    fun performanceBenchmarkIsSubMillisecondPerQuery() {
        val samples = listOf(
            "kira", "su faturası", "BİM'den aldım", "Migrostan alışveriş",
            "elektrikçi", "McDonald's", "Wi-Fi", "apple store",
            "parfüm", "harçlık", "burs", "bilinmeyen harcama notu"
        )
        // Warmup JIT
        repeat(200) { i -> engine.categorize(samples[i % samples.size], "tr") }

        val iterations = 1000
        val startNs = System.nanoTime()
        repeat(iterations) { i ->
            engine.categorize(samples[i % samples.size], "tr")
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val avgMs = elapsedMs / iterations
        assertTrue("Expected < 1.0 ms/query, got ${"%.4f".format(avgMs)} ms", avgMs < 1.0)
    }

    @Test
    fun bezDefaultsToBabyDiapersInGroceriesAndSpecificClothPhrasesStayDistinct() {
        assertCat("bez", "tr", "groceries", "🛒")
        assertCat("bezi", "tr", "groceries", "🛒")
        assertCat("bezler", "tr", "groceries", "🛒")
        assertCat("bebek bezi", "tr", "groceries", "🛒")
        assertCat("Prima", "tr", "groceries", "🛒")
        assertCat("Molfix", "tr", "groceries", "🛒")
        assertCat("diapers", "en", "groceries", "🛒")
        assertCat("temizlik bezi", "tr", "home_repair", "🛠️")
        assertCat("kurulama bezi", "tr", "home_repair", "🛠️")
        assertCat("hasta bezi", "tr", "health", "💊")
    }

    @Test
    fun extensionPacks07To12AreMergedAndEverydayPriorityConflictsResolved() {
        // Resolved brand & prefix shadows prioritizing high-frequency everyday words
        assertCat("pantolon", "tr", "shopping", "🛍️")
        assertCat("yardım", "tr", "gifts_family", "🎁")
        assertCat("fizyoterapi", "tr", "health", "💊")
        assertCat("kiraz", "tr", "groceries", "🛒")
        assertCat("salatalık", "tr", "groceries", "🛒")
        assertCat("mandalina", "tr", "groceries", "🛒")
        assertCat("masaj", "tr", "personal_care", "💄")
        assertCat("kitaplık", "tr", "home_repair", "🛠️")
        assertCat("mobilya", "tr", "home_repair", "🛠️")
        assertCat("fön", "tr", "personal_care", "💄")
        assertCat("yatırım fonu", "tr", "finance", "💳")
        assertCat("fatura tahsilatı", "tr", "bills", "🧾")
        assertCat("batarya değişimi", "tr", "tech", "💻")
        assertCat("musluk bataryası", "tr", "home_repair", "🛠️")
        assertCat("askı", "tr", "home_repair", "🛠️")
        assertCat("aski su", "tr", "bills", "🧾")
        assertCat("sınav", "tr", "education", "📚")
        assertCat("şınav barı", "tr", "sports", "🏋️")
        assertCat("comedy", "en", "entertainment", "🎬")
        assertCat("luggage", "en", "travel", "✈️")
        assertCat("parcel", "en", "shopping", "🛍️")
        assertCat("pretzel", "en", "groceries", "🛒")
        assertCat("bookshelf", "en", "home_repair", "🛠️")
        assertCat("vaseline", "en", "personal_care", "💄")
        assertCat("timberland", "en", "shopping", "🛍️")
        assertCat("disneyland", "en", "entertainment", "🎬")
        assertCat("windsurf", "en", "sports", "🏋️")
        assertCat("windsurf ai", "en", "bills", "🧾")
        // Multi-token priority still wins across distinct tokens
        assertCat("kira ekmek", "tr", "housing", "🏠")
    }

    @Test
    fun budgetAndYolKeywordsRouteToFinanceAndTransportWithoutCollisions() {
        assertCat("bütçe", "tr", "finance", "💳")
        assertCat("bütçem", "tr", "finance", "💳")
        assertCat("aylık bütçe", "tr", "finance", "💳")
        assertCat("budget", "en", "finance", "💳")
        assertCat("monthly budget", "en", "finance", "💳")
        assertCat("tatil bütçesi", "tr", "travel", "✈️")
        assertCat("budget rent", "en", "transport", "🚗")

        assertCat("yol", "tr", "transport", "🚗")
        assertCat("yol parası", "tr", "transport", "🚗")
        assertCat("yol ücreti", "tr", "transport", "🚗")
        assertCat("yol masrafı", "tr", "transport", "🚗")
        assertCat("gidiş geliş", "tr", "transport", "🚗")
        assertCat("gidiş dönüş", "tr", "travel", "✈️")
        assertCat("commute cost", "en", "transport", "🚗")
        assertCat("yol bisikleti", "tr", "sports", "🏋️")
    }

    @Test
    fun backupJsonCodecPreservesCategoryAndOverrideFlag() {
        val tokens = listOf(
            ExprToken.NumberToken(
                id = 1L,
                rawValue = "12500.75",
                label = "Kira",
                detailNote = "Mayıs",
                categoryId = "housing",
                isUserOverridden = true
            )
        )
        val encoded = BackupJsonCodec.encodeTokens(tokens)
        val decoded = BackupJsonCodec.decodeTokens(encoded)
        assertEquals(1, decoded.size)
        val num = decoded.first() as ExprToken.NumberToken
        assertEquals("12500.75", num.rawValue)
        assertEquals("Kira", num.label)
        assertEquals("housing", num.categoryId)
        assertTrue(num.isUserOverridden)
    }
}
