package com.orion.contacts.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "first_name") val firstName: String = "",
    @ColumnInfo(name = "middle_name") val middleName: String = "",
    @ColumnInfo(name = "last_name") val lastName: String = "",
    @ColumnInfo(name = "prefix") val prefix: String = "",
    @ColumnInfo(name = "suffix") val suffix: String = "",
    @ColumnInfo(name = "nickname") val nickname: String = "",
    @ColumnInfo(name = "preferred_name") val preferredName: String = "",
    @ColumnInfo(name = "phonetic_name") val phoneticName: String = "",
    @ColumnInfo(name = "photo_uri") val photoUri: String? = null,
    @ColumnInfo(name = "company") val company: String = "",
    @ColumnInfo(name = "job_title") val jobTitle: String = "",
    @ColumnInfo(name = "department") val department: String = "",
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "is_favorite") val isFavorite: Boolean = false,
    @ColumnInfo(name = "is_blocked") val isBlocked: Boolean = false,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "source") val source: String = "LOCAL",
    @ColumnInfo(name = "android_lookup_key") val androidContactLookupKey: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "sort_key") val sortKey: String = "",
    @ColumnInfo(name = "search_blob") val searchBlob: String = "",
)

@Entity(
    tableName = "phones",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id"), Index("normalized_number")],
)
data class PhoneEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    @ColumnInfo(name = "number") val number: String,
    @ColumnInfo(name = "normalized_number") val normalizedNumber: String,
    @ColumnInfo(name = "extension") val extension: String? = null,
    @ColumnInfo(name = "note") val note: String? = null,
    @ColumnInfo(name = "is_primary") val isPrimary: Boolean = false,
    @ColumnInfo(name = "position") val position: Int = 0,
)

@Entity(
    tableName = "emails",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id"), Index("address")],
)
data class EmailEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    @ColumnInfo(name = "address") val address: String,
    @ColumnInfo(name = "is_primary") val isPrimary: Boolean = false,
    @ColumnInfo(name = "position") val position: Int = 0,
)

@Entity(
    tableName = "addresses",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id")],
)
data class AddressEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    @ColumnInfo(name = "street") val street: String = "",
    @ColumnInfo(name = "number") val number: String = "",
    @ColumnInfo(name = "complement") val complement: String = "",
    @ColumnInfo(name = "neighborhood") val neighborhood: String = "",
    @ColumnInfo(name = "city") val city: String = "",
    @ColumnInfo(name = "region") val region: String = "",
    @ColumnInfo(name = "postal_code") val postalCode: String = "",
    @ColumnInfo(name = "country") val country: String = "",
    @ColumnInfo(name = "position") val position: Int = 0,
)

@Entity(
    tableName = "socials",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id")],
)
data class SocialEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    @ColumnInfo(name = "handle") val handle: String = "",
    @ColumnInfo(name = "url") val url: String? = null,
    @ColumnInfo(name = "position") val position: Int = 0,
)

@Entity(
    tableName = "websites",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id")],
)
data class WebsiteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    @ColumnInfo(name = "url") val url: String = "",
    @ColumnInfo(name = "position") val position: Int = 0,
)

@Entity(
    tableName = "important_dates",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id")],
)
data class ImportantDateEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "custom_label") val customLabel: String? = null,
    @ColumnInfo(name = "value") val value: String = "",
    @ColumnInfo(name = "position") val position: Int = 0,
)

@Entity(
    tableName = "custom_fields",
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id")],
)
data class CustomFieldEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "value") val value: String = "",
    @ColumnInfo(name = "position") val position: Int = 0,
)

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "color") val color: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "is_system") val isSystem: Boolean = false,
)

@Entity(
    tableName = "contact_group_cross_ref",
    primaryKeys = ["contact_id", "group_id"],
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id"), Index("group_id")],
)
data class ContactGroupCrossRef(
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "group_id") val groupId: String,
)

@Entity(
    tableName = "tags",
    primaryKeys = ["contact_id", "tag"],
    foreignKeys = [
        ForeignKey(
            entity = ContactEntity::class,
            parentColumns = ["id"],
            childColumns = ["contact_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("contact_id"), Index("tag")],
)
data class TagEntity(
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "tag") val tag: String,
)

@Entity(
    tableName = "contact_changes",
    indices = [Index("contact_id"), Index("timestamp")],
)
data class ContactChangeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "contact_id") val contactId: String,
    @ColumnInfo(name = "contact_name_snapshot") val contactNameSnapshot: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "summary") val summary: String,
    @ColumnInfo(name = "timestamp") val timestamp: Long,
)

data class ContactWithDetails(
    @Embedded val contact: ContactEntity,
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val phones: List<PhoneEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val emails: List<EmailEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val addresses: List<AddressEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val socials: List<SocialEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val websites: List<WebsiteEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val importantDates: List<ImportantDateEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val customFields: List<CustomFieldEntity> = emptyList(),
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = ContactGroupCrossRef::class,
            parentColumn = "contact_id",
            entityColumn = "group_id",
        ),
    )
    val groups: List<GroupEntity> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "contact_id")
    val tags: List<TagEntity> = emptyList(),
)
