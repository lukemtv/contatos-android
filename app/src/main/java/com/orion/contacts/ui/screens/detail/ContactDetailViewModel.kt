package com.orion.contacts.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.orion.contacts.data.repository.ContactRepository
import com.orion.contacts.domain.model.Contact
import com.orion.contacts.domain.model.ContactChange
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ContactDetailUiState(
    val loading: Boolean = true,
    val contact: Contact? = null,
    val changes: List<ContactChange> = emptyList(),
    val message: String? = null,
)

class ContactDetailViewModel(
    private val contactId: String,
    private val repository: ContactRepository,
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ContactDetailUiState> = combine(
        repository.observeById(contactId),
        repository.observeChanges(contactId),
        message,
    ) { contact, changes, msg ->
        ContactDetailUiState(
            loading = false,
            contact = contact,
            changes = changes,
            message = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactDetailUiState())

    fun consumeMessage() { message.value = null }

    fun toggleFavorite() {
        val c = uiState.value.contact ?: return
        viewModelScope.launch { repository.toggleFavorite(c.id, !c.isFavorite) }
    }

    fun toggleBlocked() {
        val c = uiState.value.contact ?: return
        viewModelScope.launch {
            repository.toggleBlocked(c.id, !c.isBlocked)
            message.value = if (!c.isBlocked) "Contato bloqueado no Orion" else "Contato desbloqueado"
        }
    }

    fun toggleArchived() {
        val c = uiState.value.contact ?: return
        viewModelScope.launch {
            repository.toggleArchived(c.id, !c.isArchived)
            message.value = if (!c.isArchived) "Contato arquivado" else "Contato desarquivado"
        }
    }

    fun moveToTrash() {
        viewModelScope.launch {
            repository.moveToTrash(contactId)
            message.value = "Contato movido para a lixeira"
        }
    }

    fun restore() {
        viewModelScope.launch {
            repository.restoreFromTrash(contactId)
            message.value = "Contato restaurado"
        }
    }

    fun deletePermanently() {
        viewModelScope.launch { repository.deletePermanently(contactId) }
    }

    companion object {
        fun factory(contactId: String, repository: ContactRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { ContactDetailViewModel(contactId, repository) }
        }
    }
}
