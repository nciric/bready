package org.kaziprst.bready.domain

import org.kaziprst.bready.data.local.entity.Ingredient
import java.util.Locale
import kotlin.math.round

object BakerMath {

    fun totalFlourWeight(ingredients: List<Ingredient>): Double {
        return ingredients
            .filter { it.isFlour && it.weightGrams > 0.0 }
            .sumOf { it.weightGrams }
    }

    fun totalFlourWeightFromWeights(items: List<Pair<Double, Boolean>>): Double {
        return items
            .filter { (weight, isFlour) -> isFlour && weight > 0.0 }
            .sumOf { (weight, _) -> weight }
    }

    /**
     * Returns baker's percentage relative to total flour weight, or null if total flour weight <= 0.
     */
    fun bakersPercentage(weightGrams: Double, totalFlourWeight: Double): Double? {
        if (totalFlourWeight <= 0.0) return null
        return (weightGrams.coerceAtLeast(0.0) / totalFlourWeight) * 100.0
    }

    fun baseTotalDoughWeight(ingredients: List<Ingredient>): Double {
        return ingredients.sumOf { it.weightGrams.coerceAtLeast(0.0) }
    }

    fun scaleFactor(targetDoughWeight: Double, baseTotalWeight: Double): Double {
        if (baseTotalWeight <= 0.0) return 1.0
        if (targetDoughWeight <= 0.0) return 0.0
        return targetDoughWeight / baseTotalWeight
    }

    fun scaledWeight(weightGrams: Double, scaleFactor: Double): Double {
        return (weightGrams.coerceAtLeast(0.0) * scaleFactor.coerceAtLeast(0.0))
    }

    /**
     * Rounds to nearest 0.1g for weights under 20g (e.g., salt, yeast),
     * and to the nearest whole gram for weights >= 20g.
     */
    fun roundScaledWeight(scaledGrams: Double): Double {
        val safe = scaledGrams.coerceAtLeast(0.0)
        return if (safe < 20.0) {
            round(safe * 10.0) / 10.0
        } else {
            round(safe)
        }
    }

    fun formatWeightGrams(grams: Double): String {
        val rounded = roundScaledWeight(grams)
        return if (rounded < 20.0) {
            if (rounded % 1.0 == 0.0) {
                String.format(Locale.US, "%.1f", rounded)
            } else {
                String.format(Locale.US, "%.1f", rounded)
            }
        } else {
            String.format(Locale.US, "%.0f", rounded)
        }
    }

    fun formatPercentage(percentage: Double?): String? {
        if (percentage == null || percentage.isNaN() || percentage.isInfinite()) return null
        return String.format(Locale.US, "%.1f%%", percentage)
    }
}
