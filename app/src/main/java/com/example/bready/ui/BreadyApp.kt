package com.example.bready.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.example.bready.AppContainer
import com.example.bready.R
import com.example.bready.data.timer.NotificationHelper
import com.example.bready.ui.components.WheatBackdrop
import com.example.bready.ui.recipes.RecipeDetailScreen
import com.example.bready.ui.recipes.RecipeDetailViewModel
import com.example.bready.ui.recipes.RecipeEditScreen
import com.example.bready.ui.recipes.RecipeEditViewModel
import com.example.bready.ui.recipes.RecipeListScreen
import com.example.bready.ui.recipes.RecipeListViewModel
import com.example.bready.ui.timer.TimerScreen
import com.example.bready.ui.timer.TimerViewModel
import com.example.bready.ui.timer.formatDurationMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private object Routes {
    const val RECIPE_LIST = "recipes"
    const val RECIPE_DETAIL = "recipe_detail/{recipeId}"
    const val RECIPE_CREATE = "recipe_create"
    const val RECIPE_EDIT = "recipe_edit/{recipeId}"
    const val TIMER = "timer"

    fun detail(recipeId: Long) = "recipe_detail/$recipeId"
    fun edit(recipeId: Long) = "recipe_edit/$recipeId"
}

@Composable
fun BreadyApp(
    container: AppContainer,
    timerNavNonce: Int = 0
) {
    val context = LocalContext.current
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

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully regardless of result */ }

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
                    context.getString(R.string.export_success, count)
                )
            }.onFailure { err ->
                snackbarHostState.showSnackbar(
                    context.getString(R.string.export_error, err.localizedMessage ?: "Error")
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
                val raw = readTextFromUri(context, uri)
                listViewModel.importRecipesJson(raw)
            }.onSuccess { importedCount ->
                val message = if (importedCount > 0) {
                    context.getString(R.string.import_success, importedCount)
                } else {
                    context.getString(R.string.import_empty_error)
                }
                snackbarHostState.showSnackbar(message)
            }.onFailure { err ->
                snackbarHostState.showSnackbar(
                    context.getString(R.string.import_error, err.localizedMessage ?: "Error")
                )
            }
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
                    stageName = timerUiState.timer.stageName,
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
                                        context.getString(R.string.recipe_cloned_message, copiedName)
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
                                        context.getString(R.string.recipe_deleted_message, deletedName)
                                    )
                                }
                            }
                        },
                        onExportJson = {
                            exportLauncher.launch(context.getString(R.string.export_default_filename))
                        },
                        onImportJson = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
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
                        onCloneClick = { copiedName ->
                            detailViewModel.cloneRecipe(copiedName) { newId ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.recipe_cloned_message, copiedName)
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
                                        context.getString(R.string.scaled_recipe_saved_message, scaledName)
                                    )
                                }
                                navController.navigate(Routes.detail(newId))
                            }
                        },
                        onStartStepTimer = { id, recipeName, step ->
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            timerViewModel.startFromRecipeStep(id, recipeName, step)
                            navController.navigate(Routes.TIMER) {
                                launchSingleTop = true
                            }
                        }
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
                                        context.getString(R.string.recipe_saved_message)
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
                                        context.getString(R.string.recipe_saved_message)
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
                        onCustomStageNameChange = timerViewModel::updateCustomStageName,
                        onCustomDurationChange = timerViewModel::updateCustomDurationText,
                        onStartCustomTimer = timerViewModel::startCustomTimer,
                        onAddMinutes = timerViewModel::addMinutes,
                        onFinishAndLog = {
                            timerViewModel.finishAndLogStage { stageName, elapsedMins, loggedToRecipe ->
                                scope.launch {
                                    val msgRes = if (loggedToRecipe) {
                                        R.string.timer_logged_message
                                    } else {
                                        R.string.timer_finished_standalone
                                    }
                                    snackbarHostState.showSnackbar(
                                        context.getString(msgRes, stageName, elapsedMins)
                                    )
                                }
                            }
                        },
                        onDiscardTimer = timerViewModel::discardTimer,
                        onExportJson = {
                            exportLauncher.launch(context.getString(R.string.export_default_filename))
                        },
                        onImportJson = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }
                    )
                }
            }
        }
    }
        }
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
