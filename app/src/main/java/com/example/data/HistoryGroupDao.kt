package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Undeletable DAO for user-created history groups and group memberships.
 * Uses soft-delete / soft-removal timestamps instead of SQL DELETE queries.
 */
@Dao
interface HistoryGroupDao {
    @Query("SELECT * FROM history_groups WHERE deletedAtMillis IS NULL ORDER BY createdAtMillis DESC, id DESC")
    fun getActiveGroups(): Flow<List<HistoryGroupEntity>>

    @Query("SELECT * FROM history_groups WHERE deletedAtMillis IS NULL ORDER BY createdAtMillis DESC, id DESC")
    suspend fun getActiveGroupsSnapshot(): List<HistoryGroupEntity>

    @Query("SELECT * FROM history_groups WHERE uuid = :uuid LIMIT 1")
    suspend fun findGroupByUuid(uuid: String): HistoryGroupEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroupIfNew(group: HistoryGroupEntity): Long

    @Query("UPDATE history_groups SET name = :name, deletedAtMillis = NULL WHERE uuid = :uuid")
    suspend fun updateGroupName(uuid: String, name: String)

    @Query("UPDATE history_groups SET deletedAtMillis = :deletedAtMillis WHERE uuid = :uuid")
    suspend fun softDeleteGroup(uuid: String, deletedAtMillis: Long)

    @Query("SELECT * FROM history_group_items WHERE removedAtMillis IS NULL ORDER BY addedAtMillis DESC, id DESC")
    fun getActiveGroupItems(): Flow<List<HistoryGroupItemEntity>>

    @Query("SELECT * FROM history_group_items WHERE removedAtMillis IS NULL ORDER BY addedAtMillis DESC, id DESC")
    suspend fun getActiveGroupItemsSnapshot(): List<HistoryGroupItemEntity>

    @Query("SELECT * FROM history_group_items WHERE groupUuid = :groupUuid AND removedAtMillis IS NULL")
    suspend fun getActiveItemsForGroup(groupUuid: String): List<HistoryGroupItemEntity>

    @Query("SELECT * FROM history_group_items WHERE groupUuid = :groupUuid AND historyUuid = :historyUuid LIMIT 1")
    suspend fun findMembership(groupUuid: String, historyUuid: String): HistoryGroupItemEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMembershipIfNew(item: HistoryGroupItemEntity): Long

    @Query(
        """
        UPDATE history_group_items
        SET removedAtMillis = NULL, addedAtMillis = :addedAtMillis
        WHERE groupUuid = :groupUuid AND historyUuid = :historyUuid
        """
    )
    suspend fun activateMembership(groupUuid: String, historyUuid: String, addedAtMillis: Long)

    @Query(
        """
        UPDATE history_group_items
        SET removedAtMillis = :removedAtMillis
        WHERE groupUuid = :groupUuid AND historyUuid = :historyUuid
        """
    )
    suspend fun deactivateMembership(groupUuid: String, historyUuid: String, removedAtMillis: Long)
}
