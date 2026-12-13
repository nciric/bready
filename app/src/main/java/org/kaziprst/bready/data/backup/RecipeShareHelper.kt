package org.kaziprst.bready.data.backup

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.core.os.ConfigurationCompat
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.data.settings.AppSettings
import org.kaziprst.bready.domain.AndroidIcuUnitRenderer
import org.kaziprst.bready.domain.BakerMath
import org.kaziprst.bready.domain.FallbackUnitRenderer
import org.kaziprst.bready.domain.LocaleUnitRenderer
import org.kaziprst.bready.domain.UnitFormatter
import java.io.File
import java.util.Locale

object RecipeShareHelper {

    private const val SHARED_DIR = "shared"
    private const val MAX_CACHED_SHARE_FILES = 15

    fun buildShareFilename(recipes: List<RecipeWithDetails>): String {
        if (recipes.size == 1) {
            val slug = recipes.first().recipe.name
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(48)
                .ifEmpty { "bready-recipe" }
            return "$slug.bready"
        }
        return "bready-${recipes.size}-recipes.bready"
    }

    fun formatRecipeAsPlainText(
        recipeWithDetails: RecipeWithDetails,
        senderOverride: String? = null,
        settings: AppSettings = AppSettings(),
        renderer: LocaleUnitRenderer = FallbackUnitRenderer()
    ): String {
        val recipe = recipeWithDetails.recipe
        val totalFlour = BakerMath.totalFlourWeight(recipeWithDetails.ingredients)
        val totalDough = BakerMath.baseTotalDoughWeight(recipeWithDetails.ingredients)
        val attribution = recipe.sharedBy?.trim()?.takeIf { it.isNotEmpty() }
            ?: senderOverride?.trim()?.takeIf { it.isNotEmpty() }

        return buildString {
            appendLine(recipe.name)
            if (attribution != null) {
                appendLine("Shared by $attribution")
            }
            if (recipe.notes.isNotBlank()) {
                appendLine()
                appendLine(
                    UnitFormatter.formatTemperatureText(
                        rawText = recipe.notes.trim(),
                        ambientTempUnit = settings.ambientTempUnit,
                        ovenTempUnit = settings.ovenTempUnit,
                        renderer = renderer
                    )
                )
            }
            appendLine()
            appendLine(
                "Ingredients (Total dough: ${UnitFormatter.formatGrams(totalDough, renderer)}" +
                    if (totalFlour > 0.0) {
                        ", Flour: ${UnitFormatter.formatGrams(totalFlour, renderer)})"
                    } else {
                        ")"
                    }
            )
            for (ing in recipeWithDetails.ingredients) {
                val displayName = UnitFormatter.formatTemperatureText(
                    rawText = ing.name,
                    ambientTempUnit = settings.ambientTempUnit,
                    ovenTempUnit = settings.ovenTempUnit,
                    renderer = renderer
                )
                val formattedAmount = UnitFormatter.formatIngredientAmount(
                    grams = ing.weightGrams,
                    ingredientName = ing.name,
                    isFlour = ing.isFlour,
                    weightUnit = settings.weightUnit,
                    renderer = renderer
                )
                val amountText = if (formattedAmount.exactGramsHint != null) {
                    "${formattedAmount.primaryText} (${formattedAmount.exactGramsHint})"
                } else {
                    formattedAmount.primaryText
                }
                val pct = BakerMath.bakersPercentage(ing.weightGrams, totalFlour)
                val pctSuffix = BakerMath.formatPercentage(pct)?.let { " ($it)" }.orEmpty()
                appendLine("- $displayName: $amountText$pctSuffix")
            }
            val steps = recipeWithDetails.orderedSteps
            if (steps.isNotEmpty()) {
                appendLine()
                appendLine("Baking Schedule")
                for (step in steps) {
                    val dur = formatMinutesPlain(step.plannedDurationMinutes)
                    val durSuffix = if (dur.isNotEmpty()) " ($dur)" else ""
                    val stageTitle = UnitFormatter.formatTemperatureText(
                        rawText = step.stageName,
                        ambientTempUnit = settings.ambientTempUnit,
                        ovenTempUnit = settings.ovenTempUnit,
                        renderer = renderer
                    )
                    appendLine("${step.stepOrder}. $stageTitle$durSuffix")
                    if (step.notes.isNotBlank()) {
                        val stepNotes = UnitFormatter.formatTemperatureText(
                            rawText = step.notes.trim(),
                            ambientTempUnit = settings.ambientTempUnit,
                            ovenTempUnit = settings.ovenTempUnit,
                            renderer = renderer
                        )
                        appendLine("   $stepNotes")
                    }
                }
            }
        }.trimEnd()
    }

    fun createShareFileIntent(
        context: Context,
        recipes: List<RecipeWithDetails>,
        sharedBy: String?,
        appVersionName: String,
        appVersionCode: Int,
        chooserTitle: String
    ): Intent {
        val shareDir = File(context.cacheDir, SHARED_DIR).apply { mkdirs() }
        pruneOldShareFiles(shareDir)

        val fileName = buildShareFilename(recipes)
        val outFile = File(shareDir, fileName)
        val payloadJson = RecipeBackupSerializer.exportToJson(
            recipes = recipes,
            sharedBy = sharedBy,
            appVersionName = appVersionName,
            appVersionCode = appVersionCode
        )
        outFile.writeText(payloadJson, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName.removeSuffix(".bready"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
    }

    fun createShareTextIntent(
        context: Context,
        recipe: RecipeWithDetails,
        sharedBy: String?,
        settings: AppSettings = AppSettings(),
        chooserTitle: String
    ): Intent {
        val activeLocale = ConfigurationCompat.getLocales(context.resources.configuration)[0]
            ?: Locale.getDefault()
        val text = formatRecipeAsPlainText(
            recipeWithDetails = recipe,
            senderOverride = sharedBy,
            settings = settings,
            renderer = AndroidIcuUnitRenderer(activeLocale)
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, recipe.recipe.name)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return Intent.createChooser(sendIntent, chooserTitle)
    }

    private fun pruneOldShareFiles(shareDir: File) {
        val files = shareDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > MAX_CACHED_SHARE_FILES) {
            files.drop(MAX_CACHED_SHARE_FILES).forEach { it.delete() }
        }
    }

    private fun formatMinutesPlain(minutes: Int): String {
        if (minutes <= 0) return ""
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m} min"
        }
    }
}
