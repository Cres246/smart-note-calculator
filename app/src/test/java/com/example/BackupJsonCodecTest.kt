package com.example

import com.example.data.BackupJsonCodec
import com.example.data.HistoryCategory
import com.example.data.HistoryEntity
import com.example.domain.math.ExprToken
import com.example.domain.math.MathConst
import com.example.domain.math.MathFunc
import com.example.domain.math.MathOp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupJsonCodecTest {

    @Test
    fun tokensEncodeDecodeRoundTripPreservesAllTokenKindsAndEscapes() {
        val original = listOf<ExprToken>(
            ExprToken.FunctionToken(1L, MathFunc.SIN),
            ExprToken.ParenToken(2L, isOpen = true),
            ExprToken.NumberToken(
                id = 3L,
                rawValue = "1234567890123456.75",
                label = "Kira \"Mayıs\" \\ Ev",
                detailNote = "Satır 1\nSatır 2\tDetay",
                categoryId = "housing",
                isUserOverridden = true
            ),
            ExprToken.OperatorToken(4L, MathOp.ADD),
            ExprToken.ConstantToken(5L, MathConst.PI),
            ExprToken.ParenToken(6L, isOpen = false)
        )
        val encoded = BackupJsonCodec.encodeTokens(original)
        val decoded = BackupJsonCodec.decodeTokens(encoded)
        assertEquals(original.size, decoded.size)
        val num = decoded[2] as ExprToken.NumberToken
        assertEquals("1234567890123456.75", num.rawValue)
        assertEquals("Kira \"Mayıs\" \\ Ev", num.label)
        assertEquals("Satır 1\nSatır 2\tDetay", num.detailNote)
        assertEquals("housing", num.categoryId)
        assertTrue(num.isUserOverridden)
        assertEquals(MathFunc.SIN, (decoded[0] as ExprToken.FunctionToken).func)
        assertEquals(MathOp.ADD, (decoded[3] as ExprToken.OperatorToken).op)
        assertEquals(MathConst.PI, (decoded[4] as ExprToken.ConstantToken).constant)
    }

    @Test
    fun backupEncodeDecodeRoundTripSupportsUtf8BomAndDeletedTimestamp() {
        val entries = listOf(
            HistoryEntity(
                id = 1L,
                uuid = "11111111-1111-4111-8111-111111111111",
                category = HistoryCategory.CALC,
                title = "Market",
                tokensJson = BackupJsonCodec.encodeTokens(listOf(ExprToken.NumberToken(1L, "42.5", "Süt"))),
                expressionPreview = "Süt: 42.5",
                canonicalResult = "42.5",
                displayResult = "42.5",
                createdAtMillis = 1795800000000L,
                deletedAtMillis = 1795800060000L
            )
        )
        val json = "\uFEFF" + BackupJsonCodec.encodeBackup(entries, exportedAtMillis = 1795800100000L)
        val decoded = BackupJsonCodec.decodeBackup(json)
        assertEquals(1, decoded.size)
        assertEquals("11111111-1111-4111-8111-111111111111", decoded[0].uuid)
        assertEquals("42.5", decoded[0].canonicalResult)
        assertEquals(1795800060000L, decoded[0].deletedAtMillis)
    }

    @Test
    fun malformedAndTruncatedJsonAlwaysThrowIllegalArgumentExceptionNeverIndexOutOfBounds() {
        val brokenInputs = listOf(
            "",
            "   ",
            "{",
            "{\"a\"",
            "{\"a\":",
            "{\"a\": \"unterminated",
            "{\"a\": \"\\u12\"}",
            "{\"a\": \"\\uZZZZ\"}",
            "[1, 2,",
            "-",
            "12.",
            "1e",
            "1e+",
            "{\"a\":1} trailing",
            "[" .repeat(200) + "]".repeat(200)
        )
        for (bad in brokenInputs) {
            try {
                BackupJsonCodec.parseRawJson(bad)
                fail("Expected IllegalArgumentException for input: $bad")
            } catch (_: IllegalArgumentException) {
                // expected
            }
            // decodeTokens must gracefully return emptyList() without crashing
            assertEquals(emptyList<ExprToken>(), BackupJsonCodec.decodeTokens(bad))
        }
    }
}
