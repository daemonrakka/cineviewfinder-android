package com.cineviewfinder.app.ui.navigation

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cineviewfinder.app.data.preferences.UserSettings
import com.cineviewfinder.app.ui.screens.camera.CameraViewfinderScreen
import com.cineviewfinder.app.ui.screens.projects.ProjectListScreen
import com.cineviewfinder.app.ui.screens.settings.SettingsScreen
import com.cineviewfinder.app.ui.screens.shotdetail.ShotDetailScreen
import com.cineviewfinder.app.ui.screens.storyboard.StoryboardScreen

object CineRoutes {
    const val PROJECTS = "projects"
    const val STORYBOARD = "storyboard/{projectId}"
    const val CAMERA = "camera/{projectId}"
    const val SHOT_DETAIL = "shot/{shotId}"
    const val SETTINGS = "settings"

    fun storyboard(projectId: Long) = "storyboard/$projectId"
    fun camera(projectId: Long) = "camera/$projectId"
    fun shotDetail(shotId: Long) = "shot/$shotId"
}

@Composable
fun CineNavGraph(
    windowSizeClass: WindowSizeClass,
    userSettings: UserSettings
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = CineRoutes.PROJECTS
    ) {
        composable(CineRoutes.PROJECTS) {
            ProjectListScreen(
                windowSizeClass = windowSizeClass,
                biometricEnabled = userSettings.biometricUnlockEnabled,
                onOpenProject = { projectId ->
                    navController.navigate(CineRoutes.storyboard(projectId))
                },
                onOpenSettings = {
                    navController.navigate(CineRoutes.SETTINGS)
                }
            )
        }

        composable(
            route = CineRoutes.STORYBOARD,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) {
            StoryboardScreen(
                windowSizeClass = windowSizeClass,
                userSettings = userSettings,
                onNavigateBack = { navController.popBackStack() },
                onOpenCamera = { projectId ->
                    navController.navigate(CineRoutes.camera(projectId))
                },
                onOpenShotDetail = { shotId ->
                    navController.navigate(CineRoutes.shotDetail(shotId))
                }
            )
        }

        composable(
            route = CineRoutes.CAMERA,
            arguments = listOf(navArgument("projectId") { type = NavType.LongType })
        ) {
            CameraViewfinderScreen(
                windowSizeClass = windowSizeClass,
                userSettings = userSettings,
                onClose = { navController.popBackStack() },
                onOpenShotDetail = { shotId ->
                    navController.navigate(CineRoutes.shotDetail(shotId))
                }
            )
        }

        composable(
            route = CineRoutes.SHOT_DETAIL,
            arguments = listOf(navArgument("shotId") { type = NavType.LongType })
        ) {
            ShotDetailScreen(
                windowSizeClass = windowSizeClass,
                gpsFormat = userSettings.gpsFormat,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(CineRoutes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
