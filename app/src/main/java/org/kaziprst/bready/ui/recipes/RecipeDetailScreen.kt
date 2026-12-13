package org.kaziprst.bready.ui.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.ConfigurationCompat
import org.kaziprst.bready.R
import org.kaziprst.bready.data.local.entity.ScheduleStep
import org.kaziprst.bready.data.settings.AppSettings
import org.kaziprst.bready.domain.AndroidIcuUnitRenderer
import org.kaziprst.bready.domain.BakerMath
import org.kaziprst.bready.domain.LocaleUnitRenderer
import org.kaziprst.bready.domain.UnitFormatter
import org.kaziprst.bready.ui.components.BakersPercentageChip
import org.kaziprst.bready.ui.components.formatStepDuration
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    uiState: RecipeDetailUiState,
    onBack: () -> Unit,
    onEditClick: (Long) -> Unit,
    onShareClick: (org.kaziprst.bready.data.local.entity.RecipeWithDetails) -> Unit,
    onCloneClick: (String) -> Unit,
    onDeleteConfirm: () -> Unit,
    onTargetWeightChange: (String) -> Unit,
    onMultiplierSelected: (Double) -> Unit,
    onResetScale: () -> Unit,
    onSaveScaledNewRecipe: (String) -> Unit,
    onOpenTimer: () -> Unit,
    appSettings: AppSettings = AppSettings(),
    modifier: Modifier = Modifier
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val activeLocale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }
    val unitRenderer: LocaleUnitRenderer = remember(activeLocale) {
        AndroidIcuUnitRenderer(activeLocale)
    }

    val recipeDetails = uiState.recipe

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = recipeDetails?.recipe?.name
                            ?: stringResource(R.string.recipe_detail_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTimer) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = stringResource(R.string.nav_timer)
                        )
                    }
                    if (recipeDetails != null) {
                        val copyName = stringResource(
                            R.string.recipe_copy_name_format,
                            recipeDetails.recipe.name
                        )
                        IconButton(onClick = { onShareClick(recipeDetails) }) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.action_share)
                            )
                        }
                        IconButton(onClick = { onEditClick(recipeDetails.recipe.id) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.action_edit)
                            )
                        }
                        IconButton(onClick = { onCloneClick(copyName) }) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.action_clone)
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            recipeDetails == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.recipe_not_found))
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Notes Card
                    item(key = "notes") {
                        ElevatedCard(
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.section_notes),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    val sharedBy = recipeDetails.recipe.sharedBy?.trim()
                                    if (!sharedBy.isNullOrEmpty()) {
                                        Text(
                                            text = stringResource(R.string.label_shared_by, sharedBy),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                val displayedNotes = remember(
                                    recipeDetails.recipe.notes,
                                    appSettings.ambientTempUnit,
                                    appSettings.ovenTempUnit,
                                    unitRenderer
                                ) {
                                    UnitFormatter.formatTemperatureText(
                                        rawText = recipeDetails.recipe.notes,
                                        ambientTempUnit = appSettings.ambientTempUnit,
                                        ovenTempUnit = appSettings.ovenTempUnit,
                                        renderer = unitRenderer
                                    )
                                }
                                Text(
                                    text = displayedNotes.ifBlank {
                                        stringResource(R.string.section_no_notes)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Non-Destructive Loaf Scaler
                    item(key = "scaler") {
                        LoafScalerCard(
                            recipeName = recipeDetails.recipe.name,
                            uiState = uiState,
                            onTargetWeightChange = onTargetWeightChange,
                            onMultiplierSelected = onMultiplierSelected,
                            onResetScale = onResetScale,
                            onSaveScaledNewRecipe = onSaveScaledNewRecipe
                        )
                    }

                    // Ingredients Header
                    item(key = "ingredients_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.section_ingredients),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(
                                    R.string.label_total_flour,
                                    BakerMath.formatWeightGrams(
                                        uiState.totalFlourWeight * uiState.scaleFactor
                                    )
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (uiState.totalFlourWeight <= 0.0) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.label_zero_flour_warning),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Ingredient Rows
                    item(key = "ingredients_card") {
                        ElevatedCard(
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                uiState.scaledIngredients.forEachIndexed { idx, ingredient ->
                                    IngredientDetailRow(
                                        ingredient = ingredient,
                                        isScaled = uiState.isScaled,
                                        appSettings = appSettings,
                                        unitRenderer = unitRenderer
                                    )
                                    if (idx < uiState.scaledIngredients.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Schedule Section Header
                    item(key = "schedule_header") {
                        Text(
                            text = stringResource(R.string.section_schedule),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    // Schedule Steps
                    items(uiState.steps, key = { it.id }) { step ->
                        ScheduleStepCard(
                            step = step,
                            appSettings = appSettings,
                            unitRenderer = unitRenderer
                        )
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    if (showDeleteDialog && recipeDetails != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_recipe_title)) },
            text = { Text(stringResource(R.string.delete_recipe_message, recipeDetails.recipe.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteConfirm()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoafScalerCard(
    recipeName: String,
    uiState: RecipeDetailUiState,
    onTargetWeightChange: (String) -> Unit,
    onMultiplierSelected: (Double) -> Unit,
    onResetScale: () -> Unit,
    onSaveScaledNewRecipe: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.section_loaf_scaler),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.scaler_scale_factor, uiState.scaleFactor),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Text(
                text = stringResource(R.string.scaler_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )

            Text(
                text = stringResource(
                    R.string.scaler_base_weight,
                    BakerMath.formatWeightGrams(uiState.baseTotalDoughWeight)
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            OutlinedTextField(
                value = uiState.targetDoughWeightText,
                onValueChange = onTargetWeightChange,
                label = { Text(stringResource(R.string.scaler_target_weight_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            val presets = listOf(
                0.5 to R.string.scaler_preset_half,
                1.0 to R.string.scaler_preset_1x,
                1.5 to R.string.scaler_preset_1_5x,
                2.0 to R.string.scaler_preset_2x
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                presets.forEach { (factor, labelRes) ->
                    val selected = abs(uiState.scaleFactor - factor) < 0.01
                    FilterChip(
                        selected = selected,
                        onClick = { onMultiplierSelected(factor) },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onResetScale,
                    enabled = uiState.isScaled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.scaler_reset_1x))
                }

                val targetFormatted = BakerMath.formatWeightGrams(uiState.targetDoughWeight)
                val scaledName = stringResource(
                    R.string.scaled_recipe_name_format,
                    recipeName,
                    targetFormatted
                )
                Button(
                    onClick = { onSaveScaledNewRecipe(scaledName) },
                    enabled = uiState.isScaled && uiState.targetDoughWeight > 0.0,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.SaveAs, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.scaler_save_new))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IngredientDetailRow(
    ingredient: ScaledIngredientUiModel,
    isScaled: Boolean,
    appSettings: AppSettings,
    unitRenderer: LocaleUnitRenderer
) {
    val displayName = remember(
        ingredient.name,
        appSettings.ambientTempUnit,
        appSettings.ovenTempUnit,
        unitRenderer
    ) {
        UnitFormatter.formatTemperatureText(
            rawText = ingredient.name,
            ambientTempUnit = appSettings.ambientTempUnit,
            ovenTempUnit = appSettings.ovenTempUnit,
            renderer = unitRenderer
        )
    }
    val formattedScaled = remember(
        ingredient.scaledWeightGrams,
        ingredient.name,
        ingredient.isFlour,
        appSettings.weightUnit,
        unitRenderer
    ) {
        UnitFormatter.formatIngredientAmount(
            grams = ingredient.scaledWeightGrams,
            ingredientName = ingredient.name,
            isFlour = ingredient.isFlour,
            weightUnit = appSettings.weightUnit,
            renderer = unitRenderer
        )
    }
    val formattedBase = if (isScaled) {
        remember(
            ingredient.baseWeightGrams,
            ingredient.name,
            ingredient.isFlour,
            appSettings.weightUnit,
            unitRenderer
        ) {
            UnitFormatter.formatIngredientAmount(
                grams = ingredient.baseWeightGrams,
                ingredientName = ingredient.name,
                isFlour = ingredient.isFlour,
                weightUnit = appSettings.weightUnit,
                renderer = unitRenderer
            )
        }
    } else {
        null
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.bodyLarge
                )
                if (ingredient.isFlour) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = stringResource(R.string.label_flour_tag),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (formattedBase != null) {
                Text(
                    text = stringResource(
                        R.string.weight_base_unit_hint,
                        formattedBase.primaryText
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formattedScaled.primaryText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false
                )
                if (formattedScaled.exactGramsHint != null) {
                    Text(
                        text = formattedScaled.exactGramsHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false
                    )
                }
            }
            BakersPercentageChip(
                percentageText = BakerMath.formatPercentage(ingredient.bakersPercentage)
            )
        }
    }
}

@Composable
private fun ScheduleStepCard(
    step: ScheduleStep,
    appSettings: AppSettings,
    unitRenderer: LocaleUnitRenderer
) {
    val displayedStageName = remember(
        step.stageName,
        appSettings.ambientTempUnit,
        appSettings.ovenTempUnit,
        unitRenderer
    ) {
        UnitFormatter.formatTemperatureText(
            rawText = step.stageName,
            ambientTempUnit = appSettings.ambientTempUnit,
            ovenTempUnit = appSettings.ovenTempUnit,
            renderer = unitRenderer
        )
    }
    val displayedNotes = remember(
        step.notes,
        appSettings.ambientTempUnit,
        appSettings.ovenTempUnit,
        unitRenderer
    ) {
        UnitFormatter.formatTemperatureText(
            rawText = step.notes,
            ambientTempUnit = appSettings.ambientTempUnit,
            ovenTempUnit = appSettings.ovenTempUnit,
            renderer = unitRenderer
        )
    }

    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.step_order_format, step.stepOrder),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = displayedStageName,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (step.plannedDurationMinutes > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Text(
                            text = formatStepDuration(step.plannedDurationMinutes),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (displayedNotes.isNotBlank()) {
                Text(
                    text = displayedNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
