package com.ogmediaapps.nextgen.ads.sample.data

import android.content.Context
import com.ogmediaapps.nextgen.ads.sample.language.AppLanguage
import com.ogmediaapps.nextgen.ads.sample.language.NextGenLanguage

class LanguageRepository(context: Context) {

    private val appContext = context.applicationContext

    val languages: List<AppLanguage> get() = NextGenLanguage.LANGUAGES

    /** True once the user has picked a language on the language screen. */
    fun isSelected(): Boolean = NextGenLanguage.isSelected(appContext)

    fun selectedCode(): String = NextGenLanguage.selectedCode(appContext)

    fun selectedLanguage(): AppLanguage? = selectedCode().let { code -> languages.firstOrNull { it.code == code } }

    fun save(code: String) = NextGenLanguage.save(appContext, code)
}
