package com.example.homeservice.utils

import android.util.Patterns

object Validators {

    fun isValidEmail(email: String): Boolean {
        return email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    }

    fun isValidPassword(password: String): Boolean {
        return password.length >= 6
    }

    fun isValidPhone(phone: String): Boolean {
        val cleaned = phone.trim().replace(" ", "").replace("-", "")
        return cleaned.matches(Regex("^(\\+84|0)[0-9]{8,10}$"))
    }

    fun isValidName(name: String): Boolean {
        return name.trim().length >= 2
    }
}
