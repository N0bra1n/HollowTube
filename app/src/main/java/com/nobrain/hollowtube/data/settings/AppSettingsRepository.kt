package com.nobrain.hollowtube.data.settings

import android.content.Context

class AppSettingsRepository(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun getThemeMode(): AppThemeMode =
        AppThemeMode.fromStoredValue(preferences.getString(THEME_MODE_KEY, null))

    fun setThemeMode(themeMode: AppThemeMode) {
        preferences.edit().putString(THEME_MODE_KEY, themeMode.name).apply()
    }

    fun getSkipSponsorsAutomatically(): Boolean =
        preferences.getBoolean(SKIP_SPONSORS_AUTOMATICALLY_KEY, true)

    fun setSkipSponsorsAutomatically(enabled: Boolean) {
        preferences.edit().putBoolean(SKIP_SPONSORS_AUTOMATICALLY_KEY, enabled).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "hollowtube_app_settings"
        const val THEME_MODE_KEY = "theme_mode"
        const val SKIP_SPONSORS_AUTOMATICALLY_KEY = "skip_sponsors_automatically"
    }
}
