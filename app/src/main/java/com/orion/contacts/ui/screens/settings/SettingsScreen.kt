package com.orion.contacts.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orion.contacts.OrionApp
import com.orion.contacts.data.settings.NameFormat
import com.orion.contacts.data.settings.SortOrderPref
import com.orion.contacts.data.settings.ThemeMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as OrionApp
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(app.container.contactRepository, app.container.settingsRepository))
    val state by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var pendingVcfExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBackupExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingBackupImportUri by remember { mutableStateOf<Uri?>(null) }
    var askPasswordFor by remember { mutableStateOf<String?>(null) } // "export" | "import"
    var password by remember { mutableStateOf("") }
    var replaceExisting by remember { mutableStateOf(false) }

    val pickVcfImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importVcf(context, uri)
    }
    val pickVcfExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/vcard")) { uri ->
        if (uri != null) vm.exportVcf(context, uri)
    }
    val pickBackupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) { pendingBackupExportUri = uri; askPasswordFor = "export"; password = ""; replaceExisting = false }
    }
    val pickBackupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pendingBackupImportUri = uri; askPasswordFor = "import"; password = ""; replaceExisting = false }
    }

    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() } }
    LaunchedEffect(state.error) { state.error?.let { snackbar.showSnackbar(it); vm.consumeError() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configurações") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Voltar") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Section("Aparência")
            SegmentedSetting(
                title = "Tema",
                options = listOf(
                    ThemeMode.SYSTEM to "Sistema",
                    ThemeMode.LIGHT to "Claro",
                    ThemeMode.DARK to "Escuro",
                    ThemeMode.AMOLED to "AMOLED",
                ),
                selected = state.settings.themeMode,
                onSelect = vm::setTheme,
            )
            val amoledActive = state.settings.themeMode == ThemeMode.AMOLED || (state.settings.amoledDark && state.settings.themeMode != ThemeMode.LIGHT)
            SwitchRow(
                "AMOLED preto total",
                "Usa fundo preto puro no tema escuro (economiza em OLED/AMOLED). No modo Sistema, aplica quando o sistema estiver escuro.",
                amoledActive,
                enabled = state.settings.themeMode != ThemeMode.LIGHT,
                onCheckedChange = { enabled ->
                    vm.setAmoledDark(enabled)
                    if (enabled && state.settings.themeMode == ThemeMode.DARK) vm.setTheme(ThemeMode.AMOLED)
                    if (!enabled && state.settings.themeMode == ThemeMode.AMOLED) vm.setTheme(ThemeMode.DARK)
                },
            )
            SwitchRow(
                "Cores dinâmicas (Material You)",
                if (amoledActive) "Desativado automaticamente no modo AMOLED para manter preto puro" else "Usa as cores do sistema quando disponível",
                state.settings.dynamicColor,
                enabled = !amoledActive,
                onCheckedChange = vm::setDynamicColor,
            )
            SwitchRow("Mostrar fotos dos contatos", "Exibe fotos na lista e no perfil", state.settings.showContactPhotos, onCheckedChange = vm::setShowPhotos)

            Section("Lista e organização")
            SegmentedSetting(
                title = "Ordenação",
                options = listOf(
                    SortOrderPref.FIRST_NAME to "Nome",
                    SortOrderPref.LAST_NAME to "Sobrenome",
                    SortOrderPref.RECENTLY_UPDATED to "Atualizados",
                    SortOrderPref.RECENTLY_ADDED to "Recentes",
                ),
                selected = state.settings.sortOrder,
                onSelect = vm::setSortOrder,
            )
            SegmentedSetting(
                title = "Formato do nome",
                options = listOf(NameFormat.FIRST_FIRST to "Nome primeiro", NameFormat.LAST_FIRST to "Sobrenome primeiro"),
                selected = state.settings.nameFormat,
                onSelect = vm::setNameFormat,
            )
            SwitchRow("Mostrar telefone abaixo do nome", "Facilita a identificação na lista", state.settings.showPhoneBelowName, onCheckedChange = vm::setShowPhone)
            SwitchRow("Confirmar antes de excluir", "Pede confirmação para mover à lixeira", state.settings.confirmBeforeDelete, onCheckedChange = vm::setConfirmDelete)

            Section("Privacidade e segurança")
            SwitchRow("Bloqueio do app (biometria/PIN)", "Solicita desbloqueio ao abrir o Orion", state.settings.appLockEnabled, onCheckedChange = vm::setAppLock)
            SwitchRow("Bloquear capturas de tela", "Ativa FLAG_SECURE na janela do app", state.settings.blockScreenshots, onCheckedChange = vm::setBlockScreenshots)
            Text(
                "Sem internet, sem Google, sem rastreamento. Os dados ficam no armazenamento interno do app. Backups criptografados usam AES-256-GCM com chave derivada por PBKDF2-HMAC-SHA256.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Section("Backup e importação")
            val lastBackup = state.settings.lastBackupAt?.let {
                DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(it))
            } ?: "nunca"
            Text("Último backup: $lastBackup", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { pickVcfExport.launch("orion-contatos.vcf") }, modifier = Modifier.weight(1f), enabled = !state.working) { Text("Exportar VCF") }
                OutlinedButton(onClick = { pickVcfImport.launch(arrayOf("text/vcard", "text/x-vcard", "text/*", "*/*")) }, modifier = Modifier.weight(1f), enabled = !state.working) { Text("Importar VCF") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { pickBackupExport.launch("orion-backup.orionbak") }, modifier = Modifier.weight(1f), enabled = !state.working) { Text("Backup criptografado") }
                OutlinedButton(onClick = { pickBackupImport.launch(arrayOf("application/octet-stream", "*/*")) }, modifier = Modifier.weight(1f), enabled = !state.working) { Text("Restaurar backup") }
            }

            Section("Status")
            Text("Contatos ativos: ${state.activeCount}", style = MaterialTheme.typography.bodyMedium)
            Text("Na lixeira: ${state.trashCount}", style = MaterialTheme.typography.bodyMedium)
            Text("Versão: 1.0.0 (local, sem serviços Google)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (state.working) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (askPasswordFor != null) {
        AlertDialog(
            onDismissRequest = { askPasswordFor = null; password = ""; pendingBackupExportUri = null; pendingBackupImportUri = null },
            title = { Text(if (askPasswordFor == "export") "Senha do backup" else "Restaurar backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (askPasswordFor == "export") "Defina uma senha para criptografar o backup. Guarde-a: sem ela não há recuperação." else "Digite a senha usada ao criar o backup.")
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Senha") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    if (askPasswordFor == "import") {
                        Row {
                            Checkbox(checked = replaceExisting, onCheckedChange = { replaceExisting = it })
                            Spacer(Modifier.width(8.dp))
                            Text("Substituir contatos existentes (uso cuidadoso)")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = password.length >= 6,
                    onClick = {
                        val p = password.toCharArray()
                        if (askPasswordFor == "export") {
                            pendingBackupExportUri?.let { vm.exportBackup(context, it, p) }
                        } else {
                            pendingBackupImportUri?.let { vm.importBackup(context, it, p, replaceExisting) }
                        }
                        askPasswordFor = null
                        password = ""
                        pendingBackupExportUri = null
                        pendingBackupImportUri = null
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { askPasswordFor = null; password = ""; pendingBackupExportUri = null; pendingBackupImportUri = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled) },
    )
}

@Composable
private fun <T> SegmentedSetting(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            options.forEach { (value, label) ->
                FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(label) })
            }
        }
    }
}
