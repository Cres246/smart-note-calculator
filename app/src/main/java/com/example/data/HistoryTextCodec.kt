package com.example.data

import com.example.domain.math.EvalResult
import com.example.domain.math.ExprToken
import com.example.domain.math.MathEngine
import com.example.domain.math.MathOp
import com.example.domain.math.NumberFormatter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class DecodedTextArchive(
    val entries: List<HistoryEntity>,
    val archivedLabels: List<LabelArchiveEntity>,
    val groups: List<HistoryGroupEntity> = emptyList(),
    val groupItems: List<HistoryGroupItemEntity> = emptyList(),
    val categoryOverrides: List<UserCategoryOverrideEntity> = emptyList()
)

/**
 * Human-readable, 100% lossless plain-text encoder & auto-detecting parser for Notlu Hesap.
 *
 * Produces a clean, readable UTF-8 text ledger for `Documents/NotluHesap_Gecmis.txt`:
 * ```
 * ------------------------------------------------------------
 * [28.11.2026 19:04:30] | Hesap | Kira · Elektrik
 * İfade : [Kira: 12 500.75] + [Elektrik: 845]
 * Notlar:
 *   • #1 Kira (12 500.75): Mayıs ayı ev kirası
 * Sonuç : = 13 345.75
 * Kayıt : 550e8400-e29b-41d4-a716-446655440000
 * ------------------------------------------------------------
 * ```
 *
 * On import, parses the human-readable layout directly — preserving every number, every label
 * perched above a number, every detail note, operators, parentheses, timestamps, and canonical
 * dot-decimal values without corrupting a single character.
 */
object HistoryTextCodec {

    private const val HEADER_BANNER = "============================================================"
    private const val ENTRY_SEPARATOR = "------------------------------------------------------------"
    private const val LABEL_ARCHIVE_TITLE_TR = "İSİM ARŞİVİ"
    private const val LABEL_ARCHIVE_TITLE_EN = "LABEL ARCHIVE"
    private const val GROUPS_ARCHIVE_TITLE_TR = "GRUPLAR"
    private const val GROUPS_ARCHIVE_TITLE_EN = "GROUPS"
    private const val OVERRIDES_ARCHIVE_TITLE_TR = "ÖZEL KATEGORİLER"
    private const val OVERRIDES_ARCHIVE_TITLE_EN = "CUSTOM CATEGORIES"
    private const val DELETED_ARCHIVE_TITLE_TR = "SİLİNEN NOTLAR VE KAYITLAR"
    private const val DELETED_ARCHIVE_TITLE_EN = "DELETED NOTES & RECORDS"

    private enum class DecodeSection { ACTIVE, GROUPS, LABELS, CATEGORY_OVERRIDES, DELETED }

    private val TR_LOCALE: Locale = Locale.forLanguageTag("tr-TR")

    private val DATE_TIME_FORMAT = ThreadLocal.withInitial {
        SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US)
    }

    private val DATE_TIME_MINUTE_FORMAT = ThreadLocal.withInitial {
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.US)
    }

    private val NOTE_LINE_PATTERN = Regex(
        """^(?:#(\d+)\s*)?(.*?)\s*\(([+−-]?[0-9\s\u202F\u00A0.,Ee+−-]+)\):\s*(.*)$"""
    )

    private val ORDINAL_PREFIX_PATTERN = Regex("^#(\\d+)\\b")

    private fun dateTimeFormatter(): SimpleDateFormat = requireNotNull(DATE_TIME_FORMAT.get())

    private fun dateTimeMinuteFormatter(): SimpleDateFormat = requireNotNull(DATE_TIME_MINUTE_FORMAT.get())

    /**
     * Detects whether raw text is a JSON backup or our readable plain-text ledger format.
     */
    fun isJsonBackup(rawText: String): Boolean {
        val trimmed = rawText.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return trimmed.startsWith("{")
    }

    fun encodeLedgerText(
        entries: List<HistoryEntity>,
        labels: List<LabelArchiveEntity> = emptyList(),
        exportedAtMillis: Long = System.currentTimeMillis(),
        isTurkish: Boolean = true,
        groups: List<HistoryGroupEntity> = emptyList(),
        groupItems: List<HistoryGroupItemEntity> = emptyList(),
        categoryOverrides: List<UserCategoryOverrideEntity> = emptyList()
    ): String {
        val formatter = dateTimeFormatter()
        val activeEntries = entries.filter { it.deletedAtMillis == null }
        val deletedEntries = entries.filter { it.deletedAtMillis != null }
            .sortedByDescending { it.deletedAtMillis ?: it.createdAtMillis }
        val activeGroups = groups.filter { it.deletedAtMillis == null }
        val activeItemsByGroup = groupItems
            .filter { it.removedAtMillis == null }
            .groupBy { it.groupUuid }
        val activeOverrides = categoryOverrides.filter {
            it.isActive == 1 && it.normalizedNote.isNotBlank() && it.categoryId.isNotBlank()
        }

        val sb = StringBuilder(
            entries.size * 240 + labels.size * 64 + activeGroups.size * 96 + activeOverrides.size * 56 + 384
        )
        sb.appendLine(HEADER_BANNER)
        if (isTurkish) {
            sb.appendLine("NOTLU HESAP — KALICI GEÇMİŞ DEFTERİ")
            sb.appendLine("Son Güncelleme : ${formatter.format(Date(exportedAtMillis))}")
            sb.appendLine("Aktif Kayıt    : ${activeEntries.size}")
            if (deletedEntries.isNotEmpty()) {
                sb.appendLine("Silinen Kayıt  : ${deletedEntries.size}")
            }
        } else {
            sb.appendLine("CALCULATOR — PERMANENT HISTORY LEDGER")
            sb.appendLine("Last Updated   : ${formatter.format(Date(exportedAtMillis))}")
            sb.appendLine("Active Records : ${activeEntries.size}")
            if (deletedEntries.isNotEmpty()) {
                sb.appendLine("Deleted Records: ${deletedEntries.size}")
            }
        }
        sb.appendLine(HEADER_BANNER)
        sb.appendLine()

        // Active entries first (newest first matching DAO order)
        activeEntries.forEach { entry ->
            appendHistoryEntry(sb, entry, formatter, isTurkish)
        }

        if (activeGroups.isNotEmpty()) {
            sb.appendLine(HEADER_BANNER)
            if (isTurkish) {
                sb.appendLine("$GROUPS_ARCHIVE_TITLE_TR (${activeGroups.size} GRUP)")
            } else {
                sb.appendLine("$GROUPS_ARCHIVE_TITLE_EN (${activeGroups.size} GROUPS)")
            }
            sb.appendLine(HEADER_BANNER)
            activeGroups.forEach { group ->
                val dateText = formatter.format(Date(group.createdAtMillis))
                sb.appendLine("@ ${escapeSingleLine(group.name)} | ${group.uuid} | $dateText")
                val members = activeItemsByGroup[group.uuid].orEmpty()
                members.forEach { member ->
                    sb.appendLine("  • ${member.historyUuid}")
                }
            }
            sb.appendLine()
        }

        if (labels.isNotEmpty()) {
            sb.appendLine(HEADER_BANNER)
            if (isTurkish) {
                sb.appendLine("$LABEL_ARCHIVE_TITLE_TR (${labels.size} İSİM)")
            } else {
                sb.appendLine("$LABEL_ARCHIVE_TITLE_EN (${labels.size} LABELS)")
            }
            sb.appendLine(HEADER_BANNER)
            labels.forEach { item ->
                val prettyAmount = if (item.lastCanonicalAmount.isNotBlank()) {
                    formatNumberForReadableText(item.lastCanonicalAmount)
                } else {
                    "-"
                }
                val dateText = formatter.format(Date(item.lastUsedAtMillis))
                val lastKey = if (isTurkish) "Son" else "Last"
                val dateKey = if (isTurkish) "Tarih" else "Date"
                val noteKey = if (isTurkish) "Not" else "Note"
                val detailSuffix = if (item.lastDetailNote.isNotBlank()) {
                    " | $noteKey: ${escapeSingleLine(item.lastDetailNote)}"
                } else {
                    ""
                }
                sb.appendLine(
                    "- ${escapeSingleLine(item.displayLabel)} | ${item.usageCount}x | $lastKey: $prettyAmount | $dateKey: $dateText$detailSuffix"
                )
            }
            sb.appendLine()
        }

        if (activeOverrides.isNotEmpty()) {
            sb.appendLine(HEADER_BANNER)
            if (isTurkish) {
                sb.appendLine("$OVERRIDES_ARCHIVE_TITLE_TR (${activeOverrides.size} KATEGORİ)")
            } else {
                sb.appendLine("$OVERRIDES_ARCHIVE_TITLE_EN (${activeOverrides.size} OVERRIDES)")
            }
            sb.appendLine(HEADER_BANNER)
            activeOverrides.forEach { override ->
                val dateText = formatter.format(Date(override.updatedAtMillis))
                sb.appendLine("~ ${escapeSingleLine(override.normalizedNote)} => ${escapeSingleLine(override.categoryId)} | $dateText")
            }
            sb.appendLine()
        }

        // Dedicated footer section at the end of the file preserving all soft-deleted notes/records
        if (deletedEntries.isNotEmpty()) {
            sb.appendLine(HEADER_BANNER)
            if (isTurkish) {
                sb.appendLine("$DELETED_ARCHIVE_TITLE_TR (${deletedEntries.size} KAYIT)")
            } else {
                sb.appendLine("$DELETED_ARCHIVE_TITLE_EN (${deletedEntries.size} RECORDS)")
            }
            sb.appendLine(HEADER_BANNER)
            sb.appendLine()
            deletedEntries.forEach { entry ->
                appendHistoryEntry(sb, entry, formatter, isTurkish)
            }
        }

        return sb.toString()
    }

    private fun appendHistoryEntry(
        sb: StringBuilder,
        entry: HistoryEntity,
        formatter: SimpleDateFormat,
        isTurkish: Boolean
    ) {
        sb.appendLine(ENTRY_SEPARATOR)
        val dateText = formatter.format(Date(entry.createdAtMillis))
        val catText = categoryToDisplay(entry.category, isTurkish)
        val fallbackTitle = if (isTurkish) "Hesaplama" else "Calculation"
        val localizedTitle = when {
            entry.title.isBlank() -> fallbackTitle
            !isTurkish && entry.title == "Hesaplama" -> "Calculation"
            isTurkish && entry.title == "Calculation" -> "Hesaplama"
            else -> entry.title
        }
        val titleText = escapeSingleLine(localizedTitle)
        sb.appendLine("[$dateText] | $catText | $titleText")

        val exprKey = if (isTurkish) "İfade " else "Expr  "
        val notesKey = if (isTurkish) "Notlar:" else "Notes :"
        val resultKey = if (isTurkish) "Sonuç " else "Result"
        val secondsKey = if (isTurkish) "Saniye" else "Seconds"
        val deletedKey = if (isTurkish) "Silindi" else "Deleted"
        val recordKey = if (isTurkish) "Kayıt " else "Record"

        val tokens = if (entry.category == HistoryCategory.CALC) {
            BackupJsonCodec.decodeTokens(entry.tokensJson)
        } else {
            emptyList()
        }

        if (tokens.isNotEmpty()) {
            sb.appendLine("$exprKey: ${formatTokensToReadableLine(tokens)}")
            val detailedNumbers = mutableListOf<Pair<Int, ExprToken.NumberToken>>()
            var numberOrdinal = 0
            tokens.forEach { token ->
                if (token is ExprToken.NumberToken) {
                    numberOrdinal++
                    if (token.detailNote.isNotBlank()) {
                        detailedNumbers.add(Pair(numberOrdinal, token))
                    }
                }
            }
            if (detailedNumbers.isNotEmpty()) {
                sb.appendLine(notesKey)
                detailedNumbers.forEach { (ordinal, numToken) ->
                    val prettyNum = formatNumberForReadableText(numToken.rawValue)
                    val labelPart = if (numToken.label.isNotBlank()) {
                        " ${escapeSingleLine(numToken.label)}"
                    } else {
                        ""
                    }
                    val escapedDetail = escapeSingleLine(numToken.detailNote)
                    sb.appendLine("  • #$ordinal$labelPart ($prettyNum): $escapedDetail")
                }
            }
        } else {
            sb.appendLine("$exprKey: ${escapeSingleLine(entry.expressionPreview)}")
        }

        val prettyResult = if (entry.category == HistoryCategory.DOWNLOAD && entry.displayResult.isNotBlank()) {
            escapeSingleLine(entry.displayResult)
        } else if (entry.canonicalResult.isNotBlank()) {
            formatNumberForReadableText(entry.canonicalResult)
        } else {
            escapeSingleLine(entry.displayResult)
        }
        sb.appendLine("$resultKey: = $prettyResult")
        if (entry.category == HistoryCategory.DOWNLOAD && entry.canonicalResult.isNotBlank()) {
            sb.appendLine("$secondsKey: ${entry.canonicalResult}")
        }
        entry.deletedAtMillis?.let { deletedAt ->
            sb.appendLine("$deletedKey: ${formatter.format(Date(deletedAt))}")
        }
        sb.appendLine("$recordKey: ${entry.uuid}")
        sb.appendLine(ENTRY_SEPARATOR)
        sb.appendLine()
    }

    /**
     * Auto-detects and parses our readable plain-text ledger format back into lossless
     * [HistoryEntity] and [LabelArchiveEntity] records.
     *
     * Supports both machine-exported files and lightly hand-edited text files!
     */
    fun decodeLedgerText(rawText: String): DecodedTextArchive {
        val normalized = rawText.trimStart('\uFEFF').replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n")

        val entries = mutableListOf<HistoryEntity>()
        val labels = mutableListOf<LabelArchiveEntity>()
        val groups = mutableListOf<HistoryGroupEntity>()
        val groupItems = mutableListOf<HistoryGroupItemEntity>()
        val categoryOverrides = mutableListOf<UserCategoryOverrideEntity>()

        var section = DecodeSection.ACTIVE
        var currentGroupUuid: String? = null
        var currentGroupCreatedMillis: Long = System.currentTimeMillis()
        var currentHeader: ParsedHeader? = null
        var currentExprLine: String? = null
        var currentResultLine: String? = null
        var currentSecondsLine: String? = null
        var currentDeletedLine: String? = null
        var currentUuidLine: String? = null
        val currentNoteLines = mutableListOf<String>()

        fun flushEntry() {
            val header = currentHeader ?: return
            val deletedLine = currentDeletedLine
            val deletedAtMillis = when {
                !deletedLine.isNullOrBlank() ->
                    parseDateMillis(deletedLine) ?: header.createdAtMillis
                section == DecodeSection.DELETED -> header.createdAtMillis
                else -> null
            }
            val built = buildHistoryEntity(
                header = header,
                exprLine = currentExprLine.orEmpty(),
                resultLine = currentResultLine.orEmpty(),
                secondsLine = currentSecondsLine,
                uuidLine = currentUuidLine,
                deletedAtMillis = deletedAtMillis,
                noteLines = currentNoteLines.toList()
            )
            if (built != null) {
                entries.add(built)
            }
            currentHeader = null
            currentExprLine = null
            currentResultLine = null
            currentSecondsLine = null
            currentDeletedLine = null
            currentUuidLine = null
            currentNoteLines.clear()
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            if (line.startsWith(GROUPS_ARCHIVE_TITLE_TR) ||
                line.startsWith(GROUPS_ARCHIVE_TITLE_EN)
            ) {
                flushEntry()
                section = DecodeSection.GROUPS
                currentGroupUuid = null
                continue
            }

            if (line.startsWith(LABEL_ARCHIVE_TITLE_TR) ||
                line.startsWith("ISIM ARSIVI") ||
                line.startsWith(LABEL_ARCHIVE_TITLE_EN)
            ) {
                flushEntry()
                section = DecodeSection.LABELS
                currentGroupUuid = null
                continue
            }

            if (line.startsWith(OVERRIDES_ARCHIVE_TITLE_TR) ||
                line.startsWith("OZEL KATEGORILER") ||
                line.startsWith(OVERRIDES_ARCHIVE_TITLE_EN)
            ) {
                flushEntry()
                section = DecodeSection.CATEGORY_OVERRIDES
                currentGroupUuid = null
                continue
            }

            if (line.startsWith(DELETED_ARCHIVE_TITLE_TR) ||
                line.startsWith("SILINEN NOTLAR") ||
                line.startsWith(DELETED_ARCHIVE_TITLE_EN)
            ) {
                flushEntry()
                section = DecodeSection.DELETED
                currentGroupUuid = null
                continue
            }

            if (line.startsWith("====") || line.startsWith("----")) {
                if (section != DecodeSection.LABELS &&
                    section != DecodeSection.GROUPS &&
                    section != DecodeSection.CATEGORY_OVERRIDES &&
                    currentHeader != null
                ) {
                    flushEntry()
                }
                continue
            }

            if (section == DecodeSection.GROUPS) {
                val activeGroupUuid = currentGroupUuid
                if (line.startsWith("@ ")) {
                    val parsedGroup = parseGroupHeaderLine(line)
                    if (parsedGroup != null) {
                        groups.add(parsedGroup)
                        currentGroupUuid = parsedGroup.uuid
                        currentGroupCreatedMillis = parsedGroup.createdAtMillis
                    }
                } else if (activeGroupUuid != null &&
                    (line.startsWith("•") || line.startsWith("- ") || line.startsWith("* "))
                ) {
                    val memberUuid = line.trimStart('•', '-', '*', ' ').trim()
                    if (memberUuid.isNotEmpty()) {
                        groupItems.add(
                            HistoryGroupItemEntity(
                                groupUuid = activeGroupUuid,
                                historyUuid = memberUuid,
                                addedAtMillis = currentGroupCreatedMillis
                            )
                        )
                    }
                }
                continue
            }

            if (section == DecodeSection.LABELS) {
                parseLabelArchiveLine(line)?.let { labels.add(it) }
                continue
            }

            if (section == DecodeSection.CATEGORY_OVERRIDES) {
                parseCategoryOverrideLine(line)?.let { categoryOverrides.add(it) }
                continue
            }

            // Detect entry header: "[28.11.2026 19:04:30] | Hesap | Kira · Elektrik" or "[28.11.2026 19:04:30] | Calc | Rent"
            val parsedHeader = parseHeaderLine(line)
            if (parsedHeader != null) {
                flushEntry()
                currentHeader = parsedHeader
                continue
            }

            if (currentHeader != null) {
                when {
                    (line.startsWith("İfade") || line.startsWith("Ifade") || line.startsWith("Expr")) && line.contains(":") -> {
                        currentExprLine = line.substringAfter(":").trim()
                    }
                    line.startsWith("Notlar") || line.startsWith("Notes") -> Unit
                    line.startsWith("•") || line.startsWith("- #") || line.startsWith("* #") -> {
                        currentNoteLines.add(line)
                    }
                    (line.startsWith("Sonuç") || line.startsWith("Sonuc") || line.startsWith("Result")) && line.contains(":") -> {
                        currentResultLine = line.substringAfter(":").trim()
                    }
                    (line.startsWith("Saniye") || line.startsWith("Seconds")) && line.contains(":") -> {
                        currentSecondsLine = line.substringAfter(":").trim()
                    }
                    (line.startsWith("Silindi") || line.startsWith("Deleted")) && line.contains(":") -> {
                        currentDeletedLine = line.substringAfter(":").trim()
                    }
                    (line.startsWith("Kayıt") || line.startsWith("Kayit") || line.startsWith("Record")) && line.contains(":") -> {
                        currentUuidLine = line.substringAfter(":").trim()
                    }
                }
            }
        }
        flushEntry()

        if (entries.isEmpty() && labels.isEmpty() && groups.isEmpty() && categoryOverrides.isEmpty()) {
            val errMsg = if (com.example.util.AppLocale.isTurkish()) {
                "Metin dosyasında geçerli Notlu Hesap kaydı bulunamadı"
            } else {
                "No valid history records found in text file"
            }
            throw IllegalArgumentException(errMsg)
        }

        return DecodedTextArchive(
            entries = entries,
            archivedLabels = labels,
            groups = groups,
            groupItems = groupItems,
            categoryOverrides = categoryOverrides
        )
    }

    // --- Expression Token Formatter & Lossless Lexer ---

    internal fun formatTokensToReadableLine(tokens: List<ExprToken>): String {
        val sb = StringBuilder()
        tokens.forEachIndexed { index, token ->
            if (index > 0) {
                val prev = tokens[index - 1]
                when {
                    prev is ExprToken.NumberToken && token is ExprToken.NumberToken -> {
                        sb.append(" × ")
                    }
                    token is ExprToken.OperatorToken && token.op.isPostfix -> Unit
                    prev is ExprToken.FunctionToken && token is ExprToken.ParenToken && token.isOpen -> Unit
                    prev is ExprToken.ParenToken && prev.isOpen -> Unit
                    token is ExprToken.ParenToken && !token.isOpen -> Unit
                    else -> sb.append(' ')
                }
            }
            when (token) {
                is ExprToken.NumberToken -> {
                    val pretty = formatNumberForReadableText(token.rawValue)
                    if (token.label.isNotBlank()) {
                        sb.append('[')
                        sb.append(escapeBracketLabel(token.label))
                        sb.append(": ")
                        sb.append(pretty)
                        sb.append(']')
                    } else {
                        sb.append(pretty)
                    }
                }
                is ExprToken.OperatorToken -> sb.append(token.op.symbol)
                is ExprToken.ParenToken -> sb.append(if (token.isOpen) '(' else ')')
                is ExprToken.FunctionToken -> sb.append(token.func.symbol)
                is ExprToken.ConstantToken -> sb.append(token.constant.symbol)
            }
        }
        return sb.toString()
    }

    internal fun parseReadableExpressionToTokens(exprLine: String): List<ExprToken> {
        val tokens = mutableListOf<ExprToken>()
        var nextId = 1L
        var i = 0
        val n = exprLine.length

        while (i < n) {
            val ch = exprLine[i]
            if (ch.isWhitespace()) {
                i++
                continue
            }

            // 1. Labeled number token: [Label: 12 500.75]
            if (ch == '[') {
                val (content, nextIndex) = readBracketContent(exprLine, i + 1)
                i = nextIndex
                val parsed = splitLabeledNumberContent(content)
                if (parsed != null) {
                    tokens.add(
                        ExprToken.NumberToken(
                            id = nextId++,
                            rawValue = parsed.second,
                            label = parsed.first,
                            detailNote = ""
                        )
                    )
                }
                continue
            }

            // 2. Parentheses
            if (ch == '(' || ch == ')') {
                tokens.add(ExprToken.ParenToken(id = nextId++, isOpen = ch == '('))
                i++
                continue
            }

            // 2.5. Multi-character scientific functions, constants & operators (longest-first)
            val matchedFunc = matchPrefixFunc(exprLine, i)
            if (matchedFunc != null) {
                tokens.add(ExprToken.FunctionToken(id = nextId++, func = matchedFunc.first))
                i += matchedFunc.second
                continue
            }
            if (exprLine.startsWith("mod", i, ignoreCase = true) &&
                (i + 3 >= n || !exprLine[i + 3].isLetter())
            ) {
                tokens.add(ExprToken.OperatorToken(id = nextId++, op = MathOp.MOD))
                i += 3
                continue
            }
            if (exprLine.startsWith("ʸ√", i)) {
                tokens.add(ExprToken.OperatorToken(id = nextId++, op = MathOp.NTH_ROOT))
                i += 2
                continue
            }
            if (exprLine.startsWith("⁻¹", i)) {
                tokens.add(ExprToken.OperatorToken(id = nextId++, op = MathOp.RECIPROCAL))
                i += 2
                continue
            }
            if (ch == 'π') {
                tokens.add(ExprToken.ConstantToken(id = nextId++, constant = com.example.domain.math.MathConst.PI))
                i++
                continue
            }
            if (ch == 'e' && (i + 1 >= n || !exprLine[i + 1].isLetter())) {
                tokens.add(ExprToken.ConstantToken(id = nextId++, constant = com.example.domain.math.MathConst.E))
                i++
                continue
            }

            // 3. Operators (handle negative number literal if '-' is directly followed by digit/dot in unary spot)
            if ((ch == '-' || ch == '−') && isUnaryTokenPosition(tokens) &&
                i + 1 < n && (exprLine[i + 1].isDigit() || exprLine[i + 1] == '.')
            ) {
                val (rawNum, nextIndex) = readNumericLiteral(exprLine, i)
                val canonical = normalizeReadableNumberToCanonical(rawNum)
                if (canonical != null) {
                    tokens.add(ExprToken.NumberToken(id = nextId++, rawValue = canonical))
                }
                i = nextIndex
                continue
            }

            val op = when (ch) {
                '+' -> MathOp.ADD
                '-', '−' -> MathOp.SUB
                '×', '*', 'x', 'X' -> MathOp.MUL
                '÷', '/' -> MathOp.DIV
                '%' -> MathOp.PERCENT
                '^' -> MathOp.POW
                '!' -> MathOp.FACTORIAL
                '²' -> MathOp.SQUARE
                '³' -> MathOp.CUBE
                'E' -> MathOp.EXP10
                else -> null
            }
            if (op != null) {
                tokens.add(ExprToken.OperatorToken(id = nextId++, op = op))
                i++
                continue
            }

            // 4. Plain unlabeled numeric literal (supports thousands spaces, dots, commas, scientific notation)
            if (ch.isDigit() || ch == '.') {
                val (rawNum, nextIndex) = readNumericLiteral(exprLine, i)
                val canonical = normalizeReadableNumberToCanonical(rawNum)
                if (canonical != null) {
                    tokens.add(ExprToken.NumberToken(id = nextId++, rawValue = canonical))
                }
                i = nextIndex
                continue
            }

            // Skip any stray unknown character gracefully
            i++
        }

        return tokens
    }

    private fun matchPrefixFunc(src: String, start: Int): Pair<com.example.domain.math.MathFunc, Int>? {
        val candidates = listOf(
            "sinh⁻¹" to com.example.domain.math.MathFunc.ASINH,
            "cosh⁻¹" to com.example.domain.math.MathFunc.ACOSH,
            "tanh⁻¹" to com.example.domain.math.MathFunc.ATANH,
            "sin⁻¹" to com.example.domain.math.MathFunc.ASIN,
            "cos⁻¹" to com.example.domain.math.MathFunc.ACOS,
            "tan⁻¹" to com.example.domain.math.MathFunc.ATAN,
            "sinh" to com.example.domain.math.MathFunc.SINH,
            "cosh" to com.example.domain.math.MathFunc.COSH,
            "tanh" to com.example.domain.math.MathFunc.TANH,
            "log₂" to com.example.domain.math.MathFunc.LOG2,
            "sin" to com.example.domain.math.MathFunc.SIN,
            "cos" to com.example.domain.math.MathFunc.COS,
            "tan" to com.example.domain.math.MathFunc.TAN,
            "log" to com.example.domain.math.MathFunc.LOG10,
            "abs" to com.example.domain.math.MathFunc.ABS,
            "10^" to com.example.domain.math.MathFunc.POW10,
            "2^" to com.example.domain.math.MathFunc.POW2,
            "e^" to com.example.domain.math.MathFunc.EXP,
            "³√" to com.example.domain.math.MathFunc.CBRT,
            "ln" to com.example.domain.math.MathFunc.LN,
            "√" to com.example.domain.math.MathFunc.SQRT,
            "⌊" to com.example.domain.math.MathFunc.FLOOR
        )
        for ((sym, fn) in candidates) {
            if (src.startsWith(sym, start)) {
                return fn to sym.length
            }
        }
        return null
    }

    private fun isUnaryTokenPosition(tokens: List<ExprToken>): Boolean {
        val last = tokens.lastOrNull() ?: return true
        return (last is ExprToken.ParenToken && last.isOpen) ||
            (last is ExprToken.OperatorToken && !last.op.isPostfix) ||
            last is ExprToken.FunctionToken
    }

    private fun readBracketContent(src: String, startIndex: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = startIndex
        while (i < src.length) {
            val c = src[i]
            if (c == '\\' && i + 1 < src.length) {
                sb.append(c)
                sb.append(src[i + 1])
                i += 2
            } else if (c == ']') {
                return Pair(sb.toString(), i + 1)
            } else {
                sb.append(c)
                i++
            }
        }
        return Pair(sb.toString(), src.length)
    }

    private fun splitLabeledNumberContent(rawInsideBrackets: String): Pair<String, String>? {
        // Find the LAST unescaped ':' separating label and numeric value
        var splitPos = -1
        var i = 0
        while (i < rawInsideBrackets.length) {
            val c = rawInsideBrackets[i]
            if (c == '\\' && i + 1 < rawInsideBrackets.length) {
                i += 2
                continue
            }
            if (c == ':') {
                splitPos = i
            }
            i++
        }
        if (splitPos < 0) {
            val canonicalOnly = normalizeReadableNumberToCanonical(rawInsideBrackets.trim()) ?: return null
            return Pair("", canonicalOnly)
        }
        val rawLabel = unescapeBracketLabel(rawInsideBrackets.substring(0, splitPos).trim())
        val rawNum = rawInsideBrackets.substring(splitPos + 1).trim()
        val canonical = normalizeReadableNumberToCanonical(rawNum) ?: return null
        return Pair(rawLabel, canonical)
    }

    private fun readNumericLiteral(src: String, startIndex: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = startIndex
        if (i < src.length && (src[i] == '-' || src[i] == '−')) {
            sb.append('-')
            i++
        }
        while (i < src.length) {
            val c = src[i]
            when {
                c.isDigit() || c == '.' || c == ',' -> {
                    sb.append(c)
                    i++
                }
                c == ' ' || c == '\u202F' || c == '\u00A0' -> {
                    // Treat space as thousands separator ONLY if followed by digits (e.g. "12 500")
                    var lookahead = i
                    while (lookahead < src.length &&
                        (src[lookahead] == ' ' || src[lookahead] == '\u202F' || src[lookahead] == '\u00A0')
                    ) {
                        lookahead++
                    }
                    if (lookahead < src.length && src[lookahead].isDigit()) {
                        i = lookahead
                    } else {
                        break
                    }
                }
                c == 'E' || c == 'e' -> {
                    sb.append('E')
                    i++
                    if (i < src.length && (src[i] == '+' || src[i] == '-' || src[i] == '−')) {
                        sb.append(if (src[i] == '−') '-' else src[i])
                        i++
                    }
                }
                else -> break
            }
        }
        return Pair(sb.toString(), i)
    }

    // --- Header, Notes & Label Archive Line Parsers ---

    private data class ParsedHeader(
        val createdAtMillis: Long,
        val category: String,
        val title: String
    )

    private fun parseHeaderLine(line: String): ParsedHeader? {
        if (!line.startsWith("[")) return null
        val closeBracket = line.indexOf(']')
        if (closeBracket <= 1) return null
        val datePart = line.substring(1, closeBracket).trim()
        val millis = parseDateMillis(datePart) ?: return null

        val rest = line.substring(closeBracket + 1).trim()
        val parts = rest.removePrefix("|").split("|").map { it.trim() }
        val catStr = parts.getOrNull(0).orEmpty()
        val fallbackTitle = if (com.example.util.AppLocale.isTurkish()) "Hesaplama" else "Calculation"
        val titleStr = if (parts.size >= 2) {
            unescapeSingleLine(parts.drop(1).joinToString(" | "))
        } else {
            fallbackTitle
        }

        return ParsedHeader(
            createdAtMillis = millis,
            category = displayToCategory(catStr),
            title = titleStr.ifBlank { fallbackTitle }
        )
    }

    private fun buildHistoryEntity(
        header: ParsedHeader,
        exprLine: String,
        resultLine: String,
        secondsLine: String?,
        uuidLine: String?,
        deletedAtMillis: Long?,
        noteLines: List<String>
    ): HistoryEntity? {
        val cleanedResultText = resultLine.removePrefix("=").trim()

        if (header.category == HistoryCategory.CALC) {
            val parsedTokens = parseReadableExpressionToTokens(exprLine).toMutableList()
            applyDetailNotes(parsedTokens, noteLines)

            val evaluated = MathEngine.evaluate(parsedTokens, allowIncompletePreview = true)
            val parsedResultCanonical = normalizeReadableNumberToCanonical(cleanedResultText)
            val canonicalResult = parsedResultCanonical
                ?: (evaluated as? EvalResult.Success)?.canonical
                ?: ""

            if (parsedTokens.isEmpty() && canonicalResult.isBlank()) return null

            val displayResult = if (canonicalResult.isNotBlank()) {
                NumberFormatter.formatCanonicalForDisplay(canonicalResult)
            } else {
                cleanedResultText
            }
            val expressionPreview = if (parsedTokens.isNotEmpty()) {
                MathEngine.buildExpressionPreview(parsedTokens)
            } else {
                exprLine
            }
            val tokensJson = BackupJsonCodec.encodeTokens(parsedTokens)
            val uuid = uuidLine?.takeIf { it.isNotBlank() } ?: deterministicUuid(
                header.createdAtMillis, header.category, tokensJson, canonicalResult
            )

            return HistoryEntity(
                id = 0,
                uuid = uuid,
                category = HistoryCategory.CALC,
                title = header.title,
                tokensJson = tokensJson,
                expressionPreview = expressionPreview,
                canonicalResult = canonicalResult,
                displayResult = displayResult,
                createdAtMillis = header.createdAtMillis,
                deletedAtMillis = deletedAtMillis
            )
        } else {
            val canonicalResult = when (header.category) {
                HistoryCategory.DOWNLOAD -> {
                    secondsLine?.let { normalizeReadableNumberToCanonical(it) }
                        ?: normalizeReadableNumberToCanonical(cleanedResultText)
                        ?: ""
                }
                else -> normalizeReadableNumberToCanonical(cleanedResultText) ?: ""
            }
            val displayResult = if (header.category == HistoryCategory.PROPORTION && canonicalResult.isNotBlank()) {
                NumberFormatter.formatCanonicalForDisplay(canonicalResult)
            } else {
                unescapeSingleLine(cleanedResultText)
            }
            val preview = unescapeSingleLine(exprLine)
            val uuid = uuidLine?.takeIf { it.isNotBlank() } ?: deterministicUuid(
                header.createdAtMillis, header.category, preview, canonicalResult
            )
            return HistoryEntity(
                id = 0,
                uuid = uuid,
                category = header.category,
                title = header.title,
                tokensJson = "[]",
                expressionPreview = preview,
                canonicalResult = canonicalResult,
                displayResult = displayResult,
                createdAtMillis = header.createdAtMillis,
                deletedAtMillis = deletedAtMillis
            )
        }
    }

    private fun applyDetailNotes(tokens: MutableList<ExprToken>, noteLines: List<String>) {
        if (noteLines.isEmpty() || tokens.isEmpty()) return
        val numberIndices = tokens.mapIndexedNotNull { idx, tok ->
            if (tok is ExprToken.NumberToken) idx else null
        }
        if (numberIndices.isEmpty()) return

        for (rawNoteLine in noteLines) {
            val body = rawNoteLine.trimStart('•', '-', '*', ' ')
            val match = NOTE_LINE_PATTERN.matchEntire(body)
            val ordinal: Int?
            val labelHint: String
            val valueHint: String?
            val detailText: String

            if (match != null) {
                ordinal = match.groupValues[1].toIntOrNull()
                labelHint = unescapeSingleLine(match.groupValues[2].trim())
                valueHint = normalizeReadableNumberToCanonical(match.groupValues[3])
                detailText = unescapeSingleLine(match.groupValues[4].trim())
            } else {
                val colonIdx = body.indexOf("):")
                if (colonIdx < 0) continue
                val prefixPart = body.substring(0, colonIdx + 1).trim()
                detailText = unescapeSingleLine(body.substring(colonIdx + 2).trim())
                val ordinalMatch = ORDINAL_PREFIX_PATTERN.find(prefixPart)
                ordinal = ordinalMatch?.groupValues?.get(1)?.toIntOrNull()
                val openParen = prefixPart.lastIndexOf('(')
                labelHint = if (openParen > 0) {
                    unescapeSingleLine(prefixPart.substring(0, openParen).trim())
                } else {
                    ""
                }
                valueHint = if (openParen >= 0 && prefixPart.endsWith(")")) {
                    normalizeReadableNumberToCanonical(prefixPart.substring(openParen + 1, prefixPart.length - 1))
                } else {
                    null
                }
            }

            if (detailText.isEmpty()) continue

            // Preferred exact ordinal match: "#1 Kira (12 500.75)"
            if (ordinal != null && ordinal in 1..numberIndices.size) {
                val tokenIdx = numberIndices[ordinal - 1]
                val current = tokens[tokenIdx] as ExprToken.NumberToken
                tokens[tokenIdx] = current.copy(detailNote = detailText)
                continue
            }

            // Fallback for hand-edited text lines without "#N": match by label or numeric value
            val matchedIdx = numberIndices.firstOrNull { idx ->
                val num = tokens[idx] as ExprToken.NumberToken
                num.detailNote.isBlank() &&
                    ((labelHint.isNotBlank() && num.label.equals(labelHint, ignoreCase = true)) ||
                        (valueHint != null && num.rawValue == valueHint))
            }
            if (matchedIdx != null) {
                val current = tokens[matchedIdx] as ExprToken.NumberToken
                tokens[matchedIdx] = current.copy(detailNote = detailText)
            }
        }
    }

    private fun parseGroupHeaderLine(line: String): HistoryGroupEntity? {
        if (!line.startsWith("@ ")) return null
        val content = line.removePrefix("@ ").trim()
        if (content.isEmpty()) return null
        val parts = content.split(" | ").map { it.trim() }
        if (parts.size < 2) {
            val name = unescapeSingleLine(content).trim()
            if (name.isEmpty()) return null
            val now = System.currentTimeMillis()
            val uuid = UUID.nameUUIDFromBytes("group|$name".toByteArray(StandardCharsets.UTF_8)).toString()
            return HistoryGroupEntity(uuid = uuid, name = name, createdAtMillis = now)
        }
        val parsedDate = parseDateMillis(parts.last())
        val (nameParts, rawUuid, createdMillis) = if (parsedDate != null && parts.size >= 3) {
            Triple(parts.dropLast(2), parts[parts.lastIndex - 1], parsedDate)
        } else {
            Triple(parts.dropLast(1), parts.last(), System.currentTimeMillis())
        }
        val name = unescapeSingleLine(nameParts.joinToString(" | ")).trim()
        if (name.isEmpty()) return null
        val uuid = rawUuid.takeIf { it.isNotBlank() }
            ?: UUID.nameUUIDFromBytes("group|$name|$createdMillis".toByteArray(StandardCharsets.UTF_8)).toString()
        return HistoryGroupEntity(
            uuid = uuid,
            name = name,
            createdAtMillis = createdMillis
        )
    }

    private fun parseCategoryOverrideLine(line: String): UserCategoryOverrideEntity? {
        if (!line.startsWith("~ ")) return null
        val content = line.removePrefix("~ ").trim()
        val arrowIdx = content.lastIndexOf(" => ")
        if (arrowIdx <= 0) return null
        val rawNote = unescapeSingleLine(content.substring(0, arrowIdx)).trim()
        if (rawNote.isBlank()) return null
        val rightSide = content.substring(arrowIdx + 4).trim()
        val pipeIdx = rightSide.indexOf(" | ")
        val categoryId = if (pipeIdx >= 0) {
            unescapeSingleLine(rightSide.substring(0, pipeIdx)).trim()
        } else {
            unescapeSingleLine(rightSide).trim()
        }
        if (categoryId.isBlank()) return null
        val updatedMillis = if (pipeIdx >= 0) {
            parseDateMillis(rightSide.substring(pipeIdx + 3).trim()) ?: System.currentTimeMillis()
        } else {
            System.currentTimeMillis()
        }
        return UserCategoryOverrideEntity(
            normalizedNote = rawNote,
            categoryId = categoryId,
            updatedAtMillis = updatedMillis,
            isActive = 1
        )
    }

    private fun parseLabelArchiveLine(line: String): LabelArchiveEntity? {
        if (!line.startsWith("- ")) return null
        val content = line.removePrefix("- ")
        val noteMarkerTr = " | Not: "
        val noteMarkerEn = " | Note: "
        val trIdx = content.indexOf(noteMarkerTr)
        val enIdx = content.indexOf(noteMarkerEn)
        val (noteIdx, markerLen) = when {
            trIdx >= 0 && (enIdx < 0 || trIdx <= enIdx) -> trIdx to noteMarkerTr.length
            enIdx >= 0 -> enIdx to noteMarkerEn.length
            else -> -1 to 0
        }
        val mainPart = if (noteIdx >= 0) content.substring(0, noteIdx) else content
        var lastDetail = if (noteIdx >= 0) {
            unescapeSingleLine(content.substring(noteIdx + markerLen).trim())
        } else {
            ""
        }

        val parts = mainPart.split(" | ").map { it.trim() }
        val displayLabel = unescapeSingleLine(parts.getOrNull(0).orEmpty()).trim()
        if (displayLabel.isBlank()) return null

        val countPart = parts.getOrNull(1).orEmpty().removeSuffix("x").removeSuffix(" kez").trim()
        val usageCount = countPart.toIntOrNull()?.coerceAtLeast(1) ?: 1

        var lastCanonical = ""
        var lastMillis = System.currentTimeMillis()

        parts.drop(2).forEach { seg ->
            when {
                seg.startsWith("Son:") -> {
                    val rawAmt = seg.removePrefix("Son:").trim()
                    if (rawAmt != "-") {
                        lastCanonical = normalizeReadableNumberToCanonical(rawAmt) ?: ""
                    }
                }
                seg.startsWith("Last:") -> {
                    val rawAmt = seg.removePrefix("Last:").trim()
                    if (rawAmt != "-") {
                        lastCanonical = normalizeReadableNumberToCanonical(rawAmt) ?: ""
                    }
                }
                seg.startsWith("Tarih:") -> {
                    parseDateMillis(seg.removePrefix("Tarih:").trim())?.let { lastMillis = it }
                }
                seg.startsWith("Date:") -> {
                    parseDateMillis(seg.removePrefix("Date:").trim())?.let { lastMillis = it }
                }
                seg.startsWith("Not:") -> {
                    lastDetail = unescapeSingleLine(seg.removePrefix("Not:").trim())
                }
                seg.startsWith("Note:") -> {
                    lastDetail = unescapeSingleLine(seg.removePrefix("Note:").trim())
                }
            }
        }

        return LabelArchiveEntity(
            normalizedKey = LabelArchiveEntity.normalizeKey(displayLabel),
            displayLabel = displayLabel,
            assignedIconKey = "",
            usageCount = usageCount,
            lastCanonicalAmount = lastCanonical,
            lastDetailNote = lastDetail,
            firstUsedAtMillis = lastMillis,
            lastUsedAtMillis = lastMillis
        )
    }

    // --- Formatting & Escaping Helpers ---

    private fun formatNumberForReadableText(canonical: String): String {
        return NumberFormatter.formatCanonicalForDisplay(canonical).replace('\u202F', ' ')
    }

    private fun normalizeReadableNumberToCanonical(raw: String): String? {
        val compact = raw.trim()
            .replace("\u202F", "")
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace("−", "-")
        if (compact.isEmpty()) return null
        return NumberFormatter.sanitizeToCanonical(compact)
    }

    private fun parseDateMillis(dateStr: String): Long? {
        return runCatching { dateTimeFormatter().parse(dateStr)?.time }.getOrNull()
            ?: runCatching { dateTimeMinuteFormatter().parse(dateStr)?.time }.getOrNull()
    }

    private fun categoryToDisplay(category: String, isTurkish: Boolean): String = when (category) {
        HistoryCategory.PROPORTION -> if (isTurkish) "Oran-Orantı" else "Proportion"
        HistoryCategory.DOWNLOAD -> if (isTurkish) "İndirme" else "Download"
        else -> if (isTurkish) "Hesap" else "Calc"
    }

    private fun displayToCategory(display: String): String = when (display.lowercase(TR_LOCALE)) {
        "oran-orantı", "oran–orantı", "oran orantı", "proportion", "ratio" -> HistoryCategory.PROPORTION
        "indirme", "download" -> HistoryCategory.DOWNLOAD
        else -> HistoryCategory.CALC
    }

    private fun escapeBracketLabel(label: String): String {
        val sb = StringBuilder(label.length)
        for (ch in label) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '[' -> sb.append("\\[")
                ']' -> sb.append("\\]")
                ':' -> sb.append("\\:")
                '\n' -> sb.append("\\n")
                '\r' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeBracketLabel(escaped: String): String {
        val sb = StringBuilder(escaped.length)
        var i = 0
        while (i < escaped.length) {
            val ch = escaped[i]
            if (ch == '\\' && i + 1 < escaped.length) {
                when (val next = escaped[i + 1]) {
                    'n' -> sb.append('\n')
                    else -> sb.append(next)
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun escapeSingleLine(text: String): String =
        text.replace("\\", "\\\\")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace("\n", "\\n")

    private fun unescapeSingleLine(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '\\' && i + 1 < text.length) {
                when (val next = text[i + 1]) {
                    'n' -> sb.append('\n')
                    '\\' -> sb.append('\\')
                    else -> {
                        sb.append('\\')
                        sb.append(next)
                    }
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun deterministicUuid(
        createdAtMillis: Long,
        category: String,
        body: String,
        canonicalResult: String
    ): String {
        val seed = "$createdAtMillis|$category|$body|$canonicalResult"
        return UUID.nameUUIDFromBytes(seed.toByteArray(StandardCharsets.UTF_8)).toString()
    }
}
