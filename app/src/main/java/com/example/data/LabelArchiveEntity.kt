package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.AppLocale

/**
 * Permanent, undeletable archive of every name/label written above numbers in the calculator.
 *
 * Designed for two purposes:
 * 1. Spending & category inspection via the discreet Label Archive menu.
 * 2. Future AI auto-icon assignment ([assignedIconKey] is intentionally left empty until enabled).
 *
 * CRITICAL INVARIANT:
 * [lastCanonicalAmount] ALWAYS stores pure canonical dot-decimal notation (e.g., "12500.75") or "".
 */
@Entity(
    tableName = "label_archive",
    indices = [Index(value = ["normalizedKey"], unique = true)]
)
data class LabelArchiveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val normalizedKey: String,
    val displayLabel: String,
    val assignedIconKey: String = "",
    val usageCount: Int = 1,
    val lastCanonicalAmount: String = "",
    val lastDetailNote: String = "",
    val firstUsedAtMillis: Long,
    val lastUsedAtMillis: Long
) {
    companion object {
        private val WHITESPACE_REGEX = Regex("\\s+")

        fun normalizeKey(rawLabel: String): String =
            rawLabel.trim().replace(WHITESPACE_REGEX, " ").lowercase(AppLocale.effectiveLocale())
    }
}
