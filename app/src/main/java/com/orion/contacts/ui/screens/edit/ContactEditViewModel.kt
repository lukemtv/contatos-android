package com.orion.contacts.ui.screens.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.orion.contacts.data.repository.ContactRepository
import com.orion.contacts.domain.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class ContactEditUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val contactId: String = newContactId(),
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
    val phones: List<PhoneNumber> = listOf(PhoneNumber()),
    val emails: List<EmailAddress> = emptyList(),
    val addresses: List<PostalAddress> = emptyList(),
    val socials: List<SocialProfile> = emptyList(),
    val websites: List<Website> = emptyList(),
    val importantDates: List<ImportantDate> = emptyList(),
    val customFields: List<CustomField> = emptyList(),
    val selectedGroupIds: Set<String> = emptySet(),
    val tagsText: String = "",
    val groups: List<Group> = emptyList(),
    val saving: Boolean = false,
    val savedId: String? = null,
    val error: String? = null,
    val showMoreNameFields: Boolean = false,
)

class ContactEditViewModel(
    private val contactId: String?,
    private val repository: ContactRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(ContactEditUiState(isNew = contactId == null, contactId = contactId ?: newContactId()))
    val ui: StateFlow<ContactEditUiState> = _ui.asStateFlow()

    private var original: Contact? = null

    init {
        viewModelScope.launch {
            repository.observeGroups().collect { g ->
                _ui.update { it.copy(groups = g) }
            }
        }
        viewModelScope.launch {
            if (contactId == null) {
                _ui.update { it.copy(loading = false) }
                return@launch
            }
            val contact = repository.getById(contactId)
            original = contact
            if (contact == null) {
                _ui.update { it.copy(loading = false, error = "Contato não encontrado") }
            } else {
                _ui.update {
                    it.copy(
                        loading = false,
                        isNew = false,
                        contactId = contact.id,
                        firstName = contact.firstName,
                        middleName = contact.middleName,
                        lastName = contact.lastName,
                        prefix = contact.prefix,
                        suffix = contact.suffix,
                        nickname = contact.nickname,
                        preferredName = contact.preferredName,
                        phoneticName = contact.phoneticName,
                        photoUri = contact.photoUri,
                        company = contact.company,
                        jobTitle = contact.jobTitle,
                        department = contact.department,
                        notes = contact.notes,
                        isFavorite = contact.isFavorite,
                        phones = contact.phones.ifEmpty { listOf(PhoneNumber()) },
                        emails = contact.emails,
                        addresses = contact.addresses,
                        socials = contact.socials,
                        websites = contact.websites,
                        importantDates = contact.importantDates,
                        customFields = contact.customFields,
                        selectedGroupIds = contact.groups.map { g -> g.id }.toSet(),
                        tagsText = contact.tags.joinToString(", "),
                    )
                }
            }
        }
    }

    fun update(transform: (ContactEditUiState) -> ContactEditUiState) { _ui.update(transform) }

    fun setPhoto(uri: String?) = update { it.copy(photoUri = uri) }

    fun addPhone() = update { it.copy(phones = it.phones + PhoneNumber()) }
    fun removePhone(id: String) = update { s -> s.copy(phones = s.phones.filterNot { it.id == id }.ifEmpty { listOf(PhoneNumber()) }) }
    fun updatePhone(id: String, f: (PhoneNumber) -> PhoneNumber) = update { s -> s.copy(phones = s.phones.map { if (it.id == id) f(it) else it }) }

    fun addEmail() = update { it.copy(emails = it.emails + EmailAddress()) }
    fun removeEmail(id: String) = update { s -> s.copy(emails = s.emails.filterNot { it.id == id }) }
    fun updateEmail(id: String, f: (EmailAddress) -> EmailAddress) = update { s -> s.copy(emails = s.emails.map { if (it.id == id) f(it) else it }) }

    fun addAddress() = update { it.copy(addresses = it.addresses + PostalAddress()) }
    fun removeAddress(id: String) = update { s -> s.copy(addresses = s.addresses.filterNot { it.id == id }) }
    fun updateAddress(id: String, f: (PostalAddress) -> PostalAddress) = update { s -> s.copy(addresses = s.addresses.map { if (it.id == id) f(it) else it }) }

    fun addSocial() = update { it.copy(socials = it.socials + SocialProfile()) }
    fun removeSocial(id: String) = update { s -> s.copy(socials = s.socials.filterNot { it.id == id }) }
    fun updateSocial(id: String, f: (SocialProfile) -> SocialProfile) = update { s -> s.copy(socials = s.socials.map { if (it.id == id) f(it) else it }) }

    fun addWebsite() = update { it.copy(websites = it.websites + Website()) }
    fun removeWebsite(id: String) = update { s -> s.copy(websites = s.websites.filterNot { it.id == id }) }
    fun updateWebsite(id: String, f: (Website) -> Website) = update { s -> s.copy(websites = s.websites.map { if (it.id == id) f(it) else it }) }

    fun addDate() = update { it.copy(importantDates = it.importantDates + ImportantDate()) }
    fun removeDate(id: String) = update { s -> s.copy(importantDates = s.importantDates.filterNot { it.id == id }) }
    fun updateDate(id: String, f: (ImportantDate) -> ImportantDate) = update { s -> s.copy(importantDates = s.importantDates.map { if (it.id == id) f(it) else it }) }

    fun addCustomField() = update { it.copy(customFields = it.customFields + CustomField()) }
    fun removeCustomField(id: String) = update { s -> s.copy(customFields = s.customFields.filterNot { it.id == id }) }
    fun updateCustomField(id: String, f: (CustomField) -> CustomField) = update { s -> s.copy(customFields = s.customFields.map { if (it.id == id) f(it) else it }) }

    fun toggleGroup(groupId: String) = update { s ->
        val next = s.selectedGroupIds.toMutableSet().apply { if (!add(groupId)) remove(groupId) }
        s.copy(selectedGroupIds = next)
    }

    fun save() {
        val s = _ui.value
        if (s.saving) return
        val hasAny = listOf(s.firstName, s.lastName, s.middleName, s.nickname, s.company, s.notes).any { it.isNotBlank() } ||
            s.phones.any { it.number.isNotBlank() } || s.emails.any { it.address.isNotBlank() }
        if (!hasAny) {
            _ui.value = s.copy(error = "Preencha ao menos um nome, telefone, email ou outro dado.")
            return
        }
        viewModelScope.launch {
            _ui.value = _ui.value.copy(saving = true, error = null)
            try {
                val now = Instant.now()
                val contact = Contact(
                    id = s.contactId,
                    firstName = s.firstName.trim(),
                    middleName = s.middleName.trim(),
                    lastName = s.lastName.trim(),
                    prefix = s.prefix.trim(),
                    suffix = s.suffix.trim(),
                    nickname = s.nickname.trim(),
                    preferredName = s.preferredName.trim(),
                    phoneticName = s.phoneticName.trim(),
                    photoUri = s.photoUri,
                    company = s.company.trim(),
                    jobTitle = s.jobTitle.trim(),
                    department = s.department.trim(),
                    notes = s.notes.trim(),
                    isFavorite = s.isFavorite,
                    phones = s.phones.filter { it.number.isNotBlank() },
                    emails = s.emails.filter { it.address.isNotBlank() },
                    addresses = s.addresses,
                    socials = s.socials.filter { it.handle.isNotBlank() || !it.url.isNullOrBlank() },
                    websites = s.websites.filter { it.url.isNotBlank() },
                    importantDates = s.importantDates.filter { it.value.isNotBlank() },
                    customFields = s.customFields.filter { it.label.isNotBlank() || it.value.isNotBlank() },
                    groups = s.groups.filter { it.id in s.selectedGroupIds },
                    tags = s.tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                    source = original?.source ?: ContactSource.LOCAL,
                    androidContactLookupKey = original?.androidContactLookupKey,
                    createdAt = original?.createdAt ?: now,
                    updatedAt = now,
                    isBlocked = original?.isBlocked ?: false,
                    isArchived = original?.isArchived ?: false,
                    deletedAt = original?.deletedAt,
                )
                val saved = repository.save(contact, original = original)
                _ui.value = _ui.value.copy(saving = false, savedId = saved.id)
            } catch (e: Exception) {
                _ui.value = _ui.value.copy(saving = false, error = e.message ?: "Erro ao salvar")
            }
        }
    }

    fun consumeError() { _ui.value = _ui.value.copy(error = null) }

    companion object {
        fun factory(contactId: String?, repository: ContactRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { ContactEditViewModel(contactId, repository) }
        }
    }
}
