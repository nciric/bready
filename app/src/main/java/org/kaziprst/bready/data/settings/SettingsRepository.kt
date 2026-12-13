package org.kaziprst.bready.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.kaziprst.bready.data.backup.SharePreferences

class SettingsRepository(
    context: Context,
    legacySharePreferences: SharePreferences
) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(loadInitial(legacySharePreferences))
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadInitial(legacySharePreferences: SharePreferences): AppSettings {
        val storedName = if (prefs.contains(KEY_SHAREABLE_NAME)) {
            prefs.getString(KEY_SHAREABLE_NAME, "").orEmpty()
        } else {
            val migrated = legacySharePreferences.getSenderName()
            if (migrated.isNotEmpty()) {
                prefs.edit().putString(KEY_SHAREABLE_NAME, migrated).apply()
            }
            migrated
        }

        val shareByDefault = prefs.getBoolean(KEY_SHARE_NAME_BY_DEFAULT, true)
        val weightUnit = parseEnum(
            prefs.getString(KEY_WEIGHT_UNIT, null),
            WeightUnit.GRAMS
        )
        val ambientTempUnit = parseEnum(
            prefs.getString(KEY_AMBIENT_TEMP_UNIT, null),
            TemperatureUnit.AS_WRITTEN
        )
        val ovenTempUnit = parseEnum(
            prefs.getString(KEY_OVEN_TEMP_UNIT, null),
            TemperatureUnit.AS_WRITTEN
        )

        return AppSettings(
            shareableName = storedName,
            shareNameByDefault = shareByDefault,
            weightUnit = weightUnit,
            ambientTempUnit = ambientTempUnit,
            ovenTempUnit = ovenTempUnit
        )
    }

    fun updateShareableName(name: String) {
        val cleaned = name.trim()
        prefs.edit().putString(KEY_SHAREABLE_NAME, cleaned).apply()
        _settings.update { it.copy(shareableName = cleaned) }
    }

    fun updateShareNameByDefault(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHARE_NAME_BY_DEFAULT, enabled).apply()
        _settings.update { it.copy(shareNameByDefault = enabled) }
    }

    fun updateWeightUnit(unit: WeightUnit) {
        prefs.edit().putString(KEY_WEIGHT_UNIT, unit.name).apply()
        _settings.update { it.copy(weightUnit = unit) }
    }

    fun updateAmbientTempUnit(unit: TemperatureUnit) {
        prefs.edit().putString(KEY_AMBIENT_TEMP_UNIT, unit.name).apply()
        _settings.update { it.copy(ambientTempUnit = unit) }
    }

    fun updateOvenTempUnit(unit: TemperatureUnit) {
        prefs.edit().putString(KEY_OVEN_TEMP_UNIT, unit.name).apply()
        _settings.update { it.copy(ovenTempUnit = unit) }
    }

    /**
     * Called when the user shares a recipe and enters a name in the Share dialog.
     * Preserves the user's shareNameByDefault preference while updating shareableName
     * only if they provided a non-blank name and currently have no saved name (or when
     * shareNameByDefault is enabled).
     */
    fun rememberNameFromShareDialog(enteredName: String) {
        val cleaned = enteredName.trim()
        val current = _settings.value
        if (cleaned.isNotEmpty() && (current.shareNameByDefault || current.shareableName.isBlank())) {
            updateShareableName(cleaned)
        }
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    companion object {
        private const val PREFS_NAME = "bready_app_settings"
        private const val KEY_SHAREABLE_NAME = "shareable_name"
        private const val KEY_SHARE_NAME_BY_DEFAULT = "share_name_by_default"
        private const val KEY_WEIGHT_UNIT = "weight_unit"
        private const val KEY_AMBIENT_TEMP_UNIT = "ambient_temp_unit"
        private const val KEY_OVEN_TEMP_UNIT = "oven_temp_unit"
    }
}
