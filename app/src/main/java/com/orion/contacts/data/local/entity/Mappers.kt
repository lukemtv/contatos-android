package com.orion.contacts.data.local.entity

import com.orion.contacts.domain.model.*
import com.orion.contacts.util.NameUtils
import com.orion.contacts.util.PhoneNormalizer
import java.time.Instant

fun ContactEntity.toDomain(
    phones: List<PhoneEntity> = emptyList(),
    emails: List<EmailEntity> = emptyList(),
    addresses: List<AddressEntity> = emptyList(),
    socials: List<SocialEntity> = emptyList(),
    websites: List<WebsiteEntity> = emptyList(),
    importantDates: List<ImportantDateEntity> = emptyList(),
    customFields: List<CustomFieldEntity> = emptyList(),
    groups: List<GroupEntity> = emptyList(),
    tags: List<TagEntity> = emptyList(),
): Contact = Contact(
    id = id,
    firstName = firstName,
    middleName = middleName,
    lastName = lastName,
    prefix = prefix,
    suffix = suffix,
    nickname = nickname,
    preferredName = preferredName,
    phoneticName = phoneticName,
    photoUri = photoUri,
    company = company,
    jobTitle = jobTitle,
    department = department,
    notes = notes,
    isFavorite = isFavorite,
    isBlocked = isBlocked,
    isArchived = isArchived,
    deletedAt = deletedAt?.let(Instant::ofEpochMilli),
    source = runCatching { ContactSource.valueOf(source) }.getOrDefault(ContactSource.LOCAL),
    androidContactLookupKey = androidContactLookupKey,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
    phones = phones.sortedBy { it.position }.map { it.toDomain() },
    emails = emails.sortedBy { it.position }.map { it.toDomain() },
    addresses = addresses.sortedBy { it.position }.map { it.toDomain() },
    socials = socials.sortedBy { it.position }.map { it.toDomain() },
    websites = websites.sortedBy { it.position }.map { it.toDomain() },
    importantDates = importantDates.sortedBy { it.position }.map { it.toDomain() },
    customFields = customFields.sortedBy { it.position }.map { it.toDomain() },
    groups = groups.map { it.toDomain() },
    tags = tags.map { it.tag }.sorted(),
)

fun ContactWithDetails.toDomain(): Contact = contact.toDomain(
    phones = phones, emails = emails, addresses = addresses, socials = socials,
    websites = websites, importantDates = importantDates, customFields = customFields,
    groups = groups, tags = tags,
)

fun PhoneEntity.toDomain() = PhoneNumber(
    id = id,
    label = runCatching { PhoneLabel.valueOf(label) }.getOrDefault(PhoneLabel.OTHER),
    customLabel = customLabel,
    number = number,
    normalizedNumber = normalizedNumber,
    extension = extension,
    note = note,
    isPrimary = isPrimary,
)
fun EmailEntity.toDomain() = EmailAddress(
    id = id,
    label = runCatching { EmailLabel.valueOf(label) }.getOrDefault(EmailLabel.OTHER),
    customLabel = customLabel,
    address = address,
    isPrimary = isPrimary,
)
fun AddressEntity.toDomain() = PostalAddress(
    id = id,
    label = runCatching { AddressLabel.valueOf(label) }.getOrDefault(AddressLabel.OTHER),
    customLabel = customLabel,
    street = street, number = number, complement = complement, neighborhood = neighborhood,
    city = city, region = region, postalCode = postalCode, country = country,
)
fun SocialEntity.toDomain() = SocialProfile(
    id = id,
    label = runCatching { SocialLabel.valueOf(label) }.getOrDefault(SocialLabel.OTHER),
    customLabel = customLabel, handle = handle, url = url,
)
fun WebsiteEntity.toDomain() = Website(
    id = id,
    label = runCatching { WebsiteLabel.valueOf(label) }.getOrDefault(WebsiteLabel.OTHER),
    customLabel = customLabel, url = url,
)
fun ImportantDateEntity.toDomain() = ImportantDate(
    id = id,
    label = runCatching { DateLabel.valueOf(label) }.getOrDefault(DateLabel.OTHER),
    customLabel = customLabel, value = value,
)
fun CustomFieldEntity.toDomain() = CustomField(id = id, label = label, value = value)
fun GroupEntity.toDomain() = Group(
    id = id, name = name, color = color, createdAt = Instant.ofEpochMilli(createdAt), isSystem = isSystem,
)
fun ContactChangeEntity.toDomain() = ContactChange(
    id = id, contactId = contactId, contactNameSnapshot = contactNameSnapshot,
    kind = runCatching { ChangeKind.valueOf(kind) }.getOrDefault(ChangeKind.UPDATED),
    summary = summary, timestamp = Instant.ofEpochMilli(timestamp),
)

fun Contact.toEntity(): ContactEntity {
    val blob = buildSearchBlob()
    return ContactEntity(
        id = id,
        firstName = firstName, middleName = middleName, lastName = lastName,
        prefix = prefix, suffix = suffix, nickname = nickname, preferredName = preferredName,
        phoneticName = phoneticName, photoUri = photoUri,
        company = company, jobTitle = jobTitle, department = department,
        notes = notes,
        isFavorite = isFavorite, isBlocked = isBlocked, isArchived = isArchived,
        deletedAt = deletedAt?.toEpochMilli(),
        source = source.name,
        androidContactLookupKey = androidContactLookupKey,
        createdAt = createdAt.toEpochMilli(),
        updatedAt = updatedAt.toEpochMilli(),
        sortKey = NameUtils.fold(sortKey.ifBlank { displayName }),
        searchBlob = NameUtils.fold(blob),
    )
}

private fun Contact.buildSearchBlob(): String = buildList {
    add(displayName); add(firstName); add(middleName); add(lastName); add(nickname)
    add(preferredName); add(phoneticName); add(company); add(jobTitle); add(department); add(notes)
    phones.forEach { add(it.number); add(it.normalizedNumber) }
    emails.forEach { add(it.address) }
    addresses.forEach { add(it.street); add(it.city); add(it.region); add(it.country); add(it.postalCode); add(it.neighborhood) }
    socials.forEach { add(it.handle); add(it.url ?: "") }
    websites.forEach { add(it.url) }
    customFields.forEach { add(it.label); add(it.value) }
    tags.forEach { add(it) }
    groups.forEach { add(it.name) }
}.joinToString(" ")

fun Contact.toPhoneEntities(): List<PhoneEntity> = phones.mapIndexed { i, p ->
    PhoneEntity(
        id = p.id, contactId = id, label = p.label.name, customLabel = p.customLabel,
        number = p.number,
        normalizedNumber = p.normalizedNumber.ifBlank { PhoneNormalizer.normalize(p.number) },
        extension = p.extension, note = p.note, isPrimary = p.isPrimary, position = i,
    )
}
fun Contact.toEmailEntities(): List<EmailEntity> = emails.mapIndexed { i, e ->
    EmailEntity(id = e.id, contactId = id, label = e.label.name, customLabel = e.customLabel,
        address = e.address.trim(), isPrimary = e.isPrimary, position = i)
}
fun Contact.toAddressEntities(): List<AddressEntity> = addresses.mapIndexed { i, a ->
    AddressEntity(id = a.id, contactId = id, label = a.label.name, customLabel = a.customLabel,
        street = a.street, number = a.number, complement = a.complement, neighborhood = a.neighborhood,
        city = a.city, region = a.region, postalCode = a.postalCode, country = a.country, position = i)
}
fun Contact.toSocialEntities(): List<SocialEntity> = socials.mapIndexed { i, s ->
    SocialEntity(id = s.id, contactId = id, label = s.label.name, customLabel = s.customLabel,
        handle = s.handle, url = s.url, position = i)
}
fun Contact.toWebsiteEntities(): List<WebsiteEntity> = websites.mapIndexed { i, w ->
    WebsiteEntity(id = w.id, contactId = id, label = w.label.name, customLabel = w.customLabel,
        url = w.url, position = i)
}
fun Contact.toImportantDateEntities(): List<ImportantDateEntity> = importantDates.mapIndexed { i, d ->
    ImportantDateEntity(id = d.id, contactId = id, label = d.label.name, customLabel = d.customLabel,
        value = d.value, position = i)
}
fun Contact.toCustomFieldEntities(): List<CustomFieldEntity> = customFields.mapIndexed { i, f ->
    CustomFieldEntity(id = f.id, contactId = id, label = f.label, value = f.value, position = i)
}
fun Contact.toTagEntities(): List<TagEntity> = tags.map { TagEntity(contactId = id, tag = it.trim()) }.filter { it.tag.isNotBlank() }
fun Group.toEntity() = GroupEntity(id = id, name = name, color = color, createdAt = createdAt.toEpochMilli(), isSystem = isSystem)
fun ContactChange.toEntity() = ContactChangeEntity(
    id = id, contactId = contactId, contactNameSnapshot = contactNameSnapshot,
    kind = kind.name, summary = summary, timestamp = timestamp.toEpochMilli(),
)
