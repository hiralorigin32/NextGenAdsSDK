package com.ogmediaapps.nextgen.ads.sample

import android.app.Application
import android.util.Log
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.ogmediaapps.eventbox.OGEventBoxLog
import com.ogmediaapps.eventbox.model.OGEventBoxAvailability
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.EventLogOverlay
import com.ogmediaapps.nextgen.ads.sample.splash.SplashActivity
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsRemoteConfig
import com.ogmediaapps.nextgen.ads.sample.settings.SettingActivity
import com.ogmediaapps.nextgen.ads.sample.settings.ThemePreferences

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Saved theme (system / light / dark), before the first screen is created.
        ThemePreferences.applySaved(this)

        // RemoteConfig initialize
        AdsRemoteConfig.init()

        // SDK initialize
        NextGenAds.initialize(this, getString(R.string.admob_app_id), AdsConfig.moreAppsConfig()) { isSuccess ->
            // Main thread. Ads requested before this are queued and load once it is done.
            if (isSuccess) {
                Log.e(TAG, "Mobile Ads SDK initialized")
            } else {
                Log.e(TAG, "Mobile Ads SDK initialization failed")
            }
        }

        // App-wide ad callbacks (every load and show, from any screen).
        GoogleInterAds.callback = AdCallback("Interstitial")
        AppOpenAds.callback = AdCallback("AppOpen")

        // App Open ad: shown when the user returns to the app. Not on the splash screen.
        // Waits for Remote Config: AdsRemoteConfig calls updateAdUnitId() with the fetched ID,
        // or with the default ID when the fetch fails, and only then the first ad loads.
        AppOpenAds.install(this, AdsConfig.APP_OPEN_ID, AdsConfig.isAppOpenEnabled, waitForAdUnitId = true)
        AppOpenAds.excludeActivity(SplashActivity::class.java, SettingActivity::class.java)


        // Event Box bubble style: read when the box is installed, so set before NextGenAds.initialize().
        OGEventBoxLog.setAvailability(OGEventBoxAvailability.DEBUG_ONLY)
            .setDebugModeDurationHours(0.5)
            .setBubbleIconResId(R.mipmap.origin_next_gen_logo)
            .setBubbleIconScaleType(ImageView.ScaleType.CENTER_CROP)
            .setBubbleBorderColor(ContextCompat.getColor(this, R.color.ads_theme_outlineVariant_light))
            .setBubbleBorderWidthDp(1f)
            .install(this)

        // Floating event list on every screen (debug builds only)
        EventLogOverlay.install(this)

    }

    private companion object {
        const val TAG = "NextGenAdsSDK"
    }
}
