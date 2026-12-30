package com.orion.contacts.ui.screens.trash

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.orion.contacts.OrionApp
import com.orion.contacts.data.repository.ContactRepository
import com.orion.contacts.domain.model.Contact
import com.orion.contacts.ui.components.ContactAvatar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrashViewModel(private val repository: ContactRepository) : ViewModel() {
    val items: StateFlow<List<Contact>> = repository.observeTrash()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun restore(id: String) { viewModelScope.launch { repository.restoreFromTrash(id) } }
    fun deletePermanently(id: String) { viewModelScope.launch { repository.deletePermanently(id) } }
    fun emptyTrash() { viewModelScope.launch { repository.emptyTrash() } }

    companion object {
        fun factory(repository: ContactRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { TrashViewModel(repository) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(onBack: () -> Unit, onOpenContact: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as OrionApp
    val vm: TrashViewModel = viewModel(factory = TrashViewModel.factory(app.container.contactRepository))
    val items by vm.items.collectAsState()
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lixeira") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Voltar") } },
                actions = {
                    if (items.isNotEmpty()) {
                        TextButton(onClick = { confirmEmpty = true }) { Text("Esvaziar") }
                    }
                }
            )
        }
    ) { padding ->
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Text("A lixeira está vazia")
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
                item {
                    Text(
                        "Contatos na lixeira podem ser restaurados. A exclusão definitiva não pode ser desfeita.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(items, key = { it.id }) { contact ->
                    ListItem(
                        headlineContent = { Text(contact.displayName.ifBlank { "(sem nome)" }, fontWeight = FontWeight.Medium) },
                        supportingContent = { Text(contact.primaryPhone ?: contact.primaryEmail ?: "Sem telefone/email") },
                        leadingContent = { ContactAvatar(contact.displayName, contact.initials, contact.photoUri, size = 42.dp) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { vm.restore(contact.id) }) { Icon(Icons.Default.RestoreFromTrash, contentDescription = "Restaurar") }
                                IconButton(onClick = { confirmDeleteId = contact.id }) { Icon(Icons.Default.DeleteForever, contentDescription = "Excluir definitivamente") }
                            }
                        },
                        modifier = Modifier.clickable { onOpenContact(contact.id) }
                    )
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Esvaziar lixeira?") },
            text = { Text("Todos os contatos da lixeira serão excluídos definitivamente.") },
            confirmButton = { TextButton(onClick = { vm.emptyTrash(); confirmEmpty = false }) { Text("Esvaziar") } },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancelar") } },
        )
    }
    confirmDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text("Excluir definitivamente?") },
            text = { Text("Esta ação não pode ser desfeita.") },
            confirmButton = { TextButton(onClick = { vm.deletePermanently(id); confirmDeleteId = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { confirmDeleteId = null }) { Text("Cancelar") } },
        )
    }
}
