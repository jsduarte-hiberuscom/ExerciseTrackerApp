package com.exercisetracker.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.exercisetracker.app.ui.detail.DetailRoute
import com.exercisetracker.app.ui.search.SearchRoute

private const val ROUTE_SEARCH = "search"
private const val ARG_EXERCISE_ID = "exerciseId"
private const val ROUTE_DETAIL = "detail/{$ARG_EXERCISE_ID}"

private fun detailRoute(exerciseId: String) = "detail/${Uri.encode(exerciseId)}"

@Composable
fun AppNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = ROUTE_SEARCH,
        modifier = modifier,
    ) {
        composable(ROUTE_SEARCH) {
            SearchRoute(
                onExerciseClick = { id ->
                    if (id.isNotBlank()) {
                        navController.navigate(detailRoute(id)) { launchSingleTop = true }
                    }
                },
            )
        }
        composable(
            route = ROUTE_DETAIL,
            arguments = listOf(navArgument(ARG_EXERCISE_ID) { type = NavType.StringType }),
        ) {
            DetailRoute(onBack = { navController.popBackStack() })
        }
    }
}
