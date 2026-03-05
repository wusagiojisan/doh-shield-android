package com.wesleywei.dohshield.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.wesleywei.dohshield.feature.home.HomeScreen
import com.wesleywei.dohshield.feature.querylog.QueryLogScreen
import com.wesleywei.dohshield.feature.settings.AppExclusionScreen
import com.wesleywei.dohshield.feature.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val QUERY_LOG = "query_log"
    const val APP_EXCLUSION = "app_exclusion"
}

@Composable
fun AppNavGraph(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateToQueryLog = { navController.navigate(Routes.QUERY_LOG) }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToAppExclusion = { navController.navigate(Routes.APP_EXCLUSION) }
            )
        }
        composable(Routes.QUERY_LOG) {
            QueryLogScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Routes.APP_EXCLUSION) {
            AppExclusionScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
