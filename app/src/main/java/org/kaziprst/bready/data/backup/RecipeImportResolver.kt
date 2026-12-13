package org.kaziprst.bready.data.backup

import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import kotlin.math.abs

enum class ImportConflictKind {
    NEW,
    IDENTICAL_DUPLICATE,
    TITLE_CONFLICT
}

enum class ImportResolutionAction {
    IMPORT_AS_NEW,
    KEEP_BOTH_RENAMED,
    REPLACE_EXISTING,
    SKIP
}

data class ImportCandidate(
    val index: Int,
    val incoming: RecipeWithDetails,
    val conflictKind: ImportConflictKind,
    val existingMatch: RecipeWithDetails?,
    val suggestedRenamedTitle: String?,
    val action: ImportResolutionAction
)

data class ResolvedImportPlan(
    val inserts: List<RecipeWithDetails>,
    val replacements: List<Pair<Long, RecipeWithDetails>>
)

object RecipeImportResolver {

    fun normalizeTitle(title: String): String = title.trim().lowercase()

    fun analyze(
        incomingRecipes: List<RecipeWithDetails>,
        existingRecipes: List<RecipeWithDetails>
    ): List<ImportCandidate> {
        val existingByTitle = LinkedHashMap<String, RecipeWithDetails>()
        for (existing in existingRecipes) {
            val key = normalizeTitle(existing.recipe.name)
            if (key !in existingByTitle) {
                existingByTitle[key] = existing
            }
        }

        val claimedTitles = existingByTitle.keys.toMutableSet()
        val seenIncomingByTitle = LinkedHashMap<String, RecipeWithDetails>()

        return incomingRecipes.mapIndexed { index, incoming ->
            val key = normalizeTitle(incoming.recipe.name)
            val existingMatch = existingByTitle[key]
            val batchDuplicate = if (existingMatch == null) seenIncomingByTitle[key] else null

            when {
                existingMatch != null -> {
                    val identical = areRecipesContentEqual(incoming, existingMatch)
                    val renamed = generateUniqueTitle(
                        baseName = incoming.recipe.name.trim(),
                        sharedBy = incoming.recipe.sharedBy,
                        claimedNormalizedTitles = claimedTitles
                    )
                    claimedTitles.add(normalizeTitle(renamed))
                    ImportCandidate(
                        index = index,
                        incoming = incoming,
                        conflictKind = if (identical) {
                            ImportConflictKind.IDENTICAL_DUPLICATE
                        } else {
                            ImportConflictKind.TITLE_CONFLICT
                        },
                        existingMatch = existingMatch,
                        suggestedRenamedTitle = renamed,
                        action = if (identical) {
                            ImportResolutionAction.SKIP
                        } else {
                            ImportResolutionAction.KEEP_BOTH_RENAMED
                        }
                    )
                }

                batchDuplicate != null -> {
                    val identical = areRecipesContentEqual(incoming, batchDuplicate)
                    val renamed = generateUniqueTitle(
                        baseName = incoming.recipe.name.trim(),
                        sharedBy = incoming.recipe.sharedBy,
                        claimedNormalizedTitles = claimedTitles
                    )
                    claimedTitles.add(normalizeTitle(renamed))
                    ImportCandidate(
                        index = index,
                        incoming = incoming,
                        conflictKind = if (identical) {
                            ImportConflictKind.IDENTICAL_DUPLICATE
                        } else {
                            ImportConflictKind.TITLE_CONFLICT
                        },
                        existingMatch = null,
                        suggestedRenamedTitle = renamed,
                        action = if (identical) {
                            ImportResolutionAction.SKIP
                        } else {
                            ImportResolutionAction.KEEP_BOTH_RENAMED
                        }
                    )
                }

                else -> {
                    claimedTitles.add(key)
                    seenIncomingByTitle[key] = incoming
                    ImportCandidate(
                        index = index,
                        incoming = incoming,
                        conflictKind = ImportConflictKind.NEW,
                        existingMatch = null,
                        suggestedRenamedTitle = null,
                        action = ImportResolutionAction.IMPORT_AS_NEW
                    )
                }
            }
        }
    }

    fun buildOperations(
        candidates: List<ImportCandidate>,
        existingRecipes: List<RecipeWithDetails>
    ): ResolvedImportPlan {
        val claimedTitles = existingRecipes.map { normalizeTitle(it.recipe.name) }.toMutableSet()
        val inserts = mutableListOf<RecipeWithDetails>()
        val replacements = mutableListOf<Pair<Long, RecipeWithDetails>>()

        for (candidate in candidates) {
            when (candidate.action) {
                ImportResolutionAction.SKIP -> Unit

                ImportResolutionAction.IMPORT_AS_NEW -> {
                    val key = normalizeTitle(candidate.incoming.recipe.name)
                    val finalRecipe = if (key in claimedTitles) {
                        val renamed = generateUniqueTitle(
                            baseName = candidate.incoming.recipe.name.trim(),
                            sharedBy = candidate.incoming.recipe.sharedBy,
                            claimedNormalizedTitles = claimedTitles
                        )
                        claimedTitles.add(normalizeTitle(renamed))
                        candidate.incoming.copy(recipe = candidate.incoming.recipe.copy(name = renamed))
                    } else {
                        claimedTitles.add(key)
                        candidate.incoming
                    }
                    inserts.add(finalRecipe)
                }

                ImportResolutionAction.KEEP_BOTH_RENAMED -> {
                    val preferred = candidate.suggestedRenamedTitle?.trim()?.takeIf { it.isNotEmpty() }
                    val finalName = if (preferred != null && normalizeTitle(preferred) !in claimedTitles) {
                        preferred
                    } else {
                        generateUniqueTitle(
                            baseName = candidate.incoming.recipe.name.trim(),
                            sharedBy = candidate.incoming.recipe.sharedBy,
                            claimedNormalizedTitles = claimedTitles
                        )
                    }
                    claimedTitles.add(normalizeTitle(finalName))
                    inserts.add(
                        candidate.incoming.copy(
                            recipe = candidate.incoming.recipe.copy(name = finalName)
                        )
                    )
                }

                ImportResolutionAction.REPLACE_EXISTING -> {
                    val targetId = candidate.existingMatch?.recipe?.id
                    if (targetId != null) {
                        replacements.add(targetId to candidate.incoming)
                    } else {
                        val finalName = generateUniqueTitle(
                            baseName = candidate.incoming.recipe.name.trim(),
                            sharedBy = candidate.incoming.recipe.sharedBy,
                            claimedNormalizedTitles = claimedTitles
                        )
                        claimedTitles.add(normalizeTitle(finalName))
                        inserts.add(
                            candidate.incoming.copy(
                                recipe = candidate.incoming.recipe.copy(name = finalName)
                            )
                        )
                    }
                }
            }
        }

        return ResolvedImportPlan(inserts = inserts, replacements = replacements)
    }

    fun generateUniqueTitle(
        baseName: String,
        sharedBy: String?,
        claimedNormalizedTitles: Set<String>
    ): String {
        val cleanBase = baseName.trim()
        val cleanSender = sharedBy?.trim()?.takeIf { it.isNotEmpty() }

        if (cleanSender != null) {
            val senderCandidate = "$cleanBase ($cleanSender)"
            if (normalizeTitle(senderCandidate) !in claimedNormalizedTitles) {
                return senderCandidate
            }
            var n = 2
            while (true) {
                val numberedSenderCandidate = "$cleanBase ($cleanSender $n)"
                if (normalizeTitle(numberedSenderCandidate) !in claimedNormalizedTitles) {
                    return numberedSenderCandidate
                }
                n++
            }
        }

        var n = 2
        while (true) {
            val candidate = "$cleanBase ($n)"
            if (normalizeTitle(candidate) !in claimedNormalizedTitles) {
                return candidate
            }
            n++
        }
    }

    fun areRecipesContentEqual(a: RecipeWithDetails, b: RecipeWithDetails): Boolean {
        if (a.recipe.notes.trim() != b.recipe.notes.trim()) return false
        if (a.ingredients.size != b.ingredients.size) return false

        for (i in a.ingredients.indices) {
            val ingA = a.ingredients[i]
            val ingB = b.ingredients[i]
            if (ingA.name.trim().lowercase() != ingB.name.trim().lowercase()) return false
            if (ingA.isFlour != ingB.isFlour) return false
            if (abs(ingA.weightGrams - ingB.weightGrams) > 0.001) return false
        }

        val stepsA = a.orderedSteps
        val stepsB = b.orderedSteps
        if (stepsA.size != stepsB.size) return false
        for (i in stepsA.indices) {
            val stepA = stepsA[i]
            val stepB = stepsB[i]
            if (stepA.stageName.trim() != stepB.stageName.trim()) return false
            if (stepA.plannedDurationMinutes != stepB.plannedDurationMinutes) return false
            if (stepA.notes.trim() != stepB.notes.trim()) return false
        }

        return true
    }
}
