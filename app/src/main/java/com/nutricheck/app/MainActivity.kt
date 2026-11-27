package com.nutricheck.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nutricheck.app.model.DraftIngredient
import com.nutricheck.app.model.MealSource
import com.nutricheck.app.model.MealType
import com.nutricheck.app.ui.NutriViewModel
import com.nutricheck.app.ui.screens.AddHubScreen
import com.nutricheck.app.ui.screens.AnalysisScreen
import com.nutricheck.app.ui.screens.BarcodeScannerScreen
import com.nutricheck.app.ui.screens.DishWizardScreen
import com.nutricheck.app.ui.screens.MealEditorScreen
import com.nutricheck.app.ui.screens.ProfileScreen
import com.nutricheck.app.ui.screens.TodayScreen
import com.nutricheck.app.ui.theme.NutriCheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NutriCheckTheme {
                NutriCheckApp()
            }
        }
    }
}

private object Routes {
    const val TODAY = "today"
    const val ANALYSIS = "analysis"
    const val ADD = "add"
    const val PROFILE = "profile"
    const val WIZARD = "wizard"
    const val EDITOR = "editor"
    const val BARCODE = "barcode"
}

@Composable
fun NutriCheckApp(vm: NutriViewModel = viewModel()) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedDate by vm.selectedDate.collectAsStateWithLifecycle()
    val todaySummary by vm.todaySummary.collectAsStateWithLifecycle()
    val weekSummaries by vm.weekSummaries.collectAsStateWithLifecycle()
    val monthSummaries by vm.monthSummaries.collectAsStateWithLifecycle()
    val targets by vm.dailyTargets.collectAsStateWithLifecycle()
    val meals by vm.mealsForSelectedDate.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val catalog by vm.catalog.collectAsStateWithLifecycle()
    val draft by vm.draft.collectAsStateWithLifecycle()
    val photoAnalysis by vm.photoAnalysis.collectAsStateWithLifecycle()
    val isAnalyzingPhoto by vm.isAnalyzingPhoto.collectAsStateWithLifecycle()
    val onlineResults by vm.onlineSearchResults.collectAsStateWithLifecycle()
    val isSearchingOnline by vm.isSearchingOnline.collectAsStateWithLifecycle()
    val announcement by vm.statusAnnouncement.collectAsStateWithLifecycle()

    var pendingMealType by remember { mutableStateOf(MealType.LUNCH) }
    var wizardPhotoPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(announcement) {
        announcement?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearAnnouncement()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in setOf(Routes.TODAY, Routes.ANALYSIS, Routes.ADD, Routes.PROFILE)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.TODAY,
                        onClick = { navController.navigate(Routes.TODAY) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Heute") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.ANALYSIS,
                        onClick = { navController.navigate(Routes.ANALYSIS) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                        label = { Text("Analyse") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.ADD,
                        onClick = { navController.navigate(Routes.ADD) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.AddCircle, contentDescription = null) },
                        label = { Text("Erfassen") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PROFILE,
                        onClick = { navController.navigate(Routes.PROFILE) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                        label = { Text("Profil") }
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            NavHost(navController = navController, startDestination = Routes.TODAY) {
                composable(Routes.TODAY) {
                    TodayScreen(
                        selectedDate = selectedDate,
                        summary = todaySummary,
                        targets = targets,
                        meals = meals,
                        onPreviousDay = { vm.shiftDate(-1) },
                        onNextDay = { vm.shiftDate(1) },
                        onSelectToday = { vm.selectDate(java.time.LocalDate.now()) },
                        onAddWater = { vm.addWater(it) },
                        onAddMealForType = { type ->
                            pendingMealType = type
                            navController.navigate(Routes.ADD)
                        },
                        onEditMeal = { mealId ->
                            vm.loadMealForEditing(mealId) {
                                navController.navigate(Routes.EDITOR)
                            }
                        },
                        onDeleteMeal = { vm.deleteMeal(it) },
                        onOpenAnalysis = { navController.navigate(Routes.ANALYSIS) }
                    )
                }

                composable(Routes.ANALYSIS) {
                    AnalysisScreen(
                        todaySummary = todaySummary,
                        weekSummaries = weekSummaries,
                        monthSummaries = monthSummaries,
                        targets = targets,
                        onSelectDateFromCalendar = { date ->
                            vm.selectDate(date)
                            navController.navigate(Routes.TODAY)
                        }
                    )
                }

                composable(Routes.ADD) {
                    AddHubScreen(
                        defaultMealType = pendingMealType,
                        onPhotoCaptured = { uri, savedPath ->
                            wizardPhotoPath = savedPath
                            vm.analyzePhoto(uri)
                            navController.navigate(Routes.WIZARD)
                        },
                        onOpenBarcodeScanner = {
                            navController.navigate(Routes.BARCODE)
                        },
                        onOpenDishWizard = {
                            wizardPhotoPath = null
                            navController.navigate(Routes.WIZARD)
                        },
                        onOpenManualEditor = {
                            vm.startNewDraft(mealType = pendingMealType, source = MealSource.MANUAL)
                            navController.navigate(Routes.EDITOR)
                        }
                    )
                }

                composable(Routes.WIZARD) {
                    DishWizardScreen(
                        photoPath = wizardPhotoPath,
                        photoAnalysis = if (wizardPhotoPath != null) photoAnalysis else null,
                        isAnalyzingPhoto = wizardPhotoPath != null && isAnalyzingPhoto,
                        catalog = catalog,
                        mealType = pendingMealType,
                        onBack = { navController.popBackStack() },
                        onContinueToEditor = { title, source, photo, ingredients ->
                            vm.startNewDraft(
                                mealType = pendingMealType,
                                source = source,
                                title = title,
                                photoPath = photo,
                                ingredients = ingredients
                            )
                            navController.navigate(Routes.EDITOR)
                        }
                    )
                }

                composable(Routes.BARCODE) {
                    BarcodeScannerScreen(
                        onBack = { navController.popBackStack() },
                        onBarcodeDetected = { code ->
                            vm.lookupBarcode(code) { item ->
                                if (item != null) {
                                    vm.startNewDraft(
                                        mealType = pendingMealType,
                                        source = MealSource.BARCODE,
                                        title = item.name,
                                        ingredients = listOf(
                                            DraftIngredient(
                                                name = item.name,
                                                grams = item.defaultPortionGrams,
                                                per100g = item.per100gProfile(),
                                                fromDatabase = true
                                            )
                                        )
                                    )
                                    navController.navigate(Routes.EDITOR) {
                                        popUpTo(Routes.BARCODE) { inclusive = true }
                                    }
                                } else {
                                    navController.popBackStack()
                                }
                            }
                        }
                    )
                }

                composable(Routes.EDITOR) {
                    MealEditorScreen(
                        draft = draft,
                        catalog = catalog,
                        onlineResults = onlineResults,
                        isSearchingOnline = isSearchingOnline,
                        onBack = { navController.popBackStack() },
                        onTitleChange = { vm.updateDraftTitle(it) },
                        onMealTypeChange = { vm.updateDraftMealType(it) },
                        onAddCatalogItem = { vm.addIngredientToDraft(it) },
                        onAddCustomIngredient = { name, grams, p -> vm.addCustomIngredientToDraft(name, grams, p) },
                        onUpdateGrams = { id, g -> vm.updateIngredientGrams(id, g) },
                        onRemoveIngredient = { vm.removeIngredientFromDraft(it) },
                        onSearchOnline = { vm.searchOnline(it) },
                        onSave = {
                            vm.saveCurrentDraft {
                                navController.navigate(Routes.TODAY) {
                                    popUpTo(Routes.TODAY) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        profile = profile,
                        targets = targets,
                        onSaveProfile = { vm.saveProfile(it) },
                        onExportBackup = { cb -> vm.exportBackup(cb) }
                    )
                }
            }
        }
    }
}
