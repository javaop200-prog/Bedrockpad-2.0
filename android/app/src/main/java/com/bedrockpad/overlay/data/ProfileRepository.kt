package com.bedrockpad.overlay.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bedrockpad.overlay.model.ControlJsonSerializer
import com.bedrockpad.overlay.model.ControlProfile
import com.bedrockpad.overlay.model.DefaultProfiles
import com.bedrockpad.overlay.model.GlobalSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import java.util.UUID

private val Context.bedrockDataStore: DataStore<Preferences> by preferencesDataStore(name = "bedrockpad_store")

class ProfileRepository(private val context: Context) {
    private object Keys {
        val PROFILES_JSON = stringPreferencesKey("profiles_json")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val SETTINGS_JSON = stringPreferencesKey("settings_json")
    }

    val profilesFlow: Flow<List<ControlProfile>> = context.bedrockDataStore.data.map { prefs ->
        val raw = prefs[Keys.PROFILES_JSON]
        if (raw.isNullOrBlank()) {
            DefaultProfiles.presets()
        } else {
            runCatching {
                ControlJsonSerializer.json.decodeFromString<List<ControlProfile>>(raw)
            }.getOrElse { DefaultProfiles.presets() }
        }
    }

    val activeProfileIdFlow: Flow<String> = context.bedrockDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_PROFILE_ID] ?: DefaultProfiles.presets().first().id
    }

    val settingsFlow: Flow<GlobalSettings> = context.bedrockDataStore.data.map { prefs ->
        val raw = prefs[Keys.SETTINGS_JSON]
        if (raw.isNullOrBlank()) {
            GlobalSettings()
        } else {
            runCatching {
                ControlJsonSerializer.json.decodeFromString<GlobalSettings>(raw)
            }.getOrElse { GlobalSettings() }
        }
    }

    suspend fun saveProfiles(profiles: List<ControlProfile>) {
        context.bedrockDataStore.edit { prefs ->
            prefs[Keys.PROFILES_JSON] = ControlJsonSerializer.json.encodeToString(profiles)
        }
    }

    suspend fun setActiveProfileId(id: String) {
        context.bedrockDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = id
        }
    }

    suspend fun saveSettings(settings: GlobalSettings) {
        context.bedrockDataStore.edit { prefs ->
            prefs[Keys.SETTINGS_JSON] = ControlJsonSerializer.json.encodeToString(settings)
        }
    }

    suspend fun createProfile(name: String): ControlProfile {
        val current = profilesFlow.first()
        val created = ControlProfile(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Custom Layout" },
            description = "User created layout",
            buttons = DefaultProfiles.presets().first().buttons
        )
        saveProfiles(current + created)
        setActiveProfileId(created.id)
        return created
    }

    suspend fun duplicateProfile(sourceId: String): ControlProfile? {
        val current = profilesFlow.first()
        val source = current.find { it.id == sourceId } ?: return null
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            name = "${source.name} Copy",
            updatedAtEpochMs = System.currentTimeMillis()
        )
        saveProfiles(current + copy)
        setActiveProfileId(copy.id)
        return copy
    }

    suspend fun updateProfile(updated: ControlProfile) {
        val current = profilesFlow.first()
        val next = current.map { if (it.id == updated.id) updated.copy(updatedAtEpochMs = System.currentTimeMillis()) else it }
        saveProfiles(next)
    }

    suspend fun deleteProfile(profileId: String) {
        val current = profilesFlow.first()
        if (current.size <= 1) return
        val next = current.filterNot { it.id == profileId }
        saveProfiles(next)
        if (activeProfileIdFlow.first() == profileId) {
            setActiveProfileId(next.first().id)
        }
    }

    suspend fun importProfileJson(rawJson: String): Result<ControlProfile> = runCatching {
        val imported = ControlJsonSerializer.importProfile(rawJson)
        val current = profilesFlow.first()
        saveProfiles(current + imported)
        setActiveProfileId(imported.id)
        imported
    }
}
