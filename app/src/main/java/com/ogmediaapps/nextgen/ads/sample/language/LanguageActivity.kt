package com.ogmediaapps.nextgen.ads.sample.language

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.gdpr.GDPRConsentManager
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.nativeads.NativeType
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityLanguageBinding

class LanguageActivity : BaseActivity() {
    private lateinit var binding: ActivityLanguageBinding
    private lateinit var adapter: LanguageAdapter
    private val viewModel: LanguageViewModel by viewModels { LanguageViewModel.Factory }

    private val isFirstRun get() = viewModel.isFirstRun

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenEvent("Create")
        enableEdgeToEdge()
        binding = ActivityLanguageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()

        GoogleInterAds.load(this, AdsConfig.LANGUAGE_INTER_ID, AdsConfig.isInterAdsEnabled, false, AdsConfig.interMaxShow, AdsConfig.interGapBetweenInter, AdsConfig.interCountdownMs, "LanguageAct_inter") { loaded ->
            Log.e("hp", "Interstitial ready: $loaded")
        }

        adapter = LanguageAdapter(viewModel.languages, viewModel.selectedCode) {
            viewModel.select(it.code)
            logScreenEvent("ItemClick", Bundle().apply { putString("language", it.code) })
        }

        binding.languageList.layoutManager = LinearLayoutManager(this)
        binding.languageList.adapter = adapter

        binding.btnNext.setOnClickListener { confirm() }

        if (!isFirstRun) {
            binding.btnBack.visibility = View.VISIBLE
            binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        }

        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")

            GoogleInterAds.show(
                this@LanguageActivity,
                from = "language back",
                showCallback = AdCallback("LanguageBackInter"),
                preloadKey = "LanguageAct_inter", // The same key that is used for load must be used in show.
            ) {
                if (isFirstRun) {
                    openNextAndFinish()
                } else {
                    finish()
                }
            }

        }

        if (isFirstRun) showNativeAd() else binding.nativeAdContainer.visibility = View.GONE
        if (isFirstRun && savedInstanceState == null) showConsent()

    }

    private fun showNativeAd() {
        val isBig = AdsConfig.isBigNativeLanguage()
        val type = if (isBig) NativeType.BIG else NativeType.SMALL_130
        val adUnitId = if (isBig) AdsConfig.LANGUAGE_BIG_NATIVE_ID else AdsConfig.LANGUAGE_SMALL_NATIVE_ID
        NextGenAds.showNative(
            this,
            binding.nativeAdContainer,
            adUnitId,
            type,
            AdsConfig.showLanguageNative,
            AdsConfig.languageNativeShowMoreApp,
            AdsConfig.languageNativeOnlyShowMoreApp,
            AdCallback("LanguageNative"),
            heightDp = if (isBig) AdsConfig.nativeBigHeightDp else null,
        )
    }

    private fun showConsent() {
        GDPRConsentManager.init(this).showConsentForm(this)
    }

    private fun confirm() {
        logScreenEvent("NextClick", Bundle().apply { putString("language", viewModel.selectedCode) })
        viewModel.saveSelection()
        openNextAndFinish()
    }

    private fun openNextAndFinish() {
        viewModel.nextActivity?.let { name ->
            runCatching { startActivity(Intent(this, Class.forName(name))) }
        }
        finish()
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    internal companion object {
        const val EXTRA_NEXT_ACTIVITY = "nextgen_language_next_activity"
    }
}
