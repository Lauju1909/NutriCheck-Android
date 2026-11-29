package com.nutricheck.app

import android.content.Context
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.nutricheck.app.ui.SpeechHelper
import com.nutricheck.app.ui.screens.AddHubScreen
import com.nutricheck.app.ui.screens.AnalysisScreen
import com.nutricheck.app.ui.screens.BarcodeScannerScreen
import com.nutricheck.app.ui.screens.DishWizardScreen
import com.nutricheck.app.ui.screens.MealEditorScreen
import com.nutricheck.app.ui.screens.NutritionLabelScannerScreen
import com.nutricheck.app.ui.screens.OnboardingScreen
import com.nutricheck.app.ui.screens.ProfileScreen
import com.nutricheck.app.ui.screens.RecipesScreen
import com.nutricheck.app.ui.screens.TodayScreen
import com.nutricheck.app.ui.screens.VoiceMealInputScreen
import com.nutricheck.app.ui.theme.NutriCheckTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NutriCheckAppRoot()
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
    const val RECIPES = "recipes"
    const val VOICE = "voice"
    const val LABEL_SCAN = "label_scan"
}

@Composable
fun NutriCheckAppRoot(vm: NutriViewModel = viewModel()) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("nutricheck_prefs", Context.MODE_PRIVATE) }
    var onboardingDone by remember { mutableStateOf(prefs.getBoolean("onboarding_done", false)) }
    val profile by vm.profile.collectAsStateWithLifecycle()

    NutriCheckTheme(highContrast = profile.highContrast) {
        if (!onboardingDone) {
            OnboardingScreen(
                initialProfile = profile,
                onComplete = { updated ->
                    vm.saveProfile(updated)
                    prefs.edit().putBoolean("onboarding_done", true).apply()
                    onboardingDone = true
                },
                onSkip = {
                    prefs.edit().putBoolean("onboarding_done", true).apply()
                    onboardingDone = true
                }
            )
        } else {
            NutriCheckApp(
                vm = vm,
                onReopenOnboarding = {
                    onboardingDone = false
                }
            )
        }
    }
}

@Composable
fun NutriCheckApp(
    vm: NutriViewModel = viewModel(),
    onReopenOnboarding: () -> Unit = {}
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val speechHelper = remember { SpeechHelper(context) }
    val isSpeaking by speechHelper.isSpeaking.collectAsStateWithLifecycle()
    DisposableEffect(Unit) {
        onDispose { speechHelper.shutdown() }
    }

    val selectedDate by vm.selectedDate.collectAsStateWithLifecycle()
    val todaySummary by vm.todaySummary.collectAsStateWithLifecycle()
    val weekBundle by vm.weekBundle.collectAsStateWithLifecycle()
    val monthBundle by vm.monthBundle.collectAsStateWithLifecycle()
    val targets by vm.dailyTargets.collectAsStateWithLifecycle()
    val meals by vm.mealsForSelectedDate.collectAsStateWithLifecycle()
    val latestMealsByType by vm.latestMealsByType.collectAsStateWithLifecycle()
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val dietaryPreferences by vm.dietaryPreferences.collectAsStateWithLifecycle()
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
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.TODAY,
                        onClick = { navController.navigate(Routes.TODAY) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Heute") },
                        modifier = Modifier.semantics {
                            stateDescription = if (currentRoute == Routes.TODAY) "Aktiv" else "Nicht aktiv"
                        }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.ANALYSIS,
                        onClick = { navController.navigate(Routes.ANALYSIS) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                        label = { Text("Analyse") },
                        modifier = Modifier.semantics {
                            stateDescription = if (currentRoute == Routes.ANALYSIS) "Aktiv" else "Nicht aktiv"
                        }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.ADD,
                        onClick = { navController.navigate(Routes.ADD) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.AddCircle, contentDescription = null) },
                        label = { Text("Erfassen") },
                        modifier = Modifier.semantics {
                            stateDescription = if (currentRoute == Routes.ADD) "Aktiv" else "Nicht aktiv"
                        }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.PROFILE,
                        onClick = { navController.navigate(Routes.PROFILE) { launchSingleTop = true } },
                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                        label = { Text("Profil") },
                        modifier = Modifier.semantics {
                            stateDescription = if (currentRoute == Routes.PROFILE) "Aktiv" else "Nicht aktiv"
                        }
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
                        latestMealsByType = latestMealsByType,
                        isSpeakingStatus = isSpeaking,
                        simpleLanguage = profile.simpleLanguage,
                        onPreviousDay = { vm.shiftDate(-1) },
                        onNextDay = { vm.shiftDate(1) },
                        onSelectToday = { vm.selectDate(java.time.LocalDate.now()) },
                        onToggleSpeakDailyStatus = {
                            if (isSpeaking) {
                                speechHelper.stop()
                            } else {
                                speechHelper.speak(vm.buildSpokenDailyStatus())
                            }
                        },
                        onSpeakCoachText = { speechHelper.speak(it) },
                        onRequestHonestEvaluation = { cb -> vm.requestHonestDailyEvaluation(cb) },
                        onRequestMealEvaluation = { mealType, cb -> vm.requestMealEvaluation(mealType, cb) },
                        onRequestCoachTip = { cb -> vm.requestDailyCoachTip(cb) },
                        onOpenVoiceInput = {
                            navController.navigate(Routes.VOICE)
                        },
                        onAddWater = { vm.addWater(it) },
                        onAddMealForType = { type ->
                            pendingMealType = type
                            navController.navigate(Routes.ADD)
                        },
                        onCopyLastMealForType = { lastMeal, type ->
                            pendingMealType = type
                            vm.copyMealIntoDraft(lastMeal, type)
                            navController.navigate(Routes.EDITOR)
                        },
                        onOpenRecipes = {
                            navController.navigate(Routes.RECIPES)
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
                        weekBundle = weekBundle,
                        monthBundle = monthBundle,
                        targets = targets,
                        catalog = catalog,
                        simpleLanguage = profile.simpleLanguage,
                        onSelectDateFromCalendar = { date ->
                            vm.selectDate(date)
                            navController.navigate(Routes.TODAY)
                        }
                    )
                }

                composable(Routes.ADD) {
                    AddHubScreen(
                        defaultMealType = pendingMealType,
                        lastMealForType = latestMealsByType[pendingMealType],
                        recipeCount = recipes.size,
                        onOpenVoiceInput = {
                            navController.navigate(Routes.VOICE)
                        },
                        onPhotoCaptured = { uri, savedPath ->
                            wizardPhotoPath = savedPath
                            vm.analyzePhoto(uri, savedPath)
                            navController.navigate(Routes.WIZARD)
                        },
                        onOpenNutritionLabelScanner = {
                            navController.navigate(Routes.LABEL_SCAN)
                        },
                        onOpenBarcodeScanner = {
                            navController.navigate(Routes.BARCODE)
                        },
                        onOpenDishWizard = {
                            wizardPhotoPath = null
                            navController.navigate(Routes.WIZARD)
                        },
                        onOpenRecipes = {
                            navController.navigate(Routes.RECIPES)
                        },
                        onCopyLastMeal = { lastMeal ->
                            vm.copyMealIntoDraft(lastMeal, pendingMealType)
                            navController.navigate(Routes.EDITOR)
                        },
                        onOpenManualEditor = {
                            vm.startNewDraft(mealType = pendingMealType, source = MealSource.MANUAL)
                            navController.navigate(Routes.EDITOR)
                        }
                    )
                }

                composable(Routes.VOICE) {
                    VoiceMealInputScreen(
                        defaultMealType = pendingMealType,
                        catalog = catalog,
                        simpleLanguage = profile.simpleLanguage,
                        isSpeaking = isSpeaking,
                        onSpeakText = { speechHelper.speak(it) },
                        onStopSpeaking = { speechHelper.stop() },
                        onParseSmart = { text, cb ->
                            vm.parseVoiceMealSmart(text, profile.simpleLanguage, cb)
                        },
                        onParseVoiceAudio = { audioFile, cb ->
                            vm.parseVoiceAudioSmart(audioFile, profile.simpleLanguage, cb)
                        },
                        onRefineVoiceAudio = { audioFile, prevTitle, prevSummary, cb ->
                            vm.refineVoiceAudioSmart(audioFile, prevTitle, prevSummary, profile.simpleLanguage, cb)
                        },
                        onRefineVoiceText = { prevTitle, prevSummary, correction, cb ->
                            vm.refineVoiceTextSmart(prevTitle, prevSummary, correction, profile.simpleLanguage, cb)
                        },
                        onBack = {
                            speechHelper.stop()
                            navController.popBackStack()
                        },
                        onSaveDirectly = { title, mealType, ingredients ->
                            vm.saveVoiceMealDirectly(title, mealType, ingredients) {
                                navController.navigate(Routes.TODAY) {
                                    popUpTo(Routes.TODAY) { inclusive = true }
                                }
                            }
                        },
                        onOpenInEditor = { title, mealType, ingredients ->
                            vm.startNewDraft(
                                mealType = mealType,
                                source = MealSource.MANUAL,
                                title = title,
                                ingredients = ingredients
                            )
                            navController.navigate(Routes.EDITOR)
                        },
                        onOpenDishWizard = {
                            wizardPhotoPath = null
                            navController.navigate(Routes.WIZARD)
                        }
                    )
                }

                composable(Routes.RECIPES) {
                    RecipesScreen(
                        recipes = recipes,
                        targetMealType = pendingMealType,
                        onBack = { navController.popBackStack() },
                        onCreateNewRecipeViaEditor = {
                            vm.startNewDraft(mealType = pendingMealType, source = MealSource.MANUAL)
                            navController.navigate(Routes.EDITOR)
                        },
                        onQuickLogRecipe = { recipe, portionFactor ->
                            vm.logRecipeDirectly(recipe, portionFactor, pendingMealType) {
                                navController.navigate(Routes.TODAY) {
                                    popUpTo(Routes.TODAY) { inclusive = true }
                                }
                            }
                        },
                        onOpenRecipeInEditor = { recipe, portionFactor ->
                            vm.loadRecipeIntoDraft(recipe, portionFactor, pendingMealType)
                            navController.navigate(Routes.EDITOR)
                        },
                        onDeleteRecipe = { vm.deleteRecipe(it) }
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
                        onRefinePhotoWithCorrection = { correction ->
                            vm.refinePhotoWithCorrection(correction)
                        },
                        onSaveDirectly = { title, source, photo, ingredients ->
                            vm.saveMealDirectly(
                                title = title,
                                mealType = pendingMealType,
                                source = source,
                                photoPath = photo,
                                ingredients = ingredients
                            ) {
                                navController.navigate(Routes.TODAY) {
                                    popUpTo(Routes.TODAY) { inclusive = true }
                                }
                            }
                        },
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

                composable(Routes.LABEL_SCAN) {
                    NutritionLabelScannerScreen(
                        isSpeaking = isSpeaking,
                        onSpeakText = { speechHelper.speak(it) },
                        onStopSpeaking = { speechHelper.stop() },
                        onScanPhoto = { uri, savedPath, cb ->
                            vm.scanNutritionLabel(uri, savedPath, cb)
                        },
                        onUseResultInEditor = { res ->
                            vm.startNewDraft(
                                mealType = pendingMealType,
                                source = MealSource.PHOTO,
                                title = res.productName,
                                ingredients = listOf(
                                    DraftIngredient(
                                        name = res.productName,
                                        grams = res.defaultPortionGrams,
                                        per100g = res.per100g,
                                        fromDatabase = false
                                    )
                                )
                            )
                            navController.navigate(Routes.EDITOR) {
                                popUpTo(Routes.LABEL_SCAN) { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.BARCODE) {
                    BarcodeScannerScreen(
                        onBack = { navController.popBackStack() },
                        onLookupBarcode = { code, cb ->
                            vm.lookupBarcode(code, cb)
                        },
                        onSupplementFiber = { item, fiber, cb ->
                            vm.updateScannedProductFiber(item, fiber, cb)
                        },
                        onConfirmProduct = { item ->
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
                        onSaveAsRecipe = { name, servings -> vm.saveDraftAsRecipe(name, servings) },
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
                        dietaryPreferences = dietaryPreferences,
                        onSaveDietaryPreferences = { vm.saveDietaryPreferences(it) },
                        onSaveProfile = { vm.saveProfile(it) },
                        onTestGeminiKey = { key, cb -> vm.testGeminiConnection(key, cb) },
                        onExportBackup = { cb -> vm.exportBackup(cb) },
                        onImportBackup = { raw, replace, cb -> vm.importBackup(raw, replace, cb) },
                        onExportDoctorCsv = { cb -> vm.exportDoctorCsv(cb) },
                        onReopenOnboarding = onReopenOnboarding,
                        onAnnounce = { vm.announce(it) }
                    )
                }
            }
        }
    }
}
