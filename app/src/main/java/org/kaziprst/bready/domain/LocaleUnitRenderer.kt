package org.kaziprst.bready.domain

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.round

enum class BreadyMeasureUnit {
    GRAM,
    CUP,
    TABLESPOON,
    TEASPOON,
    CELSIUS,
    FAHRENHEIT
}

/**
 * Locale-aware unit & number renderer abstraction.
 * Production Android code uses [AndroidIcuUnitRenderer] backed by `android.icu.*` (API 24+);
 * local JVM unit tests fall back to [FallbackUnitRenderer] without requiring Robolectric.
 */
interface LocaleUnitRenderer {
    fun formatMeasure(
        value: Double,
        unit: BreadyMeasureUnit,
        maxFractionDigits: Int = 1
    ): String

    fun formatTemperature(value: Int, unit: BreadyMeasureUnit): String

    fun formatTemperatureRange(
        first: Int,
        second: Int,
        unit: BreadyMeasureUnit,
        dash: String = "–"
    ): String
}

/**
 * Pure JVM fallback renderer using [java.text.NumberFormat] for unit tests and non-Android hosts.
 */
class FallbackUnitRenderer(
    private val locale: Locale = Locale.US
) : LocaleUnitRenderer {

    override fun formatMeasure(
        value: Double,
        unit: BreadyMeasureUnit,
        maxFractionDigits: Int
    ): String {
        val numberText = formatNumber(value, maxFractionDigits)
        return when (unit) {
            BreadyMeasureUnit.GRAM -> "$numberText g"
            BreadyMeasureUnit.CUP -> {
                val label = if (value == 1.0) "cup" else "cups"
                "$numberText $label"
            }
            BreadyMeasureUnit.TABLESPOON -> "$numberText tbsp"
            BreadyMeasureUnit.TEASPOON -> "$numberText tsp"
            BreadyMeasureUnit.CELSIUS -> "$numberText°C"
            BreadyMeasureUnit.FAHRENHEIT -> "$numberText°F"
        }
    }

    override fun formatTemperature(value: Int, unit: BreadyMeasureUnit): String {
        val suffix = if (unit == BreadyMeasureUnit.CELSIUS) "°C" else "°F"
        return "$value$suffix"
    }

    override fun formatTemperatureRange(
        first: Int,
        second: Int,
        unit: BreadyMeasureUnit,
        dash: String
    ): String {
        if (first == second) {
            return formatTemperature(first, unit)
        }
        val suffix = if (unit == BreadyMeasureUnit.CELSIUS) "°C" else "°F"
        return "$first$dash$second$suffix"
    }

    private fun formatNumber(value: Double, maxFractionDigits: Int): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false
            minimumFractionDigits = 0
            maximumFractionDigits = maxFractionDigits
        }
        val rounded = if (maxFractionDigits == 0) round(value) else value
        return nf.format(rounded)
    }
}
