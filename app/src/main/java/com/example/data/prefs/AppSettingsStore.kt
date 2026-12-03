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
    val ps3PricingMigrated: Boolean = false,
    val ratePs3: Long = 6000L,
    val ratePs3TwoHours: Long = 10000L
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
        val PS3_PRICING_MIGRATED = booleanPreferencesKey("ps3_pricing_migrated")
        val RATE_PS3_1H = longPreferencesKey("rate_ps3_1h")
        val RATE_PS3_2H = longPreferencesKey("rate_ps3_2h")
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
            ps3PricingMigrated = prefs[Keys.PS3_PRICING_MIGRATED] ?: false,
            ratePs3 = prefs[Keys.RATE_PS3_1H] ?: 6000L,
            ratePs3TwoHours = prefs[Keys.RATE_PS3_2H] ?: 10000L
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

    suspend fun markPs3PricingMigrated() {
        context.alifiaDataStore.edit {
            it[Keys.PS3_PRICING_MIGRATED] = true
            if (it[Keys.RATE_PS3_1H] == null) it[Keys.RATE_PS3_1H] = 6000L
            if (it[Keys.RATE_PS3_2H] == null) it[Keys.RATE_PS3_2H] = 10000L
        }
    }

    suspend fun savePs3Rates(rate1Hour: Long, rate2Hours: Long) {
        val safe1h = rate1Hour.coerceAtLeast(1000L)
        val safe2h = rate2Hours.coerceAtLeast(safe1h)
        context.alifiaDataStore.edit {
            it[Keys.RATE_PS3_1H] = safe1h
            it[Keys.RATE_PS3_2H] = safe2h
            it[Keys.PS3_PRICING_MIGRATED] = true
        }
    }
}
