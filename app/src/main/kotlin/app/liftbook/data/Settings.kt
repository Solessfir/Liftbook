package app.liftbook.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.liftbook.ui.workout.DefaultPlatesGrams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("settings")

/** Plates a gym might have; the plate hint uses the ones switched on. */
val AllPlatesGrams = listOf(25_000, 20_000, 15_000, 10_000, 5_000, 2_500, 1_250, 500)

class SettingsStore(private val context: Context) {
    private val backupKey = stringPreferencesKey("backup_folder")
    private val healthKey = booleanPreferencesKey("health_connect")
    private val platesKey = stringPreferencesKey("plates")
    private val seedKey = intPreferencesKey("seed_version")

    suspend fun seedVersionNow(): Int = context.settings.data.first()[seedKey] ?: 1

    suspend fun setSeedVersion(version: Int) {
        context.settings.edit { it[seedKey] = version }
    }

    val backupFolder: Flow<String?> = context.settings.data.map { it[backupKey] }

    suspend fun backupFolderNow(): String? = backupFolder.first()

    suspend fun setBackupFolder(uri: String?) {
        context.settings.edit { if (uri == null) it.remove(backupKey) else it[backupKey] = uri }
    }

    val healthConnect: Flow<Boolean> = context.settings.data.map { it[healthKey] ?: false }.distinctUntilChanged()

    suspend fun setHealthConnect(enabled: Boolean) {
        context.settings.edit { it[healthKey] = enabled }
    }

    val plates: Flow<List<Int>> = context.settings.data
        .map { prefs -> prefs[platesKey]?.split(',')?.mapNotNull { it.toIntOrNull() } ?: DefaultPlatesGrams }
        .distinctUntilChanged()

    suspend fun setPlates(grams: List<Int>) {
        context.settings.edit { it[platesKey] = grams.sortedDescending().joinToString(",") }
    }
}
