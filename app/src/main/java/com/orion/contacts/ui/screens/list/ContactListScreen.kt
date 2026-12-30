package com.orion.contacts.ui.screens.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orion.contacts.OrionApp
import com.orion.contacts.domain.model.Contact
import com.orion.contacts.ui.components.ContactAvatar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ContactListScreen(
    onOpenContact: (String) -> Unit,
    onCreateContact: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenDuplicates: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as OrionApp
    val vm: ContactListViewModel = viewModel(
        factory = ContactListViewModel.factory(app.container.contactRepository, app.container.settingsRepository)
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Contatos", fontWeight = FontWeight.SemiBold)
                        Text(
                            "${state.activeCount} contatos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Default.Search, contentDescription = "Pesquisar")
                    }
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("Grupos") }, leadingIcon = { Icon(Icons.Default.Folder, null) }, onClick = { menuExpanded = false; onOpenGroups() })
                        DropdownMenuItem(text = { Text("Duplicados") }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) }, onClick = { menuExpanded = false; onOpenDuplicates() })
                        DropdownMenuItem(text = { Text("Lixeira${if (state.trashCount > 0) " (${state.trashCount})" else ""}") }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null) }, onClick = { menuExpanded = false; onOpenTrash() })
                        DropdownMenuItem(text = { Text("Configurações") }, leadingIcon = { Icon(Icons.Default.Settings, null) }, onClick = { menuExpanded = false; onOpenSettings() })
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateContact) {
                Icon(Icons.Default.Add, contentDescription = "Novo contato")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AnimatedVisibility(visible = showSearch || state.query.isNotBlank()) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Nome, telefone, email, empresa, tag...") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (state.query.isNotBlank()) {
                            IconButton(onClick = { vm.onQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                )
            }

            PrimaryTabRow(selectedTabIndex = state.tab.ordinal) {
                Tab(selected = state.tab == ListTab.ALL, onClick = { vm.onTabChange(ListTab.ALL) }, text = { Text("Todos") })
                Tab(selected = state.tab == ListTab.FAVORITES, onClick = { vm.onTabChange(ListTab.FAVORITES) }, text = { Text("Favoritos") })
                Tab(selected = state.tab == ListTab.ARCHIVED, onClick = { vm.onTabChange(ListTab.ARCHIVED) }, text = { Text("Arquivados") })
            }

            if (state.groups.isNotEmpty() || state.allTags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.selectedGroupId == null && state.selectedTag == null,
                        onClick = { vm.onGroupSelect(null); vm.onTagSelect(null) },
                        label = { Text("Tudo") },
                    )
                    state.groups.take(3).forEach { group ->
                        FilterChip(
                            selected = state.selectedGroupId == group.id,
                            onClick = { vm.onGroupSelect(if (state.selectedGroupId == group.id) null else group.id); vm.onTagSelect(null) },
                            label = { Text(group.name) },
                        )
                    }
                    if (state.allTags.isNotEmpty()) {
                        val tag = state.allTags.first()
                        FilterChip(
                            selected = state.selectedTag == tag,
                            onClick = { vm.onTagSelect(if (state.selectedTag == tag) null else tag); vm.onGroupSelect(null) },
                            label = { Text("#$tag") },
                        )
                    }
                }
            }

            when {
                state.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.contacts.isEmpty() -> {
                    EmptyContactsState(
                        hasQuery = state.query.isNotBlank(),
                        onCreateContact = onCreateContact,
                    )
                }
                else -> {
                    val grouped = state.contacts.groupBy { sectionLabel(it) }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                    ) {
                        grouped.forEach { (letter, contacts) ->
                            stickyHeader(key = "header_$letter") {
                                SectionHeader(letter)
                            }
                            items(contacts, key = { it.id }) { contact ->
                                ContactRow(
                                    contact = contact,
                                    showPhone = state.settings.showPhoneBelowName,
                                    onClick = { onOpenContact(contact.id) },
                                    onToggleFavorite = { vm.toggleFavorite(contact) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sectionLabel(contact: Contact): String {
    val source = contact.lastName.ifBlank { contact.firstName }.ifBlank { contact.displayName }
    val c = source.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c.toString() else "#"
}

@Composable
private fun SectionHeader(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 20.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ContactRow(
    contact: Contact,
    showPhone: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(
            name = contact.displayName,
            initials = contact.initials,
            photoUri = contact.photoUri,
            size = 46.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName.ifBlank { "(sem nome)" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = when {
                showPhone && !contact.primaryPhone.isNullOrBlank() -> contact.primaryPhone
                !contact.company.isNullOrBlank() -> contact.company
                !contact.primaryEmail.isNullOrBlank() -> contact.primaryEmail
                else -> null
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (contact.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = if (contact.isFavorite) "Remover favorito" else "Favoritar",
                tint = if (contact.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyContactsState(hasQuery: Boolean, onCreateContact: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            Icon(
                imageVector = if (hasQuery) Icons.Default.SearchOff else Icons.Default.PersonAddAlt1,
                contentDescription = null,
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (hasQuery) "Nenhum contato encontrado" else "Sua agenda está vazia",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (hasQuery) "Tente buscar por nome, telefone, email, empresa ou tag."
                else "Crie seu primeiro contato. Tudo fica salvo localmente no aparelho, sem conta e sem Google.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!hasQuery) {
                Spacer(Modifier.height(20.dp))
                Button(onClick = onCreateContact) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Criar contato")
                }
            }
        }
    }
}
