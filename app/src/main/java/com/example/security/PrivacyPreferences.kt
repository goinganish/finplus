package com.example.security

import android.content.Context

/**
 * Local device-level privacy preferences (screen capture protection and device credential app lock).
 * Screen privacy is enabled by default to prevent balances from appearing in recent-apps thumbnails
 * or unauthorized screen captures.
 */
object PrivacyPreferences {
    private const val PREFS_NAME = "finpulse_privacy_prefs"
    private const val KEY_SCREEN_PRIVACY = "screen_privacy_flag_secure"
    private const val KEY_APP_LOCK_ENABLED = "device_credential_app_lock"

    fun isScreenPrivacyEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SCREEN_PRIVACY, true)
    }

    fun setScreenPrivacyEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SCREEN_PRIVACY, enabled).apply()
    }

    fun isAppLockEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_APP_LOCK_ENABLED, false)
    }

    fun setAppLockEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_APP_LOCK_ENABLED, enabled).apply()
    }
}
