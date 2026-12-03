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
        setupClickListeners()

    }

    private fun setupClickListeners() = with(binding) {
        btnBigNative.setOnClickListener { openNative(NativeType.BIG) }
        btnSmallNative130.setOnClickListener { openNative(NativeType.SMALL_130) }
        btnSmallNative60.setOnClickListener { openNative(NativeType.SMALL_60) }
        preloadBigNative.setOnClickListener { preloadNative() }
    }

    private fun preloadNative() {
        logScreenEvent("PreloadClick")
        NextGenAds.preloadNative(
            AdsConfig.NATIVE_AD_UNIT_ID,
            AdsConfig.showNative && !AdsConfig.nativeOnlyShowMoreApp,
            object : AdCallback("NativePreload") {
                override fun onAdRequested() {
                    super.onAdRequested()
                    setPreloading(true)
                }

                override fun onAdLoaded() {
                    super.onAdLoaded()
                    setPreloading(false)
                    showToast(getString(R.string.toast_native_preloaded))
                }

                override fun onAdFailedToLoad(code: String, message: String) {
                    super.onAdFailedToLoad(code, message)
                    setPreloading(false)
                    showToast(getString(R.string.toast_native_preload_failed, message))
                }

                override fun onAdHidden() {
                    super.onAdHidden()
                    showToast(getString(R.string.toast_native_preload_disabled))
                }
            },
        )
    }

    private fun setPreloading(isPreloading: Boolean) = with(binding) {
        preloadProgress.isVisible = isPreloading
        preloadBigNative.isEnabled = !isPreloading
        preloadBigNative.text = if (isPreloading) "" else getString(R.string.btn_preload_ads)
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
