package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Undeletable archive DAO for all number labels/names written by the user.
 * By design, no DELETE operations exist.
 */
@Dao
interface LabelArchiveDao {

    @Query("SELECT * FROM label_archive ORDER BY lastUsedAtMillis DESC, id DESC")
    fun getAllLabels(): Flow<List<LabelArchiveEntity>>

    @Query("SELECT * FROM label_archive ORDER BY lastUsedAtMillis DESC, id DESC")
    suspend fun getAllLabelsSnapshot(): List<LabelArchiveEntity>

    @Query("SELECT * FROM label_archive WHERE normalizedKey = :normalizedKey LIMIT 1")
    suspend fun findByNormalizedKey(normalizedKey: String): LabelArchiveEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNew(entity: LabelArchiveEntity): Long

    @Query(
        """
        UPDATE label_archive
        SET displayLabel = :displayLabel,
            usageCount = :usageCount,
            lastCanonicalAmount = :lastCanonicalAmount,
            lastDetailNote = :lastDetailNote,
            lastUsedAtMillis = :lastUsedAtMillis
        WHERE normalizedKey = :normalizedKey
        """
    )
    suspend fun updateExisting(
        normalizedKey: String,
        displayLabel: String,
        usageCount: Int,
        lastCanonicalAmount: String,
        lastDetailNote: String,
        lastUsedAtMillis: Long
    )

    @Query(
        """
        UPDATE label_archive
        SET assignedIconKey = :assignedIconKey
        WHERE normalizedKey = :normalizedKey
        """
    )
    suspend fun updateAssignedIconKey(
        normalizedKey: String,
        assignedIconKey: String
    )
}
