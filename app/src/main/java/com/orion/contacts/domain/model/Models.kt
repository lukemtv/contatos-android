package com.orion.contacts.domain.model

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Stable identifier type used across the app (stored as TEXT in Room). */
typealias ContactId = String
typealias GroupId = String

fun newContactId(): ContactId = UUID.randomUUID().toString()
fun newGroupId(): GroupId = UUID.randomUUID().toString()

enum class PhoneLabel(val display: String) {
    MOBILE("Celular"),
    HOME("Casa"),
    WORK("Trabalho"),
    MAIN("Principal"),
    WHATSAPP("WhatsApp"),
    FAX_HOME("Fax casa"),
    FAX_WORK("Fax trabalho"),
    PAGER("Pager"),
    OTHER("Outro"),
    CUSTOM("Personalizado");
}

enum class EmailLabel(val display: String) {
    PERSONAL("Pessoal"),
    WORK("Profissional"),
    SECONDARY("Secundário"),
    SCHOOL("Acadêmico"),
    OTHER("Outro"),
    CUSTOM("Personalizado");
}

enum class AddressLabel(val display: String) {
    HOME("Residencial"),
    WORK("Comercial"),
    MAILING("Correspondência"),
    OTHER("Outro"),
    CUSTOM("Personalizado");
}

enum class SocialLabel(val display: String) {
    TELEGRAM("Telegram"),
    SIGNAL("Signal"),
    WHATSAPP("WhatsApp"),
    INSTAGRAM("Instagram"),
    LINKEDIN("LinkedIn"),
    X("X"),
    FACEBOOK("Facebook"),
    MATRIX("Matrix"),
    OTHER("Outro"),
    CUSTOM("Personalizado");
}

enum class WebsiteLabel(val display: String) {
    PERSONAL("Pessoal"),
    WORK("Profissional"),
    BLOG("Blog"),
    OTHER("Outro"),
    CUSTOM("Personalizado");
}

enum class DateLabel(val display: String) {
    BIRTHDAY("Aniversário"),
    ANNIVERSARY("Aniversário de relacionamento"),
    OTHER("Outro"),
    CUSTOM("Personalizado");
}

enum class ContactSource {
    LOCAL,           // created inside Orion
    ANDROID_IMPORT,  // imported from Android Contacts Provider
    VCF_IMPORT,      // imported from a VCF file
    BACKUP_IMPORT;   // restored from an Orion backup
}

data class PhoneNumber(
    val id: String = UUID.randomUUID().toString(),
    val label: PhoneLabel = PhoneLabel.MOBILE,
    val customLabel: String? = null,
    val number: String = "",
    val normalizedNumber: String = "",
    val extension: String? = null,
    val note: String? = null,
    val isPrimary: Boolean = false,
)

data class EmailAddress(
    val id: String = UUID.randomUUID().toString(),
    val label: EmailLabel = EmailLabel.PERSONAL,
    val customLabel: String? = null,
    val address: String = "",
    val isPrimary: Boolean = false,
)

data class PostalAddress(
    val id: String = UUID.randomUUID().toString(),
    val label: AddressLabel = AddressLabel.HOME,
    val customLabel: String? = null,
    val street: String = "",
    val number: String = "",
    val complement: String = "",
    val neighborhood: String = "",
    val city: String = "",
    val region: String = "",
    val postalCode: String = "",
    val country: String = "",
)

data class SocialProfile(
    val id: String = UUID.randomUUID().toString(),
    val label: SocialLabel = SocialLabel.OTHER,
    val customLabel: String? = null,
    val handle: String = "",
    val url: String? = null,
)

data class Website(
    val id: String = UUID.randomUUID().toString(),
    val label: WebsiteLabel = WebsiteLabel.PERSONAL,
    val customLabel: String? = null,
    val url: String = "",
)

data class ImportantDate(
    val id: String = UUID.randomUUID().toString(),
    val label: DateLabel = DateLabel.BIRTHDAY,
    val customLabel: String? = null,
    /** ISO-8601 local date (yyyy-MM-dd) or partial (MM-dd) for birthdays without year. */
    val value: String = "",
)

data class CustomField(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",
    val value: String = "",
)

data class Group(
    val id: GroupId = newGroupId(),
    val name: String,
    val color: Long? = null,
    val createdAt: Instant = Instant.now(),
    val isSystem: Boolean = false,
)

data class Contact(
    val id: ContactId = newContactId(),
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val prefix: String = "",
    val suffix: String = "",
    val nickname: String = "",
    val preferredName: String = "",
    val phoneticName: String = "",
    val photoUri: String? = null,
    val company: String = "",
    val jobTitle: String = "",
    val department: String = "",
    val notes: String = "",
    val isFavorite: Boolean = false,
    val isBlocked: Boolean = false,
    val isArchived: Boolean = false,
    val deletedAt: Instant? = null,
    val source: ContactSource = ContactSource.LOCAL,
    val androidContactLookupKey: String? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
    val phones: List<PhoneNumber> = emptyList(),
    val emails: List<EmailAddress> = emptyList(),
    val addresses: List<PostalAddress> = emptyList(),
    val socials: List<SocialProfile> = emptyList(),
    val websites: List<Website> = emptyList(),
    val importantDates: List<ImportantDate> = emptyList(),
    val customFields: List<CustomField> = emptyList(),
    val groups: List<Group> = emptyList(),
    val tags: List<String> = emptyList(),
) {
    val isDeleted: Boolean get() = deletedAt != null

    val displayName: String
        get() {
            val structured = listOf(prefix, firstName, middleName, lastName, suffix)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            return when {
                structured.isNotBlank() -> structured
                preferredName.isNotBlank() -> preferredName
                nickname.isNotBlank() -> nickname
                company.isNotBlank() -> company
                phones.firstOrNull()?.number?.isNotBlank() == true -> phones.first().number
                emails.firstOrNull()?.address?.isNotBlank() == true -> emails.first().address
                else -> ""
            }
        }

    val sortKey: String
        get() = listOf(lastName, firstName, middleName, company, nickname)
            .joinToString(" ")
            .trim()
            .ifBlank { displayName }

    val initials: String
        get() {
            val parts = listOf(firstName, lastName).filter { it.isNotBlank() }
            if (parts.size >= 2) {
                return "${parts[0].trim().first().uppercaseChar()}${parts[1].trim().first().uppercaseChar()}"
            }
            val single = displayName.trim()
            if (single.isEmpty()) return "?"
            return single.take(2).uppercase()
        }

    val primaryPhone: String? get() = phones.firstOrNull { it.isPrimary }?.number ?: phones.firstOrNull()?.number
    val primaryEmail: String? get() = emails.firstOrNull { it.isPrimary }?.address ?: emails.firstOrNull()?.address

    fun matchesQuery(query: String): Boolean {
        if (query.isBlank()) return true
        val q = query.trim().lowercase()
        val haystacks = buildList {
            add(displayName)
            add(firstName); add(middleName); add(lastName); add(nickname); add(preferredName)
            add(phoneticName); add(company); add(jobTitle); add(department); add(notes)
            phones.forEach { add(it.number); add(it.normalizedNumber); add(it.note ?: "") }
            emails.forEach { add(it.address) }
            addresses.forEach { add(it.street); add(it.city); add(it.region); add(it.country); add(it.postalCode) }
            socials.forEach { add(it.handle); add(it.url ?: "") }
            websites.forEach { add(it.url) }
            customFields.forEach { add(it.label); add(it.value) }
            tags.forEach { add(it) }
            groups.forEach { add(it.name) }
        }
        return haystacks.any { it.lowercase().contains(q) }
    }
}

enum class SortOrder { FIRST_NAME, LAST_NAME, RECENTLY_UPDATED, RECENTLY_ADDED }

data class ContactListFilter(
    val query: String = "",
    val groupId: GroupId? = null,
    val tag: String? = null,
    val favoritesOnly: Boolean = false,
    val archivedOnly: Boolean = false,
    val showBlocked: Boolean = false,
)

enum class ChangeKind { CREATED, UPDATED, DELETED, RESTORED, MERGED, IMPORTED }

data class ContactChange(
    val id: Long = 0,
    val contactId: ContactId,
    val contactNameSnapshot: String,
    val kind: ChangeKind,
    val summary: String,
    val timestamp: Instant = Instant.now(),
)
