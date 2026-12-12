package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * User-created note group inside the History Ledger.
 * Soft-deleted via [deletedAtMillis] so no SQL DELETE is ever executed;
 * removing a group never deletes any calculation note inside it.
 */
@Immutable
@Entity(
    tableName = "history_groups",
    indices = [Index(value = ["uuid"], unique = true)]
)
data class HistoryGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String,
    val name: String,
    val createdAtMillis: Long,
    val deletedAtMillis: Long? = null
)

/**
 * Many-to-many link joining a [HistoryGroupEntity] (`groupUuid`) and a [HistoryEntity] (`historyUuid`).
 * Uses soft-removal (`removedAtMillis`) so no SQL DELETE query is ever needed and UUID links
 * round-trip losslessly through `Documents/NotluHesap_Gecmis.txt`.
 */
@Immutable
@Entity(
    tableName = "history_group_items",
    indices = [
        Index(value = ["groupUuid", "historyUuid"], unique = true),
        Index(value = ["groupUuid"]),
        Index(value = ["historyUuid"])
    ]
)
data class HistoryGroupItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupUuid: String,
    val historyUuid: String,
    val addedAtMillis: Long,
    val removedAtMillis: Long? = null
)
