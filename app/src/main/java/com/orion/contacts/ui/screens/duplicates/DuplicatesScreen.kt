package com.orion.contacts.ui.screens.duplicates

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MergeType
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
import com.orion.contacts.data.repository.DuplicateCluster
import com.orion.contacts.domain.model.Contact
import com.orion.contacts.ui.components.ContactAvatar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DuplicatesUiState(
    val loading: Boolean = true,
    val clusters: List<DuplicateCluster> = emptyList(),
    val message: String? = null,
)

class DuplicatesViewModel(private val repository: ContactRepository) : ViewModel() {
    private val _ui = MutableStateFlow(DuplicatesUiState())
    val ui: StateFlow<DuplicatesUiState> = _ui.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _ui.value = _ui.value.copy(loading = true)
            val clusters = runCatching { repository.findDuplicates() }.getOrDefault(emptyList())
            _ui.value = DuplicatesUiState(loading = false, clusters = clusters)
        }
    }

    fun merge(cluster: DuplicateCluster) {
        viewModelScope.launch {
            val primary = cluster.contacts.firstOrNull() ?: return@launch
            val others = cluster.contacts.drop(1).map { it.id }
            val result = runCatching { repository.mergeContacts(primary.id, others) }
            _ui.value = _ui.value.copy(
                message = if (result.isSuccess) "Contatos mesclados" else "Falha ao mesclar: ${result.exceptionOrNull()?.message}",
            )
            refresh()
        }
    }

    fun consumeMessage() { _ui.value = _ui.value.copy(message = null) }

    companion object {
        fun factory(repository: ContactRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { DuplicatesViewModel(repository) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(onBack: () -> Unit, onOpenContact: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as OrionApp
    val vm: DuplicatesViewModel = viewModel(factory = DuplicatesViewModel.factory(app.container.contactRepository))
    val state by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var confirmCluster by remember { mutableStateOf<DuplicateCluster?>(null) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.consumeMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Duplicados") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Voltar") } },
                actions = { TextButton(onClick = vm::refresh) { Text("Atualizar") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            state.clusters.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Text("Nenhum duplicado encontrado", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("A verificação compara telefones, emails e nomes parecidos.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("A mesclagem mantém os dados e nunca apaga nada automaticamente sem confirmação.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(state.clusters) { cluster ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(cluster.reason, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            cluster.contacts.forEach { contact ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ContactAvatar(contact.displayName, contact.initials, contact.photoUri, size = 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(contact.displayName.ifBlank { "(sem nome)" }, fontWeight = FontWeight.Medium)
                                        val detail = contact.primaryPhone ?: contact.primaryEmail ?: contact.company
                                        if (!detail.isNullOrBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { onOpenContact(contact.id) }) { Text("Abrir") }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                FilledTonalButton(onClick = { confirmCluster = cluster }) {
                                    Icon(Icons.Default.MergeType, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Mesclar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmCluster?.let { cluster ->
        AlertDialog(
            onDismissRequest = { confirmCluster = null },
            title = { Text("Mesclar contatos?") },
            text = { Text("Os ${cluster.contacts.size} contatos serão combinados em um só. Telefones, emails e campos serão preservados; os duplicados serão removidos após a mesclagem.") },
            confirmButton = { TextButton(onClick = { vm.merge(cluster); confirmCluster = null }) { Text("Mesclar") } },
            dismissButton = { TextButton(onClick = { confirmCluster = null }) { Text("Cancelar") } },
        )
    }
}
