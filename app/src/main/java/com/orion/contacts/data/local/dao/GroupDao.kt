package com.orion.contacts.data.local.dao

import androidx.room.*
import com.orion.contacts.data.local.entity.ContactGroupCrossRef
import com.orion.contacts.data.local.entity.GroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups ORDER BY is_system DESC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GroupEntity?

    @Query("SELECT COUNT(*) FROM contact_group_cross_ref WHERE group_id = :groupId")
    fun observeMemberCount(groupId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM contact_group_cross_ref WHERE group_id = :groupId")
    suspend fun memberCount(groupId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(group: GroupEntity)

    @Delete
    suspend fun delete(group: GroupEntity)

    @Query("DELETE FROM groups WHERE id = :id AND is_system = 0")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRefs(refs: List<ContactGroupCrossRef>)

    @Query("DELETE FROM contact_group_cross_ref WHERE group_id = :groupId")
    suspend fun clearGroup(groupId: String)
}
