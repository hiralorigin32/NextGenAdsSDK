package com.ogmediaapps.nextgen.ads.sample.splash

import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.data.ConfigRepository
import com.ogmediaapps.nextgen.ads.sample.data.LanguageRepository
import com.ogmediaapps.nextgen.ads.splash.SplashAdType
import com.ogmediaapps.nextgen.ads.splash.SplashAds

class SplashViewModel(
    state: SavedStateHandle,
    private val config: ConfigRepository,
    private val language: LanguageRepository,
) : ViewModel() {

    private var accumulatedElapsedMs: Long = state.get<Bundle>(KEY_ELAPSED_MS)?.getLong(KEY_ELAPSED_MS) ?: 0L
    private var visibleSinceMs = 0L

    var isTicking = false
        private set

    /**
     * True once the splash has moved on to its ad / next screen. Kept here, not in the Activity,
     * so a recreated Activity (theme change while the splash ad shows) doesn't start the flow again.
     */
    var hasNavigated = false

    init {
        // Kept across process death, the same value onSaveInstanceState used to write.
        state.setSavedStateProvider(KEY_ELAPSED_MS) { Bundle().apply { putLong(KEY_ELAPSED_MS, currentElapsedMs()) } }
    }

    // ---- Timer ----

    /** Returns false when the timer is already running. */
    fun startTicking(): Boolean {
        if (isTicking) return false
        visibleSinceMs = SystemClock.elapsedRealtime()
        isTicking = true
        return true
    }

    fun stopTicking() {
        if (!isTicking) return
        accumulatedElapsedMs = currentElapsedMs()
        isTicking = false
    }

    fun currentElapsedMs(): Long {
        val runningMs = if (isTicking) SystemClock.elapsedRealtime() - visibleSinceMs else 0L
        return (accumulatedElapsedMs + runningMs).coerceAtMost(SPLASH_DURATION)
    }

    fun isTimeUp(elapsedMs: Long) = elapsedMs >= SPLASH_DURATION

    fun progressOf(elapsedMs: Long, max: Int): Int =
        (elapsedMs.toFloat() / SPLASH_DURATION * max).toInt().coerceIn(0, max)

    // ---- Remote Config ----

    fun refreshConfig() = config.refresh()

    fun whenConfigReady(callback: () -> Unit) = config.whenReady(callback)

    val forceUpdate: Boolean get() = config.forceUpdate

    val appUpdateUrl: String get() = config.appUpdateUrl

    val showSplashAd: Boolean get() = config.showSplashAd

    // ---- Language ----

    /** True until the user picks a language: the language screen comes next. */
    fun needsLanguage(): Boolean = !language.isSelected()

    // ---- Ads that need no Activity ----

    fun preloadLanguageNative() {
        NextGenAds.preloadLaguageNative(
            AdsConfig.LANGUAGE_BIG_NATIVE_ID,
            AdsConfig.LANGUAGE_SMALL_NATIVE_ID,
            AdsConfig.isBigNativeLanguage(),
            AdsConfig.showLanguageNative && !AdsConfig.languageNativeOnlyShowMoreApp,
            AdCallback("LanguageNativePreload"),
        )
    }

    fun loadSplashAd() {
        if (!config.showSplashAd) return
        SplashAds.load(
            SplashAdType.from(config.splashAdType),
            AdsConfig.SPLASH_INTER_ID,
            AdsConfig.SPLASH_APP_OPEN_ID,
            AdCallback("Splash"),
        )
    }

    companion object {
        private const val SPLASH_DURATION = 3000L
        private const val KEY_ELAPSED_MS = "splash_elapsed_ms"

        val Factory = viewModelFactory {
            initializer {
                SplashViewModel(createSavedStateHandle(), ConfigRepository, LanguageRepository(this[APPLICATION_KEY]!!))
            }
        }
    }
}
