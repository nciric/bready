package org.kaziprst.bready.domain

import android.icu.number.LocalizedNumberFormatter
import android.icu.number.LocalizedNumberRangeFormatter
import android.icu.number.NumberFormatter
import android.icu.number.NumberRangeFormatter
import android.icu.number.Precision
import android.icu.text.MeasureFormat
import android.icu.text.NumberFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.os.Build
import androidx.annotation.RequiresApi
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Native Android ICU unit renderer (`android.icu.*`, built into Android since API 24).
 * Uses cached [NumberFormatter] / [NumberRangeFormatter] instances on API 30+ via [Api30Helper]
 * and falls back to [MeasureFormat] on API 24–29 for localized unit names, plural rules, spacing,
 * and decimal separators.
 */
class AndroidIcuUnitRenderer(
    private val locale: Locale = Locale.getDefault()
) : LocaleUnitRenderer {

    private val api30Helper: Api30Helper? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Api30Helper(locale)
    } else {
        null
    }

    override fun formatMeasure(
        value: Double,
        unit: BreadyMeasureUnit,
        maxFractionDigits: Int
    ): String {
        val icuUnit = unit.toIcuUnit()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return requireNotNull(api30Helper).formatMeasure(value, icuUnit, maxFractionDigits)
        }

        val numberFormat = NumberFormat.getNumberInstance(locale).apply {
            isGroupingUsed = false
            minimumFractionDigits = 0
            maximumFractionDigits = maxFractionDigits
        }
        val measureFormat = MeasureFormat.getInstance(
            locale,
            MeasureFormat.FormatWidth.SHORT,
            numberFormat
        )
        return measureFormat.format(Measure(value, icuUnit))
    }

    override fun formatTemperature(value: Int, unit: BreadyMeasureUnit): String {
        val icuUnit = unit.toIcuUnit()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return requireNotNull(api30Helper).formatTemperature(value, icuUnit)
        }

        val numberFormat = NumberFormat.getIntegerInstance(locale).apply {
            isGroupingUsed = false
        }
        val measureFormat = MeasureFormat.getInstance(
            locale,
            MeasureFormat.FormatWidth.SHORT,
            numberFormat
        )
        return measureFormat.format(Measure(value, icuUnit))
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
        val icuUnit = unit.toIcuUnit()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return requireNotNull(api30Helper).formatTemperatureRange(first, second, icuUnit)
        }

        val intFormat = NumberFormat.getIntegerInstance(locale).apply {
            isGroupingUsed = false
        }
        val firstStr = intFormat.format(first)
        val secondWithUnit = formatTemperature(second, unit)
        return "$firstStr$dash$secondWithUnit"
    }

    private fun BreadyMeasureUnit.toIcuUnit(): MeasureUnit = when (this) {
        BreadyMeasureUnit.GRAM -> MeasureUnit.GRAM
        BreadyMeasureUnit.CUP -> MeasureUnit.CUP
        BreadyMeasureUnit.TABLESPOON -> MeasureUnit.TABLESPOON
        BreadyMeasureUnit.TEASPOON -> MeasureUnit.TEASPOON
        BreadyMeasureUnit.CELSIUS -> MeasureUnit.CELSIUS
        BreadyMeasureUnit.FAHRENHEIT -> MeasureUnit.FAHRENHEIT
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private class Api30Helper(private val locale: Locale) {
        private val measureFormatters = ConcurrentHashMap<Pair<MeasureUnit, Int>, LocalizedNumberFormatter>()
        private val tempFormatters = ConcurrentHashMap<MeasureUnit, LocalizedNumberFormatter>()
        private val tempRangeFormatters = ConcurrentHashMap<MeasureUnit, LocalizedNumberRangeFormatter>()

        fun formatMeasure(value: Double, icuUnit: MeasureUnit, maxFractionDigits: Int): String {
            val formatter = measureFormatters.getOrPut(icuUnit to maxFractionDigits) {
                NumberFormatter.withLocale(locale)
                    .unit(icuUnit)
                    .unitWidth(NumberFormatter.UnitWidth.SHORT)
                    .grouping(NumberFormatter.GroupingStrategy.OFF)
                    .precision(Precision.maxFraction(maxFractionDigits))
            }
            return formatter.format(value).toString()
        }

        fun formatTemperature(value: Int, icuUnit: MeasureUnit): String {
            val formatter = tempFormatters.getOrPut(icuUnit) {
                NumberFormatter.withLocale(locale)
                    .unit(icuUnit)
                    .unitWidth(NumberFormatter.UnitWidth.SHORT)
                    .grouping(NumberFormatter.GroupingStrategy.OFF)
                    .precision(Precision.integer())
            }
            return formatter.format(value).toString()
        }

        fun formatTemperatureRange(first: Int, second: Int, icuUnit: MeasureUnit): String {
            val formatter = tempRangeFormatters.getOrPut(icuUnit) {
                NumberRangeFormatter.withLocale(locale)
                    .identityFallback(NumberRangeFormatter.RangeIdentityFallback.SINGLE_VALUE)
                    .numberFormatterBoth(
                        NumberFormatter.with()
                            .unit(icuUnit)
                            .unitWidth(NumberFormatter.UnitWidth.SHORT)
                            .grouping(NumberFormatter.GroupingStrategy.OFF)
                            .precision(Precision.integer())
                    )
            }
            return formatter.formatRange(first, second).toString()
        }
    }
}
