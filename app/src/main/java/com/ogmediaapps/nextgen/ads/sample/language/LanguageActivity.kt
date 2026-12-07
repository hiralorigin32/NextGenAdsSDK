package com.ogmediaapps.nextgen.ads.sample.language

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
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
    private var selectedCode = "en"

    private val isFirstRun get() = intent.hasExtra(EXTRA_NEXT_ACTIVITY)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenEvent("Create")
        enableEdgeToEdge()
        binding = ActivityLanguageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()

        GoogleInterAds.load(this, AdsConfig.LANGUAGE_INTER_ID, AdsConfig.isInterAdsEnabled,false) { loaded ->
            Log.e("hp", "Interstitial ready: $loaded")
        }

        selectedCode = savedInstanceState?.getString(STATE_SELECTED) ?: NextGenLanguage.selectedCode(this)

        adapter = LanguageAdapter(NextGenLanguage.LANGUAGES, selectedCode) {
            selectedCode = it.code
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
                AdsConfig.interMaxShow,
                AdsConfig.interGapBetweenInter,
                AdsConfig.interCountdownMs,
                from = "language back",
                showCallback = AdCallback("LanguageBackInter"),
                adUnitId = AdsConfig.LANGUAGE_INTER_ID,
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
        )
    }

    private fun showConsent() {
        GDPRConsentManager.init(this).showConsentForm(this)
    }

    private fun confirm() {
        logScreenEvent("NextClick", Bundle().apply { putString("language", selectedCode) })
        NextGenLanguage.save(this, selectedCode)
        openNextAndFinish()
    }

    private fun openNextAndFinish() {
        intent.getStringExtra(EXTRA_NEXT_ACTIVITY)?.let { name ->
            runCatching { startActivity(Intent(this, Class.forName(name))) }
        }
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SELECTED, selectedCode)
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
        private const val STATE_SELECTED = "selected_language"
    }
}
