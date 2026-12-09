package za.co.hbit.codedeck.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val beep: Boolean = false,
    val vibrate: Boolean = true,
    val defaultBatch: Boolean = false,
    val dedupe: Boolean = true,
)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private val beep = booleanPreferencesKey("beep")
    private val vibrate = booleanPreferencesKey("vibrate")
    private val defaultBatch = booleanPreferencesKey("default_batch")
    private val dedupe = booleanPreferencesKey("batch_dedupe")

    val settings: Flow<Settings> = context.dataStore.data.map(::read)

    private fun read(p: Preferences) = Settings(
        beep = p[beep] ?: false,
        vibrate = p[vibrate] ?: true,
        defaultBatch = p[defaultBatch] ?: false,
        dedupe = p[dedupe] ?: true,
    )

    suspend fun update(change: (Settings) -> Settings) {
        context.dataStore.edit { p ->
            val new = change(read(p))
            p[beep] = new.beep
            p[vibrate] = new.vibrate
            p[defaultBatch] = new.defaultBatch
            p[dedupe] = new.dedupe
        }
    }
}
