package com.ogmediaapps.nextgen.ads.sample.nativeads

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
        override fun handleOnBackPressed() = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityFullScreenNativeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        logScreenEvent("Create")
        applyCutoutInsets()
        hideSystemBars()
        onBackPressedDispatcher.addCallback(this, blockBack)

        binding.btnClose.setOnClickListener {
            logScreenEvent("CloseClick")
            finish()
        }

        showAd()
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

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    // Keeps the close button and AdChoices out from under a camera cutout
    private fun applyCutoutInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }
}
