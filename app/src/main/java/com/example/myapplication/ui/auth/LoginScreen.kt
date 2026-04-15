package com.example.myapplication.ui.auth

import android.app.Activity
import android.content.Intent
import android.util.Patterns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.data.AppState
import com.example.myapplication.data.remote.BackendResult
import com.example.myapplication.data.repository.AuthRepository
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    onGoToRegister: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val inputTextStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val yandexAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = result.data
        val code = data?.getStringExtra(OAuthWebViewActivity.EXTRA_AUTH_CODE).orEmpty()
        val provider = data?.getStringExtra(OAuthWebViewActivity.EXTRA_PROVIDER).orEmpty()
        val redirectUri = data?.getStringExtra(OAuthWebViewActivity.EXTRA_REDIRECT_URI).orEmpty()

        if (code.isBlank()) {
            errorMessage = "Не удалось получить код Яндекс авторизации"
            return@rememberLauncherForActivityResult
        }

        isLoading = true
        scope.launch {
            when (
                val resultSocial = AuthRepository.socialLogin(
                    context = context,
                    provider = if (provider.isBlank()) SocialAuthConfig.YANDEX_PROVIDER else provider,
                    code = code,
                    redirectUri = if (redirectUri.isBlank()) SocialAuthConfig.YANDEX_REDIRECT_URI else redirectUri
                )
            ) {
                is BackendResult.Success -> onLoginSuccess()
                is BackendResult.Error -> errorMessage = resultSocial.message
            }
            isLoading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (AppState.isDarkTheme) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.bg_main_curves),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = "\uD83E\uDD1D", fontSize = 64.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Плечом к плечу",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Спорт в компании проще",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(40.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMessage = "" },
                label = { Text("Email") },
                textStyle = inputTextStyle,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            )
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMessage = "" },
                label = { Text("Пароль") },
                textStyle = inputTextStyle,
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            )

            if (errorMessage.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(errorMessage, color = MaterialTheme.colorScheme.error)
            }

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    val normalizedEmail = email.trim()
                    when {
                        normalizedEmail.isEmpty() || password.isEmpty() -> {
                            errorMessage = "Заполните все поля"
                        }
                        !isValidEmail(normalizedEmail) -> {
                            errorMessage = "Некорректный email"
                        }
                        else -> {
                            isLoading = true
                            scope.launch {
                                when (val result = AuthRepository.login(context, normalizedEmail, password)) {
                                    is BackendResult.Success -> onLoginSuccess()
                                    is BackendResult.Error -> errorMessage = result.message
                                }
                                isLoading = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Войти", modifier = Modifier.padding(vertical = 4.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    if (!SocialAuthConfig.isYandexConfigured()) {
                        errorMessage = "Set YANDEX_OAUTH_CLIENT_ID and YANDEX_OAUTH_REDIRECT_URI in Gradle properties"
                        return@OutlinedButton
                    }
                    val intent = Intent(context, OAuthWebViewActivity::class.java)
                        .putExtra(OAuthWebViewActivity.EXTRA_PROVIDER, SocialAuthConfig.YANDEX_PROVIDER)
                        .putExtra(OAuthWebViewActivity.EXTRA_CLIENT_ID, SocialAuthConfig.YANDEX_CLIENT_ID)
                        .putExtra(OAuthWebViewActivity.EXTRA_REDIRECT_URI, SocialAuthConfig.YANDEX_REDIRECT_URI)
                    yandexAuthLauncher.launch(intent)
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_yandex),
                    contentDescription = "Яндекс ID",
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("\u0412\u043E\u0439\u0442\u0438 \u0447\u0435\u0440\u0435\u0437 \u042F\u043D\u0434\u0435\u043A\u0441 ID")
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onGoToRegister,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text("Нет аккаунта? Зарегистрироваться")
            }
        }
    }
}

private fun isValidEmail(email: String): Boolean =
    Patterns.EMAIL_ADDRESS.matcher(email).matches()

