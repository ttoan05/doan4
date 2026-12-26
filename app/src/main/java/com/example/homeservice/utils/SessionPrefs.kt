package com.example.homeservice.utils

import android.content.Context

object SessionPrefs {
    private const val PREFS_NAME = "homeservice_session_prefs"
    private const val KEY_REMEMBER_ME = "remember_me"

    fun isRememberMe(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_REMEMBER_ME, false)
    }

    fun setRememberMe(context: Context, remember: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_REMEMBER_ME, remember)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_REMEMBER_ME, false)
            .apply()
    }
}
