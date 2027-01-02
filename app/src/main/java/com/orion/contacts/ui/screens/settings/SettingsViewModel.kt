package com.orion.contacts.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.orion.contacts.data.backup.OrionBackup
import com.orion.contacts.data.backup.VCardCodec
import com.orion.contacts.data.backup.decodePhotoBase64
import com.orion.contacts.data.backup.toDomain
import com.orion.contacts.data.local.db.OrionDatabase
import com.orion.contacts.data.local.entity.toDomain
import com.orion.contacts.data.repository.ContactRepository
import com.orion.contacts.data.settings.AppSettings
import com.orion.contacts.data.settings.NameFormat
import com.orion.contacts.data.settings.SettingsRepository
import com.orion.contacts.data.settings.SortOrderPref
import com.orion.contacts.data.settings.ThemeMode
import com.orion.contacts.domain.model.ContactSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.util.UUID

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val activeCount: Int = 0,
    val trashCount: Int = 0,
    val working: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

class SettingsViewModel(
    private val repository: ContactRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val working = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)

    val ui: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        repository.observeActiveCount(),
        repository.observeTrashCount(),
        working,
        message,
        error,
    ) { values ->
        SettingsUiState(
            settings = values[0] as AppSettings,
            activeCount = values[1] as Int,
            trashCount = values[2] as Int,
            working = values[3] as Boolean,
            message = values[4] as String?,
            error = values[5] as String?,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun consumeMessage() { message.value = null }
    fun consumeError() { error.value = null }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setDynamicColor(value: Boolean) = viewModelScope.launch { settingsRepository.setDynamicColor(value) }
    fun setAmoledDark(value: Boolean) = viewModelScope.launch {
        settingsRepository.setAmoledDark(value)
        if (value) settingsRepository.setDynamicColor(false)
    }
    fun setSortOrder(value: SortOrderPref) = viewModelScope.launch { settingsRepository.setSortOrder(value) }
    fun setNameFormat(value: NameFormat) = viewModelScope.launch { settingsRepository.setNameFormat(value) }
    fun setShowPhone(value: Boolean) = viewModelScope.launch { settingsRepository.setShowPhoneBelowName(value) }
    fun setConfirmDelete(value: Boolean) = viewModelScope.launch { settingsRepository.setConfirmBeforeDelete(value) }
    fun setTrashDays(value: Int) = viewModelScope.launch { settingsRepository.setTrashAutoDeleteDays(value) }
    fun setAppLock(value: Boolean) = viewModelScope.launch { settingsRepository.setAppLockEnabled(value) }
    fun setBlockScreenshots(value: Boolean) = viewModelScope.launch { settingsRepository.setBlockScreenshots(value) }
    fun setShowPhotos(value: Boolean) = viewModelScope.launch { settingsRepository.setShowContactPhotos(value) }
    fun setAndroidSync(value: Boolean) = viewModelScope.launch { settingsRepository.setAndroidContactsSyncEnabled(value) }

    fun exportVcf(context: Context, uri: Uri) {
        viewModelScope.launch {
            working.value = true
            runCatching {
                val contacts = repository.getAllActiveOnce()
                val content = VCardCodec.encode(contacts)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
                        ?: error("Não foi possível abrir o destino")
                }
                message.value = "Exportado ${contacts.size} contato(s) para VCF"
            }.onFailure { error.value = it.message ?: "Falha ao exportar VCF" }
            working.value = false
        }
    }

    fun importVcf(context: Context, uri: Uri) {
        viewModelScope.launch {
            working.value = true
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("Não foi possível ler o arquivo")
                }
                val imported = VCardCodec.decode(text)
                if (imported.isEmpty()) error("Nenhum contato encontrado no arquivo")
                imported.forEach { c ->
                    repository.save(
                        c.copy(
                            id = UUID.randomUUID().toString(),
                            source = ContactSource.VCF_IMPORT,
                            createdAt = Instant.now(),
                            updatedAt = Instant.now(),
                        ),
                        log = true,
                    )
                }
                message.value = "Importado ${imported.size} contato(s) do VCF"
            }.onFailure { error.value = it.message ?: "Falha ao importar VCF" }
            working.value = false
        }
    }

    fun exportBackup(context: Context, uri: Uri, password: CharArray) {
        viewModelScope.launch {
            working.value = true
            runCatching {
                val contacts = repository.getAllOnce().filter { !it.isDeleted }
                val groups = withContext(Dispatchers.IO) {
                    OrionDatabase.get(context).groupDao().observeAll().first().map { it.toDomain() }
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        OrionBackup.export(contacts, groups, password, out)
                    } ?: error("Não foi possível abrir o destino")
                }
                settingsRepository.setLastBackupAt(System.currentTimeMillis())
                message.value = "Backup criptografado salvo (${contacts.size} contatos)"
            }.onFailure { error.value = it.message ?: "Falha ao criar backup" }
            working.value = false
        }
    }

    fun importBackup(context: Context, uri: Uri, password: CharArray, replaceExisting: Boolean) {
        viewModelScope.launch {
            working.value = true
            runCatching {
                val payload = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { OrionBackup.import(it, password) }
                        ?: error("Não foi possível ler o backup")
                }
                val groupsById = payload.groups.associate { it.id to it.toDomain() }
                groupsById.values.forEach { repository.upsertGroup(it) }

                if (replaceExisting) {
                    val existing = repository.getAllOnce()
                    existing.forEach { repository.deletePermanently(it.id) }
                }

                var count = 0
                for (cb in payload.contacts) {
                    val photoUri = decodePhotoBase64(cb.photoBase64)?.let { bytes -> savePhotoBytes(context, bytes) }
                    val contact = cb.toDomain(groupsById = groupsById, photoUri = photoUri)
                        .copy(source = ContactSource.BACKUP_IMPORT, updatedAt = Instant.now())
                    repository.save(contact, log = true)
                    count++
                }
                message.value = "Backup restaurado: $count contato(s)"
            }.onFailure { error.value = it.message ?: "Falha ao restaurar backup" }
            working.value = false
        }
    }

    private fun savePhotoBytes(context: Context, bytes: ByteArray): String? = runCatching {
        val dir = File(context.filesDir, "contact_photos").apply { mkdirs() }
        val file = File(dir, "photo_${UUID.randomUUID()}.jpg")
        file.writeBytes(bytes)
        Uri.fromFile(file).toString()
    }.getOrNull()

    companion object {
        fun factory(repository: ContactRepository, settingsRepository: SettingsRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(repository, settingsRepository) }
        }
    }
}
