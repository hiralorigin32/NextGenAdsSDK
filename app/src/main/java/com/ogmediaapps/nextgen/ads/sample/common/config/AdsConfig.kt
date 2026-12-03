package com.ogmediaapps.nextgen.ads.sample.common.config

import com.ogmediaapps.nextgen.ads.banner.BannerType
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.moreapps.MoreAppsConfig

object AdsConfig {

    const val BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"

    const val FIXED_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"

    const val COLLAPSIBLE_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/2014213617"

    const val NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"

    const val LANGUAGE_BIG_NATIVE_AD = "ca-app-pub-3940256099942544/2247696110"
    const val LANGUAGE_SMALL_NATIVE_AD = "ca-app-pub-3940256099942544/2247696110"

    fun isBigNativeLanguage(): Boolean = showBigNativeLanguage.trim().equals("yes", ignoreCase = true)

    const val EXIT_NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
    const val INTER_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val APP_OPEN_AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"
    const val SPLASH_INTER_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val SPLASH_APP_OPEN_AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"

    val TEST_DEVICE_IDS = listOf<String>(
        // 345672899188766466637737
    )


    var moreAppUrl = "http://68.183.94.44/moreapps/api/"
    var moreAccountName = "next_gen_test"

    var bannerShowMoreApp = true

    var bannerOnlyShowMoreApp = false

    var nativeShowMoreApp = true

    var nativeOnlyShowMoreApp = false

    var languageNativeShowMoreApp = true

    var languageNativeOnlyShowMoreApp = false

    var exitNativeShowMoreApp = true

    var exitNativeOnlyShowMoreApp = false

    fun moreAppsConfig() = MoreAppsConfig(
        baseUrl = moreAppUrl,
        accountName = moreAccountName,
    )

    fun bannerAdUnitId(type: BannerType): String = when (type) {
        BannerType.SIMPLE,
        BannerType.MEDIUM_RECTANGLE -> FIXED_BANNER_AD_UNIT_ID
        BannerType.ADAPTIVE,
        BannerType.INLINE -> BANNER_AD_UNIT_ID
        BannerType.COLLAPSIBLE -> COLLAPSIBLE_BANNER_AD_UNIT_ID
    }

    var showBanner = true

    var showNative = true

    var showLanguageNative = true

    var showExitNative = true

    var isInterAdsEnabled = true

    var showSplashAd = true

    var interMaxShow = GoogleInterAds.DEFAULT_MAX_SHOW

    var interGapBetweenInter = GoogleInterAds.DEFAULT_GAP_BETWEEN_INTER

    var isAppOpenEnabled = true
    var updateCheckEnabled = true

    var updateMinVersionCode = 0

    var forceUpdate = false
    var appUpdateURL = "https://play.google.com/store/apps/details?id="

    var showBigNativeLanguage = "yes"

    var splash_ad = "inter_then_open"
}
