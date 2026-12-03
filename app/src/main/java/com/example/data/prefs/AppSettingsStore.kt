package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.alifiaDataStore: DataStore<Preferences> by preferencesDataStore(name = "alifia_station_prefs")

data class AppSettings(
    val themeStyle: AppThemeStyle = AppThemeStyle.MINIMALIS,
    val syncUrl: String = "",
    val syncToken: String = "",
    val syncRevision: Int = 1,
    val lastSyncMillis: Long = 0L,
    val lastSyncStatus: String = "Belum disinkronkan",
    val starterSeeded: Boolean = false,
    val ratePs3: Long = 4000L,
    val ratePs4: Long = 6000L,
    val ratePs5: Long = 10000L
)

class AppSettingsStore(private val context: Context) {

    private object Keys {
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val SYNC_URL = stringPreferencesKey("sync_url")
        val SYNC_TOKEN = stringPreferencesKey("sync_token")
        val SYNC_REVISION = intPreferencesKey("sync_revision")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val LAST_SYNC_STATUS = stringPreferencesKey("last_sync_status")
        val STARTER_SEEDED = booleanPreferencesKey("starter_seeded")
        val RATE_PS3 = longPreferencesKey("rate_ps3")
        val RATE_PS4 = longPreferencesKey("rate_ps4")
        val RATE_PS5 = longPreferencesKey("rate_ps5")
    }

    val settingsFlow: Flow<AppSettings> = context.alifiaDataStore.data.map { prefs ->
        AppSettings(
            themeStyle = AppThemeStyle.fromId(prefs[Keys.THEME_STYLE]),
            syncUrl = prefs[Keys.SYNC_URL] ?: "",
            syncToken = prefs[Keys.SYNC_TOKEN] ?: "",
            syncRevision = prefs[Keys.SYNC_REVISION] ?: 1,
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            lastSyncStatus = prefs[Keys.LAST_SYNC_STATUS] ?: "Belum disinkronkan",
            starterSeeded = prefs[Keys.STARTER_SEEDED] ?: false,
            ratePs3 = prefs[Keys.RATE_PS3] ?: 4000L,
            ratePs4 = prefs[Keys.RATE_PS4] ?: 6000L,
            ratePs5 = prefs[Keys.RATE_PS5] ?: 10000L
        )
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        context.alifiaDataStore.edit { it[Keys.THEME_STYLE] = style.id }
    }

    suspend fun saveSyncConfig(url: String, token: String) {
        context.alifiaDataStore.edit {
            it[Keys.SYNC_URL] = url.trim()
            it[Keys.SYNC_TOKEN] = token.trim()
        }
    }

    suspend fun updateSyncResult(revision: Int, status: String, timestampMillis: Long) {
        context.alifiaDataStore.edit {
            it[Keys.SYNC_REVISION] = revision
            it[Keys.LAST_SYNC_STATUS] = status
            it[Keys.LAST_SYNC_MILLIS] = timestampMillis
        }
    }

    suspend fun markStarterSeeded() {
        context.alifiaDataStore.edit { it[Keys.STARTER_SEEDED] = true }
    }

    suspend fun saveRentalRates(ps3: Long, ps4: Long, ps5: Long) {
        context.alifiaDataStore.edit {
            it[Keys.RATE_PS3] = ps3.coerceAtLeast(1000L)
            it[Keys.RATE_PS4] = ps4.coerceAtLeast(1000L)
            it[Keys.RATE_PS5] = ps5.coerceAtLeast(1000L)
        }
    }
}
