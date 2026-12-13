package org.kaziprst.bready.domain

import org.kaziprst.bready.data.settings.TemperatureUnit
import org.kaziprst.bready.data.settings.WeightUnit
import kotlin.math.max
import kotlin.math.round

data class FormattedIngredientAmount(
    val primaryText: String,
    val exactGramsHint: String? = null
)

object UnitFormatter {

    /**
     * Physical baking boundary separating ambient/dough/fridge temps (< 100°C / 212°F)
     * from oven baking temps (>= 100°C / 212°F).
     */
    const val OVEN_THRESHOLD_CELSIUS = 100.0

    // Standard US kitchen densities in grams per US cup (1 cup = 16 tbsp = 48 tsp)
    private const val GRAMS_PER_CUP_FLOUR = 120.0
    private const val GRAMS_PER_CUP_WATER = 237.0
    private const val GRAMS_PER_CUP_OIL = 216.0
    private const val GRAMS_PER_CUP_STARTER = 227.0
    private const val GRAMS_PER_CUP_SALT = 288.0      // 18g/tbsp, 6g/tsp
    private const val GRAMS_PER_CUP_YEAST = 148.8     // 9.3g/tbsp, 3.1g/tsp
    private const val GRAMS_PER_CUP_SUGAR = 200.0
    private const val GRAMS_PER_CUP_BUTTER = 227.0
    private const val GRAMS_PER_CUP_HONEY = 340.0

    private val DEFAULT_RENDERER: LocaleUnitRenderer = FallbackUnitRenderer()

    private val NON_LETTER_REGEX = Regex("""[^\p{L}]+""")

    private val FLOUR_WORDS = setOf(
        "flour", "mehl", "farine", "farina", "făină", "faina", "брашно", "brasno"
    )
    private val FLOUR_STEMS = listOf("mehl", "flour", "брашн")

    private val STARTER_WORDS = setOf(
        "starter", "levain", "sourdough", "maia", "anstellgut", "стартер"
    )
    private val STARTER_PHRASES = listOf("lievito madre", "pasta madre", "кисело тест", "sauerteig")

    private val YEAST_WORDS = setOf(
        "yeast", "hefe", "levure", "lievito", "drojdie", "квасац", "kvasac"
    )
    private val BUTTER_WORDS = setOf(
        "butter", "beurre", "burro", "unt", "путер", "puter", "маслац", "maslac"
    )
    private val SALT_WORDS = setOf(
        "salt", "salz", "sel", "sale", "sare", "со", "соли", "so"
    )
    private val SALT_STEMS = listOf("salz") // e.g. Meersalz
    private val OIL_WORDS = setOf(
        "oil", "öl", "huile", "olio", "ulei", "уље", "ulje"
    )
    private val OIL_STEMS = listOf("olivenöl", "speiseöl")
    private val WATER_WORDS = setOf(
        "water", "wasser", "eau", "acqua", "apă", "apa", "вода", "voda", "воде",
        "milk", "milch", "lait", "latte", "lapte", "млеко", "mleko"
    )
    private val HONEY_WORDS = setOf(
        "honey", "honig", "miel", "miele", "miere", "мед", "med", "syrup", "molasses"
    )
    private val SUGAR_WORDS = setOf(
        "sugar", "zucker", "sucre", "zucchero", "zahăr", "zahar", "шећер", "secer"
    )

    private val RANGE_PARSE_REGEX = Regex(
        """(-?\d+(?:[.,]\d+)?)(?:\s*°?\s*([–-])\s*(-?\d+(?:[.,]\d+)?))?"""
    )

    /**
     * Combined single-pass regex matching:
     * 1) Dual parenthetical temperatures: e.g. `500°F (260°C)`, `500°F (~260°C)`, `-18°C (0°F)`
     * 2) Dual slash temperatures: e.g. `500–550°F / 260–290°C`, `500°F / ~260°C`
     * 3) Standalone temperatures or ranges: e.g. `19–21°C`, `19°–21°C`, `~4°C`, `20,5°C`, `430–450°C`, `450°f`
     *
     * Guarded with negative lookbehinds so hyphen-joined ranges like `220°C-240°C` do not treat
     * the connecting hyphen as a minus sign on the second temperature, and European decimals like
     * `20,5°C` are parsed as one number.
     */
    private val TEMP_REGEX = Regex(
        pattern = buildString {
            val leadNum = """(?:(?<![\p{L}\d.,°])-)?(?<![\d.,])\d+(?:[.,]\d+)?"""
            val secondNum = """-?\d+(?:[.,]\d+)?"""
            val range = """$leadNum(?:\s*°?\s*[–-]\s*$secondNum)?"""
            val optApprox = """(?:[~≈]\s*)?"""
            // Group 1..4: dual parenthetical
            append("""($range)\s*°\s*([CFcf])\s*\(\s*$optApprox($range)\s*°\s*([CFcf])\s*\)""")
            append("|")
            // Group 5..8: dual slash
            append("""($range)\s*°\s*([CFcf])\s*/\s*$optApprox($range)\s*°\s*([CFcf])""")
            append("|")
            // Group 9..12: standalone single or range (optionally with ° on first value)
            append("""($leadNum)(?:\s*°?\s*([–-])\s*($secondNum))?\s*°\s*([CFcf])\b""")
        }
    )

    fun formatGrams(
        grams: Double,
        renderer: LocaleUnitRenderer = DEFAULT_RENDERER
    ): String {
        val rounded = BakerMath.roundScaledWeight(grams)
        val maxFractionDigits = if (rounded < 20.0) 1 else 0
        return renderer.formatMeasure(rounded, BreadyMeasureUnit.GRAM, maxFractionDigits)
    }

    fun formatIngredientAmount(
        grams: Double,
        ingredientName: String,
        isFlour: Boolean,
        weightUnit: WeightUnit,
        renderer: LocaleUnitRenderer = DEFAULT_RENDERER
    ): FormattedIngredientAmount {
        val exactGramsText = formatGrams(grams, renderer)
        if (weightUnit == WeightUnit.GRAMS || grams <= 0.0) {
            return FormattedIngredientAmount(primaryText = exactGramsText)
        }

        val gramsPerCup = estimateGramsPerCup(ingredientName, isFlour)
            ?: return FormattedIngredientAmount(primaryText = exactGramsText)

        val volumeText = formatGramsAsKitchenVolume(grams, gramsPerCup, renderer)
        return FormattedIngredientAmount(
            primaryText = "~$volumeText",
            exactGramsHint = exactGramsText
        )
    }

    fun estimateGramsPerCup(ingredientName: String, isFlour: Boolean): Double? {
        if (isFlour) return GRAMS_PER_CUP_FLOUR
        val lower = ingredientName.trim().lowercase()
        val tokens = NON_LETTER_REGEX.split(lower)
            .filter { it.isNotEmpty() }
            .toSet()

        return when {
            tokens.any { it in FLOUR_WORDS } || FLOUR_STEMS.any { lower.contains(it) } ->
                GRAMS_PER_CUP_FLOUR
            tokens.any { it in STARTER_WORDS } || STARTER_PHRASES.any { lower.contains(it) } ->
                GRAMS_PER_CUP_STARTER
            tokens.any { it in YEAST_WORDS } ->
                GRAMS_PER_CUP_YEAST
            // Check butter before salt so "Salted Butter", "Gesalzene Butter", "Beurre demi-sel" resolve to butter
            tokens.any { it in BUTTER_WORDS } ->
                GRAMS_PER_CUP_BUTTER
            (tokens.any { it in SALT_WORDS } || SALT_STEMS.any { lower.contains(it) }) &&
                !tokens.contains("unsalted") ->
                GRAMS_PER_CUP_SALT
            tokens.any { it in OIL_WORDS } || OIL_STEMS.any { lower.contains(it) } ->
                GRAMS_PER_CUP_OIL
            tokens.any { it in WATER_WORDS } ->
                GRAMS_PER_CUP_WATER
            tokens.any { it in HONEY_WORDS } ->
                GRAMS_PER_CUP_HONEY
            tokens.any { it in SUGAR_WORDS } ->
                GRAMS_PER_CUP_SUGAR
            else -> null
        }
    }

    fun formatGramsAsKitchenVolume(
        grams: Double,
        gramsPerCup: Double,
        renderer: LocaleUnitRenderer = DEFAULT_RENDERER
    ): String {
        require(gramsPerCup > 0.0) { "gramsPerCup must be positive" }
        if (grams <= 0.0) {
            return renderer.formatMeasure(0.0, BreadyMeasureUnit.TEASPOON, maxFractionDigits = 0)
        }

        val cups = grams / gramsPerCup
        val tbsp = cups * 16.0
        val tsp = cups * 48.0

        return when {
            cups >= 0.25 -> {
                val snapped = roundToQuarter(cups)
                renderer.formatMeasure(snapped, BreadyMeasureUnit.CUP, maxFractionDigits = 2)
            }

            tbsp >= 1.0 -> {
                val snapped = roundToQuarter(tbsp)
                renderer.formatMeasure(snapped, BreadyMeasureUnit.TABLESPOON, maxFractionDigits = 2)
            }

            else -> {
                val snapped = if (tsp < 0.2) 0.125 else roundToQuarter(tsp)
                val maxDigits = if (snapped == 0.125) 3 else 2
                renderer.formatMeasure(snapped, BreadyMeasureUnit.TEASPOON, maxFractionDigits = maxDigits)
            }
        }
    }

    fun formatTemperatureText(
        rawText: String,
        ambientTempUnit: TemperatureUnit,
        ovenTempUnit: TemperatureUnit,
        renderer: LocaleUnitRenderer = DEFAULT_RENDERER
    ): String {
        if (rawText.isEmpty()) return rawText
        if (ambientTempUnit == TemperatureUnit.AS_WRITTEN && ovenTempUnit == TemperatureUnit.AS_WRITTEN) {
            return rawText
        }

        return TEMP_REGEX.replace(rawText) { match ->
            // Case 1: Dual parenthetical e.g. 500°F (260°C)
            val p1 = match.groups[1]?.value
            if (p1 != null) {
                val u1 = match.groups[2]!!.value.uppercase()
                val p2 = match.groups[3]!!.value
                val u2 = match.groups[4]!!.value.uppercase()
                resolveDualTemperature(
                    original = match.value,
                    expr1 = p1,
                    unit1 = u1,
                    expr2 = p2,
                    unit2 = u2,
                    ambientTempUnit = ambientTempUnit,
                    ovenTempUnit = ovenTempUnit,
                    renderer = renderer
                )
            } else {
                // Case 2: Dual slash e.g. 500–550°F / 260–290°C
                val s1 = match.groups[5]?.value
                if (s1 != null) {
                    val u1 = match.groups[6]!!.value.uppercase()
                    val s2 = match.groups[7]!!.value
                    val u2 = match.groups[8]!!.value.uppercase()
                    resolveDualTemperature(
                        original = match.value,
                        expr1 = s1,
                        unit1 = u1,
                        expr2 = s2,
                        unit2 = u2,
                        ambientTempUnit = ambientTempUnit,
                        ovenTempUnit = ovenTempUnit,
                        renderer = renderer
                    )
                } else {
                    // Case 3: Standalone single value or range
                    val v1 = parseLocalizedDouble(match.groups[9]!!.value)
                    val dash = match.groups[10]?.value
                    val v2 = match.groups[11]?.value?.let(::parseLocalizedDouble)
                    val unit = match.groups[12]!!.value.uppercase()
                    resolveStandaloneTemperature(
                        original = match.value,
                        v1 = v1,
                        dash = dash,
                        v2 = v2,
                        unit = unit,
                        ambientTempUnit = ambientTempUnit,
                        ovenTempUnit = ovenTempUnit,
                        renderer = renderer
                    )
                }
            }
        }
    }

    private fun resolveDualTemperature(
        original: String,
        expr1: String,
        unit1: String,
        expr2: String,
        unit2: String,
        ambientTempUnit: TemperatureUnit,
        ovenTempUnit: TemperatureUnit,
        renderer: LocaleUnitRenderer
    ): String {
        if (unit1 == unit2) return original
        val celsiusExpr = if (unit1 == "C") expr1 else expr2
        val fahrenheitExpr = if (unit1 == "F") expr1 else expr2
        val refCelsius = maxValueInRange(celsiusExpr)
        val targetUnit = if (refCelsius >= OVEN_THRESHOLD_CELSIUS) ovenTempUnit else ambientTempUnit

        return when (targetUnit) {
            TemperatureUnit.AS_WRITTEN -> original
            TemperatureUnit.CELSIUS -> formatTempExpression(celsiusExpr, BreadyMeasureUnit.CELSIUS, renderer)
            TemperatureUnit.FAHRENHEIT -> formatTempExpression(fahrenheitExpr, BreadyMeasureUnit.FAHRENHEIT, renderer)
        }
    }

    private fun formatTempExpression(
        expr: String,
        unit: BreadyMeasureUnit,
        renderer: LocaleUnitRenderer
    ): String {
        val parsed = RANGE_PARSE_REGEX.matchEntire(expr.trim()) ?: return expr.trim()
        val first = round(parseLocalizedDouble(parsed.groupValues[1])).toInt()
        val secondRaw = parsed.groupValues[3]
        if (secondRaw.isNotEmpty()) {
            val second = round(parseLocalizedDouble(secondRaw)).toInt()
            if (first == second) {
                return renderer.formatTemperature(first, unit)
            }
            val dash = parsed.groupValues[2].ifEmpty { "–" }
            return renderer.formatTemperatureRange(first, second, unit, dash)
        }
        return renderer.formatTemperature(first, unit)
    }

    private fun resolveStandaloneTemperature(
        original: String,
        v1: Double,
        dash: String?,
        v2: Double?,
        unit: String,
        ambientTempUnit: TemperatureUnit,
        ovenTempUnit: TemperatureUnit,
        renderer: LocaleUnitRenderer
    ): String {
        val v1C = if (unit == "C") v1 else fahrenheitToCelsius(v1)
        val v2C = v2?.let { if (unit == "C") it else fahrenheitToCelsius(it) }
        val refCelsius = if (v2C != null) max(v1C, v2C) else v1C
        val isOven = refCelsius >= OVEN_THRESHOLD_CELSIUS
        val targetUnit = if (isOven) ovenTempUnit else ambientTempUnit

        if (targetUnit == TemperatureUnit.AS_WRITTEN) return original

        val measureUnit = if (targetUnit == TemperatureUnit.CELSIUS) {
            BreadyMeasureUnit.CELSIUS
        } else {
            BreadyMeasureUnit.FAHRENHEIT
        }

        val alreadyInTarget = (targetUnit == TemperatureUnit.CELSIUS && unit == "C") ||
            (targetUnit == TemperatureUnit.FAHRENHEIT && unit == "F")

        val out1 = if (alreadyInTarget) round(v1).toInt() else convertSingle(v1, unit, targetUnit, isOven)
        if (v2 != null && dash != null) {
            val out2 = if (alreadyInTarget) round(v2).toInt() else convertSingle(v2, unit, targetUnit, isOven)
            return if (out1 == out2) {
                renderer.formatTemperature(out1, measureUnit)
            } else {
                renderer.formatTemperatureRange(out1, out2, measureUnit, dash)
            }
        }
        return renderer.formatTemperature(out1, measureUnit)
    }

    private fun convertSingle(
        value: Double,
        fromUnit: String,
        toUnit: TemperatureUnit,
        isOven: Boolean
    ): Int {
        val raw = when {
            fromUnit == "C" && toUnit == TemperatureUnit.FAHRENHEIT -> celsiusToFahrenheit(value)
            fromUnit == "F" && toUnit == TemperatureUnit.CELSIUS -> fahrenheitToCelsius(value)
            else -> value
        }
        return if (isOven) {
            (round(raw / 5.0) * 5.0).toInt()
        } else {
            round(raw).toInt()
        }
    }

    private fun celsiusToFahrenheit(c: Double): Double = c * 9.0 / 5.0 + 32.0

    private fun fahrenheitToCelsius(f: Double): Double = (f - 32.0) * 5.0 / 9.0

    private fun roundToQuarter(value: Double): Double = round(value * 4.0) / 4.0

    private fun parseLocalizedDouble(raw: String): Double =
        raw.trim().replace(',', '.').toDouble()

    private fun maxValueInRange(expr: String): Double {
        val parsed = RANGE_PARSE_REGEX.matchEntire(expr.trim()) ?: return 0.0
        val first = parseLocalizedDouble(parsed.groupValues[1])
        val secondRaw = parsed.groupValues[3]
        return if (secondRaw.isNotEmpty()) {
            max(first, parseLocalizedDouble(secondRaw))
        } else {
            first
        }
    }
}
