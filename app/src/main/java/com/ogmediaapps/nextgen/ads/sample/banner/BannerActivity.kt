package com.ogmediaapps.nextgen.ads.sample.banner

import androidx.activity.addCallback
import android.os.Bundle
import android.view.ViewGroup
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
import com.ogmediaapps.nextgen.ads.sample.databinding.ViewPreloadButtonBinding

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

        NextGenAds.showBanner(this,
            binding.bannerContainer as ViewGroup,
            AdsConfig.BANNER_ID,
            BannerType.SIMPLE,
            AdsConfig.showBanner,
            AdsConfig.bannerShowMoreApp,
            AdsConfig.bannerOnlyShowMoreApp,
//            AdCallback("ShowBanner")
            object : AdCallback("BannerPreload") {
                override fun onAdLoaded() {
                    super.onAdLoaded()
                    Toast.makeText(this@BannerActivity, "banner ads loaded", Toast.LENGTH_SHORT).show()

                }

                override fun onAdFailedToLoad(code: String, message: String) {
                    super.onAdFailedToLoad(code, message)
                    Toast.makeText(this@BannerActivity, "banner ads failed to load", Toast.LENGTH_SHORT).show()
                }

                override fun onAdShowed() {
                    super.onAdShowed()
                    Toast.makeText(this@BannerActivity, "banner ads showed", Toast.LENGTH_SHORT).show()
                }

            }
        )

        logScreenEvent("Create")

        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }
    }

    private fun setupClickListeners() = with(binding) {

        btnSimpleBanner.setOnClickListener { openBanner(BannerType.SIMPLE) }
        btnAdaptiveBanner.setOnClickListener { openBanner(BannerType.ADAPTIVE) }
        btnInlineBanner.setOnClickListener { openBanner(BannerType.INLINE) }
        btnMediumRectangle.setOnClickListener { openBanner(BannerType.MEDIUM_RECTANGLE) }
        btnCollapsibleBanner.setOnClickListener { openBanner(BannerType.COLLAPSIBLE) }

        preloadButtonFor(BannerType.SIMPLE).preloadButton.setOnClickListener { preloadBanner(BannerType.SIMPLE) }
        preloadButtonFor(BannerType.ADAPTIVE).preloadButton.setOnClickListener { preloadBanner(BannerType.ADAPTIVE) }
        preloadButtonFor(BannerType.INLINE).preloadButton.setOnClickListener { preloadBanner(BannerType.INLINE) }
        preloadButtonFor(BannerType.MEDIUM_RECTANGLE).preloadButton.setOnClickListener { preloadBanner(BannerType.MEDIUM_RECTANGLE) }
        preloadButtonFor(BannerType.COLLAPSIBLE).preloadButton.setOnClickListener { preloadBanner(BannerType.COLLAPSIBLE) }

        btnClearSimpleBanner.setOnClickListener { clearBanner(BannerType.SIMPLE) }
        btnClearAdaptiveBanner.setOnClickListener { clearBanner(BannerType.ADAPTIVE) }
        btnClearInlineBanner.setOnClickListener { clearBanner(BannerType.INLINE) }
        btnClearMediumRectangle.setOnClickListener { clearBanner(BannerType.MEDIUM_RECTANGLE) }
        btnClearCollapsibleBanner.setOnClickListener { clearBanner(BannerType.COLLAPSIBLE) }

    }

    private fun preloadButtonFor(type: BannerType): ViewPreloadButtonBinding = when (type) {
        BannerType.SIMPLE -> binding.preloadSimpleBanner
        BannerType.ADAPTIVE -> binding.preloadAdaptiveBanner
        BannerType.INLINE -> binding.preloadInlineBanner
        BannerType.MEDIUM_RECTANGLE -> binding.preloadMediumRectangle
        BannerType.COLLAPSIBLE -> binding.preloadCollapsibleBanner
    }

    // Preloads a single banner type; the SDK keeps one preloaded ad per ad unit ID + type.
    private fun preloadBanner(type: BannerType) {
        logScreenEvent("Preload" + type.name.split('_').joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) } + "Click")
        setPreloading(type, true)

        fun finish(message: String) {
            setPreloading(type, false)
            showToast(message)
        }

        val enabled = AdsConfig.showBanner && !AdsConfig.bannerOnlyShowMoreApp
        NextGenAds.preloadBanner(
            this,
            AdsConfig.bannerAdUnitId(type),
            type,
            enabled,
            object : AdCallback("BannerPreload") {
                override fun onAdLoaded() {
                    super.onAdLoaded()
                    finish(getString(R.string.toast_banner_preloaded, type.name))
                }

                override fun onAdFailedToLoad(code: String, message: String) {
                    super.onAdFailedToLoad(code, message)
                    finish(getString(R.string.toast_banner_preload_failed, "${type.name}: $message"))
                }

                override fun onAdHidden() {
                    super.onAdHidden()
                    finish(getString(R.string.toast_banner_preload_disabled))
                }
            },
            "BannerAct_banner",
        )
    }

    private fun setPreloading(type: BannerType, isPreloading: Boolean) = with(preloadButtonFor(type)) {
        preloadProgress.isVisible = isPreloading
        preloadButton.isEnabled = !isPreloading
        preloadButton.text = if (isPreloading) "" else getString(R.string.btn_preload)
    }

    private fun clearBanner(type: BannerType) {
        logScreenEvent("Clear" + type.name.split('_').joinToString("") { it.lowercase().replaceFirstChar(Char::uppercase) } + "Click")
        NextGenAds.clearPreloadedBanner(AdsConfig.bannerAdUnitId(type), type, "BannerAct_banner")
        showToast(getString(R.string.toast_preload_cleared))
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
