package com.ogmediaapps.nextgen.ads.sample.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ogmediaapps.nextgen.ads.sample.data.LanguageRepository
import com.ogmediaapps.nextgen.ads.sample.data.ThemeRepository
import com.ogmediaapps.nextgen.ads.sample.language.AppLanguage

class SettingViewModel(
    private val languages: LanguageRepository,
    private val themes: ThemeRepository,
) : ViewModel() {

    /** Read on every resume: the language can change on the language screen. */
    fun currentLanguage(): AppLanguage? = languages.selectedLanguage()

    fun currentTheme(): ThemeMode = themes.mode()

    fun isCurrentTheme(mode: ThemeMode): Boolean = mode == themes.mode()

    /** Saves [mode] and applies it to every open screen. */
    fun saveTheme(mode: ThemeMode) = themes.save(mode)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY]!!
                SettingViewModel(LanguageRepository(app), ThemeRepository(app))
            }
        }
    }
}
