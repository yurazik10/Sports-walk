package com.example.myapplication.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.myapplication.data.AppState
import com.example.myapplication.ui.auth.LoginScreen
import com.example.myapplication.ui.auth.RegisterScreen
import com.example.myapplication.ui.events.CreateEventScreen
import com.example.myapplication.ui.main.MainScreen
import com.example.myapplication.ui.settings.SettingsScreen

object Routes {
    const val LOGIN        = "login"
    const val REGISTER     = "register"
    const val MAIN         = "main"
    const val CREATE_EVENT = "create_event"
    const val SETTINGS     = "settings"
}

@Composable
fun AppNavigation() {
    val context       = LocalContext.current
    val prefs         = context.getSharedPreferences("auth", Context.MODE_PRIVATE)
    val isLoggedIn    = prefs.getBoolean("is_logged_in", false)
    val userId        = prefs.getInt("user_id", -1)
    if (userId > 0) {
        AppState.currentUserId = "user_$userId"
    }
    val navController = rememberNavController()

    NavHost(
        navController    = navController,
        startDestination = if (isLoggedIn) Routes.MAIN else Routes.LOGIN
    ) {
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginSuccess  = {
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onGoToRegister  = { navController.navigate(Routes.REGISTER) }
            )
        }

        composable(Routes.REGISTER) {
            RegisterScreen(
                onRegisterSuccess = {
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                },
                onGoToLogin = { navController.popBackStack() }
            )
        }

        composable(Routes.MAIN) {
            MainScreen(
                onCreateEvent  = { navController.navigate(Routes.CREATE_EVENT) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onLogout = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.MAIN) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Routes.CREATE_EVENT) {
            CreateEventScreen(
                onBack         = { navController.popBackStack() },
                onEventCreated = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
