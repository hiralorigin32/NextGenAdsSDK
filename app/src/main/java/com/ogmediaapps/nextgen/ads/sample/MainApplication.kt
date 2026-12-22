package com.ogmediaapps.nextgen.ads.sample

import android.app.Application
import android.util.Log
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.ogmediaapps.eventbox.OGEventBoxLog
import com.ogmediaapps.eventbox.model.OGEventBoxAvailability
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAdsManager
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.EventLogOverlay
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsRemoteConfig
import com.ogmediaapps.nextgen.ads.sample.settings.ThemePreferences

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Saved theme (system / light / dark), before the first screen is created.
        ThemePreferences.applySaved(this)

        // RemoteConfig initialize
        AdsRemoteConfig.init()

        // AdMob App ID set from code (Google's public TEST App ID; replace with the real one before release).
        NextGenAdsManager.initialize(this)

        // SDK initialize
        NextGenAds.initialize(this, AdsConfig.moreAppsConfig()) { isSuccess ->
            // Main thread. Ads requested before this are queued and load once it is done.
            if (isSuccess) {
                Log.e(TAG, "Mobile Ads SDK initialized")
            } else {
                // Not final: this is the 10 s wait limit. The SDK can still become ready later (slow first install).
                Log.e(TAG, "Mobile Ads SDK not ready within the wait limit")
            }
        }

        // App-wide ad callbacks (every load and show, from any screen).
        GoogleInterAds.callback = AdCallback("Interstitial")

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
