package com.ogmediaapps.nextgen.ads.sample.nativeads

import android.os.Bundle
import android.widget.Toast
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
        logScreenEvent("Create")
        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }
        enableEdgeToEdge()
        binding = ActivityNativeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupHeader(binding.header, R.string.btn_native_ads)
        setupHeaderClear(binding.header) {
            logScreenEvent("ClearClick")
            NativeType.entries.forEach { NextGenAds.clearPreloadedNative(AdsConfig.nativeAdUnitId(it), AdsConfig.nativePreloadKey(it)) }
            Toast.makeText(this, R.string.toast_preload_cleared, Toast.LENGTH_SHORT).show()
        }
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
    }

    // Preloads a single native type with its own ad unit ID; the SDK keeps one preloaded ad per ad unit ID.
    private fun preloadNative(type: NativeType) {
        logScreenEvent("Preload" + type.name.split('_').joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) } + "Click")
        setPreloading(type, true)

        fun finish(message: String) {
            setPreloading(type, false)
            showToast(message)
        }

        val enabled = AdsConfig.showNative && !AdsConfig.nativeOnlyShowMoreApp
        NextGenAds.preloadNative(
            AdsConfig.nativeAdUnitId(type),
            enabled,
            object : AdCallback("NativePreload") {
                override fun onAdLoaded() {
                    super.onAdLoaded()
                    finish(getString(R.string.toast_native_preloaded, type.name))
                }

                override fun onAdFailedToLoad(code: String, message: String) {
                    super.onAdFailedToLoad(code, message)
                    finish(getString(R.string.toast_native_preload_failed, "${type.name}: $message"))
                }

                override fun onAdHidden() {
                    super.onAdHidden()
                    finish(getString(R.string.toast_native_preload_disabled))
                }
            },
            AdsConfig.nativePreloadKey(type),
        )
    }

    private fun setPreloading(type: NativeType, isPreloading: Boolean) = with(preloadButtonFor(type)) {
        preloadProgress.isVisible = isPreloading
        preloadButton.isEnabled = !isPreloading
        preloadButton.text = if (isPreloading) "" else getString(R.string.btn_preload)
    }

    private fun clearNative(type: NativeType) {
        logScreenEvent("Clear" + type.name.split('_').joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) } + "Click")
        NextGenAds.clearPreloadedNative(AdsConfig.nativeAdUnitId(type), AdsConfig.nativePreloadKey(type))
        showToast(getString(R.string.toast_preload_cleared))
    }

    private fun showToast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    private fun openNative(type: NativeType) {
        logScreenEvent(type.name.split('_').joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) } + "Click")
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
