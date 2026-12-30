package com.orion.contacts.ui.screens.detail

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orion.contacts.OrionApp
import com.orion.contacts.data.backup.VCardCodec
import com.orion.contacts.domain.model.*
import com.orion.contacts.ui.components.ContactAvatar
import com.orion.contacts.util.IntentUtils
import androidx.core.content.FileProvider
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactDetailScreen(
    contactId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onShowQr: () -> Unit,
    onDeleted: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as OrionApp
    val vm: ContactDetailViewModel = viewModel(factory = ContactDetailViewModel.factory(contactId, app.container.contactRepository))
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmHardDelete by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.consumeMessage()
        if (msg.contains("lixeira") || msg.contains("excluído")) {
            // keep on screen for trashed view; hard delete navigates back via callback below
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contato") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    val c = state.contact
                    if (c != null) {
                        IconButton(onClick = vm::toggleFavorite) {
                            Icon(
                                if (c.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorito",
                            )
                        }
                        IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Editar") }
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Mais") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Compartilhar vCard") }, leadingIcon = { Icon(Icons.Default.Share, null) }, onClick = {
                                menuOpen = false
                                shareVcard(context, c)
                            })
                            DropdownMenuItem(text = { Text("QR Code") }, leadingIcon = { Icon(Icons.Default.QrCode2, null) }, onClick = { menuOpen = false; onShowQr() })
                            DropdownMenuItem(text = { Text(if (c.isArchived) "Desarquivar" else "Arquivar") }, leadingIcon = { Icon(Icons.Default.Archive, null) }, onClick = { menuOpen = false; vm.toggleArchived() })
                            DropdownMenuItem(text = { Text(if (c.isBlocked) "Desbloquear (no app)" else "Bloquear (no app)") }, leadingIcon = { Icon(Icons.Default.Block, null) }, onClick = { menuOpen = false; vm.toggleBlocked() })
                            DropdownMenuItem(text = { Text("Histórico") }, leadingIcon = { Icon(Icons.Default.History, null) }, onClick = { menuOpen = false; showHistory = true })
                            if (c.isDeleted) {
                                DropdownMenuItem(text = { Text("Restaurar") }, leadingIcon = { Icon(Icons.Default.RestoreFromTrash, null) }, onClick = { menuOpen = false; vm.restore() })
                                DropdownMenuItem(text = { Text("Excluir definitivamente") }, leadingIcon = { Icon(Icons.Default.DeleteForever, null) }, onClick = { menuOpen = false; confirmHardDelete = true })
                            } else {
                                DropdownMenuItem(text = { Text("Mover para lixeira") }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null) }, onClick = { menuOpen = false; confirmDelete = true })
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val contact = state.contact
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            contact == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { Text("Contato não encontrado") }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 32.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ContactAvatar(contact.displayName, contact.initials, contact.photoUri, size = 96.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(contact.displayName.ifBlank { "(sem nome)" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        val subtitle = listOf(contact.jobTitle, contact.company).filter { it.isNotBlank() }.joinToString(" • ")
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (contact.isBlocked || contact.isArchived || contact.isDeleted) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (contact.isBlocked) AssistChip(onClick = {}, label = { Text("Bloqueado") })
                                if (contact.isArchived) AssistChip(onClick = {}, label = { Text("Arquivado") })
                                if (contact.isDeleted) AssistChip(onClick = {}, label = { Text("Na lixeira") })
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            contact.primaryPhone?.let { phone ->
                                FilledTonalIconButton(onClick = { IntentUtils.dial(context, phone) }) { Icon(Icons.Default.Call, contentDescription = "Ligar") }
                                FilledTonalIconButton(onClick = { IntentUtils.sms(context, phone) }) { Icon(Icons.Default.Sms, contentDescription = "SMS") }
                            }
                            contact.primaryEmail?.let { email ->
                                FilledTonalIconButton(onClick = { IntentUtils.email(context, email) }) { Icon(Icons.Default.Email, contentDescription = "Email") }
                            }
                        }
                    }

                    if (contact.phones.isNotEmpty()) {
                        SectionCard("Telefones") {
                            contact.phones.forEach { p ->
                                InfoRow(
                                    label = labelFor(p.label, p.customLabel),
                                    value = buildString {
                                        append(p.number)
                                        if (!p.extension.isNullOrBlank()) append(" ramal ${p.extension}")
                                    },
                                    trailing = {
                                        Row {
                                            IconButton(onClick = { IntentUtils.dial(context, p.number) }) { Icon(Icons.Default.Call, contentDescription = "Ligar") }
                                            IconButton(onClick = { IntentUtils.sms(context, p.number) }) { Icon(Icons.Default.Sms, contentDescription = "SMS") }
                                        }
                                    },
                                )
                                if (!p.note.isNullOrBlank()) {
                                    Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
                                }
                            }
                        }
                    }

                    if (contact.emails.isNotEmpty()) {
                        SectionCard("Emails") {
                            contact.emails.forEach { e ->
                                InfoRow(
                                    label = labelFor(e.label, e.customLabel),
                                    value = e.address,
                                    trailing = {
                                        IconButton(onClick = { IntentUtils.email(context, e.address) }) { Icon(Icons.Default.Email, contentDescription = "Enviar email") }
                                    },
                                )
                            }
                        }
                    }

                    if (contact.addresses.isNotEmpty()) {
                        SectionCard("Endereços") {
                            contact.addresses.forEach { a ->
                                val formatted = listOf(
                                    listOf(a.street, a.number).filter { it.isNotBlank() }.joinToString(", "),
                                    a.complement, a.neighborhood, a.city, a.region, a.postalCode, a.country,
                                ).filter { it.isNotBlank() }.joinToString("\n")
                                InfoRow(
                                    label = labelFor(a.label, a.customLabel),
                                    value = formatted,
                                    trailing = {
                                        if (formatted.isNotBlank()) {
                                            IconButton(onClick = { IntentUtils.openGeo(context, formatted.replace("\n", ", ")) }) {
                                                Icon(Icons.Default.Map, contentDescription = "Abrir mapa")
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }

                    if (contact.socials.isNotEmpty() || contact.websites.isNotEmpty()) {
                        SectionCard("Redes e sites") {
                            contact.socials.forEach { s ->
                                InfoRow(
                                    label = labelFor(s.label, s.customLabel),
                                    value = s.handle + (s.url?.let { " • $it" } ?: ""),
                                    trailing = {
                                        val target = s.url ?: s.handle
                                        if (target.isNotBlank()) {
                                            IconButton(onClick = { openSocial(context, s.label, target) }) {
                                                Icon(Icons.Default.OpenInNew, contentDescription = "Abrir")
                                            }
                                        }
                                    },
                                )
                            }
                            contact.websites.forEach { w ->
                                InfoRow(
                                    label = labelFor(w.label, w.customLabel),
                                    value = w.url,
                                    trailing = {
                                        if (w.url.isNotBlank()) {
                                            IconButton(onClick = { IntentUtils.openUrl(context, w.url) }) {
                                                Icon(Icons.Default.OpenInNew, contentDescription = "Abrir")
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }

                    val hasPersonal = contact.importantDates.isNotEmpty() || contact.company.isNotBlank() || contact.notes.isNotBlank() || contact.nickname.isNotBlank()
                    if (hasPersonal) {
                        SectionCard("Detalhes") {
                            if (contact.nickname.isNotBlank()) InfoRow("Apelido", contact.nickname)
                            if (contact.preferredName.isNotBlank()) InfoRow("Nome preferido", contact.preferredName)
                            if (contact.company.isNotBlank()) InfoRow("Empresa", contact.company)
                            if (contact.jobTitle.isNotBlank()) InfoRow("Cargo", contact.jobTitle)
                            if (contact.department.isNotBlank()) InfoRow("Departamento", contact.department)
                            contact.importantDates.forEach { d ->
                                InfoRow(labelFor(d.label, d.customLabel), d.value)
                            }
                            if (contact.notes.isNotBlank()) InfoRow("Notas", contact.notes)
                        }
                    }

                    if (contact.tags.isNotEmpty() || contact.groups.isNotEmpty()) {
                        SectionCard("Organização") {
                            if (contact.groups.isNotEmpty()) {
                                Text("Grupos: ${contact.groups.joinToString { it.name }}", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                            if (contact.tags.isNotEmpty()) {
                                Text("Tags: ${contact.tags.joinToString { "#$it" }}", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    if (contact.customFields.isNotEmpty()) {
                        SectionCard("Campos personalizados") {
                            contact.customFields.forEach { f -> InfoRow(f.label.ifBlank { "Campo" }, f.value) }
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Mover para a lixeira?") },
            text = { Text("O contato ficará na lixeira e poderá ser restaurado depois.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; vm.moveToTrash(); onBack() }) { Text("Mover") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }

    if (confirmHardDelete) {
        AlertDialog(
            onDismissRequest = { confirmHardDelete = false },
            title = { Text("Excluir definitivamente?") },
            text = { Text("Esta ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmHardDelete = false
                    vm.deletePermanently()
                    onDeleted()
                }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { confirmHardDelete = false }) { Text("Cancelar") } },
        )
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text("Histórico") },
            text = {
                if (state.changes.isEmpty()) {
                    Text("Nenhuma alteração registrada.")
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        state.changes.forEach { ch ->
                            Text("• ${ch.summary}", style = MaterialTheme.typography.bodyMedium)
                            Text(ch.timestamp.toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHistory = false }) { Text("Fechar") } },
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            content()
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(value.ifBlank { "-" }, style = MaterialTheme.typography.bodyLarge)
        }
        if (trailing != null) trailing()
    }
}

private fun labelFor(label: Enum<*>, custom: String?): String {
    if (label.name == "CUSTOM" && !custom.isNullOrBlank()) return custom
    return when (label) {
        is PhoneLabel -> label.display
        is EmailLabel -> label.display
        is AddressLabel -> label.display
        is SocialLabel -> label.display
        is WebsiteLabel -> label.display
        is DateLabel -> label.display
        else -> label.name
    }
}

private fun openSocial(context: Context, label: SocialLabel, target: String) {
    when (label) {
        SocialLabel.WHATSAPP -> IntentUtils.openWhatsApp(context, target)
        SocialLabel.TELEGRAM -> IntentUtils.openTelegram(context, target)
        SocialLabel.SIGNAL -> IntentUtils.openSignal(context, target)
        else -> {
            val url = when {
                target.startsWith("http") -> target
                label == SocialLabel.INSTAGRAM -> "https://instagram.com/${target.removePrefix("@")}"
                label == SocialLabel.LINKEDIN -> "https://www.linkedin.com/in/${target.removePrefix("@")}"
                label == SocialLabel.X -> "https://x.com/${target.removePrefix("@")}"
                else -> target
            }
            IntentUtils.openUrl(context, url)
        }
    }
}

private fun shareVcard(context: Context, contact: Contact) {
    val vcf = VCardCodec.encodeOne(contact)
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val safeName = contact.displayName.ifBlank { "contato" }.replace(Regex("[^A-Za-z0-9._-]+"), "_")
    val file = File(dir, "$safeName.vcf")
    file.writeText(vcf, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    IntentUtils.shareVcf(context, uri, contact.displayName.ifBlank { "Contato" })
}
