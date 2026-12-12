package com.ogmediaapps.nextgen.ads.sample.common.config

import com.ogmediaapps.nextgen.ads.banner.BannerType
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.moreapps.MoreAppsConfig
import com.ogmediaapps.nextgen.ads.nativeads.NativeType

object AdsConfig {
    var ADAPTIVE_BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
    var SIMPLE_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    var MAIN_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    var BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    var INLINE_BANNER_ID = "/21775744923/example/adaptive-banner"
    var MEDIUM_RECTANGLE_BANNER_ID = "/21775744923/example/fixed-size-banner"
    var COLLAPSIBLE_BANNER_ID = "ca-app-pub-3940256099942544/2014213617"
    var NATIVE_ID = "ca-app-pub-3940256099942544/1044960115"
    var SMALL_NATIVE_ID = "ca-app-pub-3940256099942544/2247696110"
    var SMALL_NATIVE_ID_60 = "/21775744923/example/native"
    var LANGUAGE_BIG_NATIVE_ID = "ca-app-pub-3940256099942544/1044960115"
    var LANGUAGE_SMALL_NATIVE_ID = "ca-app-pub-3940256099942544/2247696110"
    var EXIT_NATIVE_ID = "ca-app-pub-3940256099942544/2247696110"
    var INTER_ID = "ca-app-pub-3940256099942544/1033173712"
    var LANGUAGE_INTER_ID = "/21775744923/example/interstitial"
    var APP_OPEN_ID = "ca-app-pub-3940256099942544/9257395921"
    var SPLASH_INTER_ID = "ca-app-pub-3940256099942544/1033173712"
    var SPLASH_APP_OPEN_ID = "ca-app-pub-3940256099942544/9257395921"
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
    var showBanner = true
    var showNative = true
    var showLanguageNative = true
    var showExitNative = true
    var isInterAdsEnabled = true
    var showSplashAd = true
    var interMaxShow = GoogleInterAds.DEFAULT_MAX_SHOW
    var interGapBetweenInter = GoogleInterAds.DEFAULT_GAP_BETWEEN_INTER
    var interCountdownMs = GoogleInterAds.DEFAULT_COUNTDOWN_MS
    var isAppOpenEnabled = true
    // Remote Config: true = preload again after a preloaded ad is shown; false = preloaded ad is used once only
    var reloadPreloadAfterShow = false
    var updateCheckEnabled = true
    var updateMinVersionCode = 0
    var forceUpdate = false
    var appUpdateURL = "https://play.google.com/store/apps/details?id="
    var showBigNativeLanguage = "yes"
    var splash_ad = "inter_then_open"

    // CTA button shape on native ads / More Apps cards: "round" or "square"
    var ctaShape = "round"

    val TEST_DEVICE_IDS = listOf<String>(
        // 345672899188766466637737
    )

    fun bannerAdUnitId(type: BannerType): String = when (type) {
        BannerType.SIMPLE -> SIMPLE_BANNER_ID
        BannerType.MEDIUM_RECTANGLE -> MEDIUM_RECTANGLE_BANNER_ID
        BannerType.ADAPTIVE -> ADAPTIVE_BANNER_ID
        BannerType.INLINE -> INLINE_BANNER_ID
        BannerType.COLLAPSIBLE -> COLLAPSIBLE_BANNER_ID
    }

    fun nativeAdUnitId(type: NativeType): String = when (type) {
        NativeType.BIG -> NATIVE_ID
        NativeType.SMALL_130 -> SMALL_NATIVE_ID
        NativeType.SMALL_60 -> SMALL_NATIVE_ID_60
    }

    // Unique preload keys: a preload made for one screen is used only by that screen, even if other
    // screens share the same ad unit ID.
    fun bannerPreloadKey(type: BannerType): String = "show_banner_${type.name.lowercase()}"
    fun nativePreloadKey(type: NativeType): String = "show_native_${type.name.lowercase()}"

    fun isBigNativeLanguage(): Boolean = showBigNativeLanguage.trim().equals("yes", ignoreCase = true)

    fun moreAppsConfig() = MoreAppsConfig(
        baseUrl = moreAppUrl,
        accountName = moreAccountName,
    )

}
