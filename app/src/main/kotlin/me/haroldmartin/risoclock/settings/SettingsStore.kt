package me.haroldmartin.risoclock.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal interface SettingsStore {
    suspend fun read(): Settings
    suspend fun save(settings: Settings)
}

/** The settings, in storage that can be read before the first unlock, because a ringing alarm needs them. */
internal class DeviceSettings(context: Context) : SettingsStore {
    // DataStore's own delegate would go back to the storage that stays locked.
    private val preferences: DataStore<Preferences> = context.createDeviceProtectedStorageContext().let { storage ->
        PreferenceDataStoreFactory.create { storage.preferencesDataStoreFile("settings") }
    }

    val settings: Flow<Settings> = preferences.data.map(Preferences::toSettings)

    override suspend fun read(): Settings = settings.first()

    override suspend fun save(settings: Settings) {
        preferences.edit { values -> values.put(settings) }
    }
}
