package org.kaziprst.bready.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.kaziprst.bready.AppContainer
import org.kaziprst.bready.BuildConfig
import org.kaziprst.bready.R
import org.kaziprst.bready.data.backup.ImportConflictKind
import org.kaziprst.bready.data.backup.ImportResolutionAction
import org.kaziprst.bready.data.backup.RecipeShareHelper
import org.kaziprst.bready.data.local.entity.RecipeWithDetails
import org.kaziprst.bready.ui.components.ImportPreviewDialog
import org.kaziprst.bready.ui.components.PendingImportSession
import org.kaziprst.bready.ui.components.ShareRecipeDialog
import org.kaziprst.bready.ui.components.WheatBackdrop
import org.kaziprst.bready.ui.recipes.ImportPreviewLoadResult
import org.kaziprst.bready.ui.recipes.RecipeDetailScreen
import org.kaziprst.bready.ui.recipes.RecipeDetailViewModel
import org.kaziprst.bready.ui.recipes.RecipeEditScreen
import org.kaziprst.bready.ui.recipes.RecipeEditViewModel
import org.kaziprst.bready.ui.recipes.RecipeListScreen
import org.kaziprst.bready.ui.recipes.RecipeListViewModel
import org.kaziprst.bready.ui.settings.SettingsScreen
import org.kaziprst.bready.ui.timer.TimerScreen
import org.kaziprst.bready.ui.timer.TimerViewModel
import org.kaziprst.bready.ui.timer.formatDurationMillis
import kotlin.math.abs

data class IncomingShareRequest(
    val nonce: Int,
    val uri: Uri? = null,
    val rawText: String? = null
)

private object Routes {
    const val RECIPE_LIST = "recipes"
    const val RECIPE_DETAIL = "recipe_detail/{recipeId}"
    const val RECIPE_CREATE = "recipe_create"
    const val RECIPE_EDIT = "recipe_edit/{recipeId}"
    const val TIMER = "timer"
    const val SETTINGS = "settings"

    fun detail(recipeId: Long) = "recipe_detail/$recipeId"
    fun edit(recipeId: Long) = "recipe_edit/$recipeId"
}

@Composable
fun BreadyApp(
    container: AppContainer,
    timerNavNonce: Int = 0,
    incomingShareRequest: IncomingShareRequest? = null,
    onIncomingShareConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val appContext = context.applicationContext
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val listViewModel: RecipeListViewModel = viewModel(
        factory = BreadyViewModelFactory(container, appContext)
    )
    val timerViewModel: TimerViewModel = viewModel(
        factory = BreadyViewModelFactory(container, appContext)
    )
    val timerUiState by timerViewModel.uiState.collectAsStateWithLifecycle()
    val appSettings by container.settingsRepository.settings.collectAsStateWithLifecycle()

    var pendingImportSession by remember { mutableStateOf<PendingImportSession?>(null) }
    var pendingShareRecipes by remember { mutableStateOf<List<RecipeWithDetails>?>(null) }

    suspend fun openImportPreviewFromRaw(rawJson: String) {
        runCatching {
            listViewModel.prepareImportPreview(rawJson)
        }.onSuccess { result ->
            when (result) {
                is ImportPreviewLoadResult.Ready -> {
                    pendingImportSession = result.session
                }

                ImportPreviewLoadResult.Empty -> {
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.import_empty_error)
                    )
                }

                is ImportPreviewLoadResult.UnsupportedFormat -> {
                    val message = if (!result.sourceAppVersionName.isNullOrBlank()) {
                        resources.getString(
                            R.string.import_unsupported_version_named,
                            result.sourceAppVersionName
                        )
                    } else {
                        resources.getString(R.string.import_unsupported_version)
                    }
                    snackbarHostState.showSnackbar(message)
                }
            }
        }.onFailure { err ->
            snackbarHostState.showSnackbar(
                resources.getString(R.string.import_error, err.localizedMessage ?: "Error")
            )
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = listViewModel.exportRecipesJson()
                writeTextToUri(context, uri, json)
                listViewModel.uiState.value.recipes.size
            }.onSuccess { count ->
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.export_success, count)
                )
            }.onFailure { err ->
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.export_error, err.localizedMessage ?: "Error")
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                readTextFromUri(context, uri)
            }.onSuccess { raw ->
                openImportPreviewFromRaw(raw)
            }.onFailure { err ->
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.import_error, err.localizedMessage ?: "Error")
                )
            }
        }
    }

    LaunchedEffect(incomingShareRequest?.nonce) {
        val request = incomingShareRequest ?: return@LaunchedEffect
        onIncomingShareConsumed()
        runCatching {
            when {
                request.uri != null -> readTextFromUri(context, request.uri)
                !request.rawText.isNullOrBlank() -> request.rawText
                else -> error("Empty share payload")
            }
        }.onSuccess { raw ->
            openImportPreviewFromRaw(raw)
        }.onFailure { err ->
            snackbarHostState.showSnackbar(
                resources.getString(R.string.import_error, err.localizedMessage ?: "Error")
            )
        }
    }

    LaunchedEffect(timerNavNonce) {
        if (timerNavNonce > 0) {
            navController.navigate(Routes.TIMER) {
                launchSingleTop = true
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute == Routes.RECIPE_LIST || currentRoute == Routes.TIMER

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        WheatBackdrop {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showBottomBar) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentRoute == Routes.RECIPE_LIST,
                                onClick = {
                                    navController.navigate(Routes.RECIPE_LIST) {
                                        popUpTo(Routes.RECIPE_LIST) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_recipes)) }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.TIMER,
                                onClick = {
                                    navController.navigate(Routes.TIMER) {
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(Icons.Default.Timer, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_timer)) }
                            )
                        }
                    }
                }
            ) { outerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(outerPadding)
                ) {
                    if (timerUiState.timer.isActive && currentRoute != Routes.TIMER) {
                        ActiveTimerTopBanner(
                            stageName = timerUiState.timer.label.ifBlank {
                                stringResource(R.string.timer_default_custom_stage)
                            },
                            remainingMillis = timerUiState.remainingMillis,
                            isOvertime = timerUiState.isOvertime,
                            onClick = {
                                navController.navigate(Routes.TIMER) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.RECIPE_LIST,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.RECIPE_LIST) {
                            val listState by listViewModel.uiState.collectAsStateWithLifecycle()
                            RecipeListScreen(
                                uiState = listState,
                                onRecipeClick = { id -> navController.navigate(Routes.detail(id)) },
                                onCreateRecipe = { navController.navigate(Routes.RECIPE_CREATE) },
                                onCloneRecipe = { id, copiedName ->
                                    listViewModel.cloneRecipe(id, copiedName) { newId ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(R.string.recipe_cloned_message, copiedName)
                                            )
                                        }
                                        navController.navigate(Routes.edit(newId))
                                    }
                                },
                                onDeleteRecipe = { id ->
                                    val deletedName = listState.recipes.firstOrNull { it.id == id }?.name.orEmpty()
                                    listViewModel.deleteRecipe(id)
                                    if (deletedName.isNotEmpty()) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(R.string.recipe_deleted_message, deletedName)
                                            )
                                        }
                                    }
                                },
                                onReorderRecipes = listViewModel::reorderRecipes,
                                onShareSelectedRecipes = { selectedIds ->
                                    scope.launch {
                                        val recipes = listViewModel.getRecipesForSharing(selectedIds)
                                        if (recipes.isNotEmpty()) {
                                            pendingShareRecipes = recipes
                                        }
                                    }
                                },
                                onOpenSettings = {
                                    navController.navigate(Routes.SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                onExportJson = {
                                    exportLauncher.launch(resources.getString(R.string.export_default_filename))
                                },
                                onImportJson = {
                                    importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
                                },
                                appSettings = appSettings
                            )
                        }

                        composable(
                            route = Routes.RECIPE_DETAIL,
                            arguments = listOf(navArgument("recipeId") { type = NavType.LongType })
                        ) { entry ->
                            val recipeId = entry.arguments?.getLong("recipeId") ?: 0L
                            val detailViewModel: RecipeDetailViewModel = viewModel(
                                key = "detail_$recipeId",
                                factory = BreadyViewModelFactory(container, appContext, recipeId = recipeId)
                            )
                            val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()
                            RecipeDetailScreen(
                                uiState = detailState,
                                onBack = { navController.popBackStack() },
                                onEditClick = { id -> navController.navigate(Routes.edit(id)) },
                                onShareClick = { recipeDetails ->
                                    pendingShareRecipes = listOf(recipeDetails)
                                },
                                onCloneClick = { copiedName ->
                                    detailViewModel.cloneRecipe(copiedName) { newId ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(R.string.recipe_cloned_message, copiedName)
                                            )
                                        }
                                        navController.navigate(Routes.edit(newId))
                                    }
                                },
                                onDeleteConfirm = {
                                    detailViewModel.deleteRecipe {
                                        navController.popBackStack()
                                    }
                                },
                                onTargetWeightChange = detailViewModel::updateTargetDoughWeightText,
                                onMultiplierSelected = detailViewModel::applyMultiplier,
                                onResetScale = detailViewModel::resetToOneX,
                                onSaveScaledNewRecipe = { scaledName ->
                                    detailViewModel.saveScaledAsNewRecipe(scaledName) { newId ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(R.string.scaled_recipe_saved_message, scaledName)
                                            )
                                        }
                                        navController.navigate(Routes.detail(newId))
                                    }
                                },
                                onOpenTimer = {
                                    navController.navigate(Routes.TIMER) {
                                        launchSingleTop = true
                                    }
                                },
                                appSettings = appSettings
                            )
                        }

                        composable(Routes.RECIPE_CREATE) {
                            val editViewModel: RecipeEditViewModel = viewModel(
                                key = "create_recipe",
                                factory = BreadyViewModelFactory(container, appContext, recipeId = null)
                            )
                            val editState by editViewModel.uiState.collectAsStateWithLifecycle()
                            RecipeEditScreen(
                                uiState = editState,
                                onBack = { navController.popBackStack() },
                                onNameChange = editViewModel::updateName,
                                onNotesChange = editViewModel::updateNotes,
                                onSharedByChange = editViewModel::updateSharedBy,
                                onAddIngredient = editViewModel::addIngredient,
                                onUpdateIngredient = editViewModel::updateIngredient,
                                onRemoveIngredient = editViewModel::removeIngredient,
                                onAddStep = editViewModel::addStep,
                                onUpdateStep = editViewModel::updateStep,
                                onMoveStep = editViewModel::moveStep,
                                onRemoveStep = editViewModel::removeStep,
                                onSave = {
                                    editViewModel.saveRecipe { savedId ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(R.string.recipe_saved_message)
                                            )
                                        }
                                        navController.navigate(Routes.detail(savedId)) {
                                            popUpTo(Routes.RECIPE_CREATE) { inclusive = true }
                                        }
                                    }
                                }
                            )
                        }

                        composable(
                            route = Routes.RECIPE_EDIT,
                            arguments = listOf(navArgument("recipeId") { type = NavType.LongType })
                        ) { entry ->
                            val recipeId = entry.arguments?.getLong("recipeId") ?: 0L
                            val editViewModel: RecipeEditViewModel = viewModel(
                                key = "edit_$recipeId",
                                factory = BreadyViewModelFactory(container, appContext, recipeId = recipeId)
                            )
                            val editState by editViewModel.uiState.collectAsStateWithLifecycle()
                            RecipeEditScreen(
                                uiState = editState,
                                onBack = { navController.popBackStack() },
                                onNameChange = editViewModel::updateName,
                                onNotesChange = editViewModel::updateNotes,
                                onSharedByChange = editViewModel::updateSharedBy,
                                onAddIngredient = editViewModel::addIngredient,
                                onUpdateIngredient = editViewModel::updateIngredient,
                                onRemoveIngredient = editViewModel::removeIngredient,
                                onAddStep = editViewModel::addStep,
                                onUpdateStep = editViewModel::updateStep,
                                onMoveStep = editViewModel::moveStep,
                                onRemoveStep = editViewModel::removeStep,
                                onSave = {
                                    editViewModel.saveRecipe { savedId ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                resources.getString(R.string.recipe_saved_message)
                                            )
                                        }
                                        navController.navigate(Routes.detail(savedId)) {
                                            popUpTo(Routes.RECIPE_EDIT) { inclusive = true }
                                        }
                                    }
                                }
                            )
                        }

                        composable(Routes.TIMER) {
                            TimerScreen(
                                uiState = timerUiState,
                                onLabelChange = timerViewModel::updateLabelInput,
                                onDurationChange = timerViewModel::updateDurationInput,
                                onSelectPresetMinutes = timerViewModel::selectPresetMinutes,
                                onStartTimer = timerViewModel::startTimer,
                                onAddMinutes = timerViewModel::addMinutes,
                                onResetTimer = timerViewModel::resetTimer,
                                onClearTimer = timerViewModel::clearTimer,
                                onOpenSettings = {
                                    navController.navigate(Routes.SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                onExportJson = {
                                    exportLauncher.launch(resources.getString(R.string.export_default_filename))
                                },
                                onImportJson = {
                                    importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
                                }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                settings = appSettings,
                                onBack = { navController.popBackStack() },
                                onShareableNameChange = container.settingsRepository::updateShareableName,
                                onShareNameByDefaultChange = container.settingsRepository::updateShareNameByDefault,
                                onWeightUnitChange = container.settingsRepository::updateWeightUnit,
                                onAmbientTempUnitChange = container.settingsRepository::updateAmbientTempUnit,
                                onOvenTempUnitChange = container.settingsRepository::updateOvenTempUnit
                            )
                        }
                    }
                }
            }
        }
    }

    pendingShareRecipes?.let { recipesToShare ->
        ShareRecipeDialog(
            recipeCount = recipesToShare.size,
            initialSenderName = appSettings.defaultShareSenderName,
            allowPlainText = recipesToShare.size == 1,
            onDismiss = { pendingShareRecipes = null },
            onShareFile = { senderName ->
                container.settingsRepository.rememberNameFromShareDialog(senderName)
                pendingShareRecipes = null
                scope.launch {
                    runCatching {
                        val chooserTitle = resources.getString(R.string.share_chooser_title)
                        val shareIntent = withContext(Dispatchers.IO) {
                            RecipeShareHelper.createShareFileIntent(
                                context = context,
                                recipes = recipesToShare,
                                sharedBy = senderName,
                                appVersionName = BuildConfig.VERSION_NAME,
                                appVersionCode = BuildConfig.VERSION_CODE,
                                chooserTitle = chooserTitle
                            )
                        }
                        context.startActivity(shareIntent)
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(
                            resources.getString(R.string.share_error, err.localizedMessage ?: "Error")
                        )
                    }
                }
            },
            onSharePlainText = if (recipesToShare.size == 1) {
                { senderName ->
                    container.settingsRepository.rememberNameFromShareDialog(senderName)
                    pendingShareRecipes = null
                    runCatching {
                        val chooserTitle = resources.getString(R.string.share_chooser_title)
                        val textIntent = RecipeShareHelper.createShareTextIntent(
                            context = context,
                            recipe = recipesToShare.first(),
                            sharedBy = senderName,
                            settings = appSettings,
                            chooserTitle = chooserTitle
                        )
                        context.startActivity(textIntent)
                    }.onFailure { err ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.share_error, err.localizedMessage ?: "Error")
                            )
                        }
                    }
                }
            } else {
                null
            }
        )
    }

    pendingImportSession?.let { session ->
        ImportPreviewDialog(
            session = session,
            onUpdateAction = { index, action ->
                pendingImportSession = session.copy(
                    candidates = session.candidates.map { candidate ->
                        if (candidate.index == index) candidate.copy(action = action) else candidate
                    }
                )
            },
            onKeepAllConflicts = {
                pendingImportSession = session.copy(
                    candidates = session.candidates.map { candidate ->
                        if (candidate.conflictKind != ImportConflictKind.NEW) {
                            candidate.copy(action = ImportResolutionAction.KEEP_BOTH_RENAMED)
                        } else {
                            candidate
                        }
                    }
                )
            },
            onSkipAllConflicts = {
                pendingImportSession = session.copy(
                    candidates = session.candidates.map { candidate ->
                        if (candidate.conflictKind != ImportConflictKind.NEW) {
                            candidate.copy(action = ImportResolutionAction.SKIP)
                        } else {
                            candidate
                        }
                    }
                )
            },
            onConfirmImport = {
                val toApply = session.candidates
                pendingImportSession = null
                scope.launch {
                    runCatching {
                        listViewModel.applyImportCandidates(toApply)
                    }.onSuccess { appliedCount ->
                        snackbarHostState.showSnackbar(
                            resources.getString(R.string.import_success, appliedCount)
                        )
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar(
                            resources.getString(R.string.import_error, err.localizedMessage ?: "Error")
                        )
                    }
                }
            },
            onDismiss = { pendingImportSession = null }
        )
    }
}

@Composable
private fun ActiveTimerTopBanner(
    stageName: String,
    remainingMillis: Long,
    isOvertime: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (isOvertime) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Timer, contentDescription = null)
            val timeFormatted = formatDurationMillis(abs(remainingMillis))
            Text(
                text = if (isOvertime) {
                    stringResource(R.string.timer_overtime_banner, stageName, timeFormatted)
                } else {
                    stringResource(R.string.timer_active_banner, stageName, timeFormatted)
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

private suspend fun writeTextToUri(context: Context, uri: Uri, content: String) {
    withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(content)
            }
        } ?: error("Unable to open output stream")
    }
}

private suspend fun readTextFromUri(context: Context, uri: Uri): String {
    return withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readText()
            }
        } ?: error("Unable to open input stream")
    }
}
