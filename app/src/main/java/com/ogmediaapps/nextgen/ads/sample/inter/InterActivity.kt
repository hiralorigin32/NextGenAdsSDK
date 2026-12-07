package com.ogmediaapps.nextgen.ads.sample.inter

import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityInterBinding

class InterActivity : BaseActivity() {
    private lateinit var binding: ActivityInterBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenEvent("Create")
        enableEdgeToEdge()

        binding = ActivityInterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupHeader(binding.header, R.string.btn_interstitial_ads)

        binding.btnShowInter.setOnClickListener {
            logScreenEvent("ShowAdClick")
            GoogleInterAds.show(this, AdsConfig.interMaxShow, AdsConfig.interGapBetweenInter, AdsConfig.interCountdownMs, showCallback = AdCallback("InterButton"), adUnitId = AdsConfig.INTER_ID)
        }

        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            GoogleInterAds.show(
                this@InterActivity,
                AdsConfig.interMaxShow,
                AdsConfig.interGapBetweenInter,
                AdsConfig.interCountdownMs,
                showCallback = AdCallback("InterBack"),
                adUnitId = AdsConfig.INTER_ID,
            ) { finish() }
        }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }
}
