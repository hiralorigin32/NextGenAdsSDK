package com.ogmediaapps.nextgen.ads.sample.banner

import androidx.activity.addCallback
import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.banner.BannerType
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityBannerBinding

class BannerActivity : BaseActivity() {

    private lateinit var binding: ActivityBannerBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        binding = ActivityBannerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()
        setupHeader(binding.header, R.string.btn_banner_ads)
        setupClickListeners()

        logScreenEvent("Create")
        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }
    }

    private fun setupClickListeners() = with(binding) {
        preloadBanner.setOnClickListener { preloadBanner(BannerType.ADAPTIVE) }
        btnSimpleBanner.setOnClickListener { openBanner(BannerType.SIMPLE) }
        btnAdaptiveBanner.setOnClickListener { openBanner(BannerType.ADAPTIVE) }
        btnInlineBanner.setOnClickListener { openBanner(BannerType.INLINE) }
        btnMediumRectangle.setOnClickListener { openBanner(BannerType.MEDIUM_RECTANGLE) }
        btnCollapsibleBanner.setOnClickListener { openBanner(BannerType.COLLAPSIBLE) }
    }

    private fun preloadBanner(type: BannerType) {
        logScreenEvent("PreloadClick")
        NextGenAds.preloadBanner(
            this,
            AdsConfig.bannerAdUnitId(type),
            type,
            AdsConfig.showBanner && !AdsConfig.bannerOnlyShowMoreApp,
            object : AdCallback("BannerPreload") {
                override fun onAdRequested() {
                    super.onAdRequested()
                    setPreloading(true)
                }

                override fun onAdLoaded() {
                    super.onAdLoaded()
                    setPreloading(false)
                    showToast(getString(R.string.toast_banner_preloaded, type.name))
                }

                override fun onAdFailedToLoad(code: String, message: String) {
                    super.onAdFailedToLoad(code, message)
                    setPreloading(false)
                    showToast(getString(R.string.toast_banner_preload_failed, message))
                }

                override fun onAdHidden() {
                    super.onAdHidden()
                    showToast(getString(R.string.toast_banner_preload_disabled))
                }
            },
        )
    }

    private fun setPreloading(isPreloading: Boolean) = with(binding) {
        preloadProgress.isVisible = isPreloading
        preloadBanner.isEnabled = !isPreloading
        preloadBanner.text = if (isPreloading) "" else getString(R.string.btn_preload_ads)
    }

    private fun showToast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    private fun openBanner(type: BannerType) {
        logScreenEvent(type.name.split('_').joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) } + "Click")
        startActivity(ShowBannerActivity.newIntent(this, type))
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }
}
