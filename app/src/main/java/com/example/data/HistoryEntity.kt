package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object HistoryCategory {
    const val CALC = "CALC"
    const val PROPORTION = "PROPORTION"
    const val DOWNLOAD = "DOWNLOAD"
}

/**
 * Permanent, undeletable ledger record stored in local Room SQLite and exportable to JSON backups.
 *
 * CRITICAL INVARIANT:
 * [canonicalResult] ALWAYS stores pure canonical decimal notation (e.g., "12500.75") or empty string
 * for non-numeric entries, NEVER formatted with thousands separators or localized commas.
 */
@Immutable
@Entity(
    tableName = "calculation_history",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(
            name = "index_calculation_history_deletedAtMillis_createdAtMillis_id",
            value = ["deletedAtMillis", "createdAtMillis", "id"]
        ),
        Index(
            name = "index_calculation_history_createdAtMillis_id",
            value = ["createdAtMillis", "id"]
        )
    ]
)
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val category: String,
    val title: String,
    val tokensJson: String,
    val expressionPreview: String,
    val canonicalResult: String,
    val displayResult: String,
    val createdAtMillis: Long,
    val deletedAtMillis: Long? = null
)
