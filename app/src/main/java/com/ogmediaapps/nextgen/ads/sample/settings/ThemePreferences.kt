package com.ogmediaapps.nextgen.ads.sample.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

enum class ThemeMode(val nightMode: Int) {
    SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
    DARK(AppCompatDelegate.MODE_NIGHT_YES),
}

object ThemePreferences {
    private const val PREFS_NAME = "nextgen_theme"
    private const val KEY_MODE = "theme_mode"

    fun mode(context: Context): ThemeMode {
        val saved = prefs(context).getString(KEY_MODE, null)
        return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
    }

    fun save(context: Context, mode: ThemeMode) {
        prefs(context).edit().putString(KEY_MODE, mode.name).apply()
        AppCompatDelegate.setDefaultNightMode(mode.nightMode)
    }

    fun applySaved(context: Context) = AppCompatDelegate.setDefaultNightMode(mode(context).nightMode)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
