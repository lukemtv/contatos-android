package com.orion.contacts.ui.screens.groups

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
import com.orion.contacts.domain.model.Group
import com.orion.contacts.domain.model.newGroupId
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GroupsViewModel(private val repository: ContactRepository) : ViewModel() {
    val groups: StateFlow<List<Group>> = repository.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch { repository.upsertGroup(Group(id = newGroupId(), name = trimmed)) }
    }

    fun rename(group: Group, name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch { repository.upsertGroup(group.copy(name = trimmed)) }
    }

    fun delete(group: Group) {
        viewModelScope.launch { repository.deleteGroup(group.id) }
    }

    companion object {
        fun factory(repository: ContactRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { GroupsViewModel(repository) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as OrionApp
    val vm: GroupsViewModel = viewModel(factory = GroupsViewModel.factory(app.container.contactRepository))
    val groups by vm.groups.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Group?>(null) }
    var deleteTarget by remember { mutableStateOf<Group?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Grupos") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Voltar") } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = "Novo grupo") }
        }
    ) { padding ->
        if (groups.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Nenhum grupo ainda.")
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(groups, key = { it.id }) { group ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(group.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                                if (group.isSystem) Text("Grupo padrão", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { renameTarget = group }) { Icon(Icons.Default.Edit, contentDescription = "Renomear") }
                            if (!group.isSystem) {
                                IconButton(onClick = { deleteTarget = group }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        NameDialog(title = "Novo grupo", initial = "", confirmLabel = "Criar", onDismiss = { showAdd = false }, onConfirm = { vm.add(it); showAdd = false })
    }
    renameTarget?.let { g ->
        NameDialog(title = "Renomear grupo", initial = g.name, confirmLabel = "Salvar", onDismiss = { renameTarget = null }, onConfirm = { vm.rename(g, it); renameTarget = null })
    }
    deleteTarget?.let { g ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Excluir grupo?") },
            text = { Text("O grupo \"${g.name}\" será removido. Os contatos não serão apagados.") },
            confirmButton = { TextButton(onClick = { vm.delete(g); deleteTarget = null }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, confirmLabel: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, label = { Text("Nome") }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
