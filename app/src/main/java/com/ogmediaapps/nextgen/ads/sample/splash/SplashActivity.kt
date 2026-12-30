package com.ogmediaapps.nextgen.ads.sample.splash

import androidx.activity.addCallback
import android.app.Dialog
import android.content.Intent
import com.ogmediaapps.nextgen.ads.splash.SplashForceUpdateDialog
import android.content.pm.ApplicationInfo
import com.ogmediaapps.nextgen.ads.gdpr.GDPRConsentManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import com.ogmediaapps.nextgen.ads.splash.SplashAds
import com.ogmediaapps.nextgen.ads.NextGenAdsManager
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivitySplashBinding
import com.ogmediaapps.nextgen.ads.sample.language.NextGenLanguage
import com.ogmediaapps.nextgen.ads.sample.main.MainActivity

class SplashActivity : BaseActivity() {
    private lateinit var binding: ActivitySplashBinding
    private val viewModel: SplashViewModel by viewModels { SplashViewModel.Factory }
    private var updateDialog: Dialog? = null
    // The splash always shows the default (English) text, whatever language is picked or set on the device
    override val fixedLanguageCode: String get() = "en"

    private val progressTicker = object : Runnable {
        override fun run() {

            if (!viewModel.isTicking) return
            val elapsedMs = viewModel.currentElapsedMs()
            updateProgress(elapsedMs)
            if (viewModel.isTimeUp(elapsedMs)) {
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

        onBackPressedDispatcher.addCallback(this) {
            logPreloadedAds("onBack")
            // Back only sends the app to the background (on every Android version): the splash stays alive,
            // so its ad and the language preload carry on when the user returns.
            moveTaskToBack(true)
        }

        // Transparent bars; icons dark on the light theme, light on the dark theme
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()

        binding.progressSplash.max = PROGRESS_MAX
        updateProgress(viewModel.currentElapsedMs())

        //  GDPR Consent initialize
        if (savedInstanceState == null) {
            GDPRConsentManager.init(this).apply {
                setTestDeviceIds(AdsConfig.TEST_DEVICE_IDS)
                resetConsentOnRequest = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            }.requestGDPRDialog(this)

        }

        if (savedInstanceState == null) viewModel.refreshConfig()

        //  Preload language native ad: after Remote Config (real ad unit IDs / big-small flag, so the
        //  preload key matches LanguageActivity) and after the Mobile Ads SDK is ready.
        if (viewModel.needsLanguage()) {
            viewModel.whenConfigReady {
                if (isFinishing || isDestroyed) return@whenConfigReady
                NextGenAdsManager.observeReady(this) { ready ->
                    if (ready) viewModel.preloadLanguageNativeOnce()
                }
            }
        }

        //  Force Update dialog
        viewModel.whenConfigReady {
            viewModel.applyConfig()
            showForceUpdateIfNeeded()
        }

        //  splash ads: load starts at once, the ad is shown as soon as it is ready; the progress bar is
        //  the time limit (see SplashViewModel), then the app moves on with or without the ad.
        if (savedInstanceState == null) {
            var started = false
            val startLoad = {
                if (!started && !isFinishing && !isDestroyed) {
                    started = true
                    if (viewModel.loadSplashAd()) attachSplashAd()
                }
            }
            viewModel.whenConfigReady { startLoad() }
            binding.root.postDelayed({ startLoad() }, REMOTE_CONFIG_WAIT_MS)
        }

        // Recreated (e.g. theme change) after the flow had already moved on, maybe with the splash
        // ad on screen: hand this new Activity to SplashAds instead of starting over.
        if (savedInstanceState != null && viewModel.hasNavigated) continueToNextScreen()

    }

    override fun onStart() {
        super.onStart()
        startTicking()
    }

    override fun onResume() {
        super.onResume()
        // Back on top (e.g. the consent form closed): a splash ad that loaded meanwhile can show now
        // or the next screen could not be opened because the app was in the background then.
        if (viewModel.hasNavigated) continueToNextScreen() else if (viewModel.splashAdStarted) attachSplashAd()
    }

    // Registers this Activity for the splash ad: shown as soon as it is loaded, then the next screen opens.
    // Also opens the next screen at once when every ad format failed to load.
    private fun attachSplashAd() {
        if (isFinishing || isDestroyed || updateDialog != null || viewModel.forceUpdate) return
        SplashAds.show(this, onShowed = {
            // The ad is on screen: the splash progress is complete
            viewModel.completeProgress()
            updateProgress(viewModel.currentElapsedMs())
        }) { openNextScreen() }
    }

    override fun onStop() {
        stopTicking()
        super.onStop()
    }

    override fun onDestroy() {
        updateDialog?.dismiss()
        updateDialog = null
        binding.progressSplash.removeCallbacks(progressTicker)
        super.onDestroy()
    }

    private fun startTicking() {
        if (viewModel.hasNavigated) return
        if (!viewModel.startTicking()) return
        binding.progressSplash.postOnAnimation(progressTicker)
    }

    private fun stopTicking() {
        if (!viewModel.isTicking) return
        viewModel.stopTicking()
        binding.progressSplash.removeCallbacks(progressTicker)
    }

    private fun updateProgress(elapsedMs: Long) {
        binding.progressSplash.progress = viewModel.progressOf(elapsedMs, PROGRESS_MAX)
    }

    private fun navigateToMain() {
        if (viewModel.hasNavigated) return
        viewModel.hasNavigated = true
        stopTicking()
        continueToNextScreen()
    }

    // Time limit reached: stop waiting for the splash ad (or reattach to the one on screen), then open the next screen
    private fun continueToNextScreen() {
        viewModel.whenConfigReady {
            if (isFinishing || isDestroyed) return@whenConfigReady
            if (updateDialog != null) return@whenConfigReady
            if (viewModel.splashAdStarted) SplashAds.giveUp(this) { openNextScreen() } else openNextScreen()
        }
    }

    private fun showForceUpdateIfNeeded() {
        if (isFinishing || isDestroyed || !viewModel.forceUpdate || updateDialog != null) return
        updateDialog = SplashForceUpdateDialog.show(this, viewModel.appUpdateUrl)
    }

    private fun openNextScreen() {
        if (isFinishing || isDestroyed) return
        // Never from the background (Android may block it): onResume comes back here
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        val next = if (viewModel.needsLanguage()) {
            NextGenLanguage.createIntent(this, MainActivity::class.java)
        } else {
            Intent(this, MainActivity::class.java)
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
        const val PROGRESS_MAX = 30000
        const val REMOTE_CONFIG_WAIT_MS = 2000L
    }

}
