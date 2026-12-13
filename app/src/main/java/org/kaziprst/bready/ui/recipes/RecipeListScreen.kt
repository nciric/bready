package org.kaziprst.bready.ui.recipes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.os.ConfigurationCompat
import org.kaziprst.bready.R
import org.kaziprst.bready.data.settings.AppSettings
import org.kaziprst.bready.domain.AndroidIcuUnitRenderer
import org.kaziprst.bready.domain.LocaleUnitRenderer
import org.kaziprst.bready.domain.UnitFormatter
import org.kaziprst.bready.ui.components.BreadyOverflowMenu
import java.util.Locale

private enum class RecipeListMode {
    BROWSE,
    REORDER,
    SHARE_SELECT
}

internal fun <T> moveItemInList(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex == toIndex || fromIndex !in items.indices || toIndex !in items.indices) {
        return items
    }
    val mutable = items.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return mutable
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeListScreen(
    uiState: RecipeListUiState,
    onRecipeClick: (Long) -> Unit,
    onCreateRecipe: () -> Unit,
    onCloneRecipe: (Long, String) -> Unit,
    onDeleteRecipe: (Long) -> Unit,
    onReorderRecipes: (List<Long>) -> Unit,
    onShareSelectedRecipes: (List<Long>) -> Unit,
    onOpenSettings: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    appSettings: AppSettings = AppSettings(),
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val activeLocale = remember(configuration) {
        ConfigurationCompat.getLocales(configuration)[0] ?: Locale.getDefault()
    }
    val unitRenderer: LocaleUnitRenderer = remember(activeLocale) {
        AndroidIcuUnitRenderer(activeLocale)
    }

    var pendingDelete by remember { mutableStateOf<RecipeSummaryUiModel?>(null) }
    var mode by remember { mutableStateOf(RecipeListMode.BROWSE) }
    var reorderItems by remember { mutableStateOf<List<RecipeSummaryUiModel>>(emptyList()) }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var selectedShareIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(mode, uiState.recipes) {
        when (mode) {
            RecipeListMode.REORDER -> {
                if (uiState.recipes.size < 2) {
                    mode = RecipeListMode.BROWSE
                    draggedId = null
                    dragOffsetY = 0f
                } else if (draggedId == null) {
                    val currentIds = reorderItems.map { it.id }.toSet()
                    val latestIds = uiState.recipes.map { it.id }.toSet()
                    if (reorderItems.isEmpty() || currentIds != latestIds) {
                        reorderItems = uiState.recipes
                    }
                }
            }

            RecipeListMode.SHARE_SELECT -> {
                if (uiState.recipes.isEmpty()) {
                    mode = RecipeListMode.BROWSE
                    selectedShareIds = emptySet()
                } else {
                    val validIds = uiState.recipes.map { it.id }.toSet()
                    selectedShareIds = selectedShareIds.intersect(validIds)
                }
            }

            RecipeListMode.BROWSE -> Unit
        }
    }

    BackHandler(enabled = mode != RecipeListMode.BROWSE) {
        if (mode == RecipeListMode.REORDER && reorderItems.size > 1) {
            onReorderRecipes(reorderItems.map { it.id })
        }
        mode = RecipeListMode.BROWSE
        draggedId = null
        dragOffsetY = 0f
        selectedShareIds = emptySet()
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    val titleText = when (mode) {
                        RecipeListMode.BROWSE -> stringResource(R.string.recipe_list_title)
                        RecipeListMode.REORDER -> stringResource(R.string.recipe_reorder_title)
                        RecipeListMode.SHARE_SELECT -> stringResource(
                            R.string.recipe_share_select_title,
                            selectedShareIds.size
                        )
                    }
                    Text(
                        text = titleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (mode == RecipeListMode.SHARE_SELECT) {
                        IconButton(
                            onClick = {
                                mode = RecipeListMode.BROWSE
                                selectedShareIds = emptySet()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_cancel)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                actions = {
                    when (mode) {
                        RecipeListMode.REORDER -> {
                            TextButton(
                                onClick = {
                                    if (reorderItems.size > 1) {
                                        onReorderRecipes(reorderItems.map { it.id })
                                    }
                                    mode = RecipeListMode.BROWSE
                                    draggedId = null
                                    dragOffsetY = 0f
                                }
                            ) {
                                Text(stringResource(R.string.action_done))
                            }
                        }

                        RecipeListMode.SHARE_SELECT -> {
                            val allSelected = uiState.recipes.isNotEmpty() &&
                                selectedShareIds.size == uiState.recipes.size
                            TextButton(
                                onClick = {
                                    selectedShareIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        uiState.recipes.map { it.id }.toSet()
                                    }
                                }
                            ) {
                                Text(
                                    stringResource(
                                        if (allSelected) R.string.action_clear_selection else R.string.action_select_all
                                    )
                                )
                            }
                            TextButton(
                                onClick = {
                                    val orderedSelection = uiState.recipes
                                        .map { it.id }
                                        .filter { it in selectedShareIds }
                                    if (orderedSelection.isNotEmpty()) {
                                        onShareSelectedRecipes(orderedSelection)
                                        mode = RecipeListMode.BROWSE
                                        selectedShareIds = emptySet()
                                    }
                                },
                                enabled = selectedShareIds.isNotEmpty()
                            ) {
                                Text(stringResource(R.string.action_share))
                            }
                        }

                        RecipeListMode.BROWSE -> {
                            if (uiState.recipes.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        selectedShareIds = emptySet()
                                        mode = RecipeListMode.SHARE_SELECT
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = stringResource(R.string.action_share_recipes)
                                    )
                                }
                            }
                            if (uiState.recipes.size > 1) {
                                IconButton(
                                    onClick = {
                                        reorderItems = uiState.recipes
                                        mode = RecipeListMode.REORDER
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SwapVert,
                                        contentDescription = stringResource(R.string.action_reorder_recipes)
                                    )
                                }
                            }
                            BreadyOverflowMenu(
                                onOpenSettings = onOpenSettings,
                                onExportJson = onExportJson,
                                onImportJson = onImportJson
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (mode == RecipeListMode.BROWSE) {
                ExtendedFloatingActionButton(
                    onClick = onCreateRecipe,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.action_new_recipe)) }
                )
            }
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

            uiState.recipes.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.BakeryDining,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.recipe_list_empty_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.recipe_list_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            mode == RecipeListMode.REORDER -> {
                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(reorderItems, key = { _, item -> item.id }) { index, recipe ->
                        val isDragged = draggedId == recipe.id
                        ReorderRecipeRow(
                            recipeId = recipe.id,
                            title = recipe.name,
                            canMoveUp = index > 0,
                            canMoveDown = index < reorderItems.lastIndex,
                            isDragged = isDragged,
                            dragOffsetY = if (isDragged) dragOffsetY else 0f,
                            modifier = if (isDragged) Modifier else Modifier.animateItem(),
                            onMoveUp = {
                                val updated = moveItemInList(reorderItems, index, index - 1)
                                reorderItems = updated
                                onReorderRecipes(updated.map { it.id })
                            },
                            onMoveDown = {
                                val updated = moveItemInList(reorderItems, index, index + 1)
                                reorderItems = updated
                                onReorderRecipes(updated.map { it.id })
                            },
                            onDragStart = {
                                draggedId = recipe.id
                                dragOffsetY = 0f
                            },
                            onDragDelta = { deltaY ->
                                dragOffsetY += deltaY
                                val currentIndex = reorderItems.indexOfFirst { it.id == recipe.id }
                                if (currentIndex != -1) {
                                    val visibleItems = listState.layoutInfo.visibleItemsInfo
                                    val currentInfo = visibleItems.firstOrNull { it.key == recipe.id }
                                    if (currentInfo != null) {
                                        val draggedCenter = currentInfo.offset + currentInfo.size / 2f + dragOffsetY
                                        val targetInfo = visibleItems.firstOrNull { info ->
                                            info.key != recipe.id &&
                                                draggedCenter >= info.offset &&
                                                draggedCenter <= info.offset + info.size
                                        }
                                        if (targetInfo != null) {
                                            val targetIndex = reorderItems.indexOfFirst { it.id == targetInfo.key }
                                            if (targetIndex != -1 && targetIndex != currentIndex) {
                                                val offsetDiff = targetInfo.offset - currentInfo.offset
                                                reorderItems = moveItemInList(reorderItems, currentIndex, targetIndex)
                                                dragOffsetY -= offsetDiff
                                            }
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                draggedId = null
                                dragOffsetY = 0f
                                onReorderRecipes(reorderItems.map { it.id })
                            }
                        )
                    }
                }
            }

            mode == RecipeListMode.SHARE_SELECT -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.recipes, key = { it.id }) { recipe ->
                        val isSelected = recipe.id in selectedShareIds
                        ShareSelectRecipeRow(
                            title = recipe.name,
                            sharedBy = recipe.sharedBy,
                            selected = isSelected,
                            onToggle = {
                                selectedShareIds = if (isSelected) {
                                    selectedShareIds - recipe.id
                                } else {
                                    selectedShareIds + recipe.id
                                }
                            }
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.recipes, key = { it.id }) { recipe ->
                        val copiedName = stringResource(R.string.recipe_copy_name_format, recipe.name)
                        RecipeSummaryCard(
                            recipe = recipe,
                            appSettings = appSettings,
                            unitRenderer = unitRenderer,
                            onClick = { onRecipeClick(recipe.id) },
                            onCloneClick = { onCloneRecipe(recipe.id, copiedName) },
                            onDeleteClick = { pendingDelete = recipe }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_recipe_title)) },
            text = { Text(stringResource(R.string.delete_recipe_message, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRecipe(target.id)
                        pendingDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ShareSelectRecipeRow(
    title: String,
    sharedBy: String?,
    selected: Boolean,
    onToggle: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = { onToggle() }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!sharedBy.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.label_shared_by, sharedBy),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ReorderRecipeRow(
    recipeId: Long,
    title: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isDragged: Boolean,
    dragOffsetY: Float,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragDelta by rememberUpdatedState(onDragDelta)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(if (isDragged) 1f else 0f)
            .graphicsLayer {
                translationY = dragOffsetY
                if (isDragged) {
                    scaleX = 1.02f
                    scaleY = 1.02f
                }
            },
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isDragged) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = if (isDragged) 8.dp else 2.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pointerInput(recipeId) {
                        detectDragGestures(
                            onDragStart = { latestOnDragStart() },
                            onDragEnd = { latestOnDragEnd() },
                            onDragCancel = { latestOnDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                latestOnDragDelta(dragAmount.y)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DragHandle,
                    contentDescription = stringResource(R.string.action_drag_to_reorder),
                    tint = if (isDragged) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isDragged) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            )
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = stringResource(R.string.action_move_up)
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = stringResource(R.string.action_move_down)
                )
            }
        }
    }
}

@Composable
private fun RecipeSummaryCard(
    recipe: RecipeSummaryUiModel,
    appSettings: AppSettings,
    unitRenderer: LocaleUnitRenderer,
    onClick: () -> Unit,
    onCloneClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val displayedNotes = remember(
        recipe.notes,
        appSettings.ambientTempUnit,
        appSettings.ovenTempUnit,
        unitRenderer
    ) {
        UnitFormatter.formatTemperatureText(
            rawText = recipe.notes,
            ambientTempUnit = appSettings.ambientTempUnit,
            ovenTempUnit = appSettings.ovenTempUnit,
            renderer = unitRenderer
        )
    }
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = recipe.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!recipe.sharedBy.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.label_shared_by, recipe.sharedBy),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row {
                    IconButton(onClick = onCloneClick) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.action_clone),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (displayedNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = displayedNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                SuggestionChip(
                    onClick = onClick,
                    label = {
                        Text(stringResource(R.string.recipe_flour_badge, recipe.totalFlourGrams))
                    }
                )
                Text(
                    text = stringResource(
                        R.string.recipe_summary_format,
                        recipe.totalDoughGrams,
                        recipe.ingredientCount,
                        recipe.stepCount
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
