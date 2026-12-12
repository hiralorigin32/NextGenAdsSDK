package com.ogmediaapps.nextgen.ads.sample.banner

import androidx.activity.addCallback
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.banner.BannerType
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityShowBannerBinding

class ShowBannerActivity : BaseActivity() {

    private lateinit var binding: ActivityShowBannerBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenEvent("Create")
        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }
        enableEdgeToEdge()
        binding = ActivityShowBannerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()

        val type = bannerTypeFromIntent()
        setupHeader(binding.header, type.labelRes())
        setupHeaderClear(binding.header) {
            logScreenEvent("ClearClick")
            NextGenAds.clearPreloadedBanner(AdsConfig.bannerAdUnitId(type), type)
            Toast.makeText(this, R.string.toast_preload_cleared, Toast.LENGTH_SHORT).show()
        }

        NextGenAds.showBanner(this,
            binding.bannerContainer as ViewGroup,
            AdsConfig.bannerAdUnitId(type),
            type,
            AdsConfig.showBanner,
            AdsConfig.bannerShowMoreApp,
            AdsConfig.bannerOnlyShowMoreApp,
            AdCallback("ShowBanner"))
    }

    private fun bannerTypeFromIntent(): BannerType {
        val name = intent.getStringExtra(EXTRA_BANNER_TYPE)
        return BannerType.entries.firstOrNull { it.name == name } ?: BannerType.ADAPTIVE
    }

    private fun BannerType.labelRes(): Int = when (this) {
        BannerType.SIMPLE -> R.string.btn_simple_banner
        BannerType.ADAPTIVE -> R.string.btn_adaptive_banner
        BannerType.INLINE -> R.string.btn_inline_banner
        BannerType.MEDIUM_RECTANGLE -> R.string.btn_medium_rectangle
        BannerType.COLLAPSIBLE -> R.string.btn_collapsible_banner
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_BANNER_TYPE = "extra_banner_type"

        fun newIntent(context: Context, type: BannerType): Intent =
            Intent(context, ShowBannerActivity::class.java).putExtra(EXTRA_BANNER_TYPE, type.name)
    }
}
