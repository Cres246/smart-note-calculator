package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for the Personal Learning Dictionary (`user_category_overrides`).
 * Preserves the strict zero-SQL-DELETE policy by using `isActive = 0` for resets.
 */
@Dao
interface UserCategoryOverrideDao {

    @Query("SELECT * FROM user_category_overrides WHERE isActive = 1 ORDER BY updatedAtMillis DESC")
    fun getActiveOverrides(): Flow<List<UserCategoryOverrideEntity>>

    @Query("SELECT * FROM user_category_overrides WHERE isActive = 1 ORDER BY updatedAtMillis DESC")
    suspend fun getActiveOverridesSnapshot(): List<UserCategoryOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOverride(entity: UserCategoryOverrideEntity)

    @Query(
        """
        UPDATE user_category_overrides
        SET isActive = 0,
            updatedAtMillis = :updatedAtMillis
        WHERE isActive = 1
        """
    )
    suspend fun deactivateAll(updatedAtMillis: Long)
}
