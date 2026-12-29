package com.studytracker.app.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.studytracker.app.R
import com.studytracker.app.di.AppContainer
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.screens.apps.AppControlScreen
import com.studytracker.app.ui.screens.apps.AppControlViewModel
import com.studytracker.app.ui.screens.focus.FocusModeViewModel
import com.studytracker.app.ui.screens.focus.StrictStudyModeScreen
import com.studytracker.app.ui.screens.home.HomeScreen
import com.studytracker.app.ui.screens.home.HomeViewModel
import com.studytracker.app.ui.screens.onboarding.OnboardingScreen
import com.studytracker.app.ui.screens.reports.ReportsScreen
import com.studytracker.app.ui.screens.reports.ReportsViewModel
import com.studytracker.app.ui.screens.settings.SettingsScreen
import com.studytracker.app.ui.screens.settings.SettingsViewModel
import com.studytracker.app.ui.screens.study.StudyScreen
import com.studytracker.app.ui.screens.study.StudyViewModel
import com.studytracker.app.ui.theme.StudyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

sealed class Routes(val route: String) {
    data object Onboarding : Routes("onboarding")
    data object Home : Routes("home")
    data object Apps : Routes("apps")
    data object Study : Routes("study")
    data object Reports : Routes("reports")
    data object FocusMode : Routes("focus_mode")
    data object Settings : Routes("settings")
}

private data class BottomTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomTab(Routes.Home.route, R.string.nav_home, AppIcons.Home),
    BottomTab(Routes.Apps.route, R.string.nav_apps, AppIcons.AppsGrid),
    BottomTab(Routes.Study.route, R.string.nav_study, AppIcons.GraduationCap),
    BottomTab(Routes.Reports.route, R.string.nav_reports, AppIcons.BarChart)
)

@Composable
fun StudyTrackerNavRoot(
    container: AppContainer,
    showOnboarding: Boolean
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute in bottomTabs.map { it.route }
    val colors = StudyTheme.colors

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            if (showBottomBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.navBarBg)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.6f), thickness = 0.8.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = backStack?.destination?.hierarchy?.any { it.route == tab.route } == true
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) colors.orangeGlowTint
                                            else androidx.compose.ui.graphics.Color.Transparent
                                        )
                                        .padding(horizontal = 14.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = stringResource(tab.labelRes),
                                        tint = if (selected) colors.orangeBright else colors.textSecondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) colors.orangeBright else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (showOnboarding) Routes.Onboarding.route else Routes.Home.route,
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(140)) },
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
        ) {
            composable(Routes.Onboarding.route) {
                val scope = rememberCoroutineScope()
                OnboardingScreen(
                    onComplete = {
                        scope.launch(Dispatchers.IO) {
                            container.preferences.setOnboardingCompleted(true)
                        }
                        navController.navigate(Routes.Home.route) {
                            popUpTo(Routes.Onboarding.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.Home.route) {
                val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
                HomeScreen(
                    viewModel = vm,
                    onOpenSettings = { navController.navigate(Routes.Settings.route) },
                    onOpenAllApps = {
                        navController.navigate(Routes.Apps.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenFocusMode = { navController.navigate(Routes.FocusMode.route) },
                    onOpenReports = {
                        navController.navigate(Routes.Reports.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(Routes.Apps.route) {
                val vm: AppControlViewModel = viewModel(factory = AppControlViewModel.Factory(container))
                AppControlScreen(viewModel = vm)
            }

            composable(Routes.Study.route) {
                val vm: StudyViewModel = viewModel(factory = StudyViewModel.Factory(container))
                StudyScreen(
                    viewModel = vm,
                    onOpenFocusMode = { navController.navigate(Routes.FocusMode.route) }
                )
            }

            composable(Routes.Reports.route) {
                val vm: ReportsViewModel = viewModel(factory = ReportsViewModel.Factory(container))
                ReportsScreen(viewModel = vm)
            }

            composable(Routes.FocusMode.route) {
                val vm: FocusModeViewModel = viewModel(factory = FocusModeViewModel.Factory(container))
                StrictStudyModeScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.Settings.route) {
                val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))
                SettingsScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
