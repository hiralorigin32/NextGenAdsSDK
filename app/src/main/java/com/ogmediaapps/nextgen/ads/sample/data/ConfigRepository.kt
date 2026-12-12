package com.ogmediaapps.nextgen.ads.sample.data

import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsRemoteConfig

/** What the screens need from Remote Config, without reaching into [AdsRemoteConfig] or [AdsConfig] directly. */
object ConfigRepository {

    fun refresh() = AdsRemoteConfig.refresh()

    /** Runs [callback] now if the values are fetched, otherwise as soon as they are. */
    fun whenReady(callback: () -> Unit) = AdsRemoteConfig.whenReady(callback)

    val showSplashAd: Boolean get() = AdsConfig.showSplashAd

    val splashAdType: String get() = AdsConfig.splash_ad

    val forceUpdate: Boolean get() = AdsConfig.forceUpdate

    val appUpdateUrl: String get() = AdsConfig.appUpdateURL
}
