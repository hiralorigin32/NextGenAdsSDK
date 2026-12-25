package com.ogmediaapps.nextgen.ads.sample.nativeads

import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.nativeads.NativeType
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityNativeBinding
import com.ogmediaapps.nextgen.ads.sample.databinding.ViewPreloadButtonBinding

class NativeActivity : BaseActivity() {

    private lateinit var binding: ActivityNativeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this) {
            logPreloadedAds("onBack")
            finish()
        }
        enableEdgeToEdge()
        binding = ActivityNativeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupHeader(binding.header, R.string.btn_native_ads)

        setupClickListeners()

    }

    private fun setupClickListeners() = with(binding) {
        btnBigNative.setOnClickListener { openNative(NativeType.BIG) }
        btnSmallNative130.setOnClickListener { openNative(NativeType.SMALL_130) }
        btnSmallNative60.setOnClickListener { openNative(NativeType.SMALL_60) }

        preloadButtonFor(NativeType.BIG).preloadButton.setOnClickListener { preloadNative(NativeType.BIG) }
        preloadButtonFor(NativeType.SMALL_130).preloadButton.setOnClickListener { preloadNative(NativeType.SMALL_130) }
        preloadButtonFor(NativeType.SMALL_60).preloadButton.setOnClickListener { preloadNative(NativeType.SMALL_60) }

        btnClearBigNative.setOnClickListener { clearNative(NativeType.BIG) }
        btnClearSmallNative130.setOnClickListener { clearNative(NativeType.SMALL_130) }
        btnClearSmallNative60.setOnClickListener { clearNative(NativeType.SMALL_60) }
    }

    private fun preloadButtonFor(type: NativeType): ViewPreloadButtonBinding = when (type) {
        NativeType.BIG -> binding.preloadBigNative
        NativeType.SMALL_130 -> binding.preloadSmallNative130
        NativeType.SMALL_60 -> binding.preloadSmallNative60
        NativeType.FULL_SCREEN -> error("Full screen native has no preload button")
    }

    // Preloads a single native type with its own ad unit ID; the SDK keeps one preloaded ad per ad unit ID.
    private fun preloadNative(type: NativeType) {
        setPreloading(type, true)

        fun finish() {
            setPreloading(type, false)
        }

        val enabled = AdsConfig.showNative && !AdsConfig.nativeOnlyShowMoreApp
        NextGenAds.preloadNative(
            AdsConfig.nativeAdUnitId(type),
            enabled,
            object : AdCallback("NativePreload") {
                override fun onAdLoaded() {
                    super.onAdLoaded()
                    finish()
                }

                override fun onAdFailedToLoad(code: String, message: String) {
                    super.onAdFailedToLoad(code, message)
                    finish()
                }

                override fun onAdHidden() {
                    super.onAdHidden()
                    finish()
                }
            },
            "NativeAct_native",
        )
    }

    private fun setPreloading(type: NativeType, isPreloading: Boolean) = with(preloadButtonFor(type)) {
        preloadProgress.isVisible = isPreloading
        preloadButton.isEnabled = !isPreloading
        preloadButton.text = if (isPreloading) "" else getString(R.string.btn_preload)
    }

    private fun clearNative(type: NativeType) {
        NextGenAds.clearPreloadedNative(AdsConfig.nativeAdUnitId(type), "NativeAct_native")
    }

    private fun openNative(type: NativeType) {
        startActivity(ShowNativeActivity.newIntent(this, type))
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }
}
