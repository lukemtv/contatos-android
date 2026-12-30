package com.orion.contacts.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.orion.contacts.data.local.db.OrionDatabase
import com.orion.contacts.data.local.entity.*
import com.orion.contacts.domain.model.*
import com.orion.contacts.util.PhoneNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

class ContactRepository(
    private val db: OrionDatabase,
) {
    private val dao = db.contactDao()
    private val groupDao = db.groupDao()

    fun observeContacts(): Flow<List<Contact>> = dao.observeActive().map { list -> list.map { it.toDomain() } }
    fun observeFavorites(): Flow<List<Contact>> = dao.observeFavorites().map { list -> list.map { it.toDomain() } }
    fun observeArchived(): Flow<List<Contact>> = dao.observeArchived().map { list -> list.map { it.toDomain() } }
    fun observeTrash(): Flow<List<Contact>> = dao.observeTrash().map { list -> list.map { it.toDomain() } }
    fun observeById(id: String): Flow<Contact?> = dao.observeById(id).map { it?.toDomain() }
    fun observeActiveCount(): Flow<Int> = dao.observeActiveCount()
    fun observeTrashCount(): Flow<Int> = dao.observeTrashCount()
    fun observeGroups(): Flow<List<Group>> = groupDao.observeAll().map { it.map(GroupEntity::toDomain) }
    fun observeGroupMemberCount(groupId: String): Flow<Int> = groupDao.observeMemberCount(groupId)
    fun observeChanges(contactId: String): Flow<List<ContactChange>> =
        dao.observeChanges(contactId).map { it.map(ContactChangeEntity::toDomain) }
    fun observeRecentChanges(limit: Int = 100): Flow<List<ContactChange>> =
        dao.observeRecentChanges(limit).map { it.map(ContactChangeEntity::toDomain) }

    suspend fun getById(id: String): Contact? = dao.getById(id)?.toDomain()
    suspend fun getAllActiveOnce(): List<Contact> = dao.getAllActiveOnce().map { it.toDomain() }
    suspend fun getAllOnce(): List<Contact> = dao.getAllOnce().map { it.toDomain() }

    suspend fun save(contact: Contact, log: Boolean = true, original: Contact? = null): Contact {
        val now = Instant.now()
        val normalized = contact.copy(
            updatedAt = now,
            createdAt = if (contact.createdAt.epochSecond == 0L) now else contact.createdAt,
            phones = contact.phones
                .filter { it.number.isNotBlank() }
                .map { it.copy(normalizedNumber = PhoneNormalizer.normalize(it.number)) },
            emails = contact.emails.filter { it.address.isNotBlank() }.map { it.copy(address = it.address.trim()) },
            addresses = contact.addresses.filter { it.street.isNotBlank() || it.city.isNotBlank() || it.region.isNotBlank() || it.postalCode.isNotBlank() || it.country.isNotBlank() },
            socials = contact.socials.filter { it.handle.isNotBlank() || !it.url.isNullOrBlank() },
            websites = contact.websites.filter { it.url.isNotBlank() },
            importantDates = contact.importantDates.filter { it.value.isNotBlank() },
            customFields = contact.customFields.filter { it.label.isNotBlank() || it.value.isNotBlank() },
            tags = contact.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
        )
        db.withTransaction {
            val existing = dao.getById(normalized.id)
            dao.upsertContact(normalized.toEntity())
            dao.deletePhones(normalized.id)
            dao.deleteEmails(normalized.id)
            dao.deleteAddresses(normalized.id)
            dao.deleteSocials(normalized.id)
            dao.deleteWebsites(normalized.id)
            dao.deleteImportantDates(normalized.id)
            dao.deleteCustomFields(normalized.id)
            dao.deleteTags(normalized.id)
            dao.deleteGroupRefs(normalized.id)
            dao.upsertPhones(normalized.toPhoneEntities())
            dao.upsertEmails(normalized.toEmailEntities())
            dao.upsertAddresses(normalized.toAddressEntities())
            dao.upsertSocials(normalized.toSocialEntities())
            dao.upsertWebsites(normalized.toWebsiteEntities())
            dao.upsertImportantDates(normalized.toImportantDateEntities())
            dao.upsertCustomFields(normalized.toCustomFieldEntities())
            dao.upsertTags(normalized.toTagEntities())
            dao.upsertGroupRefs(normalized.groups.map { ContactGroupCrossRef(contactId = normalized.id, groupId = it.id) })

            if (log) {
                val kind = if (existing == null) ChangeKind.CREATED else ChangeKind.UPDATED
                val summary = if (existing == null) {
                    "Contato criado"
                } else {
                    diffSummary(original ?: existing.toDomain(), normalized)
                }
                dao.insertChange(
                    ContactChange(
                        contactId = normalized.id,
                        contactNameSnapshot = normalized.displayName.ifBlank { "(sem nome)" },
                        kind = kind,
                        summary = summary,
                        timestamp = now,
                    ).toEntity()
                )
            }
        }
        return normalized
    }

    suspend fun create(contact: Contact): Contact = save(contact.copy(createdAt = Instant.now(), updatedAt = Instant.now()), log = true)

    suspend fun moveToTrash(id: String) {
        val now = Instant.now()
        db.withTransaction {
            val existing = dao.getById(id) ?: return@withTransaction
            dao.setDeletedAt(id, now.toEpochMilli(), now.toEpochMilli())
            dao.insertChange(
                ContactChange(
                    contactId = id,
                    contactNameSnapshot = existing.toDomain().displayName.ifBlank { "(sem nome)" },
                    kind = ChangeKind.DELETED,
                    summary = "Contato movido para a lixeira",
                    timestamp = now,
                ).toEntity()
            )
        }
    }

    suspend fun restoreFromTrash(id: String) {
        val now = Instant.now()
        db.withTransaction {
            val existing = dao.getById(id) ?: return@withTransaction
            dao.setDeletedAt(id, null, now.toEpochMilli())
            dao.insertChange(
                ContactChange(
                    contactId = id,
                    contactNameSnapshot = existing.toDomain().displayName.ifBlank { "(sem nome)" },
                    kind = ChangeKind.RESTORED,
                    summary = "Contato restaurado da lixeira",
                    timestamp = now,
                ).toEntity()
            )
        }
    }

    suspend fun deletePermanently(id: String) {
        db.withTransaction { dao.hardDelete(id) }
    }

    suspend fun emptyTrash() {
        db.withTransaction {
            val trashed = dao.observeTrash() // not ideal; use once
        }
        // Simple: fetch once and delete
        val all = getAllOnce().filter { it.isDeleted }
        db.withTransaction {
            all.forEach { dao.hardDelete(it.id) }
        }
    }

    suspend fun purgeTrashOlderThan(days: Int) {
        val threshold = Instant.now().minusSeconds(days.toLong() * 24 * 60 * 60).toEpochMilli()
        dao.purgeTrashOlderThan(threshold)
    }

    suspend fun toggleFavorite(id: String, favorite: Boolean) {
        val now = Instant.now()
        db.withTransaction {
            dao.setFavorite(id, favorite, now.toEpochMilli())
            val c = dao.getById(id) ?: return@withTransaction
            dao.insertChange(
                ContactChange(
                    contactId = id,
                    contactNameSnapshot = c.toDomain().displayName.ifBlank { "(sem nome)" },
                    kind = ChangeKind.UPDATED,
                    summary = if (favorite) "Marcado como favorito" else "Removido dos favoritos",
                    timestamp = now,
                ).toEntity()
            )
        }
    }

    suspend fun toggleBlocked(id: String, blocked: Boolean) {
        val now = Instant.now()
        dao.setBlocked(id, blocked, now.toEpochMilli())
    }

    suspend fun toggleArchived(id: String, archived: Boolean) {
        val now = Instant.now()
        db.withTransaction {
            dao.setArchived(id, archived, now.toEpochMilli())
            val c = dao.getById(id) ?: return@withTransaction
            dao.insertChange(
                ContactChange(
                    contactId = id,
                    contactNameSnapshot = c.toDomain().displayName.ifBlank { "(sem nome)" },
                    kind = ChangeKind.UPDATED,
                    summary = if (archived) "Contato arquivado" else "Contato desarquivado",
                    timestamp = now,
                ).toEntity()
            )
        }
    }

    suspend fun setAndroidLookupKey(id: String, lookupKey: String?) {
        dao.setAndroidLookupKey(id, lookupKey, Instant.now().toEpochMilli())
    }

    // Groups
    suspend fun upsertGroup(group: Group) = groupDao.upsert(group.toEntity())
    suspend fun deleteGroup(id: String) = groupDao.deleteById(id)
    suspend fun getGroup(id: String): Group? = groupDao.getById(id)?.toDomain()

    // Duplicates
    suspend fun findDuplicates(): List<DuplicateCluster> {
        val contacts = getAllActiveOnce()
        if (contacts.size < 2) return emptyList()
        val byPhone = mutableMapOf<String, MutableSet<String>>()
        val byEmail = mutableMapOf<String, MutableSet<String>>()
        for (c in contacts) {
            c.phones.forEach { p ->
                val n = PhoneNormalizer.normalize(p.number)
                if (n.length >= 6) byPhone.getOrPut(n.takeLast(9)) { mutableSetOf() }.add(c.id)
                if (n.length >= 8) byPhone.getOrPut(n) { mutableSetOf() }.add(c.id)
            }
            c.emails.forEach { e ->
                val a = e.address.trim().lowercase()
                if (a.contains("@")) byEmail.getOrPut(a) { mutableSetOf() }.add(c.id)
            }
        }
        // name similarity (cheap O(n^2) but fine for local contacts)
        val byName = mutableMapOf<String, MutableSet<String>>()
        for (i in contacts.indices) {
            for (j in i + 1 until contacts.size) {
                val a = contacts[i]
                val b = contacts[j]
                val na = a.displayName
                val nb = b.displayName
                if (na.isBlank() || nb.isBlank()) continue
                val sim = com.orion.contacts.util.NameUtils.similarity(na, nb)
                if (sim >= 0.92) {
                    val key = "name:${na.lowercase().take(12)}"
                    byName.getOrPut(key) { mutableSetOf() }.apply { add(a.id); add(b.id) }
                }
            }
        }

        val idSets = mutableListOf<Pair<String, Set<String>>>()
        byPhone.filter { it.value.size > 1 }.forEach { (k, v) -> idSets.add("Telefone igual ($k)" to v) }
        byEmail.filter { it.value.size > 1 }.forEach { (k, v) -> idSets.add("Email igual ($k)" to v) }
        byName.filter { it.value.size > 1 }.forEach { (k, v) -> idSets.add("Nome parecido" to v) }

        // merge overlapping clusters
        val merged = mutableListOf<MutableSet<String>>()
        val reasons = mutableMapOf<Int, MutableSet<String>>()
        for ((reason, ids) in idSets) {
            val existingIdx = merged.indexOfFirst { it.any { id -> id in ids } }
            if (existingIdx >= 0) {
                merged[existingIdx].addAll(ids)
                reasons.getOrPut(existingIdx) { mutableSetOf() }.add(reason)
                // also merge any other overlapping cluster
                var i = 0
                while (i < merged.size) {
                    if (i != existingIdx && merged[i].any { it in merged[existingIdx] }) {
                        merged[existingIdx].addAll(merged[i])
                        reasons[existingIdx]?.addAll(reasons.remove(i) ?: emptySet())
                        merged.removeAt(i)
                    } else i++
                }
            } else {
                merged.add(ids.toMutableSet())
                reasons[merged.lastIndex] = mutableSetOf(reason)
            }
        }

        val byId = contacts.associateBy { it.id }
        return merged.mapIndexedNotNull { idx, ids ->
            val list = ids.mapNotNull { byId[it] }.sortedBy { it.sortKey.lowercase() }
            if (list.size < 2) null else DuplicateCluster(
                reason = reasons[idx]?.joinToString(" • ") ?: "Possível duplicado",
                contacts = list,
            )
        }.sortedByDescending { it.contacts.size }
    }

    suspend fun mergeContacts(targetId: String, sourceIds: List<String>): Contact? {
        val target = getById(targetId) ?: return null
        val sources = sourceIds.mapNotNull { getById(it) }.filter { it.id != targetId }
        if (sources.isEmpty()) return target
        var merged = target
        for (s in sources) merged = mergeTwo(merged, s)
        val now = Instant.now()
        db.withTransaction {
            save(merged.copy(updatedAt = now), log = false)
            for (s in sources) {
                // preserve history marker on source then hard-delete
                dao.insertChange(
                    ContactChange(
                        contactId = s.id,
                        contactNameSnapshot = s.displayName.ifBlank { "(sem nome)" },
                        kind = ChangeKind.MERGED,
                        summary = "Mesclado em ${merged.displayName.ifBlank { targetId }}",
                        timestamp = now,
                    ).toEntity()
                )
                dao.hardDelete(s.id)
            }
            dao.insertChange(
                ContactChange(
                    contactId = merged.id,
                    contactNameSnapshot = merged.displayName.ifBlank { "(sem nome)" },
                    kind = ChangeKind.MERGED,
                    summary = "Mesclou ${sources.size} contato(s): ${sources.joinToString { it.displayName.ifBlank { "(sem nome)" } }}",
                    timestamp = now,
                ).toEntity()
            )
        }
        return getById(merged.id)
    }

    private fun mergeTwo(primary: Contact, secondary: Contact): Contact {
        fun pick(a: String, b: String) = a.ifBlank { b }
        fun <T> mergeLists(a: List<T>, b: List<T>, key: (T) -> String): List<T> {
            val seen = LinkedHashSet<String>()
            val out = mutableListOf<T>()
            for (item in a + b) {
                val k = key(item).trim().lowercase()
                if (k.isBlank() || seen.add(k)) out.add(item)
            }
            return out
        }
        return primary.copy(
            firstName = pick(primary.firstName, secondary.firstName),
            middleName = pick(primary.middleName, secondary.middleName),
            lastName = pick(primary.lastName, secondary.lastName),
            prefix = pick(primary.prefix, secondary.prefix),
            suffix = pick(primary.suffix, secondary.suffix),
            nickname = pick(primary.nickname, secondary.nickname),
            preferredName = pick(primary.preferredName, secondary.preferredName),
            phoneticName = pick(primary.phoneticName, secondary.phoneticName),
            photoUri = primary.photoUri ?: secondary.photoUri,
            company = pick(primary.company, secondary.company),
            jobTitle = pick(primary.jobTitle, secondary.jobTitle),
            department = pick(primary.department, secondary.department),
            notes = listOf(primary.notes, secondary.notes).filter { it.isNotBlank() }.distinct().joinToString("\n---\n"),
            isFavorite = primary.isFavorite || secondary.isFavorite,
            isBlocked = primary.isBlocked || secondary.isBlocked,
            isArchived = primary.isArchived && secondary.isArchived,
            phones = mergeLists(primary.phones, secondary.phones) { PhoneNormalizer.normalize(it.number) },
            emails = mergeLists(primary.emails, secondary.emails) { it.address.trim().lowercase() },
            addresses = mergeLists(primary.addresses, secondary.addresses) { listOf(it.street, it.number, it.city, it.postalCode).joinToString("|") },
            socials = mergeLists(primary.socials, secondary.socials) { "${it.label}:${it.handle}:${it.url}" },
            websites = mergeLists(primary.websites, secondary.websites) { it.url.trim().lowercase() },
            importantDates = mergeLists(primary.importantDates, secondary.importantDates) { "${it.label}:${it.value}" },
            customFields = mergeLists(primary.customFields, secondary.customFields) { "${it.label}:${it.value}".lowercase() },
            groups = mergeLists(primary.groups, secondary.groups) { it.id },
            tags = (primary.tags + secondary.tags).map { it.trim() }.filter { it.isNotBlank() }.distinct(),
        )
    }

    private fun diffSummary(before: Contact, after: Contact): String {
        val changes = mutableListOf<String>()
        if (before.displayName != after.displayName) changes += "nome"
        if (before.phones != after.phones) changes += "telefones"
        if (before.emails != after.emails) changes += "emails"
        if (before.addresses != after.addresses) changes += "endereços"
        if (before.company != after.company || before.jobTitle != after.jobTitle) changes += "empresa/cargo"
        if (before.notes != after.notes) changes += "notas"
        if (before.photoUri != after.photoUri) changes += "foto"
        if (before.tags != after.tags) changes += "etiquetas"
        if (before.groups.map { it.id } != after.groups.map { it.id }) changes += "grupos"
        if (before.isFavorite != after.isFavorite) changes += "favorito"
        if (before.isArchived != after.isArchived) changes += "arquivo"
        return if (changes.isEmpty()) "Contato atualizado" else "Atualizado: ${changes.joinToString(", ")}"
    }

    companion object {
        fun from(context: Context): ContactRepository =
            ContactRepository(OrionDatabase.get(context))
    }
}

data class DuplicateCluster(
    val reason: String,
    val contacts: List<Contact>,
)
