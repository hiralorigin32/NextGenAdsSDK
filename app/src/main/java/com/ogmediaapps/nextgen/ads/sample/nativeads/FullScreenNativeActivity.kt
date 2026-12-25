package com.ogmediaapps.nextgen.ads.sample.nativeads

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.nativeads.NativeType
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityFullScreenNativeBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds


class FullScreenNativeActivity : BaseActivity() {
    private lateinit var binding: ActivityFullScreenNativeBinding

    private var isCountdownStarted = false

    // Back is blocked only while the ad is on screen and the close button is not there yet
    private val blockBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = logPreloadedAds("onBack")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityFullScreenNativeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        applySystemBarVisibility()

        // Used once blockBack is disabled; blockBack is added later, so it wins while enabled
        onBackPressedDispatcher.addCallback(this) {
            logPreloadedAds("onBack")
            finish()
        }
        onBackPressedDispatcher.addCallback(this, blockBack)

        binding.btnClose.setOnClickListener {
            finish()
        }

        // Recreated (e.g. the device theme changed) after the close button was shown: keep it, don't wait again
        if (savedInstanceState?.getBoolean(KEY_CLOSE_SHOWN) == true) {
            isCountdownStarted = true
            binding.btnClose.isVisible = true
        }

        showAd()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_CLOSE_SHOWN, binding.btnClose.isVisible)
    }

    private fun showAd() {
        NextGenAds.showNative(
            this,
            binding.nativeContainer,
            AdsConfig.nativeAdUnitId(NativeType.FULL_SCREEN),
            NativeType.FULL_SCREEN,
            AdsConfig.showFullScreenNative,
            AdsConfig.nativeShowMoreApp,
            AdsConfig.nativeOnlyShowMoreApp,
            object : AdCallback("FullScreenNative") {
                override fun onAdLoaded() {
                    super.onAdLoaded()
                    startCloseCountdown()
                }

                override fun onMoreAppsShowed() {
                    super.onMoreAppsShowed()
                    startCloseCountdown()
                }

                // Nothing to show (disabled, offline, failed to load): don't leave an empty screen
                override fun onAdHidden() {
                    super.onAdHidden()
                    finish()
                }
            },
            onPaidEvent = true,
        )
    }

    private fun startCloseCountdown() {
        if (isCountdownStarted) return
        isCountdownStarted = true
        blockBack.isEnabled = true
        lifecycleScope.launch {
            delay((AdsConfig.fullScreenNativeCloseDelaySec * 1000L).milliseconds)
            binding.btnClose.isVisible = true
            blockBack.isEnabled = false
        }
    }



    // Bars come back after a dialog / focus change: hide them again
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applySystemBarVisibility()
    }

    // The ad (and the close button) stay between the bars, or inside the cutout when the bars are hidden
    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private companion object {
        const val KEY_CLOSE_SHOWN = "close_button_shown"
    }
}
