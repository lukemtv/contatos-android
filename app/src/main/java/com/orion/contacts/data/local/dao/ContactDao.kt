package com.orion.contacts.data.local.dao

import androidx.room.*
import com.orion.contacts.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {

    @Transaction
    @Query("SELECT * FROM contacts WHERE deleted_at IS NULL AND is_archived = 0 ORDER BY sort_key COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<ContactWithDetails>>

    @Transaction
    @Query("SELECT * FROM contacts WHERE deleted_at IS NULL AND is_archived = 0 AND is_favorite = 1 ORDER BY sort_key COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<ContactWithDetails>>

    @Transaction
    @Query("SELECT * FROM contacts WHERE deleted_at IS NULL AND is_archived = 1 ORDER BY sort_key COLLATE NOCASE ASC")
    fun observeArchived(): Flow<List<ContactWithDetails>>

    @Transaction
    @Query("SELECT * FROM contacts WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC")
    fun observeTrash(): Flow<List<ContactWithDetails>>

    @Transaction
    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<ContactWithDetails?>

    @Transaction
    @Query("SELECT * FROM contacts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ContactWithDetails?

    @Transaction
    @Query("SELECT * FROM contacts WHERE deleted_at IS NULL ORDER BY sort_key COLLATE NOCASE ASC")
    suspend fun getAllActiveOnce(): List<ContactWithDetails>

    @Transaction
    @Query("SELECT * FROM contacts")
    suspend fun getAllOnce(): List<ContactWithDetails>

    @Query("SELECT COUNT(*) FROM contacts WHERE deleted_at IS NULL AND is_archived = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM contacts WHERE deleted_at IS NOT NULL")
    fun observeTrashCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(entity: ContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPhones(items: List<PhoneEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmails(items: List<EmailEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAddresses(items: List<AddressEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSocials(items: List<SocialEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWebsites(items: List<WebsiteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportantDates(items: List<ImportantDateEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomFields(items: List<CustomFieldEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTags(items: List<TagEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroupRefs(items: List<ContactGroupCrossRef>)

    @Query("DELETE FROM phones WHERE contact_id = :contactId")
    suspend fun deletePhones(contactId: String)
    @Query("DELETE FROM emails WHERE contact_id = :contactId")
    suspend fun deleteEmails(contactId: String)
    @Query("DELETE FROM addresses WHERE contact_id = :contactId")
    suspend fun deleteAddresses(contactId: String)
    @Query("DELETE FROM socials WHERE contact_id = :contactId")
    suspend fun deleteSocials(contactId: String)
    @Query("DELETE FROM websites WHERE contact_id = :contactId")
    suspend fun deleteWebsites(contactId: String)
    @Query("DELETE FROM important_dates WHERE contact_id = :contactId")
    suspend fun deleteImportantDates(contactId: String)
    @Query("DELETE FROM custom_fields WHERE contact_id = :contactId")
    suspend fun deleteCustomFields(contactId: String)
    @Query("DELETE FROM tags WHERE contact_id = :contactId")
    suspend fun deleteTags(contactId: String)
    @Query("DELETE FROM contact_group_cross_ref WHERE contact_id = :contactId")
    suspend fun deleteGroupRefs(contactId: String)

    @Query("UPDATE contacts SET deleted_at = :deletedAt, updated_at = :updatedAt WHERE id = :id")
    suspend fun setDeletedAt(id: String, deletedAt: Long?, updatedAt: Long)

    @Query("UPDATE contacts SET is_favorite = :favorite, updated_at = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean, updatedAt: Long)

    @Query("UPDATE contacts SET is_archived = :archived, updated_at = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, updatedAt: Long)

    @Query("UPDATE contacts SET is_blocked = :blocked, updated_at = :updatedAt WHERE id = :id")
    suspend fun setBlocked(id: String, blocked: Boolean, updatedAt: Long)

    @Query("DELETE FROM contacts WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM contacts WHERE deleted_at IS NOT NULL AND deleted_at < :threshold")
    suspend fun purgeTrashOlderThan(threshold: Long)

    @Query("UPDATE contacts SET android_lookup_key = :lookupKey, updated_at = :updatedAt WHERE id = :id")
    suspend fun setAndroidLookupKey(id: String, lookupKey: String?, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChange(change: ContactChangeEntity)

    @Query("SELECT * FROM contact_changes WHERE contact_id = :contactId ORDER BY timestamp DESC LIMIT :limit")
    fun observeChanges(contactId: String, limit: Int = 50): Flow<List<ContactChangeEntity>>

    @Query("SELECT * FROM contact_changes ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentChanges(limit: Int = 100): Flow<List<ContactChangeEntity>>

    @Query("SELECT * FROM phones WHERE normalized_number != ''")
    suspend fun getAllPhones(): List<PhoneEntity>

    @Query("SELECT * FROM emails WHERE address != ''")
    suspend fun getAllEmails(): List<EmailEntity>
}
