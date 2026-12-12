package com.ogmediaapps.nextgen.ads.sample.settings

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ogmediaapps.nextgen.ads.sample.R

class FeedbackViewModel(state: SavedStateHandle) : ViewModel() {

    sealed interface Validation {
        data class Invalid(@StringRes val message: Int) : Validation
        /** [message] is the trimmed text. */
        data class Valid(val categories: List<String>, val message: String) : Validation
    }

    /** Star rating from the rate dialog (an intent extra). */
    val rating: Int = state[FeedbackActivity.EXTRA_RATING] ?: 0

    fun validate(categories: List<String>, text: String): Validation {
        val message = text.trim()
        return when {
            categories.isEmpty() -> Validation.Invalid(R.string.feedback_pick_category)
            message.length < MIN_TEXT_LENGTH -> Validation.Invalid(R.string.feedback_too_short)
            else -> Validation.Valid(categories, message)
        }
    }

    companion object {
        private const val MIN_TEXT_LENGTH = 6

        val Factory = viewModelFactory {
            initializer { FeedbackViewModel(createSavedStateHandle()) }
        }
    }
}
