package org.kaziprst.bready.data.settings

enum class WeightUnit {
    GRAMS,
    KITCHEN_VOLUME
}

enum class TemperatureUnit {
    AS_WRITTEN,
    CELSIUS,
    FAHRENHEIT
}

data class AppSettings(
    val shareableName: String = "",
    val shareNameByDefault: Boolean = true,
    val weightUnit: WeightUnit = WeightUnit.GRAMS,
    val ambientTempUnit: TemperatureUnit = TemperatureUnit.AS_WRITTEN,
    val ovenTempUnit: TemperatureUnit = TemperatureUnit.AS_WRITTEN
) {
    val defaultShareSenderName: String
        get() = if (shareNameByDefault) shareableName.trim() else ""
}
