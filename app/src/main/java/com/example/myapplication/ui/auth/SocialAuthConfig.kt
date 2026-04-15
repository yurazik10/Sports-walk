package com.example.myapplication.ui.auth

import com.example.myapplication.BuildConfig

object SocialAuthConfig {
    const val YANDEX_PROVIDER = "yandex"
    val YANDEX_CLIENT_ID: String
        get() = BuildConfig.YANDEX_OAUTH_CLIENT_ID
    val YANDEX_REDIRECT_URI: String
        get() = BuildConfig.YANDEX_OAUTH_REDIRECT_URI

    fun isYandexConfigured(): Boolean {
        return YANDEX_CLIENT_ID.isNotBlank() &&
            YANDEX_REDIRECT_URI.isNotBlank()
    }
}
