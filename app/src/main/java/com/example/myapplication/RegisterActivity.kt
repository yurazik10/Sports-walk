package com.example.myapplication

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity

class RegisterActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        val etName = findViewById<EditText>(R.id.nameInput)
        val etEmail = findViewById<EditText>(R.id.emailInput)
        val etPassword = findViewById<EditText>(R.id.passwordInput)
        val etPassword2 = findViewById<EditText>(R.id.confirmPasswordInput)
        val btnRegister = findViewById<Button>(R.id.registerButton)
        val tvLogin = findViewById<Button>(R.id.backButton)

        btnRegister.setOnClickListener {
            val name      = etName.text.toString().trim()
            val email     = etEmail.text.toString().trim()
            val password  = etPassword.text.toString()
            val password2 = etPassword2.text.toString()

            when {
                name.isEmpty() || email.isEmpty() || password.isEmpty() ->
                    Toast.makeText(this, "Заполните все поля", Toast.LENGTH_SHORT).show()
                password != password2 ->
                    Toast.makeText(this, "Пароли не совпадают", Toast.LENGTH_SHORT).show()
                password.length < 6 ->
                    Toast.makeText(this, "Пароль минимум 6 символов", Toast.LENGTH_SHORT).show()
                else -> {
                    val prefs = getSharedPreferences("auth", Context.MODE_PRIVATE)
                    prefs.edit()
                        .putString("name", name)
                        .putString("email", email)
                        .putString("password", password)
                        .putBoolean("is_logged_in", true)
                        .apply()

                    Toast.makeText(this, "Регистрация успешна!", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, MainActivity::class.java))
                    finishAffinity()
                }
            }
        }

        tvLogin.setOnClickListener { finish() }
    }
}
