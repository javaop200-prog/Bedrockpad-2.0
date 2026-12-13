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

    private fun sanitizeButton(btn: com.bedrockpad.overlay.model.ControlButtonData): com.bedrockpad.overlay.model.ControlButtonData {
        val safeW = btn.widthDp.takeIf { it.isFinite() }?.coerceIn(20f, 280f) ?: 58f
        val safeH = btn.heightDp.takeIf { it.isFinite() }?.coerceIn(20f, 280f) ?: 56f
        val safeX = btn.xFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.98f) ?: 0.5f
        val safeY = btn.yFraction.takeIf { it.isFinite() }?.coerceIn(0f, 0.98f) ?: 0.5f
        val safeOpacity = btn.bgOpacity.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.52f
        val safeCorner = btn.cornerRadiusDp.takeIf { it.isFinite() }?.coerceIn(0f, 999f) ?: 2f
        val safeStroke = btn.strokeWidthDp.takeIf { it.isFinite() }?.coerceIn(0f, 8f) ?: 1f
        val safeTapX = btn.tapXFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
        val safeTapY = btn.tapYFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
        val cleanedChildren = btn.drawerButtons
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
            .map { sanitizeButton(it) }
        return btn.copy(
            xFraction = safeX,
            yFraction = safeY,
            widthDp = safeW,
            heightDp = safeH,
            bgOpacity = safeOpacity,
            cornerRadiusDp = safeCorner,
            strokeWidthDp = safeStroke,
            tapXFraction = safeTapX,
            tapYFraction = safeTapY,
            drawerButtons = cleanedChildren
        )
    }

    private fun sanitizeProfiles(list: List<ControlProfile>): List<ControlProfile> {
        val cleaned = list
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
            .map { profile ->
                profile.copy(
                    buttons = profile.buttons
                        .filter { it.id.isNotBlank() }
                        .distinctBy { it.id }
                        .map { sanitizeButton(it) }
                )
            }
        return cleaned.ifEmpty { DefaultProfiles.presets() }
    }

    val profilesFlow: Flow<List<ControlProfile>> = context.bedrockDataStore.data.map { prefs ->
        val raw = prefs[Keys.PROFILES_JSON]
        if (raw.isNullOrBlank()) {
            DefaultProfiles.presets()
        } else {
            runCatching {
                sanitizeProfiles(ControlJsonSerializer.json.decodeFromString<List<ControlProfile>>(raw))
            }.getOrElse { DefaultProfiles.presets() }
        }
    }

    val activeProfileIdFlow: Flow<String> = context.bedrockDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_PROFILE_ID]?.takeIf { it.isNotBlank() } ?: DefaultProfiles.presets().first().id
    }

    private fun sanitizeSettings(settings: GlobalSettings): GlobalSettings {
        val cleanedApps = settings.selectedApps
            .mapNotNull { app ->
                val pkg = app.packageName.trim()
                if (pkg.isBlank()) null else app.copy(packageName = pkg, label = app.label.trim().ifBlank { pkg })
            }
            .distinctBy { it.packageName }
        return settings.copy(
            cameraSensitivity = settings.cameraSensitivity.takeIf { it.isFinite() }?.coerceIn(0.1f, 5.0f) ?: 1.0f,
            axisMultiplierX = settings.axisMultiplierX.takeIf { it.isFinite() }?.coerceIn(0.3f, 2.5f) ?: 1.0f,
            axisMultiplierY = settings.axisMultiplierY.takeIf { it.isFinite() }?.coerceIn(0.3f, 2.5f) ?: 1.0f,
            swipeThresholdDp = settings.swipeThresholdDp.takeIf { it.isFinite() }?.coerceIn(4f, 36f) ?: 12f,
            virtualCursorSpeed = settings.virtualCursorSpeed.takeIf { it.isFinite() }?.coerceIn(0.5f, 3.5f) ?: 1.4f,
            virtualCursorSizeDp = settings.virtualCursorSizeDp.takeIf { it.isFinite() }?.coerceIn(14f, 42f) ?: 24f,
            selectedApps = cleanedApps,
            activeAppPackage = settings.activeAppPackage.trim()
        )
    }

    val settingsFlow: Flow<GlobalSettings> = context.bedrockDataStore.data.map { prefs ->
        val raw = prefs[Keys.SETTINGS_JSON]
        if (raw.isNullOrBlank()) {
            GlobalSettings()
        } else {
            runCatching {
                sanitizeSettings(ControlJsonSerializer.json.decodeFromString<GlobalSettings>(raw))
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
        val cleaned = sanitizeSettings(settings)
        context.bedrockDataStore.edit { prefs ->
            prefs[Keys.SETTINGS_JSON] = ControlJsonSerializer.json.encodeToString(cleaned)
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
