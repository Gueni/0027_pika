package com.pika.gallery.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("pika_prefs")

data class Settings(
    val gridColumns: Int = 4,
    /** 0 = system, 1 = light, 2 = dark */
    val themeMode: Int = 0,
    val dynamicColor: Boolean = true,
    val amoled: Boolean = false,
    val driveConnected: Boolean = false,
    val driveEmail: String? = null,
    val driveRootId: String? = null,
    val rootFolderName: String = "Pika Backup",
    val wifiOnly: Boolean = true,
    val chargingOnly: Boolean = false,
    val intervalHours: Int = 6,
    val lastSync: Long = 0L,
    /** Upload straight into the chosen Drive folder instead of one sub-folder per album. */
    val flatUpload: Boolean = false,
    /** Two-way: also download files that exist only in the Drive folders. */
    val downloadFromDrive: Boolean = true,
    /** SortBy ordinal: 0 taken, 1 added, 2 name, 3 size */
    val sortBy: Int = 0,
    val sortDesc: Boolean = true,
    /** GroupBy ordinal: 0 auto, 1 day, 2 month, 3 year, 4 album, 5 none */
    val groupBy: Int = 0,
    /** MediaStore ids of old HEIC/MOV copies (replaced by JPG/MP4 in Drive) waiting for the user's OK to remove. */
    val pendingReplaced: List<Long> = emptyList(),
    /** MediaStore ids of files changed in Drive that need write permission to be updated here. */
    val pendingUpdate: List<Long> = emptyList(),
)

object Keys {
    val GRID = intPreferencesKey("grid_columns")
    val THEME = intPreferencesKey("theme_mode")
    val DYNAMIC = booleanPreferencesKey("dynamic_color")
    val AMOLED = booleanPreferencesKey("amoled")
    val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
    val DRIVE_EMAIL = stringPreferencesKey("drive_email")
    val DRIVE_ROOT = stringPreferencesKey("drive_root")
    val ROOT_NAME = stringPreferencesKey("root_name")
    val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    val CHARGING_ONLY = booleanPreferencesKey("charging_only")
    val INTERVAL = intPreferencesKey("interval_hours")
    val LAST_SYNC = longPreferencesKey("last_sync")
    val FLAT = booleanPreferencesKey("flat_upload")
    val DOWNLOAD = booleanPreferencesKey("download_from_drive")
    val SORT_BY = intPreferencesKey("sort_by")
    val SORT_DESC = booleanPreferencesKey("sort_desc")
    val GROUP_BY = intPreferencesKey("group_by")
    val PENDING_REPLACED = stringPreferencesKey("pending_replaced")
    val PENDING_UPDATE = stringPreferencesKey("pending_update")
}

class Prefs(context: Context) {
    private val ds = context.applicationContext.dataStore

    val settings: Flow<Settings> = ds.data.map { p ->
        Settings(
            gridColumns = p[Keys.GRID] ?: 4,
            themeMode = p[Keys.THEME] ?: 0,
            dynamicColor = p[Keys.DYNAMIC] ?: true,
            amoled = p[Keys.AMOLED] ?: false,
            driveConnected = p[Keys.DRIVE_CONNECTED] ?: false,
            driveEmail = p[Keys.DRIVE_EMAIL],
            driveRootId = p[Keys.DRIVE_ROOT],
            rootFolderName = p[Keys.ROOT_NAME] ?: "Pika Backup",
            wifiOnly = p[Keys.WIFI_ONLY] ?: true,
            chargingOnly = p[Keys.CHARGING_ONLY] ?: false,
            intervalHours = p[Keys.INTERVAL] ?: 6,
            lastSync = p[Keys.LAST_SYNC] ?: 0L,
            flatUpload = p[Keys.FLAT] ?: false,
            downloadFromDrive = p[Keys.DOWNLOAD] ?: true,
            sortBy = p[Keys.SORT_BY] ?: 0,
            sortDesc = p[Keys.SORT_DESC] ?: true,
            groupBy = p[Keys.GROUP_BY] ?: 0,
            pendingUpdate = p[Keys.PENDING_UPDATE]?.split(',')?.mapNotNull { it.toLongOrNull() } ?: emptyList(),
            pendingReplaced = p[Keys.PENDING_REPLACED]?.split(',')?.mapNotNull { it.toLongOrNull() } ?: emptyList(),
        )
    }

    suspend fun update(block: (MutablePreferences) -> Unit) {
        ds.edit { block(it) }
    }
}
