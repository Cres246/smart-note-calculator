package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Personal Learning Dictionary entry mapping a normalized note string (via
 * `NoteCategorizerNormalizer.normalize(...)`) to the user's manually chosen category ID.
 *
 * Soft-deactivated (`isActive = 0`) on reset to preserve the zero-SQL-DELETE database invariant.
 */
@Immutable
@Entity(tableName = "user_category_overrides")
data class UserCategoryOverrideEntity(
    @PrimaryKey val normalizedNote: String,
    val categoryId: String,
    val updatedAtMillis: Long,
    val isActive: Int = 1
)
