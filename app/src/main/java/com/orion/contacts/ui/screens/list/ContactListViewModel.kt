package com.orion.contacts.ui.screens.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.orion.contacts.data.repository.ContactRepository
import com.orion.contacts.data.settings.AppSettings
import com.orion.contacts.data.settings.SettingsRepository
import com.orion.contacts.data.settings.SortOrderPref
import com.orion.contacts.domain.model.Contact
import com.orion.contacts.domain.model.Group
import com.orion.contacts.util.NameUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class ListTab { ALL, FAVORITES, ARCHIVED }

data class ContactListUiState(
    val loading: Boolean = true,
    val query: String = "",
    val tab: ListTab = ListTab.ALL,
    val selectedGroupId: String? = null,
    val selectedTag: String? = null,
    val contacts: List<Contact> = emptyList(),
    val allTags: List<String> = emptyList(),
    val groups: List<Group> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val activeCount: Int = 0,
    val trashCount: Int = 0,
)

class ContactListViewModel(
    private val repository: ContactRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val tab = MutableStateFlow(ListTab.ALL)
    private val selectedGroupId = MutableStateFlow<String?>(null)
    private val selectedTag = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ContactListUiState> = combine(
        listOf(
            repository.observeContacts(),
            repository.observeFavorites(),
            repository.observeArchived(),
            repository.observeGroups(),
            settingsRepository.settings,
            repository.observeActiveCount(),
            repository.observeTrashCount(),
            query,
            tab,
            selectedGroupId,
            selectedTag,
        )
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<Contact>
        @Suppress("UNCHECKED_CAST")
        val favorites = values[1] as List<Contact>
        @Suppress("UNCHECKED_CAST")
        val archived = values[2] as List<Contact>
        @Suppress("UNCHECKED_CAST")
        val groups = values[3] as List<Group>
        val settings = values[4] as AppSettings
        val activeCount = values[5] as Int
        val trashCount = values[6] as Int
        val q = values[7] as String
        val t = values[8] as ListTab
        val groupId = values[9] as String?
        val tag = values[10] as String?

        val base = when (t) {
            ListTab.ALL -> all
            ListTab.FAVORITES -> favorites
            ListTab.ARCHIVED -> archived
        }

        val filtered = base.asSequence()
            .filter { c -> groupId == null || c.groups.any { it.id == groupId } }
            .filter { c -> tag == null || c.tags.any { it.equals(tag, ignoreCase = true) } }
            .filter { c -> matchesQuery(c, q) }
            .toList()
            .sortedWith(comparatorFor(settings.sortOrder))

        val tags = all.flatMap { it.tags }.distinct().sorted()

        ContactListUiState(
            loading = false,
            query = q,
            tab = t,
            selectedGroupId = groupId,
            selectedTag = tag,
            contacts = filtered,
            allTags = tags,
            groups = groups,
            settings = settings,
            activeCount = activeCount,
            trashCount = trashCount,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactListUiState())

    fun onQueryChange(value: String) { query.value = value }
    fun onTabChange(value: ListTab) { tab.value = value }
    fun onGroupSelect(groupId: String?) { selectedGroupId.value = groupId }
    fun onTagSelect(tag: String?) { selectedTag.value = tag }

    fun toggleFavorite(contact: Contact) {
        viewModelScope.launch { repository.toggleFavorite(contact.id, !contact.isFavorite) }
    }

    private fun matchesQuery(contact: Contact, raw: String): Boolean {
        if (raw.isBlank()) return true
        val q = NameUtils.fold(raw)
        if (q.isBlank()) return true
        val hay = buildList {
            add(contact.displayName); add(contact.firstName); add(contact.lastName)
            add(contact.nickname); add(contact.preferredName); add(contact.company)
            add(contact.jobTitle); add(contact.department); add(contact.notes)
            contact.phones.forEach { add(it.number); add(it.normalizedNumber) }
            contact.emails.forEach { add(it.address) }
            contact.tags.forEach { add(it) }
            contact.groups.forEach { add(it.name) }
            contact.customFields.forEach { add(it.label); add(it.value) }
        }.joinToString(" ")
        return NameUtils.fold(hay).contains(q) || hay.lowercase().contains(raw.lowercase().trim())
    }

    private fun comparatorFor(order: SortOrderPref): Comparator<Contact> = when (order) {
        SortOrderPref.FIRST_NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.firstName.ifBlank { it.displayName } }
        SortOrderPref.LAST_NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.lastName.ifBlank { it.displayName } }
        SortOrderPref.RECENTLY_UPDATED -> compareByDescending<Contact> { it.updatedAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        SortOrderPref.RECENTLY_ADDED -> compareByDescending<Contact> { it.createdAt }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
    }

    companion object {
        fun factory(repository: ContactRepository, settingsRepository: SettingsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { ContactListViewModel(repository, settingsRepository) }
        }
    }
}
