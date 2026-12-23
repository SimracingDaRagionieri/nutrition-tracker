package com.nutritrack.app.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.window.DialogProperties
import com.nutritrack.app.ui.components.MEDICAL_NOTICE_FULL
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.domain.model.MealSlot
import com.nutritrack.app.ui.MainViewModel
import com.nutritrack.app.ui.ProfileState
import com.nutritrack.app.ui.screens.activity.ActivityScreen
import com.nutritrack.app.ui.screens.dashboard.DashboardScreen
import com.nutritrack.app.ui.screens.diary.DiaryScreen
import com.nutritrack.app.ui.screens.food.CustomFoodScreen
import com.nutritrack.app.ui.screens.food.FoodSearchScreen
import com.nutritrack.app.ui.screens.onboarding.ProfileScreen
import com.nutritrack.app.ui.screens.plan.ShoppingScreen
import com.nutritrack.app.ui.screens.plan.WeekScreen
import com.nutritrack.app.ui.screens.progress.ProgressScreen
import com.nutritrack.app.ui.screens.scanner.ScannerScreen
import com.nutritrack.app.ui.screens.settings.SettingsScreen
import java.time.LocalDate

object Routes {
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val DIARY = "diary"
    const val ACTIVITY = "activity"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val EDIT_PROFILE = "edit_profile"
    const val FOOD = "food/{day}/{slot}"
    const val WEEK = "week"
    const val SHOPPING = "shopping"
    const val SCANNER = "scanner"
    const val CUSTOM_FOOD = "custom_food?barcode={barcode}"

    fun food(date: LocalDate, slot: MealSlot) = "food/${date.toEpochDay()}/${slot.name}"
    fun customFood(barcode: String?) = if (barcode == null) "custom_food" else "custom_food?barcode=$barcode"

    const val KEY_BARCODE = "scanned_barcode"
}

private data class TopLevel(val route: String, val label: String, val icon: ImageVector)

private val topLevel = listOf(
    TopLevel(Routes.DASHBOARD, "Oggi", Icons.Filled.Dashboard),
    TopLevel(Routes.DIARY, "Diario", Icons.AutoMirrored.Filled.MenuBook),
    TopLevel(Routes.ACTIVITY, "Sport", Icons.Filled.FitnessCenter),
    TopLevel(Routes.PROGRESS, "Progressi", Icons.Filled.ShowChart),
    TopLevel(Routes.SETTINGS, "Impostazioni", Icons.Filled.Settings),
)

@Composable
fun NutriNavHost(
    container: AppContainer,
    pendingSlot: MealSlot?,
    onPendingSlotConsumed: () -> Unit,
    pendingDay: LocalDate? = null,
    onPendingDayConsumed: () -> Unit = {},
) {
    CompositionLocalProvider(LocalAppContainer provides container) {
        val mainVm = containerViewModel { MainViewModel(it) }
        val profileState by mainVm.profileState.collectAsStateWithLifecycle()
        when (profileState) {
            ProfileState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> {
                AppNav(mainVm, startOnboarding = profileState is ProfileState.Missing, pendingSlot, onPendingSlotConsumed, pendingDay, onPendingDayConsumed)
                val ready = profileState as? ProfileState.Ready
                if (ready != null && !ready.profile.disclaimerAccepted) {
                    DisclaimerDialog(onAccept = { mainVm.acceptDisclaimer() })
                }
            }
        }
    }
}

@Composable
private fun AppNav(
    mainVm: MainViewModel,
    startOnboarding: Boolean,
    pendingSlot: MealSlot?,
    onPendingSlotConsumed: () -> Unit,
    pendingDay: LocalDate?,
    onPendingDayConsumed: () -> Unit,
) {
    val nav = rememberNavController()
    // La destinazione iniziale si decide una volta sola: dopo l'onboarding si naviga esplicitamente.
    val startRoute = remember { if (startOnboarding) Routes.ONBOARDING else Routes.DASHBOARD }
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = topLevel.any { it.route == currentRoute }

    // Permesso notifiche richiesto al primo ingresso nell'app (Android 13+).
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(startOnboarding) {
        if (!startOnboarding && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) { mainVm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(pendingSlot, startOnboarding) {
        if (pendingSlot != null && !startOnboarding) {
            nav.navigate(Routes.food(LocalDate.now(), pendingSlot))
            onPendingSlotConsumed()
        }
    }

    LaunchedEffect(pendingDay, startOnboarding) {
        if (pendingDay != null && !startOnboarding) {
            mainVm.setDate(pendingDay)
            nav.popBackStack(Routes.DASHBOARD, inclusive = false)
            onPendingDayConsumed()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevel.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = { nav.navigateTopLevel(item.route) },
                            icon = { Icon(item.icon, item.label) },
                            label = { Text(item.label, maxLines = 1) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = startRoute,
        ) {
            composable(Routes.ONBOARDING) {
                ProfileScreen(
                    onDone = {
                        nav.navigate(Routes.DASHBOARD) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    },
                    onBack = null,
                )
            }
            composable(Routes.EDIT_PROFILE) {
                ProfileScreen(onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() })
            }
            composable(Routes.DASHBOARD) { 
                DashboardScreen(mainVm, padding, onWeek = { nav.navigate(Routes.WEEK) }, onShopping = { nav.navigate(Routes.SHOPPING) })
            }
            composable(Routes.WEEK) { WeekScreen(mainVm, onBack = { nav.popBackStack() }) }
            composable(Routes.SHOPPING) { ShoppingScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.DIARY) {
                DiaryScreen(mainVm, padding, onAddFood = { d, s -> nav.navigate(Routes.food(d, s)) })
            }
            composable(Routes.ACTIVITY) { ActivityScreen(mainVm, padding) }
            composable(Routes.PROGRESS) { ProgressScreen(padding) }
            composable(Routes.SETTINGS) { SettingsScreen(mainVm, padding, onEditProfile = { nav.navigate(Routes.EDIT_PROFILE) }) }
            composable(
                Routes.FOOD,
                arguments = listOf(
                    navArgument("day") { type = NavType.LongType },
                    navArgument("slot") { type = NavType.StringType },
                ),
            ) { entry ->
                val day = entry.arguments?.getLong("day") ?: LocalDate.now().toEpochDay()
                val slot = MealSlot.entries.firstOrNull { it.name == entry.arguments?.getString("slot") } ?: MealSlot.EXTRA
                val scanned by entry.savedStateHandle.getStateFlow<String?>(Routes.KEY_BARCODE, null).collectAsStateWithLifecycle()
                FoodSearchScreen(
                    date = LocalDate.ofEpochDay(day),
                    slot = slot,
                    scannedBarcode = scanned,
                    onBarcodeConsumed = { entry.savedStateHandle[Routes.KEY_BARCODE] = null },
                    onScan = { nav.navigate(Routes.SCANNER) },
                    onCreateFood = { bc -> nav.navigate(Routes.customFood(bc)) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.SCANNER) {
                ScannerScreen(
                    onResult = { code ->
                        nav.previousBackStackEntry?.savedStateHandle?.set(Routes.KEY_BARCODE, code)
                        nav.popBackStack()
                    },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.CUSTOM_FOOD,
                arguments = listOf(navArgument("barcode") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                CustomFoodScreen(initialBarcode = entry.arguments?.getString("barcode"), onDone = { nav.popBackStack() })
            }
        }
    }
}

@Composable
private fun DisclaimerDialog(onAccept: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Prima di iniziare") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(MEDICAL_NOTICE_FULL, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { Button(onClick = onAccept) { Text("Ho capito") } },
    )
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
