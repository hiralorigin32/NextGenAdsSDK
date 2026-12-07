package com.ogmediaapps.nextgen.ads.sample.splash

import androidx.activity.addCallback
import android.app.Dialog
import android.content.Intent
import com.ogmediaapps.nextgen.ads.splash.SplashForceUpdateDialog
import android.content.pm.ApplicationInfo
import com.ogmediaapps.nextgen.ads.gdpr.GDPRConsentManager
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.splash.SplashAdType
import com.ogmediaapps.nextgen.ads.splash.SplashAds
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsRemoteConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivitySplashBinding
import com.ogmediaapps.nextgen.ads.sample.language.NextGenLanguage
import com.ogmediaapps.nextgen.ads.sample.main.MainActivity

class SplashActivity : BaseActivity() {

    private lateinit var binding: ActivitySplashBinding
    private var accumulatedElapsedMs = 0L
    private var visibleSinceMs = 0L
    private var isTicking = false
    private var hasNavigated = false
    private var updateDialog: Dialog? = null

    private val progressTicker = object : Runnable {
        override fun run() {
            if (!isTicking) return
            val elapsedMs = currentElapsedMs()
            updateProgress(elapsedMs)
            if (elapsedMs >= SPLASH_DURATION) {
                navigateToMain()
            } else {
                binding.progressSplash.postOnAnimation(this)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNavigationBar()
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenEvent("Create")
        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            isEnabled = false
            onBackPressedDispatcher.onBackPressed()
            isEnabled = true
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()

        accumulatedElapsedMs = savedInstanceState?.getLong(KEY_ELAPSED_MS) ?: 0L
        binding.progressSplash.max = PROGRESS_MAX
        updateProgress(accumulatedElapsedMs)

        if (savedInstanceState == null && !NextGenLanguage.isSelected(this)) {
            GDPRConsentManager.init(this).apply {
                setTestDeviceIds(AdsConfig.TEST_DEVICE_IDS)
                resetConsentOnRequest = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            }.requestGDPRDialog(this)

            NextGenAds.preloadLaguageNative(
                AdsConfig.LANGUAGE_BIG_NATIVE_ID,
                AdsConfig.LANGUAGE_SMALL_NATIVE_ID,
                AdsConfig.isBigNativeLanguage(),
                AdsConfig.showLanguageNative && !AdsConfig.languageNativeOnlyShowMoreApp,
                AdCallback("LanguageNativePreload"),
            )
        }

        if (savedInstanceState == null) AdsRemoteConfig.refresh()
        AdsRemoteConfig.whenReady { showForceUpdateIfNeeded() }

        if (savedInstanceState == null) {
            var started = false
            val startLoad = {
                if (!started && !isFinishing && !isDestroyed) {
                    started = true
                    if (AdsConfig.showSplashAd) {
                        SplashAds.load(
                            SplashAdType.from(AdsConfig.splash_ad),
                            AdsConfig.SPLASH_INTER_ID,
                            AdsConfig.SPLASH_APP_OPEN_ID,
                            AdCallback("Splash"),
                        )
                    }
                }
            }
            AdsRemoteConfig.whenReady { startLoad() }
            binding.root.postDelayed({ startLoad() }, REMOTE_CONFIG_WAIT_MS)
        }
    }

    override fun onStart() {
        super.onStart()
        startTicking()
    }

    override fun onStop() {
        stopTicking()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_ELAPSED_MS, currentElapsedMs())
    }

    override fun onDestroy() {
        updateDialog?.dismiss()
        updateDialog = null
        binding.progressSplash.removeCallbacks(progressTicker)
        super.onDestroy()
    }

    private fun startTicking() {
        if (isTicking || hasNavigated) return
        visibleSinceMs = SystemClock.elapsedRealtime()
        isTicking = true
        binding.progressSplash.postOnAnimation(progressTicker)
    }

    private fun stopTicking() {
        if (!isTicking) return
        accumulatedElapsedMs = currentElapsedMs()
        isTicking = false
        binding.progressSplash.removeCallbacks(progressTicker)
    }

    private fun currentElapsedMs(): Long {
        val runningMs = if (isTicking) SystemClock.elapsedRealtime() - visibleSinceMs else 0L
        return (accumulatedElapsedMs + runningMs).coerceAtMost(SPLASH_DURATION)
    }

    private fun updateProgress(elapsedMs: Long) {
        val fraction = elapsedMs.toFloat() / SPLASH_DURATION
        binding.progressSplash.progress = (fraction * PROGRESS_MAX).toInt().coerceIn(0, PROGRESS_MAX)
    }

    private fun navigateToMain() {
        if (hasNavigated) return
        hasNavigated = true
        stopTicking()
        AdsRemoteConfig.whenReady {
            if (isFinishing || isDestroyed) return@whenReady
            if (updateDialog != null) return@whenReady
            if (AdsConfig.showSplashAd) SplashAds.show(this) { openNextScreen() } else openNextScreen()
        }
    }

    private fun showForceUpdateIfNeeded() {
        if (isFinishing || isDestroyed || !AdsConfig.forceUpdate || updateDialog != null) return
        updateDialog = SplashForceUpdateDialog.show(
            this,
            AdsConfig.appUpdateURL,
        )
    }

    private fun openNextScreen() {
        if (isFinishing || isDestroyed) return
        val next = if (NextGenLanguage.isSelected(this)) {
            Intent(this, MainActivity::class.java)
        } else {
            NextGenLanguage.createIntent(this, MainActivity::class.java)
        }
        startActivity(next)
        finish()
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private companion object {
        const val SPLASH_DURATION = 3000L

        const val PROGRESS_MAX = 1000

        const val KEY_ELAPSED_MS = "splash_elapsed_ms"

        const val REMOTE_CONFIG_WAIT_MS = 2000L
    }
}
