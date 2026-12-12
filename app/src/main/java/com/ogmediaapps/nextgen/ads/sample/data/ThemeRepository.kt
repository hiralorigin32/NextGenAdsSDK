package com.ogmediaapps.nextgen.ads.sample.data

import android.content.Context
import com.ogmediaapps.nextgen.ads.sample.settings.ThemeMode
import com.ogmediaapps.nextgen.ads.sample.settings.ThemePreferences

class ThemeRepository(context: Context) {

    private val appContext = context.applicationContext

    fun mode(): ThemeMode = ThemePreferences.mode(appContext)

    /** Saves [mode] and applies it to every open screen. */
    fun save(mode: ThemeMode) = ThemePreferences.save(appContext, mode)
}
