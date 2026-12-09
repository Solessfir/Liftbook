package app.liftbook.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private val backupKey = stringPreferencesKey("backup_folder")

    val backupFolder: Flow<String?> = context.settings.data.map { it[backupKey] }

    suspend fun backupFolderNow(): String? = backupFolder.first()

    suspend fun setBackupFolder(uri: String?) {
        context.settings.edit { if (uri == null) it.remove(backupKey) else it[backupKey] = uri }
    }
}
