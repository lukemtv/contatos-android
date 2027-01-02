package com.orion.contacts.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "orion_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }
enum class SortOrderPref { FIRST_NAME, LAST_NAME, RECENTLY_UPDATED, RECENTLY_ADDED }
enum class NameFormat { FIRST_FIRST, LAST_FIRST }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val amoledDark: Boolean = false,
    val sortOrder: SortOrderPref = SortOrderPref.FIRST_NAME,
    val nameFormat: NameFormat = NameFormat.FIRST_FIRST,
    val showPhoneBelowName: Boolean = true,
    val confirmBeforeDelete: Boolean = true,
    val trashAutoDeleteDays: Int = 30,
    val appLockEnabled: Boolean = false,
    val blockScreenshots: Boolean = false,
    val showContactPhotos: Boolean = true,
    val lastBackupAt: Long? = null,
    val onboarded: Boolean = false,
    // integration behavior
    val androidContactsSyncEnabled: Boolean = false,
    val openLinksWithConfirmation: Boolean = false,
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AMOLED_DARK = booleanPreferencesKey("amoled_dark")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val NAME_FORMAT = stringPreferencesKey("name_format")
        val SHOW_PHONE = booleanPreferencesKey("show_phone_below_name")
        val CONFIRM_DELETE = booleanPreferencesKey("confirm_before_delete")
        val TRASH_DAYS = intPreferencesKey("trash_auto_delete_days")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val SHOW_PHOTOS = booleanPreferencesKey("show_contact_photos")
        val LAST_BACKUP = longPreferencesKey("last_backup_at")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val ANDROID_SYNC = booleanPreferencesKey("android_contacts_sync_enabled")
        val LINK_CONFIRM = booleanPreferencesKey("open_links_with_confirmation")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppSettings(
                themeMode = p[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                dynamicColor = p[Keys.DYNAMIC_COLOR] ?: true,
                amoledDark = p[Keys.AMOLED_DARK] ?: false,
                sortOrder = p[Keys.SORT_ORDER]?.let { runCatching { SortOrderPref.valueOf(it) }.getOrNull() } ?: SortOrderPref.FIRST_NAME,
                nameFormat = p[Keys.NAME_FORMAT]?.let { runCatching { NameFormat.valueOf(it) }.getOrNull() } ?: NameFormat.FIRST_FIRST,
                showPhoneBelowName = p[Keys.SHOW_PHONE] ?: true,
                confirmBeforeDelete = p[Keys.CONFIRM_DELETE] ?: true,
                trashAutoDeleteDays = p[Keys.TRASH_DAYS] ?: 30,
                appLockEnabled = p[Keys.APP_LOCK] ?: false,
                blockScreenshots = p[Keys.BLOCK_SCREENSHOTS] ?: false,
                showContactPhotos = p[Keys.SHOW_PHOTOS] ?: true,
                lastBackupAt = p[Keys.LAST_BACKUP],
                onboarded = p[Keys.ONBOARDED] ?: false,
                androidContactsSyncEnabled = p[Keys.ANDROID_SYNC] ?: false,
                openLinksWithConfirmation = p[Keys.LINK_CONFIRM] ?: false,
            )
        }

    suspend fun setThemeMode(value: ThemeMode) = update { it[Keys.THEME] = value.name }
    suspend fun setDynamicColor(value: Boolean) = update { it[Keys.DYNAMIC_COLOR] = value }
    suspend fun setAmoledDark(value: Boolean) = update { it[Keys.AMOLED_DARK] = value }
    suspend fun setSortOrder(value: SortOrderPref) = update { it[Keys.SORT_ORDER] = value.name }
    suspend fun setNameFormat(value: NameFormat) = update { it[Keys.NAME_FORMAT] = value.name }
    suspend fun setShowPhoneBelowName(value: Boolean) = update { it[Keys.SHOW_PHONE] = value }
    suspend fun setConfirmBeforeDelete(value: Boolean) = update { it[Keys.CONFIRM_DELETE] = value }
    suspend fun setTrashAutoDeleteDays(value: Int) = update { it[Keys.TRASH_DAYS] = value }
    suspend fun setAppLockEnabled(value: Boolean) = update { it[Keys.APP_LOCK] = value }
    suspend fun setBlockScreenshots(value: Boolean) = update { it[Keys.BLOCK_SCREENSHOTS] = value }
    suspend fun setShowContactPhotos(value: Boolean) = update { it[Keys.SHOW_PHOTOS] = value }
    suspend fun setLastBackupAt(value: Long?) = update { if (value == null) it.remove(Keys.LAST_BACKUP) else it[Keys.LAST_BACKUP] = value }
    suspend fun setOnboarded(value: Boolean) = update { it[Keys.ONBOARDED] = value }
    suspend fun setAndroidContactsSyncEnabled(value: Boolean) = update { it[Keys.ANDROID_SYNC] = value }
    suspend fun setOpenLinksWithConfirmation(value: Boolean) = update { it[Keys.LINK_CONFIRM] = value }

    private suspend fun update(block: (MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { block(it) }
    }
}
