package com.example.data

import com.example.domain.math.ExprToken
import com.example.domain.math.MathConst
import com.example.domain.math.MathFunc
import com.example.domain.math.MathOp
import com.example.domain.math.NumberFormatter
import java.util.Locale
import java.util.UUID

/**
 * Zero-dependency, pure-Kotlin RFC-8259 JSON encoder/decoder for expression tokens
 * and full undeletable history backups. Runs cleanly in both Android runtime and JVM unit tests.
 */
object BackupJsonCodec {

    private const val MAX_JSON_DEPTH = 128

    fun parseRawJson(json: String): Any? = JsonParser(json).parseRoot()

    fun encodeTokens(tokens: List<ExprToken>): String {
        val sb = StringBuilder()
        sb.append("[")
        tokens.forEachIndexed { index, token ->
            if (index > 0) sb.append(",")
            sb.append("{")
            when (token) {
                is ExprToken.NumberToken -> {
                    sb.append("\"t\":\"n\",")
                    sb.append("\"id\":").append(token.id).append(",")
                    sb.append("\"v\":").append(quote(token.rawValue)).append(",")
                    sb.append("\"l\":").append(quote(token.label)).append(",")
                    sb.append("\"d\":").append(quote(token.detailNote))
                    if (token.categoryId.isNotEmpty()) {
                        sb.append(",\"c\":").append(quote(token.categoryId))
                    }
                    if (token.isUserOverridden) {
                        sb.append(",\"u\":true")
                    }
                }
                is ExprToken.OperatorToken -> {
                    sb.append("\"t\":\"o\",")
                    sb.append("\"id\":").append(token.id).append(",")
                    sb.append("\"op\":").append(quote(token.op.name))
                }
                is ExprToken.ParenToken -> {
                    sb.append("\"t\":\"p\",")
                    sb.append("\"id\":").append(token.id).append(",")
                    sb.append("\"open\":").append(token.isOpen)
                }
                is ExprToken.FunctionToken -> {
                    sb.append("\"t\":\"f\",")
                    sb.append("\"id\":").append(token.id).append(",")
                    sb.append("\"fn\":").append(quote(token.func.name))
                }
                is ExprToken.ConstantToken -> {
                    sb.append("\"t\":\"c\",")
                    sb.append("\"id\":").append(token.id).append(",")
                    sb.append("\"k\":").append(quote(token.constant.name))
                }
            }
            sb.append("}")
        }
        sb.append("]")
        return sb.toString()
    }

    fun decodeTokens(json: String): List<ExprToken> {
        if (json.isBlank()) return emptyList()
        val parsed = try {
            JsonParser(json).parseRoot()
        } catch (_: Exception) {
            return emptyList()
        }
        val list = parsed as? List<*> ?: return emptyList()
        val result = mutableListOf<ExprToken>()
        var fallbackId = 1L
        for (item in list) {
            val map = item as? Map<*, *> ?: continue
            val type = map["t"] as? String ?: continue
            val id = (map["id"] as? Number)?.toLong() ?: fallbackId++
            when (type) {
                "n" -> {
                    val raw = (map["v"] as? String) ?: continue
                    val safeRaw = if (NumberFormatter.isStrictCanonicalToken(raw)) {
                        raw
                    } else {
                        NumberFormatter.sanitizeToCanonical(raw) ?: raw
                    }
                    val label = (map["l"] as? String) ?: ""
                    val detail = (map["d"] as? String) ?: ""
                    val categoryId = (map["c"] as? String) ?: ""
                    val isUserOverridden = (map["u"] as? Boolean) ?: false
                    result.add(
                        ExprToken.NumberToken(
                            id = id,
                            rawValue = safeRaw,
                            label = label,
                            detailNote = detail,
                            categoryId = categoryId,
                            isUserOverridden = isUserOverridden
                        )
                    )
                }
                "o" -> {
                    val opName = (map["op"] as? String) ?: continue
                    val op = MathOp.fromName(opName) ?: continue
                    result.add(ExprToken.OperatorToken(id, op))
                }
                "p" -> {
                    val isOpen = (map["open"] as? Boolean) ?: continue
                    result.add(ExprToken.ParenToken(id, isOpen))
                }
                "f" -> {
                    val fnName = (map["fn"] as? String) ?: continue
                    val fn = MathFunc.fromName(fnName) ?: continue
                    result.add(ExprToken.FunctionToken(id, fn))
                }
                "c" -> {
                    val kName = (map["k"] as? String) ?: continue
                    val constant = MathConst.fromName(kName) ?: continue
                    result.add(ExprToken.ConstantToken(id, constant))
                }
            }
        }
        return result
    }

    fun encodeBackup(entries: List<HistoryEntity>, exportedAtMillis: Long = System.currentTimeMillis()): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"app\": \"NotluHesap\",\n")
        sb.append("  \"version\": 1,\n")
        sb.append("  \"exportedAtMillis\": ").append(exportedAtMillis).append(",\n")
        sb.append("  \"entryCount\": ").append(entries.size).append(",\n")
        sb.append("  \"entries\": [\n")
        entries.forEachIndexed { index, e ->
            sb.append("    {\n")
            sb.append("      \"uuid\": ").append(quote(e.uuid)).append(",\n")
            sb.append("      \"category\": ").append(quote(e.category)).append(",\n")
            sb.append("      \"title\": ").append(quote(e.title)).append(",\n")
            sb.append("      \"tokensJson\": ").append(quote(e.tokensJson)).append(",\n")
            sb.append("      \"expressionPreview\": ").append(quote(e.expressionPreview)).append(",\n")
            sb.append("      \"canonicalResult\": ").append(quote(e.canonicalResult)).append(",\n")
            sb.append("      \"displayResult\": ").append(quote(e.displayResult)).append(",\n")
            sb.append("      \"createdAtMillis\": ").append(e.createdAtMillis).append(",\n")
            sb.append("      \"deletedAtMillis\": ").append(e.deletedAtMillis?.toString() ?: "null").append("\n")
            sb.append("    }").append(if (index < entries.lastIndex) "," else "").append("\n")
        }
        sb.append("  ]\n")
        sb.append("}\n")
        return sb.toString()
    }

    fun decodeBackup(json: String): List<HistoryEntity> {
        val tr = com.example.util.AppLocale.isTurkish()
        val root = JsonParser(json).parseRoot() as? Map<*, *>
            ?: throw IllegalArgumentException(
                if (tr) "Geçersiz yedek dosyası formatı" else "Invalid backup file format"
            )
        val rawEntries = root["entries"] as? List<*>
            ?: throw IllegalArgumentException(
                if (tr) "Yedek dosyasında kayıt listesi bulunamadı" else "No record list found in backup file"
            )

        val result = mutableListOf<HistoryEntity>()
        for (item in rawEntries) {
            val map = item as? Map<*, *> ?: continue
            val uuid = (map["uuid"] as? String)?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
            val category = (map["category"] as? String) ?: HistoryCategory.CALC
            val title = (map["title"] as? String) ?: ""
            val tokensJson = (map["tokensJson"] as? String) ?: "[]"
            val expressionPreview = (map["expressionPreview"] as? String) ?: ""
            val rawCanonical = (map["canonicalResult"] as? String) ?: ""
            val safeCanonical = if (rawCanonical.isNotBlank()) {
                NumberFormatter.sanitizeToCanonical(rawCanonical) ?: rawCanonical
            } else {
                ""
            }
            val displayResult = (map["displayResult"] as? String)
                ?: if (safeCanonical.isNotBlank()) NumberFormatter.formatCanonicalForDisplay(safeCanonical) else ""
            val createdAt = (map["createdAtMillis"] as? Number)?.toLong() ?: System.currentTimeMillis()
            val deletedAt = (map["deletedAtMillis"] as? Number)?.toLong()

            result.add(
                HistoryEntity(
                    id = 0,
                    uuid = uuid,
                    category = category,
                    title = title,
                    tokensJson = tokensJson,
                    expressionPreview = expressionPreview,
                    canonicalResult = safeCanonical,
                    displayResult = displayResult,
                    createdAtMillis = createdAt,
                    deletedAtMillis = deletedAt
                )
            )
        }
        return result
    }

    private fun quote(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", ch.code))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private class JsonParser(rawSrc: String) {
        private val src: String = if (rawSrc.startsWith('\uFEFF')) rawSrc.substring(1) else rawSrc
        private var pos = 0
        private var depth = 0

        fun parseRoot(): Any? {
            val value = parseValue()
            skipWhitespace()
            if (pos < src.length) {
                throw IllegalArgumentException("Unexpected trailing char '${src[pos]}' at $pos")
            }
            return value
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected char '${src[pos]}' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            if (++depth > MAX_JSON_DEPTH) {
                throw IllegalArgumentException("JSON nesting exceeds maximum depth ($MAX_JSON_DEPTH)")
            }
            try {
                pos++ // '{'
                val map = LinkedHashMap<String, Any?>()
                skipWhitespace()
                if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                }
                while (true) {
                    skipWhitespace()
                    val key = parseString()
                    skipWhitespace()
                    if (pos >= src.length || src[pos] != ':') {
                        throw IllegalArgumentException("Expected ':' at $pos")
                    }
                    pos++
                    val value = parseValue()
                    map[key] = value
                    skipWhitespace()
                    if (pos >= src.length) throw IllegalArgumentException("Unterminated object")
                    when (src[pos]) {
                        ',' -> pos++
                        '}' -> {
                            pos++
                            return map
                        }
                        else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                    }
                }
            } finally {
                depth--
            }
        }

        private fun parseArray(): List<Any?> {
            if (++depth > MAX_JSON_DEPTH) {
                throw IllegalArgumentException("JSON nesting exceeds maximum depth ($MAX_JSON_DEPTH)")
            }
            try {
                pos++ // '['
                val list = ArrayList<Any?>()
                skipWhitespace()
                if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                }
                while (true) {
                    list.add(parseValue())
                    skipWhitespace()
                    if (pos >= src.length) throw IllegalArgumentException("Unterminated array")
                    when (src[pos]) {
                        ',' -> pos++
                        ']' -> {
                            pos++
                            return list
                        }
                        else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                    }
                }
            } finally {
                depth--
            }
        }

        private fun parseString(): String {
            if (pos >= src.length || src[pos] != '"') {
                throw IllegalArgumentException("Expected '\"' at $pos")
            }
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                val codePoint = hex.toIntOrNull(16)
                                    ?: throw IllegalArgumentException("Invalid unicode hex '\\u$hex'")
                                sb.append(codePoint.toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseNumber(): Number {
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON number")
            val start = pos
            if (src[pos] == '-') pos++
            val digitsStart = pos
            while (pos < src.length && src[pos] in '0'..'9') pos++
            if (pos == digitsStart) {
                throw IllegalArgumentException("Invalid number at $start")
            }
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                val fracStart = pos
                while (pos < src.length && src[pos] in '0'..'9') pos++
                if (pos == fracStart) {
                    throw IllegalArgumentException("Invalid fractional number at $start")
                }
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                val expStart = pos
                while (pos < src.length && src[pos] in '0'..'9') pos++
                if (pos == expStart) {
                    throw IllegalArgumentException("Invalid exponent at $start")
                }
            }
            val token = src.substring(start, pos)
            val parsed: Number? = if (isFloat) {
                token.toDoubleOrNull()
            } else {
                token.toLongOrNull() ?: token.toDoubleOrNull()
            }
            return parsed ?: throw IllegalArgumentException("Unparseable number '$token' at $start")
        }

        private fun <T> expectLiteral(literal: String, value: T): T {
            if (!src.startsWith(literal, pos)) {
                throw IllegalArgumentException("Expected '$literal' at $pos")
            }
            pos += literal.length
            return value
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
