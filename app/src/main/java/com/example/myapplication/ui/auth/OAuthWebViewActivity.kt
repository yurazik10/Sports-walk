package com.example.myapplication.ui.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import androidx.activity.ComponentActivity
import com.example.myapplication.R
import java.util.UUID

class OAuthWebViewActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PROVIDER = "provider"
        const val EXTRA_CLIENT_ID = "client_id"
        const val EXTRA_REDIRECT_URI = "redirect_uri"
        const val EXTRA_AUTH_CODE = "auth_code"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_oauth_webview)

        val provider = intent.getStringExtra(EXTRA_PROVIDER).orEmpty()
        val clientId = intent.getStringExtra(EXTRA_CLIENT_ID).orEmpty()
        val redirectUri = intent.getStringExtra(EXTRA_REDIRECT_URI).orEmpty()
        val state = UUID.randomUUID().toString()
        if (provider != SocialAuthConfig.YANDEX_PROVIDER || clientId.isBlank() || redirectUri.isBlank()) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        val webView = findViewById<WebView>(R.id.webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            cacheMode = WebSettings.LOAD_NO_CACHE
            builtInZoomControls = false
            displayZoomControls = false
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString().orEmpty()
                return handleRedirect(url, redirectUri, provider, state)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                return handleRedirect(url.orEmpty(), redirectUri, provider, state)
            }
        }

        val authUrl = Uri.parse("https://oauth.yandex.ru/authorize")
            .buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("scope", "login:email")
            .appendQueryParameter("state", state)
            .appendQueryParameter("force_confirm", "true")
            .build()
            .toString()

        webView.loadUrl(authUrl)
    }

    private fun handleRedirect(url: String, redirectUri: String, provider: String, expectedState: String): Boolean {
        if (!url.startsWith(redirectUri, ignoreCase = true)) return false
        val uri = Uri.parse(url)
        val returnedState = uri.getQueryParameter("state").orEmpty()
        if (returnedState != expectedState) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return true
        }
        val code = uri.getQueryParameter("code").orEmpty()
        if (code.isBlank()) {
            setResult(Activity.RESULT_CANCELED)
        } else {
            setResult(
                Activity.RESULT_OK,
                Intent()
                    .putExtra(EXTRA_PROVIDER, provider)
                    .putExtra(EXTRA_REDIRECT_URI, redirectUri)
                    .putExtra(EXTRA_AUTH_CODE, code)
            )
        }
        finish()
        return true
    }
}
