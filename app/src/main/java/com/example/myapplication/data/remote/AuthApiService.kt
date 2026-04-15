package com.example.myapplication.data.remote

import org.json.JSONObject

object AuthApiService {

    suspend fun login(email: String, password: String): BackendResult<AuthPayload> {
        return safeCall {
            val payload = JSONObject()
                .put("email", email)
                .put("password", password)
            parseAuthResponse(BackendApi.postJson("auth/login.php", payload))
        }
    }

    suspend fun register(name: String, city: String, email: String, password: String): BackendResult<AuthPayload> {
        return safeCall {
            val payload = JSONObject()
                .put("name", name)
                .put("city", city)
                .put("email", email)
                .put("password", password)
            parseAuthResponse(BackendApi.postJson("auth/register.php", payload))
        }
    }

    suspend fun getProfile(token: String): BackendResult<RemoteUser> {
        return safeCall {
            val response = BackendApi.postJson("auth/profile.php", JSONObject(), token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Profile request failed"))
            }
            val user = response.optJSONObject("user")
                ?: return@safeCall BackendResult.Error("Profile payload is missing")
            BackendResult.Success(user.toRemoteUser())
        }
    }

    suspend fun logout(token: String): BackendResult<Unit> {
        return safeCall {
            val response = BackendApi.postJson("auth/logout.php", JSONObject(), token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Logout failed"))
            }
            BackendResult.Success(Unit)
        }
    }

    suspend fun socialLogin(provider: String, code: String, redirectUri: String): BackendResult<AuthPayload> {
        return safeCall {
            val payload = JSONObject()
                .put("provider", provider)
                .put("code", code)
                .put("redirect_uri", redirectUri)
            parseAuthResponse(BackendApi.postJson("auth/social.php", payload))
        }
    }

    suspend fun updateProfile(
        token: String,
        age: Int? = null,
        tnumber: String? = null,
        name: String? = null,
        city: String? = null,
        avatarUrl: String? = null,
        avatarBase64: String? = null
    ): BackendResult<RemoteUser> {
        return safeCall {
            val payload = JSONObject()
            if (age != null) payload.put("age", age)
            if (!tnumber.isNullOrBlank()) payload.put("tnumber", tnumber)
            if (!name.isNullOrBlank()) payload.put("name", name)
            if (!city.isNullOrBlank()) payload.put("city", city)
            if (!avatarUrl.isNullOrBlank()) payload.put("avatar_url", avatarUrl)
            if (!avatarBase64.isNullOrBlank()) payload.put("avatar_base64", avatarBase64)

            val response = BackendApi.postJson("profile/update.php", payload, token)
            if (!response.optBoolean("success")) {
                return@safeCall BackendResult.Error(response.optString("error", "Profile update failed"))
            }
            val user = response.optJSONObject("user")
                ?: return@safeCall BackendResult.Error("Profile payload is missing")
            BackendResult.Success(user.toRemoteUser())
        }
    }

    suspend fun incrementEntries(token: String): BackendResult<Unit> {
        return safeCall {
            val response = BackendApi.postJson("profile/increment_entries.php", JSONObject(), token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Increment entries failed"))
        }
    }

    suspend fun incrementVisited(token: String): BackendResult<Unit> {
        return safeCall {
            val response = BackendApi.postJson("profile/increment_visited.php", JSONObject(), token)
            if (response.optBoolean("success")) BackendResult.Success(Unit)
            else BackendResult.Error(response.optString("error", "Increment visited failed"))
        }
    }

    private fun parseAuthResponse(response: JSONObject): BackendResult<AuthPayload> {
        if (!response.optBoolean("success")) {
            return BackendResult.Error(response.optString("error", "Authentication failed"))
        }

        val token = response.optString("token")
        if (token.isBlank()) return BackendResult.Error("Token is missing")

        val user = response.optJSONObject("user")
            ?: return BackendResult.Error("User payload is missing")

        return BackendResult.Success(AuthPayload(token, user.toRemoteUser()))
    }

    private fun JSONObject.toRemoteUser(): RemoteUser = RemoteUser(
        id = optInt("id"),
        email = optString("email"),
        name = optString("name"),
        city = optString("city").ifBlank { null },
        avatarUrl = BackendApi.normalizeMediaUrl(optString("avatar_url").ifBlank { null }),
        provider = optString("provider").ifBlank { null },
        age = if (has("age") && !isNull("age")) optInt("age") else null,
        tnumber = optString("tnumber").ifBlank { null },
        rating = if (has("rating") && !isNull("rating")) optInt("rating") else null,
        totalVisited = optInt("total_visited", 0),
        totalEntries = optInt("total_entries", 0),
        empathyPoints = optInt("empathy_points", 0),
        reliabilityPoints = optInt("reliability_points", 100),
        scorePoints = optInt("score_points", 0),
        streakDays = optInt("streak_days", 0)
    )

    private inline fun <T> safeCall(block: () -> BackendResult<T>): BackendResult<T> {
        return try {
            block()
        } catch (e: Exception) {
            BackendResult.Error(e.message ?: "Network error")
        }
    }
}
