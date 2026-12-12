package com.ogmediaapps.nextgen.ads.sample.language

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale
import androidx.core.content.edit

data class AppLanguage(val code: String, val nativeName: String, val flag: String)

object NextGenLanguage {
    private const val PREFS_NAME = "nextgen_language"
    private const val KEY_LANGUAGE = "language_code"

    val LANGUAGES = listOf(
        AppLanguage("en", "English", "🇬🇧"),
        AppLanguage("hi", "हिन्दी", "🇮🇳"),
        AppLanguage("zh", "普通话", "🇨🇳"),
        AppLanguage("es", "Español", "🇪🇸"),
        AppLanguage("fr", "Français", "🇫🇷"),
        AppLanguage("ar", "عربي", "🇦🇪"),
        AppLanguage("bn", "বাংলা", "🇧🇩"),
        AppLanguage("ru", "Русский", "🇷🇺"),
        AppLanguage("de", "Deutsch", "🇩🇪"),
        AppLanguage("ja", "日本語", "🇯🇵"),
        AppLanguage("pt", "Português", "🇵🇹"),
        AppLanguage("ur", "اردو", "🇵🇰"),
    )

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isSelected(context: Context): Boolean = prefs(context).contains(KEY_LANGUAGE)

    fun selectedCode(context: Context): String =
        prefs(context).getString(KEY_LANGUAGE, null)
            ?: Locale.getDefault().language.takeIf { code -> LANGUAGES.any { it.code == code } }
            ?: "en"

    fun save(context: Context, code: String) {
        prefs(context).edit { putString(KEY_LANGUAGE, code) }
    }

    fun savedCode(context: Context): String? = prefs(context).getString(KEY_LANGUAGE, null)

    fun wrap(context: Context): Context {
        val code = savedCode(context) ?: return context
        return wrap(context, code)
    }

    /** Wraps [context] in the language [code], whatever the user picked or the device uses. */
    fun wrap(context: Context, code: String): Context {
        val locale = Locale.forLanguageTag(code)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }

    fun createIntent(context: Context): Intent = Intent(context, LanguageActivity::class.java)

    fun createIntent(context: Context, next: Class<out Activity>): Intent =
        Intent(context, LanguageActivity::class.java).putExtra(LanguageActivity.EXTRA_NEXT_ACTIVITY, next.name)

    fun clearAppLocale() {
        if (!AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
    }
}
