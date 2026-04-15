package com.example.myapplication.data.repository

import android.content.Context
import com.example.myapplication.data.AppState
import com.example.myapplication.data.remote.AuthApiService
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.remote.RemoteUser
import com.example.myapplication.notifications.NotificationHelper

object AuthRepository {

    private const val AUTH_PREFS = "auth"
    private const val KEY_TOKEN = "auth_token"
    private const val KEY_USER_ID = "user_id"

    suspend fun login(context: Context, email: String, password: String): BackendResult<RemoteUser> {
        return when (val result = AuthApiService.login(email, password)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                saveSession(context, result.data.token, result.data.user)
                BackendResult.Success(result.data.user)
            }
        }
    }

    suspend fun register(context: Context, name: String, city: String, email: String, password: String): BackendResult<RemoteUser> {
        return when (val result = AuthApiService.register(name, city, email, password)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                saveSession(context, result.data.token, result.data.user, city)
                BackendResult.Success(result.data.user)
            }
        }
    }

    suspend fun refreshProfile(context: Context): BackendResult<RemoteUser> {
        val token = getToken(context)
            ?: return BackendResult.Error("No auth token")

        return when (val result = AuthApiService.getProfile(token)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                updateUserPrefs(context, result.data)
                BackendResult.Success(result.data)
            }
        }
    }

    suspend fun updateProfile(
        context: Context,
        name: String? = null,
        city: String? = null,
        age: Int? = null,
        tnumber: String? = null,
        avatarUrl: String? = null,
        avatarBase64: String? = null
    ): BackendResult<RemoteUser> {
        val token = getToken(context)
            ?: return BackendResult.Error("No auth token")

        return when (
            val result = AuthApiService.updateProfile(
                token = token,
                age = age,
                tnumber = tnumber,
                name = name,
                city = city,
                avatarUrl = avatarUrl,
                avatarBase64 = avatarBase64
            )
        ) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                updateUserPrefs(context, result.data)
                BackendResult.Success(result.data)
            }
        }
    }

    suspend fun socialLogin(
        context: Context,
        provider: String,
        code: String,
        redirectUri: String
    ): BackendResult<RemoteUser> {
        return when (val result = AuthApiService.socialLogin(provider, code, redirectUri)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                saveSession(context, result.data.token, result.data.user)
                BackendResult.Success(result.data.user)
            }
        }
    }

    suspend fun logout(context: Context): BackendResult<Unit> {
        val token = getToken(context)
        if (token.isNullOrBlank()) {
            clearSession(context)
            return BackendResult.Success(Unit)
        }

        return when (val result = AuthApiService.logout(token)) {
            is BackendResult.Error -> result
            is BackendResult.Success -> {
                clearSession(context)
                BackendResult.Success(Unit)
            }
        }
    }

    fun getToken(context: Context): String? {
        return context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, null)
    }

    fun getUserId(context: Context): Int? {
        val value = context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_USER_ID, -1)
        return if (value > 0) value else null
    }

    private fun saveSession(context: Context, token: String, user: RemoteUser, fallbackCity: String? = null) {
        val prefs = context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putInt(KEY_USER_ID, user.id)
            .putBoolean("is_logged_in", true)
            .putString("name", user.name)
            .putString("email", user.email)
            .putString("city", user.city ?: fallbackCity.orEmpty())
            .putString("avatar_url", user.avatarUrl.orEmpty())
            .putString("avatar_uri", user.avatarUrl.orEmpty())
            .putInt("empathy_points", user.empathyPoints)
            .putInt("reliability_points", user.reliabilityPoints)
            .putInt("rating", user.rating ?: user.reliabilityPoints)
            .putInt("score_points", user.scorePoints)
            .putInt("streak_days", user.streakDays)
            .putInt("total_visited", user.totalVisited)
            .putInt("total_entries", user.totalEntries)
            .apply()
        AppState.currentUserId = "user_${user.id}"
    }

    private fun updateUserPrefs(context: Context, user: RemoteUser) {
        val prefs = context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_USER_ID, user.id)
            .putString("name", user.name)
            .putString("email", user.email)
            .putString("city", user.city.orEmpty())
            .putString("avatar_url", user.avatarUrl.orEmpty())
            .putString("avatar_uri", user.avatarUrl.orEmpty())
            .putInt("empathy_points", user.empathyPoints)
            .putInt("reliability_points", user.reliabilityPoints)
            .putInt("rating", user.rating ?: user.reliabilityPoints)
            .putInt("score_points", user.scorePoints)
            .putInt("streak_days", user.streakDays)
            .putInt("total_visited", user.totalVisited)
            .putInt("total_entries", user.totalEntries)
            .apply()
        AppState.currentUserId = "user_${user.id}"
    }

    private fun clearSession(context: Context) {
        val prefs = context.getSharedPreferences(AUTH_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .putBoolean("is_logged_in", false)
            .apply()
        NotificationHelper.resetFriendEventTracking(context)
        AppState.currentUserId = "user_1"
    }
}
