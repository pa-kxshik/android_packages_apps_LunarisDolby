/*
 * Copyright (C) 2024-2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.lunaris.dolby.ui.viewmodel.AppProfileViewModel
import org.lunaris.dolby.ui.viewmodel.DolbyViewModel
import org.lunaris.dolby.ui.viewmodel.EqualizerViewModel

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Equalizer : Screen("equalizer")
    object Tuning : Screen("tuning")
    object AppProfiles : Screen("app_profiles")
    object AutoEq : Screen("autoeq")
    object ImportExport : Screen("import_export")
    object Credits : Screen("credits")
}

@Composable
fun DolbyNavHost(
    dolbyViewModel: DolbyViewModel,
    equalizerViewModel: EqualizerViewModel
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        enterTransition = { slideInHorizontally { it / 5 } + fadeIn(tween(200)) },
        exitTransition = { fadeOut(tween(150)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { slideOutHorizontally { it / 5 } + fadeOut(tween(150)) }
    ) {
        composable(Screen.Home.route) { HomeScreen(dolbyViewModel, navController) }
        composable(Screen.Equalizer.route) { EqualizerScreen(equalizerViewModel, navController) }
        composable(Screen.Tuning.route) { TuningScreen(dolbyViewModel, navController) }
        composable(Screen.AppProfiles.route) {
            AppProfileScreen(viewModel<AppProfileViewModel>(), navController)
        }
        composable(Screen.AutoEq.route) { AutoEqScreen(equalizerViewModel, navController) }
        composable(Screen.ImportExport.route) {
            PresetImportExportScreen(equalizerViewModel, navController)
        }
        composable(Screen.Credits.route) { CreditsPage(onBack = { navController.navigateUp() }) }
    }
}
