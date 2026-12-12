package com.example.domain.categorizer

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.data.BackupJsonCodec
import java.io.File
import java.text.Normalizer
import java.util.Locale

@Immutable
data class CategoryMeta(
    val id: String,
    val emoji: String,
    val nameTr: String,
    val nameEn: String,
    val colorHex: String,
    val colorArgb: Long,
    val priority: Int
) {
    fun displayName(isTurkish: Boolean): String = if (isTurkish) nameTr else nameEn
}

@Immutable
data class CategoryResult(
    val category: CategoryMeta,
    val isUserOverridden: Boolean = false,
    val matchedLayer: Int = 0
)

/**
 * Authoritative built-in fallback metadata for all 19 categories matching `categories.json` v1.1.
 * Guarantees instant, crash-free UI rendering even during the ~15ms async asset load at startup.
 */
object CategoryCatalog {
    const val OTHER_ID: String = "other"

    val DEFAULT_CATEGORIES: List<CategoryMeta> = listOf(
        meta("income", "💰", "Gelir & Maaş", "Income & Salary", "#2E7D32", 95),
        meta("bills", "🧾", "Faturalar & Abonelik", "Bills & Utilities", "#F57C00", 95),
        meta("housing", "🏠", "Ev & Kira", "Housing & Rent", "#5D4037", 90),
        meta("finance", "💳", "Banka, Borç & Vergi", "Finance, Debt & Tax", "#37474F", 90),
        meta("health", "💊", "Sağlık & Eczane", "Health & Medical", "#D32F2F", 85),
        meta("travel", "✈️", "Tatil & Seyahat", "Travel & Vacation", "#0288D1", 85),
        meta("transport", "🚗", "Ulaşım & Araç", "Transport & Auto", "#1976D2", 80),
        meta("education", "📚", "Eğitim & Kırtasiye", "Education & Books", "#303F9F", 80),
        meta("pets", "🐾", "Evcil Hayvan", "Pets", "#8D6E63", 80),
        meta("dining", "🍔", "Yeme & İçme", "Dining & Cafe", "#E64A19", 75),
        meta("tech", "💻", "Teknoloji & Elektronik", "Tech & Electronics", "#455A64", 75),
        meta("home_repair", "🛠️", "Tadilat, Eşya & Bahçe", "Home, Repair & DIY", "#6D4C41", 75),
        meta("gifts_family", "🎁", "Hediye, Aile & Bağış", "Gifts, Family & Charity", "#C2185B", 75),
        meta("sports", "🏋️", "Spor & Fitness", "Sports & Fitness", "#00796B", 75),
        meta("groceries", "🛒", "Market & Manav", "Groceries", "#43A047", 70),
        meta("personal_care", "💄", "Bakım & Kozmetik", "Personal Care & Beauty", "#AD1457", 70),
        meta("entertainment", "🎬", "Eğlence & Hobi", "Entertainment & Hobbies", "#7B1FA2", 70),
        meta("shopping", "🛍️", "Giyim & Alışveriş", "Shopping & Apparel", "#E91E63", 65),
        meta("other", "📌", "Diğer", "Other", "#757575", 0)
    )

    val OTHER: CategoryMeta = DEFAULT_CATEGORIES.last()

    private val DEFAULT_BY_ID: Map<String, CategoryMeta> = DEFAULT_CATEGORIES.associateBy { it.id }

    fun byIdOrNull(id: String): CategoryMeta? = DEFAULT_BY_ID[id]

    fun byId(id: String): CategoryMeta = DEFAULT_BY_ID[id] ?: OTHER

    fun parseColorArgb(hex: String): Long {
        val cleaned = hex.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> 0xFF000000L or (cleaned.toLongOrNull(16) ?: 0x757575L)
            8 -> cleaned.toLongOrNull(16) ?: 0xFF757575L
            else -> 0xFF757575L
        }
    }

    private fun meta(
        id: String,
        emoji: String,
        nameTr: String,
        nameEn: String,
        colorHex: String,
        priority: Int
    ): CategoryMeta = CategoryMeta(
        id = id,
        emoji = emoji,
        nameTr = nameTr,
        nameEn = nameEn,
        colorHex = colorHex,
        colorArgb = parseColorArgb(colorHex),
        priority = priority
    )
}

/**
 * Deterministic, locale-independent bilingual normalizer shared identically between
 * dictionary indexing and user query evaluation.
 *
 * Rules:
 * 1. Turkish ASCII folding BEFORE lowercasing (`İ/I/ı -> i`, `Ş/ş -> s`, `Ğ/ğ -> g`, `Ü/ü -> u`, `Ö/ö -> o`, `Ç/ç -> c`).
 * 2. Latin diacritic stripping (NFD) only when non-ASCII characters remain (zero overhead on ASCII/Turkish text).
 * 3. `Locale.ROOT` lowercasing (eliminates Android Turkish-locale `I -> ı` bugs).
 * 4. Splits punctuation & apostrophes (`' ’ ‘ ` - – — / _ ( ) [ ] , . & + : ; ! ? " *`) into single spaces and trims.
 */
object NoteCategorizerNormalizer {

    fun normalize(text: String): String {
        if (text.isEmpty()) return ""
        val folded = StringBuilder(text.length)
        var hasRemainingNonAscii = false
        for (i in text.indices) {
            val ch = text[i]
            val mapped = foldTurkishChar(ch)
            if (mapped != '\u0000') {
                folded.append(mapped)
            } else {
                if (ch.code > 0x7F) {
                    hasRemainingNonAscii = true
                }
                folded.append(ch)
            }
        }

        val diacriticFree: CharSequence = if (hasRemainingNonAscii) {
            val nfd = Normalizer.normalize(folded, Normalizer.Form.NFD)
            val stripped = StringBuilder(nfd.length)
            for (i in nfd.indices) {
                val c = nfd[i]
                if (Character.getType(c) != Character.NON_SPACING_MARK.toInt()) {
                    stripped.append(c)
                }
            }
            stripped
        } else {
            folded
        }

        val lower = diacriticFree.toString().lowercase(Locale.ROOT)
        val out = StringBuilder(lower.length)
        var prevSpace = true
        for (i in lower.indices) {
            val ch = lower[i]
            if (isSeparatorChar(ch)) {
                if (!prevSpace) {
                    out.append(' ')
                    prevSpace = true
                }
            } else {
                out.append(ch)
                prevSpace = false
            }
        }
        val len = out.length
        if (len > 0 && out[len - 1] == ' ') {
            out.setLength(len - 1)
        }
        return out.toString()
    }

    fun isBlankOrNumericOnly(normalized: String): Boolean {
        if (normalized.isEmpty()) return true
        for (i in normalized.indices) {
            val ch = normalized[i]
            if (ch != ' ' && ch !in '0'..'9') {
                return false
            }
        }
        return true
    }

    private fun foldTurkishChar(ch: Char): Char = when (ch) {
        'İ', 'I', 'ı' -> 'i'
        'Ş', 'ş' -> 's'
        'Ğ', 'ğ' -> 'g'
        'Ü', 'ü' -> 'u'
        'Ö', 'ö' -> 'o'
        'Ç', 'ç' -> 'c'
        else -> '\u0000'
    }

    private fun isSeparatorChar(ch: Char): Boolean = when (ch) {
        '\'', '’', '‘', '`', '-', '–', '—', '/', '_', '(', ')', '[', ']', ',', '.', '&', '+', ':', ';', '!', '?', '"', '*' -> true
        else -> ch.isWhitespace()
    }
}

/**
 * 100% offline, zero-API, <1ms bilingual (TR/EN) note categorizer engine.
 *
 * Indexed structure for O(1) / sub-millisecond evaluation across ~10,000+ terms:
 * - Level 1 (`phrases` & multi-word brands): `Map<firstToken, List<PhraseEntry>>`
 * - Level 2 (`exact` & short brands <= 3 chars): `Map<token, List<categoryId>>`
 * - Level 3 (`prefix` & long brands >= 4 chars): 3-char bucketed `Map<prefix3, List<PrefixEntry>>`
 *
 * Modular pack design: any number of `pack_XX_*.json` files can be merged without code changes.
 */
class NoteCategorizerEngine private constructor(
    val categories: List<CategoryMeta>,
    private val categoryById: Map<String, CategoryMeta>,
    private val langIndices: Map<String, LanguageIndex>,
    private val brandsIndex: LanguageIndex
) {
    private data class PhraseEntry(
        val tokens: Array<String>,
        val normalizedLength: Int,
        val categoryId: String
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is PhraseEntry) return false
            return normalizedLength == other.normalizedLength &&
                categoryId == other.categoryId &&
                tokens.contentEquals(other.tokens)
        }

        override fun hashCode(): Int {
            var res = tokens.contentHashCode()
            res = 31 * res + normalizedLength
            res = 31 * res + categoryId.hashCode()
            return res
        }
    }

    private data class PrefixEntry(
        val keyword: String,
        val categoryId: String
    )

    private class LanguageIndex(
        val phrasesByFirstToken: Map<String, List<PhraseEntry>>,
        val exactByToken: Map<String, List<String>>,
        val prefixBy3Char: Map<String, List<PrefixEntry>>,
        val shortPrefixes: List<PrefixEntry>
    ) {
        companion object {
            val EMPTY = LanguageIndex(emptyMap(), emptyMap(), emptyMap(), emptyList())
        }
    }

    private val otherCategory: CategoryMeta = categoryById[CategoryCatalog.OTHER_ID] ?: CategoryCatalog.OTHER

    fun categoryForId(id: String): CategoryMeta = categoryById[id] ?: otherCategory

    /**
     * Categorizes [rawNote], returning `null` if [rawNote] is empty or contains only digits.
     */
    fun categorizeOrNull(
        rawNote: String,
        activeLang: String = "tr",
        userOverrides: Map<String, String> = emptyMap()
    ): CategoryResult? {
        val normalized = NoteCategorizerNormalizer.normalize(rawNote)
        if (NoteCategorizerNormalizer.isBlankOrNumericOnly(normalized)) {
            return null
        }

        // Step 1: Personal Learning Dictionary (Highest Priority)
        val overrideCatId = userOverrides[normalized]
        if (overrideCatId != null) {
            val meta = categoryById[overrideCatId]
            if (meta != null) {
                return CategoryResult(category = meta, isUserOverridden = true, matchedLayer = 0)
            }
        }

        val tokens = splitTokens(normalized)
        val primaryLang = if (activeLang.equals("en", ignoreCase = true)) "en" else "tr"
        val secondaryLang = if (primaryLang == "tr") "en" else "tr"

        val primaryIndex = langIndices[primaryLang] ?: LanguageIndex.EMPTY
        val secondaryIndex = langIndices[secondaryLang] ?: LanguageIndex.EMPTY

        // Step 2: Active language + universal brands (strict Level 1 -> Level 2 -> Level 3)
        scanIndices(tokens, primaryIndex, brandsIndex)?.let { return it }

        // Step 3: Secondary language fallback (strict Level 1 -> Level 2 -> Level 3)
        scanIndices(tokens, secondaryIndex, null)?.let { return it }

        // Step 5: Default fallback
        return CategoryResult(category = otherCategory, isUserOverridden = false, matchedLayer = 0)
    }

    /**
     * Categorizes [rawNote], always returning a valid [CategoryResult] (falls back to `other` 📌).
     */
    fun categorize(
        rawNote: String,
        activeLang: String = "tr",
        userOverrides: Map<String, String> = emptyMap()
    ): CategoryResult = categorizeOrNull(rawNote, activeLang, userOverrides)
        ?: CategoryResult(category = otherCategory, isUserOverridden = false, matchedLayer = 0)

    private fun scanIndices(
        tokens: List<String>,
        first: LanguageIndex,
        second: LanguageIndex?
    ): CategoryResult? {
        // Level 1: Phrases & multi-word brands (exact whole-word boundary matching)
        var bestCategory: CategoryMeta? = null
        var bestPriority = Int.MIN_VALUE
        var bestMatchLen = -1

        fun consider(categoryId: String, matchLen: Int) {
            val cat = categoryById[categoryId] ?: return
            if (cat.priority > bestPriority || (cat.priority == bestPriority && matchLen > bestMatchLen)) {
                bestCategory = cat
                bestPriority = cat.priority
                bestMatchLen = matchLen
            }
        }

        fun scanPhrases(index: LanguageIndex) {
            if (index.phrasesByFirstToken.isEmpty()) return
            for (i in tokens.indices) {
                val candidates = index.phrasesByFirstToken[tokens[i]] ?: continue
                for (cIdx in candidates.indices) {
                    val entry = candidates[cIdx]
                    val pLen = entry.tokens.size
                    if (i + pLen > tokens.size) continue
                    var matches = true
                    for (k in 1 until pLen) {
                        if (tokens[i + k] != entry.tokens[k]) {
                            matches = false
                            break
                        }
                    }
                    if (matches) {
                        consider(entry.categoryId, entry.normalizedLength)
                    }
                }
            }
        }

        scanPhrases(first)
        if (second != null) scanPhrases(second)
        bestCategory?.let { return CategoryResult(it, isUserOverridden = false, matchedLayer = 1) }

        // Level 2: Exact single-word & short brands (<= 3 chars)
        fun scanExact(index: LanguageIndex) {
            if (index.exactByToken.isEmpty()) return
            for (i in tokens.indices) {
                val tok = tokens[i]
                val cats = index.exactByToken[tok] ?: continue
                val tokLen = tok.length
                for (cIdx in cats.indices) {
                    consider(cats[cIdx], tokLen)
                }
            }
        }

        scanExact(first)
        if (second != null) scanExact(second)
        bestCategory?.let { return CategoryResult(it, isUserOverridden = false, matchedLayer = 2) }

        // Level 3: Prefix stems & long brands (>= 4 chars) via 3-char bucket lookup.
        // Within each individual token, a strictly longer prefix match (e.g. `kiraz` vs `kira`,
        // `salatalik` vs `salata`, `bookshelf` vs `book`) represents the more specific root word
        // and supersedes shorter accidental prefix collisions; equal-length matches on the same
        // token break ties by category priority. Across distinct tokens, category priority decides.
        for (i in tokens.indices) {
            val tok = tokens[i]
            var tokBestCatId: String? = null
            var tokBestLen = -1
            var tokBestPrio = Int.MIN_VALUE

            for (pass in 0..1) {
                val index = if (pass == 0) first else (second ?: break)
                if (index.prefixBy3Char.isNotEmpty() && tok.length >= 3) {
                    val bucketKey = tok.substring(0, 3)
                    val entries = index.prefixBy3Char[bucketKey]
                    if (entries != null) {
                        for (eIdx in entries.indices) {
                            val entry = entries[eIdx]
                            if (tok.startsWith(entry.keyword)) {
                                val cat = categoryById[entry.categoryId] ?: continue
                                val mLen = entry.keyword.length
                                if (mLen > tokBestLen || (mLen == tokBestLen && cat.priority > tokBestPrio)) {
                                    tokBestCatId = entry.categoryId
                                    tokBestLen = mLen
                                    tokBestPrio = cat.priority
                                }
                            }
                        }
                    }
                }
                if (index.shortPrefixes.isNotEmpty()) {
                    for (eIdx in index.shortPrefixes.indices) {
                        val entry = index.shortPrefixes[eIdx]
                        if (tok.startsWith(entry.keyword)) {
                            val cat = categoryById[entry.categoryId] ?: continue
                            val mLen = entry.keyword.length
                            if (mLen > tokBestLen || (mLen == tokBestLen && cat.priority > tokBestPrio)) {
                                tokBestCatId = entry.categoryId
                                tokBestLen = mLen
                                tokBestPrio = cat.priority
                            }
                        }
                    }
                }
            }
            tokBestCatId?.let { consider(it, tokBestLen) }
        }
        bestCategory?.let { return CategoryResult(it, isUserOverridden = false, matchedLayer = 3) }

        return null
    }

    private fun splitTokens(normalized: String): List<String> {
        val result = ArrayList<String>(4)
        var start = 0
        for (i in normalized.indices) {
            if (normalized[i] == ' ') {
                if (i > start) {
                    result.add(normalized.substring(start, i))
                }
                start = i + 1
            }
        }
        if (start < normalized.length) {
            result.add(normalized.substring(start))
        }
        return result
    }

    companion object {
        val EMPTY: NoteCategorizerEngine = NoteCategorizerEngine(
            categories = CategoryCatalog.DEFAULT_CATEGORIES,
            categoryById = CategoryCatalog.DEFAULT_CATEGORIES.associateBy { it.id },
            langIndices = emptyMap(),
            brandsIndex = LanguageIndex.EMPTY
        )

        private enum class SourceKind { PHRASE, EXACT, PREFIX, BRAND }

        private class MutableLanguageIndex {
            val phrasesByFirstToken = HashMap<String, LinkedHashSet<PhraseEntry>>(512)
            val exactByToken = HashMap<String, LinkedHashSet<String>>(512)
            val prefixBy3Char = HashMap<String, LinkedHashSet<PrefixEntry>>(512)
            val shortPrefixes = LinkedHashSet<PrefixEntry>()

            fun addPhrase(norm: String, categoryId: String) {
                val tokens = norm.split(' ').toTypedArray()
                if (tokens.isEmpty()) return
                phrasesByFirstToken
                    .getOrPut(tokens[0]) { LinkedHashSet() }
                    .add(PhraseEntry(tokens = tokens, normalizedLength = norm.length, categoryId = categoryId))
            }

            fun addExact(norm: String, categoryId: String) {
                exactByToken.getOrPut(norm) { LinkedHashSet() }.add(categoryId)
            }

            fun addPrefix(norm: String, categoryId: String) {
                val entry = PrefixEntry(keyword = norm, categoryId = categoryId)
                if (norm.length >= 3) {
                    prefixBy3Char.getOrPut(norm.substring(0, 3)) { LinkedHashSet() }.add(entry)
                } else {
                    shortPrefixes.add(entry)
                }
            }

            fun freeze(): LanguageIndex = LanguageIndex(
                phrasesByFirstToken = phrasesByFirstToken.mapValues { it.value.toList() },
                exactByToken = exactByToken.mapValues { it.value.toList() },
                prefixBy3Char = prefixBy3Char.mapValues { it.value.toList() },
                shortPrefixes = shortPrefixes.toList()
            )
        }

        /**
         * Builds an immutable O(1) indexed [NoteCategorizerEngine] from `categories.json`
         * and any number of modular pack JSON strings (`pack_01_*.json`, ..., `pack_07_*.json`, etc.).
         */
        fun buildFromJsonStrings(
            categoriesJson: String?,
            packJsons: List<String>
        ): NoteCategorizerEngine {
            val categories = parseCategoriesJson(categoriesJson) ?: CategoryCatalog.DEFAULT_CATEGORIES
            val categoryById = categories.associateBy { it.id }

            val trBuilder = MutableLanguageIndex()
            val enBuilder = MutableLanguageIndex()
            val brandsBuilder = MutableLanguageIndex()

            fun indexTerm(raw: String, target: MutableLanguageIndex, kind: SourceKind, categoryId: String) {
                val norm = NoteCategorizerNormalizer.normalize(raw)
                if (norm.isEmpty()) return
                val hasSpace = norm.indexOf(' ') >= 0

                // Rule 1: Auto-promote ANY multi-word normalized term to Level 1 (`phrases`)
                if (hasSpace) {
                    target.addPhrase(norm, categoryId)
                } else {
                    when (kind) {
                        SourceKind.PHRASE -> target.addPhrase(norm, categoryId)
                        SourceKind.EXACT -> target.addExact(norm, categoryId)
                        SourceKind.PREFIX -> target.addPrefix(norm, categoryId)
                        // Rule 3: Brands length routing (<= 3 -> exact, >= 4 -> prefix)
                        SourceKind.BRAND -> {
                            if (norm.length <= 3) {
                                target.addExact(norm, categoryId)
                            } else {
                                target.addPrefix(norm, categoryId)
                            }
                        }
                    }
                }

                // Rule 2: Apostrophe (', ’) and Hyphen (-) dual indexing (strictly skip '&' brands like h&m, d&r, b&b)
                if (raw.indexOf('&') < 0 && hasApostropheOrHyphen(raw)) {
                    val joinedRaw = stripApostropheAndHyphen(raw)
                    val joinedNorm = NoteCategorizerNormalizer.normalize(joinedRaw)
                    if (joinedNorm.length >= 4 && joinedNorm.indexOf(' ') < 0) {
                        when (kind) {
                            SourceKind.BRAND, SourceKind.PREFIX -> target.addPrefix(joinedNorm, categoryId)
                            SourceKind.EXACT, SourceKind.PHRASE -> target.addExact(joinedNorm, categoryId)
                        }
                    }
                }
            }

            for (packJson in packJsons) {
                if (packJson.isBlank()) continue
                val root = runCatching { BackupJsonCodec.parseRawJson(packJson) as? Map<*, *> }.getOrNull()
                    ?: continue
                val entries = root["entries"] as? List<*> ?: continue
                for (rawEntry in entries) {
                    val entryMap = rawEntry as? Map<*, *> ?: continue
                    val categoryId = (entryMap["categoryId"] as? String)?.trim().orEmpty()
                    if (categoryId.isEmpty() || !categoryById.containsKey(categoryId)) continue

                    indexLangBlock(entryMap["phrases"] as? Map<*, *>, trBuilder, enBuilder, SourceKind.PHRASE, categoryId, ::indexTerm)
                    indexLangBlock(entryMap["exact"] as? Map<*, *>, trBuilder, enBuilder, SourceKind.EXACT, categoryId, ::indexTerm)
                    indexLangBlock(entryMap["prefix"] as? Map<*, *>, trBuilder, enBuilder, SourceKind.PREFIX, categoryId, ::indexTerm)

                    val brands = entryMap["brands"] as? List<*>
                    if (brands != null) {
                        for (b in brands) {
                            val word = b as? String ?: continue
                            indexTerm(word, brandsBuilder, SourceKind.BRAND, categoryId)
                        }
                    }
                }
            }

            return NoteCategorizerEngine(
                categories = categories,
                categoryById = categoryById,
                langIndices = mapOf(
                    "tr" to trBuilder.freeze(),
                    "en" to enBuilder.freeze()
                ),
                brandsIndex = brandsBuilder.freeze()
            )
        }

        private inline fun indexLangBlock(
            block: Map<*, *>?,
            trBuilder: MutableLanguageIndex,
            enBuilder: MutableLanguageIndex,
            kind: SourceKind,
            categoryId: String,
            indexer: (String, MutableLanguageIndex, SourceKind, String) -> Unit
        ) {
            if (block == null) return
            val trList = block["tr"] as? List<*>
            if (trList != null) {
                for (item in trList) {
                    val w = item as? String ?: continue
                    indexer(w, trBuilder, kind, categoryId)
                }
            }
            val enList = block["en"] as? List<*>
            if (enList != null) {
                for (item in enList) {
                    val w = item as? String ?: continue
                    indexer(w, enBuilder, kind, categoryId)
                }
            }
        }

        private fun hasApostropheOrHyphen(raw: String): Boolean {
            for (i in raw.indices) {
                val c = raw[i]
                if (c == '\'' || c == '’' || c == '-') return true
            }
            return false
        }

        private fun stripApostropheAndHyphen(raw: String): String {
            val sb = StringBuilder(raw.length)
            for (i in raw.indices) {
                val c = raw[i]
                if (c != '\'' && c != '’' && c != '-') {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseCategoriesJson(json: String?): List<CategoryMeta>? {
            if (json.isNullOrBlank()) return null
            val root = runCatching { BackupJsonCodec.parseRawJson(json) as? Map<*, *> }.getOrNull()
                ?: return null
            val list = root["categories"] as? List<*> ?: return null
            val parsed = ArrayList<CategoryMeta>(list.size)
            for (item in list) {
                val map = item as? Map<*, *> ?: continue
                val id = (map["id"] as? String)?.trim().orEmpty()
                val emoji = (map["emoji"] as? String)?.trim().orEmpty()
                val nameMap = map["name"] as? Map<*, *>
                val nameTr = (nameMap?.get("tr") as? String)?.trim().orEmpty()
                val nameEn = (nameMap?.get("en") as? String)?.trim().orEmpty()
                val colorHex = (map["color"] as? String)?.trim().orEmpty().ifEmpty { "#757575" }
                val priority = (map["priority"] as? Number)?.toInt() ?: 0
                if (id.isNotEmpty() && emoji.isNotEmpty()) {
                    parsed.add(
                        CategoryMeta(
                            id = id,
                            emoji = emoji,
                            nameTr = nameTr.ifEmpty { id },
                            nameEn = nameEn.ifEmpty { id },
                            colorHex = colorHex,
                            colorArgb = CategoryCatalog.parseColorArgb(colorHex),
                            priority = priority
                        )
                    )
                }
            }
            return parsed.takeIf { it.isNotEmpty() }
        }
    }
}

/**
 * Dynamically discovers and merges all JSON dictionary packs under `assets/categorizer/packs/`
 * so adding future expansion packs (`pack_07_*.json`, etc.) requires ZERO code changes.
 */
object NoteCategorizerLoader {
    private const val ASSETS_ROOT = "categorizer"
    private const val ASSETS_CATEGORIES = "$ASSETS_ROOT/categories.json"
    private const val ASSETS_PACKS_DIR = "$ASSETS_ROOT/packs"

    fun loadFromAssets(context: Context): NoteCategorizerEngine {
        val assetManager = context.assets
        val categoriesJson = runCatching {
            assetManager.open(ASSETS_CATEGORIES).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()

        val packFiles = runCatching {
            assetManager.list(ASSETS_PACKS_DIR)
                ?.filter { it.endsWith(".json", ignoreCase = true) }
                ?.sorted()
                .orEmpty()
        }.getOrDefault(emptyList())

        val packJsons = ArrayList<String>(packFiles.size)
        for (fileName in packFiles) {
            val content = runCatching {
                assetManager.open("$ASSETS_PACKS_DIR/$fileName")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                packJsons.add(content)
            }
        }
        return NoteCategorizerEngine.buildFromJsonStrings(categoriesJson, packJsons)
    }

    fun loadFromDirectory(categorizerDir: File): NoteCategorizerEngine {
        val categoriesFile = File(categorizerDir, "categories.json")
        val categoriesJson = if (categoriesFile.isFile) categoriesFile.readText(Charsets.UTF_8) else null
        val packsDir = File(categorizerDir, "packs")
        val packJsons = packsDir.listFiles { f -> f.isFile && f.name.endsWith(".json", ignoreCase = true) }
            ?.sortedBy { it.name }
            ?.map { it.readText(Charsets.UTF_8) }
            .orEmpty()
        return NoteCategorizerEngine.buildFromJsonStrings(categoriesJson, packJsons)
    }
}
