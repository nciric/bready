package org.kaziprst.bready

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kaziprst.bready.data.backup.RecipeBackupSerializer
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.settings.TemperatureUnit
import org.kaziprst.bready.data.settings.WeightUnit
import org.kaziprst.bready.domain.BreadyMeasureUnit
import org.kaziprst.bready.domain.FallbackUnitRenderer
import org.kaziprst.bready.domain.LocaleUnitRenderer
import org.kaziprst.bready.domain.UnitFormatter
import java.io.File
import java.util.Locale

class UnitFormatterTest {

    private fun loadSeedRecipes(): List<RecipeWithDetails> {
        val rawFile = File("src/main/res/raw/seed_recipes.json")
        assertTrue("Expected seed_recipes.json at ${rawFile.absolutePath}", rawFile.exists())
        return RecipeBackupSerializer.importSeedEntries(rawFile.readText(Charsets.UTF_8))
            .map { it.recipeWithDetails }
    }

    @Test
    fun `all 6 bundled recipes convert every ingredient cleanly to kitchen volume`() {
        val recipes = loadSeedRecipes()
        assertEquals(6, recipes.size)

        for (item in recipes) {
            for (ing in item.ingredients) {
                val formatted = UnitFormatter.formatIngredientAmount(
                    grams = ing.weightGrams,
                    ingredientName = ing.name,
                    isFlour = ing.isFlour,
                    weightUnit = WeightUnit.KITCHEN_VOLUME
                )
                assertTrue(
                    "Expected volume conversion for '${ing.name}' in '${item.recipe.name}', got '${formatted.primaryText}'",
                    formatted.primaryText.startsWith("~")
                )
                assertNotNull(
                    "Expected exact gram hint for '${ing.name}'",
                    formatted.exactGramsHint
                )
            }
        }

        // Spot-check key ingredients
        assertEquals(
            "~6.25 cups",
            UnitFormatter.formatIngredientAmount(750.0, "Home-Milled Whole Wheat Flour", true, WeightUnit.KITCHEN_VOLUME).primaryText
        )
        assertEquals(
            "~5 cups",
            UnitFormatter.formatIngredientAmount(600.0, "Tipo 00 Pizza Flour", true, WeightUnit.KITCHEN_VOLUME).primaryText
        )
        assertEquals(
            "~0.5 tsp",
            UnitFormatter.formatIngredientAmount(1.5, "Instant Dry Yeast", false, WeightUnit.KITCHEN_VOLUME).primaryText
        )
        assertEquals(
            "~2.75 tsp",
            UnitFormatter.formatIngredientAmount(16.5, "Fine Sea Salt", false, WeightUnit.KITCHEN_VOLUME).primaryText
        )
        assertEquals(
            "~0.75 cups",
            UnitFormatter.formatIngredientAmount(160.0, "Active Sourdough Starter (100% hydration)", false, WeightUnit.KITCHEN_VOLUME).primaryText
        )
    }

    @Test
    fun `delegates decimal and unit rendering to LocaleUnitRenderer`() {
        val germanRenderer = FallbackUnitRenderer(Locale.GERMANY)
        val flour = UnitFormatter.formatIngredientAmount(
            grams = 750.0,
            ingredientName = "Weizenmehl",
            isFlour = true,
            weightUnit = WeightUnit.KITCHEN_VOLUME,
            renderer = germanRenderer
        )
        assertEquals("~6,25 cups", flour.primaryText)
        assertEquals("750 g", flour.exactGramsHint)

        val salt = UnitFormatter.formatIngredientAmount(
            grams = 16.5,
            ingredientName = "Salz",
            isFlour = false,
            weightUnit = WeightUnit.GRAMS,
            renderer = germanRenderer
        )
        assertEquals("16,5 g", salt.primaryText)

        // Verify custom ICU-like renderer is invoked for dual & standalone temperatures
        val customRenderer = object : LocaleUnitRenderer {
            override fun formatMeasure(value: Double, unit: BreadyMeasureUnit, maxFractionDigits: Int) = "$value $unit"
            override fun formatTemperature(value: Int, unit: BreadyMeasureUnit) =
                if (unit == BreadyMeasureUnit.CELSIUS) "$value °C" else "$value °F"
            override fun formatTemperatureRange(first: Int, second: Int, unit: BreadyMeasureUnit, dash: String) =
                if (unit == BreadyMeasureUnit.CELSIUS) "$first–$second °C" else "$first–$second °F"
        }
        val rendered = UnitFormatter.formatTemperatureText(
            rawText = "Ambient 19–21°C, oven 500°F (260°C), pizza 430–450°C.",
            ambientTempUnit = TemperatureUnit.CELSIUS,
            ovenTempUnit = TemperatureUnit.FAHRENHEIT,
            renderer = customRenderer
        )
        assertEquals("Ambient 19–21 °C, oven 500 °F, pizza 805–840 °F.", rendered)
    }

    @Test
    fun `unknown non-flour ingredient falls back cleanly to exact grams`() {
        val formatted = UnitFormatter.formatIngredientAmount(
            grams = 25.0,
            ingredientName = "Crushed Cardamom Pods",
            isFlour = false,
            weightUnit = WeightUnit.KITCHEN_VOLUME
        )
        assertEquals("25 g", formatted.primaryText)
        assertNull(formatted.exactGramsHint)
    }

    @Test
    fun `all 6 bundled recipes render cleanly with Dough C and Oven F split setting`() {
        val recipes = loadSeedRecipes()

        for (item in recipes) {
            val formattedNotes = UnitFormatter.formatTemperatureText(
                item.recipe.notes,
                ambientTempUnit = TemperatureUnit.CELSIUS,
                ovenTempUnit = TemperatureUnit.FAHRENHEIT
            )
            // No dual-unit parentheticals or oven-range Celsius should remain
            assertFalse("Unexpected dual temp in notes: $formattedNotes", formattedNotes.contains("°F ("))
            assertFalse("Unexpected oven °C in notes: $formattedNotes", formattedNotes.contains("430–450°C"))

            for (step in item.orderedSteps) {
                val formattedStep = UnitFormatter.formatTemperatureText(
                    step.notes,
                    ambientTempUnit = TemperatureUnit.CELSIUS,
                    ovenTempUnit = TemperatureUnit.FAHRENHEIT
                )
                assertFalse("Unexpected dual temp in step '${step.stageName}': $formattedStep", formattedStep.contains("°F ("))
                assertFalse("Unexpected slash dual temp in step '${step.stageName}': $formattedStep", formattedStep.contains("°F /"))
                assertFalse("Unexpected 260°C in step '${step.stageName}': $formattedStep", formattedStep.contains("260°C"))
                assertFalse("Unexpected 220°C in step '${step.stageName}': $formattedStep", formattedStep.contains("220°C"))
                assertFalse("Unexpected 430–450°C in step '${step.stageName}': $formattedStep", formattedStep.contains("430–450°C"))
            }
        }

        // Exact assertions on real bundled recipes
        val wholeWheat = recipes[0]
        assertTrue(
            UnitFormatter.formatTemperatureText(wholeWheat.recipe.notes, TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
                .contains("19–21°C")
        )
        assertTrue(
            UnitFormatter.formatTemperatureText(wholeWheat.orderedSteps[4].notes, TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
                .contains("~4°C")
        )
        assertTrue(
            UnitFormatter.formatTemperatureText(wholeWheat.orderedSteps[5].notes, TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
                .contains("500°F for 30–45 min")
        )
        assertTrue(
            UnitFormatter.formatTemperatureText(wholeWheat.orderedSteps[6].notes, TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
                .contains("430°F, and bake")
        )

        val pizzaYeast = recipes[2]
        assertTrue(
            UnitFormatter.formatTemperatureText(pizzaYeast.recipe.notes, TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
                .contains("805–840°F")
        )
        val pizzaPreheat = UnitFormatter.formatTemperatureText(
            pizzaYeast.orderedSteps[5].notes,
            TemperatureUnit.CELSIUS,
            TemperatureUnit.FAHRENHEIT
        )
        assertTrue("Expected 500–550°F in: $pizzaPreheat", pizzaPreheat.contains("500–550°F"))
        assertTrue("Expected 805–840°F in: $pizzaPreheat", pizzaPreheat.contains("805–840°F"))
    }

    @Test
    fun `all 6 bundled recipes convert completely when both settings are Celsius or both Fahrenheit`() {
        val recipes = loadSeedRecipes()

        for (item in recipes) {
            val texts = buildList {
                add(item.recipe.notes)
                item.ingredients.forEach { add(it.name) }
                item.orderedSteps.forEach { add(it.notes) }
            }

            for (raw in texts) {
                // AS_WRITTEN leaves every character untouched
                assertEquals(
                    raw,
                    UnitFormatter.formatTemperatureText(raw, TemperatureUnit.AS_WRITTEN, TemperatureUnit.AS_WRITTEN)
                )

                // All Celsius -> zero °F anywhere across all 6 recipes
                val allC = UnitFormatter.formatTemperatureText(raw, TemperatureUnit.CELSIUS, TemperatureUnit.CELSIUS)
                assertFalse("Found leftover °F in All-Celsius output: $allC", allC.contains("°F"))

                // All Fahrenheit -> zero °C anywhere across all 6 recipes
                val allF = UnitFormatter.formatTemperatureText(raw, TemperatureUnit.FAHRENHEIT, TemperatureUnit.FAHRENHEIT)
                assertFalse("Found leftover °C in All-Fahrenheit output: $allF", allF.contains("°C"))
            }
        }
    }

    @Test
    fun `ambient F and oven C converts dough temps to F while simplifying oven temps to C`() {
        val sample = "Ambient 19–21°C, fridge ~4°C, preheat to 500°F (260°C) or 500–550°F / 260–290°C."
        val formatted = UnitFormatter.formatTemperatureText(
            sample,
            ambientTempUnit = TemperatureUnit.FAHRENHEIT,
            ovenTempUnit = TemperatureUnit.CELSIUS
        )
        assertEquals(
            "Ambient 66–70°F, fridge ~39°F, preheat to 260°C or 260–290°C.",
            formatted
        )
    }

    @Test
    fun `handles negative temps, hyphen-joined ranges, decimal commas, degree on first value, tilde duals, and lowercase units`() {
        // Negative single & dual parenthetical temps
        assertEquals(
            "Freezer -18°C",
            UnitFormatter.formatTemperatureText("Freezer -18°C (0°F)", TemperatureUnit.CELSIUS, TemperatureUnit.CELSIUS)
        )
        assertEquals(
            "Freezer 0°F",
            UnitFormatter.formatTemperatureText("Freezer -18°C (0°F)", TemperatureUnit.FAHRENHEIT, TemperatureUnit.FAHRENHEIT)
        )
        assertEquals(
            "Range -20–-18°C",
            UnitFormatter.formatTemperatureText("Range -20–-18°C (-4–0°F)", TemperatureUnit.CELSIUS, TemperatureUnit.CELSIUS)
        )

        // Hyphen-joined separate temperatures (hyphen must NOT negate second value!)
        assertEquals(
            "Bake 430°F-465°F",
            UnitFormatter.formatTemperatureText("Bake 220°C-240°C", TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
        )
        assertEquals(
            "Water 68°F-75°F",
            UnitFormatter.formatTemperatureText("Water 20°C-24°C", TemperatureUnit.FAHRENHEIT, TemperatureUnit.FAHRENHEIT)
        )

        // European decimal comma
        assertEquals(
            "Wasser 69°F",
            UnitFormatter.formatTemperatureText("Wasser 20,5°C", TemperatureUnit.FAHRENHEIT, TemperatureUnit.FAHRENHEIT)
        )

        // Degree symbol on first value of range + tilde inside dual parens + lowercase unit
        assertEquals(
            "Proof 66–70°F",
            UnitFormatter.formatTemperatureText("Proof 19°–21°C", TemperatureUnit.FAHRENHEIT, TemperatureUnit.FAHRENHEIT)
        )
        assertEquals(
            "Oven 260°C",
            UnitFormatter.formatTemperatureText("Oven 500°F (~260°C)", TemperatureUnit.CELSIUS, TemperatureUnit.CELSIUS)
        )
        assertEquals(
            "Bake 430°F",
            UnitFormatter.formatTemperatureText("Bake 220°c", TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
        )

        // Oven threshold boundary (99°C ambient vs 100°C oven) & equal-endpoint range collapse
        assertEquals(
            "Water 99°C, steam 210°F",
            UnitFormatter.formatTemperatureText("Water 99°C, steam 100°C", TemperatureUnit.CELSIUS, TemperatureUnit.FAHRENHEIT)
        )
        assertEquals(
            "Bake 220°C",
            UnitFormatter.formatTemperatureText("Bake 430–432°F", TemperatureUnit.CELSIUS, TemperatureUnit.CELSIUS)
        )
    }

    @Test
    fun `density lookup respects word boundaries and classifies salted butter correctly`() {
        // Salted butter across locales resolves to butter (227 g/cup), NOT salt (288 g/cup)
        assertEquals(227.0, UnitFormatter.estimateGramsPerCup("Salted Butter", false))
        assertEquals(227.0, UnitFormatter.estimateGramsPerCup("Unsalted Butter", false))
        assertEquals(227.0, UnitFormatter.estimateGramsPerCup("Gesalzene Butter", false))
        assertEquals(227.0, UnitFormatter.estimateGramsPerCup("Beurre demi-sel", false))

        // Word boundaries prevent cross-locale false positives
        assertNull(UnitFormatter.estimateGramsPerCup("Haselnuss", false))
        assertNull(UnitFormatter.estimateGramsPerCup("Medium Egg", false))
        assertNull(UnitFormatter.estimateGramsPerCup("Morceaux de chocolat", false))
        assertNull(UnitFormatter.estimateGramsPerCup("Papaya", false))
        assertNull(UnitFormatter.estimateGramsPerCup("Boiled Potatoes", false))
        assertNull(UnitFormatter.estimateGramsPerCup("Bunter Pfeffer", false))

        // Parenthesized Serbian salt still matches
        assertEquals(288.0, UnitFormatter.estimateGramsPerCup("Морска (со)", false))

        // Bounds guards for 0g and tiny weights
        assertEquals("0 tsp", UnitFormatter.formatGramsAsKitchenVolume(0.0, 120.0))
        assertEquals("0.125 tsp", UnitFormatter.formatGramsAsKitchenVolume(0.1, 148.8))
        assertEquals("1 cup", UnitFormatter.formatGramsAsKitchenVolume(120.0, 120.0))
        assertEquals("2 tbsp", UnitFormatter.formatGramsAsKitchenVolume(27.0, 216.0))
    }
}
