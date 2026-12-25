package com.ogmediaapps.nextgen.ads.sample.rewarded

import android.os.Bundle
import android.widget.Button
import android.widget.ProgressBar
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.rewarded.RewardedType
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityRewardedBinding
import com.ogmediaapps.nextgen.ads.sample.databinding.ViewPreloadButtonBinding

class RewardedActivity : BaseActivity() {

    private lateinit var binding: ActivityRewardedBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this) {
            logPreloadedAds("onBack")
            finish()
        }
        enableEdgeToEdge()
        binding = ActivityRewardedBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupHeader(binding.header, R.string.btn_rewarded_ads)

        setupClickListeners()
    }

    private fun setupClickListeners() = with(binding) {
        btnRewarded.setOnClickListener { showRewarded(RewardedType.REWARDED) }
        btnRewardedInterstitial.setOnClickListener { showRewarded(RewardedType.REWARDED_INTERSTITIAL) }

        preloadButtonFor(RewardedType.REWARDED).preloadButton.setOnClickListener { preloadRewarded(RewardedType.REWARDED) }
        preloadButtonFor(RewardedType.REWARDED_INTERSTITIAL).preloadButton.setOnClickListener { preloadRewarded(RewardedType.REWARDED_INTERSTITIAL) }

        btnClearRewarded.setOnClickListener { clearRewarded(RewardedType.REWARDED) }
        btnClearRewardedInterstitial.setOnClickListener { clearRewarded(RewardedType.REWARDED_INTERSTITIAL) }
    }

    private fun preloadButtonFor(type: RewardedType): ViewPreloadButtonBinding = when (type) {
        RewardedType.REWARDED -> binding.preloadRewarded
        RewardedType.REWARDED_INTERSTITIAL -> binding.preloadRewardedInterstitial
    }

    private fun showButtonFor(type: RewardedType): Button = when (type) {
        RewardedType.REWARDED -> binding.btnRewarded
        RewardedType.REWARDED_INTERSTITIAL -> binding.btnRewardedInterstitial
    }

    private fun showProgressFor(type: RewardedType): ProgressBar = when (type) {
        RewardedType.REWARDED -> binding.progressRewarded
        RewardedType.REWARDED_INTERSTITIAL -> binding.progressRewardedInterstitial
    }

    private fun adUnitIdFor(type: RewardedType): String = when (type) {
        RewardedType.REWARDED -> AdsConfig.REWARDED_ID
        RewardedType.REWARDED_INTERSTITIAL -> AdsConfig.REWARDED_INTER_ID
    }

    // Preloads a single rewarded type; the SDK keeps one preloaded ad per type and preload key.
    private fun preloadRewarded(type: RewardedType) {
        setPreloading(type, true)

        fun finish() {
            setPreloading(type, false)
        }

        NextGenAds.preloadRewarded(
            this,
            adUnitIdFor(type),
            type,
            AdsConfig.isRewardedAdsEnabled,
            object : AdCallback("RewardedPreload") {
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
            PRELOAD_KEY,
        )
    }

    // Preloaded: shows right away. Not preloaded: loads with the progress on screen, then shows
    private fun showRewarded(type: RewardedType) {
        NextGenAds.showRewarded(
            this,
            adUnitIdFor(type),
            type,
            AdsConfig.isRewardedAdsEnabled,
            object : AdCallback("ShowRewarded") {
                override fun onAdRequested() {
                    super.onAdRequested()
                    setLoading(type, true)
                }

                override fun onAdShowed() {
                    super.onAdShowed()
                    setLoading(type, false)
                }

                override fun onAdFailedToShow(message: String) {
                    super.onAdFailedToShow(message)
                    setLoading(type, false)
                }

                override fun onAdHidden() {
                    super.onAdHidden()
                    setLoading(type, false)
                }

                override fun onUserEarnedReward(reward: RewardItem) {
                    super.onUserEarnedReward(reward)
                }
            },
            onPaidEvent = true,
            preloadKey = PRELOAD_KEY, // The same key that is used for preload must be used in show.
        )
    }

    private fun setPreloading(type: RewardedType, isPreloading: Boolean) = with(preloadButtonFor(type)) {
        preloadProgress.isVisible = isPreloading
        preloadButton.isEnabled = !isPreloading
        preloadButton.text = if (isPreloading) "" else getString(R.string.btn_preload)
    }

    private fun setLoading(type: RewardedType, isLoading: Boolean) {
        showProgressFor(type).isVisible = isLoading
        showButtonFor(type).isEnabled = !isLoading
        showButtonFor(type).text = if (isLoading) "" else getString(R.string.btn_show)
        // A preload started now would get no callback: the load is already in flight
        preloadButtonFor(type).preloadButton.isEnabled = !isLoading
    }

    private fun clearRewarded(type: RewardedType) {
        NextGenAds.clearPreloadedRewarded(adUnitIdFor(type), type, PRELOAD_KEY)
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private companion object {
        const val PRELOAD_KEY = "RewardedAct_rewarded"
    }
}
