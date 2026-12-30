package com.orion.contacts.ui.screens.edit

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orion.contacts.OrionApp
import com.orion.contacts.domain.model.*
import com.orion.contacts.ui.components.ContactAvatar
import com.orion.contacts.util.PhoneNormalizer
import java.io.File
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditScreen(
    contactId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val app = LocalContext.current.applicationContext as OrionApp
    val vm: ContactEditViewModel = viewModel(factory = ContactEditViewModel.factory(contactId, app.container.contactRepository))
    val state by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            // copy into app-private storage so it survives and we don't depend on external URI grants
            val imported = importPhoto(context, uri)
            vm.setPhoto(imported ?: uri.toString())
        }
    }

    LaunchedEffect(state.savedId) {
        val id = state.savedId ?: return@LaunchedEffect
        onSaved(id)
    }
    LaunchedEffect(state.error) {
        val err = state.error ?: return@LaunchedEffect
        snackbar.showSnackbar(err)
        vm.consumeError()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "Novo contato" else "Editar contato") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.Close, contentDescription = "Cancelar") } },
                actions = {
                    TextButton(onClick = vm::save, enabled = !state.saving) {
                        if (state.saving) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("Salvar")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state.loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Photo
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ContactAvatar(
                    name = listOf(state.firstName, state.lastName).joinToString(" ").trim(),
                    initials = initialsFrom(state.firstName, state.lastName),
                    photoUri = state.photoUri,
                    size = 96.dp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.Photo, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.photoUri == null) "Adicionar foto" else "Trocar foto")
                    }
                    if (state.photoUri != null) {
                        TextButton(onClick = { vm.setPhoto(null) }) { Text("Remover") }
                    }
                }
            }

            SectionTitle("Nome")
            OutlinedTextField(state.firstName, { vm.update { s -> s.copy(firstName = it) } }, label = { Text("Nome") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            OutlinedTextField(state.lastName, { vm.update { s -> s.copy(lastName = it) } }, label = { Text("Sobrenome") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            TextButton(onClick = { vm.update { s -> s.copy(showMoreNameFields = !s.showMoreNameFields) } }) {
                Text(if (state.showMoreNameFields) "Ocultar campos de nome" else "Mais campos de nome")
            }
            if (state.showMoreNameFields) {
                OutlinedTextField(state.prefix, { vm.update { s -> s.copy(prefix = it) } }, label = { Text("Prefixo") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(state.middleName, { vm.update { s -> s.copy(middleName = it) } }, label = { Text("Nome do meio") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                OutlinedTextField(state.suffix, { vm.update { s -> s.copy(suffix = it) } }, label = { Text("Sufixo") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(state.nickname, { vm.update { s -> s.copy(nickname = it) } }, label = { Text("Apelido") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(state.preferredName, { vm.update { s -> s.copy(preferredName = it) } }, label = { Text("Nome preferido") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(state.phoneticName, { vm.update { s -> s.copy(phoneticName = it) } }, label = { Text("Pronúncia / fonético") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }

            SectionTitle("Telefones")
            state.phones.forEachIndexed { index, phone ->
                PhoneEditor(
                    phone = phone,
                    onChange = { vm.updatePhone(phone.id) { _ -> it } },
                    onRemove = { vm.removePhone(phone.id) },
                    showPrimary = true,
                )
            }
            AddLineButton("Adicionar telefone", vm::addPhone)

            SectionTitle("Emails")
            state.emails.forEach { email ->
                EmailEditor(email = email, onChange = { vm.updateEmail(email.id) { _ -> it } }, onRemove = { vm.removeEmail(email.id) })
            }
            AddLineButton("Adicionar email", vm::addEmail)

            SectionTitle("Empresa")
            OutlinedTextField(state.company, { vm.update { s -> s.copy(company = it) } }, label = { Text("Empresa") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            OutlinedTextField(state.jobTitle, { vm.update { s -> s.copy(jobTitle = it) } }, label = { Text("Cargo") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            OutlinedTextField(state.department, { vm.update { s -> s.copy(department = it) } }, label = { Text("Departamento") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

            SectionTitle("Endereços")
            state.addresses.forEach { addr ->
                AddressEditor(addr = addr, onChange = { vm.updateAddress(addr.id) { _ -> it } }, onRemove = { vm.removeAddress(addr.id) })
            }
            AddLineButton("Adicionar endereço", vm::addAddress)

            SectionTitle("Redes e sites")
            state.socials.forEach { social ->
                SocialEditor(social = social, onChange = { vm.updateSocial(social.id) { _ -> it } }, onRemove = { vm.removeSocial(social.id) })
            }
            AddLineButton("Adicionar rede/perfil", vm::addSocial)
            state.websites.forEach { site ->
                WebsiteEditor(site = site, onChange = { vm.updateWebsite(site.id) { _ -> it } }, onRemove = { vm.removeWebsite(site.id) })
            }
            AddLineButton("Adicionar site", vm::addWebsite)

            SectionTitle("Datas importantes")
            state.importantDates.forEach { d ->
                ImportantDateEditor(d = d, onChange = { vm.updateDate(d.id) { _ -> it } }, onRemove = { vm.removeDate(d.id) })
            }
            AddLineButton("Adicionar data", vm::addDate)

            SectionTitle("Notas e organização")
            OutlinedTextField(
                state.notes, { vm.update { s -> s.copy(notes = it) } },
                label = { Text("Notas") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            OutlinedTextField(
                state.tagsText, { vm.update { s -> s.copy(tagsText = it) } },
                label = { Text("Tags (separadas por vírgula)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                supportingText = { Text("Ex.: família, trabalho, emergência") },
            )

            if (state.groups.isNotEmpty()) {
                Text("Grupos", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRowGroups(groups = state.groups, selected = state.selectedGroupIds, onToggle = vm::toggleGroup)
            }

            SectionTitle("Campos personalizados")
            state.customFields.forEach { field ->
                CustomFieldEditor(field = field, onChange = { vm.updateCustomField(field.id) { _ -> it } }, onRemove = { vm.removeCustomField(field.id) })
            }
            AddLineButton("Adicionar campo personalizado", vm::addCustomField)

            Spacer(Modifier.height(24.dp))
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth(), enabled = !state.saving) {
                Text(if (state.saving) "Salvando..." else "Salvar contato")
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun AddLineButton(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(text)
    }
}

@Composable
private fun PhoneEditor(phone: PhoneNumber, onChange: (PhoneNumber) -> Unit, onRemove: () -> Unit, showPrimary: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelDropdown(
                    selected = phone.label.display,
                    options = PhoneLabel.entries.map { it.display },
                    onSelect = { name -> onChange(phone.copy(label = PhoneLabel.entries.first { it.display == name })) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Remover") }
            }
            OutlinedTextField(phone.number, { onChange(phone.copy(number = it, normalizedNumber = PhoneNormalizer.normalize(it))) }, label = { Text("Número") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(phone.extension ?: "", { onChange(phone.copy(extension = it.ifBlank { null })) }, label = { Text("Ramal") }, modifier = Modifier.weight(1f), singleLine = true)
                if (showPrimary) {
                    FilterChip(selected = phone.isPrimary, onClick = { onChange(phone.copy(isPrimary = !phone.isPrimary)) }, label = { Text("Principal") })
                }
            }
            OutlinedTextField(phone.note ?: "", { onChange(phone.copy(note = it.ifBlank { null })) }, label = { Text("Observação") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (phone.label == PhoneLabel.CUSTOM) {
                OutlinedTextField(phone.customLabel ?: "", { onChange(phone.copy(customLabel = it)) }, label = { Text("Rótulo personalizado") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    }
}

@Composable
private fun EmailEditor(email: EmailAddress, onChange: (EmailAddress) -> Unit, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelDropdown(
                    selected = email.label.display,
                    options = EmailLabel.entries.map { it.display },
                    onSelect = { name -> onChange(email.copy(label = EmailLabel.entries.first { it.display == name })) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Remover") }
            }
            OutlinedTextField(email.address, { onChange(email.copy(address = it)) }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = email.isPrimary, onClick = { onChange(email.copy(isPrimary = !email.isPrimary)) }, label = { Text("Principal") })
            }
            if (email.label == EmailLabel.CUSTOM) {
                OutlinedTextField(email.customLabel ?: "", { onChange(email.copy(customLabel = it)) }, label = { Text("Rótulo personalizado") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    }
}

@Composable
private fun AddressEditor(addr: PostalAddress, onChange: (PostalAddress) -> Unit, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelDropdown(
                    selected = addr.label.display,
                    options = AddressLabel.entries.map { it.display },
                    onSelect = { name -> onChange(addr.copy(label = AddressLabel.entries.first { it.display == name })) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Remover") }
            }
            OutlinedTextField(addr.street, { onChange(addr.copy(street = it)) }, label = { Text("Rua") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(addr.number, { onChange(addr.copy(number = it)) }, label = { Text("Número") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(addr.complement, { onChange(addr.copy(complement = it)) }, label = { Text("Complemento") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            OutlinedTextField(addr.neighborhood, { onChange(addr.copy(neighborhood = it)) }, label = { Text("Bairro") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(addr.city, { onChange(addr.copy(city = it)) }, label = { Text("Cidade") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(addr.region, { onChange(addr.copy(region = it)) }, label = { Text("Estado") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(addr.postalCode, { onChange(addr.copy(postalCode = it)) }, label = { Text("CEP") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(addr.country, { onChange(addr.copy(country = it)) }, label = { Text("País") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            if (addr.label == AddressLabel.CUSTOM) {
                OutlinedTextField(addr.customLabel ?: "", { onChange(addr.copy(customLabel = it)) }, label = { Text("Rótulo personalizado") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    }
}

@Composable
private fun SocialEditor(social: SocialProfile, onChange: (SocialProfile) -> Unit, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelDropdown(
                    selected = social.label.display,
                    options = SocialLabel.entries.map { it.display },
                    onSelect = { name -> onChange(social.copy(label = SocialLabel.entries.first { it.display == name })) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Remover") }
            }
            OutlinedTextField(social.handle, { onChange(social.copy(handle = it)) }, label = { Text("Usuário / número / handle") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(social.url ?: "", { onChange(social.copy(url = it.ifBlank { null })) }, label = { Text("URL (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (social.label == SocialLabel.CUSTOM) {
                OutlinedTextField(social.customLabel ?: "", { onChange(social.copy(customLabel = it)) }, label = { Text("Rótulo personalizado") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    }
}

@Composable
private fun WebsiteEditor(site: Website, onChange: (Website) -> Unit, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelDropdown(
                    selected = site.label.display,
                    options = WebsiteLabel.entries.map { it.display },
                    onSelect = { name -> onChange(site.copy(label = WebsiteLabel.entries.first { it.display == name })) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Remover") }
            }
            OutlinedTextField(site.url, { onChange(site.copy(url = it)) }, label = { Text("URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            if (site.label == WebsiteLabel.CUSTOM) {
                OutlinedTextField(site.customLabel ?: "", { onChange(site.copy(customLabel = it)) }, label = { Text("Rótulo personalizado") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    }
}

@Composable
private fun ImportantDateEditor(d: ImportantDate, onChange: (ImportantDate) -> Unit, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabelDropdown(
                    selected = d.label.display,
                    options = DateLabel.entries.map { it.display },
                    onSelect = { name -> onChange(d.copy(label = DateLabel.entries.first { it.display == name })) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Remover") }
            }
            OutlinedTextField(d.value, { onChange(d.copy(value = it)) }, label = { Text("Data (AAAA-MM-DD ou MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (d.label == DateLabel.CUSTOM) {
                OutlinedTextField(d.customLabel ?: "", { onChange(d.copy(customLabel = it)) }, label = { Text("Rótulo personalizado") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
    }
}

@Composable
private fun CustomFieldEditor(field: CustomField, onChange: (CustomField) -> Unit, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(field.label, { onChange(field.copy(label = it)) }, label = { Text("Nome do campo") }, modifier = Modifier.weight(1f), singleLine = true)
                IconButton(onClick = onRemove) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Remover") }
            }
            OutlinedTextField(field.value, { onChange(field.copy(value = it)) }, label = { Text("Valor") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
    }
}

@Composable
private fun LabelDropdown(selected: String, options: List<String>, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(selected)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { expanded = false; onSelect(option) })
            }
        }
    }
}

@Composable
private fun FlowRowGroups(groups: List<Group>, selected: Set<String>, onToggle: (String) -> Unit) {
    // Simple wrap using Column+Row chunks to avoid extra deps
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        groups.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { g ->
                    FilterChip(selected = g.id in selected, onClick = { onToggle(g.id) }, label = { Text(g.name) })
                }
            }
        }
    }
}

private fun initialsFrom(first: String, last: String): String {
    val a = first.trim().firstOrNull()?.uppercaseChar()
    val b = last.trim().firstOrNull()?.uppercaseChar()
    return when {
        a != null && b != null -> "$a$b"
        a != null -> "$a"
        b != null -> "$b"
        else -> "?"
    }
}

private fun importPhoto(context: android.content.Context, source: Uri): String? {
    return runCatching {
        val dir = File(context.filesDir, "contact_photos").apply { mkdirs() }
        val file = File(dir, "photo_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(source)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        // store as file uri string; we can read it via FileProvider/absolute path
        Uri.fromFile(file).toString()
    }.getOrNull()
}
