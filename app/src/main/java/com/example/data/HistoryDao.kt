package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Undeletable ledger DAO.
 * By design, no DELETE operations exist so recorded calculations can never be accidentally erased.
 */
@Dao
interface HistoryDao {
    @Query("SELECT * FROM calculation_history ORDER BY createdAtMillis DESC, id DESC")
    fun getAllHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM calculation_history WHERE deletedAtMillis IS NULL ORDER BY createdAtMillis DESC, id DESC")
    fun getActiveHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM calculation_history WHERE deletedAtMillis IS NULL ORDER BY createdAtMillis DESC, id DESC LIMIT :limit")
    fun getActiveHistoryWindow(limit: Int): Flow<List<HistoryEntity>>

    @Query(
        """
        SELECT * FROM calculation_history
        WHERE deletedAtMillis IS NULL AND createdAtMillis >= :startMillis AND createdAtMillis < :endMillisExclusive
        ORDER BY createdAtMillis DESC, id DESC
        """
    )
    fun getActiveHistoryByCreatedRange(startMillis: Long, endMillisExclusive: Long): Flow<List<HistoryEntity>>

    @Query("SELECT COUNT(*) FROM calculation_history WHERE deletedAtMillis IS NULL")
    fun getActiveHistoryCount(): Flow<Int>

    @Query(
        """
        SELECT DISTINCT CAST(strftime('%Y', createdAtMillis / 1000, 'unixepoch', 'localtime') AS INTEGER)
        FROM calculation_history
        WHERE deletedAtMillis IS NULL
        """
    )
    fun getActiveHistoryYears(): Flow<List<Int>>

    @Query("SELECT * FROM calculation_history WHERE deletedAtMillis IS NOT NULL ORDER BY deletedAtMillis DESC, id DESC")
    fun getDeletedHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM calculation_history WHERE deletedAtMillis IS NOT NULL ORDER BY deletedAtMillis DESC, id DESC LIMIT :limit")
    fun getDeletedHistoryWindow(limit: Int): Flow<List<HistoryEntity>>

    @Query(
        """
        SELECT * FROM calculation_history
        WHERE deletedAtMillis IS NOT NULL
          AND (
            (createdAtMillis >= :startMillis AND createdAtMillis < :endMillisExclusive)
            OR (deletedAtMillis >= :startMillis AND deletedAtMillis < :endMillisExclusive)
          )
        ORDER BY deletedAtMillis DESC, id DESC
        """
    )
    fun getDeletedHistoryByDateRange(startMillis: Long, endMillisExclusive: Long): Flow<List<HistoryEntity>>

    @Query("SELECT COUNT(*) FROM calculation_history WHERE deletedAtMillis IS NOT NULL")
    fun getDeletedHistoryCount(): Flow<Int>

    @Query(
        """
        SELECT DISTINCT CAST(strftime('%Y', createdAtMillis / 1000, 'unixepoch', 'localtime') AS INTEGER)
        FROM calculation_history
        WHERE deletedAtMillis IS NOT NULL
        UNION
        SELECT DISTINCT CAST(strftime('%Y', deletedAtMillis / 1000, 'unixepoch', 'localtime') AS INTEGER)
        FROM calculation_history
        WHERE deletedAtMillis IS NOT NULL
        """
    )
    fun getDeletedHistoryYears(): Flow<List<Int>>

    @Query("SELECT EXISTS(SELECT 1 FROM calculation_history LIMIT 1)")
    suspend fun hasAnyHistory(): Boolean

    @Query("SELECT * FROM calculation_history ORDER BY createdAtMillis DESC, id DESC")
    suspend fun getAllHistorySnapshot(): List<HistoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNew(entry: HistoryEntity): Long

    @Query("UPDATE calculation_history SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String)

    @Query("UPDATE calculation_history SET deletedAtMillis = :deletedAtMillis WHERE id = :id")
    suspend fun softDeleteEntry(id: Long, deletedAtMillis: Long)

    @Query("UPDATE calculation_history SET deletedAtMillis = NULL WHERE id = :id")
    suspend fun restoreEntry(id: Long)

    @Query(
        """
        UPDATE calculation_history
        SET title = :title,
            tokensJson = :tokensJson,
            expressionPreview = :expressionPreview,
            canonicalResult = :canonicalResult,
            displayResult = :displayResult
        WHERE id = :id
        """
    )
    suspend fun updateCalculationRecord(
        id: Long,
        title: String,
        tokensJson: String,
        expressionPreview: String,
        canonicalResult: String,
        displayResult: String
    )
}
