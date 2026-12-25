package com.ogmediaapps.nextgen.ads.sample.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ogmediaapps.eventbox.OGEventBoxLog
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds
import com.ogmediaapps.nextgen.ads.banner.BannerType
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.sample.banner.BannerActivity
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityMainBinding
import com.ogmediaapps.nextgen.ads.sample.inter.InterActivity
import com.ogmediaapps.nextgen.ads.sample.nativeads.ExitDialog
import com.ogmediaapps.nextgen.ads.sample.nativeads.FullScreenNativeActivity
import com.ogmediaapps.nextgen.ads.sample.nativeads.NativeActivity
import com.ogmediaapps.nextgen.ads.sample.rewarded.RewardedActivity
import com.ogmediaapps.nextgen.ads.sample.settings.SettingActivity
import com.ogmediaapps.nextgen.ads.sample.splash.SplashActivity
import com.ogmediaapps.nextgen.ads.splash.InAppUpdateChecker

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupClickListeners()

//       Banner ad load
        NextGenAds.showBanner(this,
            binding.bannerContainer as ViewGroup,
            AdsConfig.MAIN_BANNER_ID,
            BannerType.SIMPLE,
            AdsConfig.showMainBanner,
            AdsConfig.bannerShowMoreApp,
            AdsConfig.bannerOnlyShowMoreApp,
            true,
            callback = AdCallback("ShowBanner"))

//       Inter ad load
        GoogleInterAds.load(this, AdsConfig.INTER_ID, AdsConfig.isInterAdsEnabled, true, AdsConfig.interMaxShow, AdsConfig.interGapBetweenInter, AdsConfig.interCountdownMs, "InterAct_inter") { loaded ->
            Log.e(TAG, "Interstitial ready: $loaded")
        }

        val exitDialog = ExitDialog(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                logPreloadedAds("onBack")
                exitDialog.show()
            }
        })

//       App Open ad
        setupAppOpenAds()

        //   ask notification permission
        askNotificationPermission()

        //   update check
        checkForUpdate()
    }

    // App Open ad: shown when the user returns to the app. Not on the splash or settings screens.
    // Installed here (after Splash / Remote Config), so the current ad unit ID is used right away.
    private fun setupAppOpenAds() {
        AppOpenAds.callback = AdCallback("AppOpen")
        AppOpenAds.install(application, AdsConfig.APP_OPEN_ID, AdsConfig.isAppOpenEnabled, onPaidEvent = true)
        AppOpenAds.excludeActivity(SplashActivity::class.java, SettingActivity::class.java)
    }

    private fun checkForUpdate() {
        InAppUpdateChecker.check(
            this,
            InAppUpdateChecker.InAppUpdateCheck(AdsConfig.updateCheckEnabled, AdsConfig.updateMinVersionCode),
            onDone = { },
        )
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || notificationAskedThisLaunch) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        notificationAskedThisLaunch = true
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun setupClickListeners() = with(binding) {
        btnNativeAds.setOnClickListener { onNativeAdsClicked() }
        btnFullScreenNative.setOnClickListener { onFullScreenNativeClicked() }
        btnBannerAds.setOnClickListener { onBannerAdsClicked() }
        btnInterstitialAds.setOnClickListener { onInterstitialAdsClicked() }

        btnRewardedAds.setOnClickListener { onRewardedAdsClicked() }
        btnBox.setOnClickListener { onBoxClicked() }
        btnSettings.setOnClickListener { onSettingsClicked() }
    }

    private fun onNativeAdsClicked() = openScreen(NativeActivity::class.java)

    private fun onFullScreenNativeClicked() {
        if (!AdsConfig.showFullScreenNative) return
        openScreen(FullScreenNativeActivity::class.java)
    }

    private fun onBannerAdsClicked() = openScreen(BannerActivity::class.java)

    private fun onInterstitialAdsClicked() = openScreen(InterActivity::class.java)

    private fun onRewardedAdsClicked() = openScreen(RewardedActivity::class.java)

    private fun onSettingsClicked() = openScreen(SettingActivity::class.java)

    private fun onBoxClicked() {
        OGEventBoxLog.setEnabled(this, true)
    }

    private fun openScreen(screen: Class<*>) {
        startActivity(Intent(this, screen))
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private companion object {
        const val TAG = "NextGenAds"

        var notificationAskedThisLaunch = false
    }
}
