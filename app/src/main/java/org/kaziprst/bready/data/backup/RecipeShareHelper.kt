package org.kaziprst.bready.data.backup

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.domain.BakerMath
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
        senderOverride: String? = null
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
                appendLine(recipe.notes.trim())
            }
            appendLine()
            appendLine(
                "Ingredients (Total dough: ${BakerMath.formatWeightGrams(totalDough)}g" +
                    if (totalFlour > 0.0) {
                        ", Flour: ${BakerMath.formatWeightGrams(totalFlour)}g)"
                    } else {
                        ")"
                    }
            )
            for (ing in recipeWithDetails.ingredients) {
                val pct = BakerMath.bakersPercentage(ing.weightGrams, totalFlour)
                val pctSuffix = BakerMath.formatPercentage(pct)?.let { " ($it)" }.orEmpty()
                appendLine("- ${ing.name}: ${BakerMath.formatWeightGrams(ing.weightGrams)}g$pctSuffix")
            }
            val steps = recipeWithDetails.orderedSteps
            if (steps.isNotEmpty()) {
                appendLine()
                appendLine("Baking Schedule")
                for (step in steps) {
                    val dur = formatMinutesPlain(step.plannedDurationMinutes)
                    val durSuffix = if (dur.isNotEmpty()) " ($dur)" else ""
                    appendLine("${step.stepOrder}. ${step.stageName}$durSuffix")
                    if (step.notes.isNotBlank()) {
                        appendLine("   ${step.notes.trim()}")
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
        recipe: RecipeWithDetails,
        sharedBy: String?,
        chooserTitle: String
    ): Intent {
        val text = formatRecipeAsPlainText(recipe, senderOverride = sharedBy)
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
