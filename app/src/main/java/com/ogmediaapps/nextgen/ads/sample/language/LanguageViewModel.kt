package com.ogmediaapps.nextgen.ads.sample.language

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ogmediaapps.nextgen.ads.sample.data.LanguageRepository

class LanguageViewModel(
    private val state: SavedStateHandle,
    private val repository: LanguageRepository,
) : ViewModel() {

    val languages: List<AppLanguage> get() = repository.languages

    /** The screen to open after this one. Intent extras are part of the SavedStateHandle. */
    val nextActivity: String? = state[LanguageActivity.EXTRA_NEXT_ACTIVITY]

    /** First run: opened from splash, before the main screen. Otherwise opened from settings. */
    val isFirstRun: Boolean = nextActivity != null

    /** The highlighted language; kept across rotation and process death. */
    var selectedCode: String = state[KEY_SELECTED] ?: repository.selectedCode()
        private set(value) {
            field = value
            state[KEY_SELECTED] = value
        }

    fun select(code: String) {
        selectedCode = code
    }

    fun saveSelection() = repository.save(selectedCode)

    companion object {
        private const val KEY_SELECTED = "selected_language"

        val Factory = viewModelFactory {
            initializer {
                LanguageViewModel(createSavedStateHandle(), LanguageRepository(this[APPLICATION_KEY]!!))
            }
        }
    }
}
