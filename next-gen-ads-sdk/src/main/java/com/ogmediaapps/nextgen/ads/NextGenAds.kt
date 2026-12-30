package com.ogmediaapps.nextgen.ads

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.ogmediaapps.nextgen.ads.common.log.Log
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.banner.BannerAdLoader
import com.ogmediaapps.nextgen.ads.banner.BannerAdPreloader
import com.ogmediaapps.nextgen.ads.banner.BannerType
import com.ogmediaapps.nextgen.ads.common.network.NetworkState
import com.ogmediaapps.nextgen.ads.moreapps.MoreAppsConfig
import com.ogmediaapps.nextgen.ads.moreapps.NextGenMoreAppsManager
import com.ogmediaapps.nextgen.ads.nativeads.NativeAdLoader
import com.ogmediaapps.nextgen.ads.nativeads.NativeAdPreloader
import com.ogmediaapps.nextgen.ads.nativeads.NativeStyle
import com.ogmediaapps.nextgen.ads.nativeads.NativeType
import com.ogmediaapps.nextgen.ads.rewarded.RewardedAdLoader
import com.ogmediaapps.nextgen.ads.rewarded.RewardedType
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking


object NextGenAds {

    internal const val TAG = "NextGenAds"

    internal val adsExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "NextGenAds-worker")
    }

    @Volatile
    private var isInitializeCalled = false

    @Volatile
    private var appContext: Context? = null

    internal fun isOnline(): Boolean = appContext?.let(NetworkState::isOnline) ?: true

    /** False while the Mobile Ads SDK is not initialized; starts the initialization so a later ad request can load. */
    internal fun ensureSdkInitialized(): Boolean {
        if (NextGenAdsManager.isInitialized()) return true
        appContext?.let(NextGenAdsManager::initialize)
        return false
    }

    @Volatile
    @JvmStatic
    var moreAppsConfig: MoreAppsConfig? = null
        set(value) {
            field = value
            if (value != null && NextGenMoreAppsManager.repository != null) {
                NextGenMoreAppsManager.configureMoreAppsApi(value.baseUrl, value.accountName, value.cacheExpiryHours)
            }
        }

    /**
     * CTA button shape for native ads and More Apps cards shown from now on.
     * The press animation follows the same shape. Set it from Remote Config with [CtaShape.from].
     */
    @Volatile
    @JvmStatic
    var ctaShape: CtaShape = CtaShape.ROUND

    /**
     * What happens after a preloaded native / banner ad has been shown.
     * true (default): a fresh ad is preloaded for the next visit.
     * false: the preloaded ad is used once and nothing is preloaded again; the next show loads normally.
     */
    @Volatile
    @JvmStatic
    var reloadPreloadAfterShow: Boolean = false

    @JvmStatic
    @JvmOverloads
    fun initialize(
        context: Context,
        moreAppsConfig: MoreAppsConfig? = null,
        listener: NextGenAdsInitListener? = null,
    ) {
        appContext = context.applicationContext
        NextGenMoreAppsManager.initialize(context)
        if (moreAppsConfig != null) this.moreAppsConfig = moreAppsConfig

        val isFirstCall = synchronized(this) {
            if (isInitializeCalled) false else true.also { isInitializeCalled = true }
        }
        if (!isFirstCall) {
            if (listener != null) adsExecutor.execute { notifyInitialized(listener, MobileAds.isInitialized) }
            return
        }

        // Holds the worker thread, so ads requested in the meantime load once the SDK is ready
        adsExecutor.execute {
            val isSuccess = runBlocking { NextGenAdsManager.awaitReady() }
            if (isSuccess) logEvent("Initialized_NextGenAdsSDK")
            if (listener != null) notifyInitialized(listener, isSuccess)
        }
    }

    private fun notifyInitialized(listener: NextGenAdsInitListener, isSuccess: Boolean) {
        Handler(Looper.getMainLooper()).post { listener.onInitialized(isSuccess) }
    }
    @JvmStatic
    @JvmOverloads
    fun showBanner(
        activity: ComponentActivity,
        container: ViewGroup,
        adUnitId: String,
        type: BannerType = BannerType.ADAPTIVE,
        isEnabled: Boolean,
        showMoreApp: Boolean = false,
        onlyShowMoreApp: Boolean = false,
        onPaidEvent: Boolean = true,
        callback: NextGenAdCallback? = null,
        preloadKey: String? = null,

    ) {
        if (!isEnabled) {
            Log.e(TAG, "Banner disabled; not loading $type $adUnitId")
            BannerAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }

        if (!NextGenAdsManager.isInitialized()){
            NextGenAdsManager.initialize(activity)
            BannerAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }

        if (!isInitializeCalled) {
            Log.e(TAG, "NextGenAds.initialize() must be called before showBanner()")
            BannerAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }
        if (!isOnline()) {
            Log.e(TAG, "No internet; not loading $type banner $adUnitId")
            BannerAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }
        BannerAdLoader(activity, container, adUnitId, type, preloadKey ?: adUnitId, showMoreApp, onlyShowMoreApp, callback, onPaidEvent).load()
    }

    @JvmStatic
    @JvmOverloads
    fun preloadBanner(
        context: Context,
        adUnitId: String,
        type: BannerType = BannerType.ADAPTIVE,
        isEnabled: Boolean = true,
        callback: NextGenAdCallback? = null,
        preloadKey: String? = null,
    ) {
        if (!isEnabled) {
            Log.e(TAG, "Banner preload disabled ($adUnitId)")
            callback?.onAdHidden()
            return
        }
        if (!NextGenAdsManager.isInitialized()) {
            NextGenAdsManager.initialize(context)
            callback?.onAdHidden()
            return
        }
        if (!isInitializeCalled) {
            Log.e(TAG, "NextGenAds.initialize() must be called before preloadBanner()")
            return
        }
        if (!isOnline()) {
            Log.e(TAG, "No internet; not preloading banner ($adUnitId)")
            callback?.onAdFailedToLoad("no_internet", "No internet connection")
            return
        }
        BannerAdPreloader.preload(context, adUnitId, preloadKey ?: adUnitId, type, callback)
    }

    /** Discards the banner preloaded for [preloadKey] (default: the ad unit ID) + [type], so the next show loads a fresh one. */
    @JvmStatic
    @JvmOverloads
    fun clearPreloadedBanner(adUnitId: String, type: BannerType = BannerType.ADAPTIVE, preloadKey: String? = null) =
        BannerAdPreloader.clear(preloadKey ?: adUnitId, type)

    /** Discards the native ad preloaded for [preloadKey] (default: the ad unit ID), so the next show loads a fresh one. */
    @JvmStatic
    @JvmOverloads
    fun clearPreloadedNative(adUnitId: String, preloadKey: String? = null) {
        NativeAdPreloader.clear(preloadKey ?: adUnitId)
    }

    @JvmStatic
    @JvmOverloads
    fun preloadNative(adUnitId: String, isEnabled: Boolean = true, callback: NextGenAdCallback? = null, preloadKey: String? = null) {
        if (!isEnabled) {
            Log.e(TAG, "Native preload disabled ($adUnitId)")
            callback?.onAdHidden()
            return
        }
        if (!ensureSdkInitialized()) {
            callback?.onAdHidden()
            return
        }
        if (!isInitializeCalled) {
            Log.e(TAG, "NextGenAds.initialize() must be called before preloadNative()")
            return
        }
        if (!isOnline()) {
            Log.e(TAG, "No internet; not preloading native ($adUnitId)")
            callback?.onAdFailedToLoad("no_internet", "No internet connection")
            return
        }
        NativeAdPreloader.preload(adUnitId, preloadKey ?: adUnitId, callback)
    }

    @JvmStatic
    @JvmOverloads
    fun preloadLaguageNative(
        bigAdUnitId: String,
        smallAdUnitId: String,
        showBig: Boolean,
        isEnabled: Boolean = true,
        callback: NextGenAdCallback? = null,
    ) = preloadNative(if (showBig) bigAdUnitId else smallAdUnitId, isEnabled, callback)

    @JvmStatic
    @JvmOverloads
    fun showNative(
        activity: ComponentActivity,
        container: ViewGroup,
        adUnitId: String,
        type: NativeType = NativeType.BIG,
        isEnabled: Boolean,
        showMoreApp: Boolean = false,
        onlyShowMoreApp: Boolean = false,
        callback: NextGenAdCallback? = null,
        style: NativeStyle = NativeStyle.STYLE_1,
        preloadKey: String? = null,
        heightDp: Int? = null,
        /** true: the SDK also records the ad's revenue with [NextGenPaidEventManager]. [NextGenAdCallback.onAdPaid] is called either way. */
        onPaidEvent: Boolean = true,
    ) {


        if (!isEnabled) {
            Log.e(TAG, "Native disabled; not loading $type $adUnitId")
            NativeAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }

        if (!NextGenAdsManager.isInitialized()){
            NextGenAdsManager.initialize(activity)
            NativeAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }

        if (!isInitializeCalled) {
            Log.e(TAG, "NextGenAds.initialize() must be called before showNative()")
            NativeAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }
        if (!isOnline()) {
            Log.e(TAG, "No internet; not loading $type native $adUnitId")
            NativeAdLoader.hide(container)
            callback?.onAdHidden()
            return
        }

        NativeAdLoader(activity, container, adUnitId, type, preloadKey ?: adUnitId, showMoreApp, onlyShowMoreApp, callback, style, heightDp, onPaidEvent).load()
    }

    @JvmStatic
    @JvmOverloads
    fun preloadRewarded(
        context: Context,
        adUnitId: String,
        type: RewardedType = RewardedType.REWARDED,
        isEnabled: Boolean = true,
        callback: NextGenAdCallback? = null,
        preloadKey: String? = null,
    ) {
        if (!isEnabled) {
            Log.e(TAG, "$type preload disabled ($adUnitId)")
            callback?.onAdHidden()
            return
        }
        if (!NextGenAdsManager.isInitialized()) {
            NextGenAdsManager.initialize(context)
            callback?.onAdHidden()
            return
        }
        if (!isInitializeCalled) {
            Log.e(TAG, "NextGenAds.initialize() must be called before preloadRewarded()")
            callback?.onAdHidden()
            return
        }
        if (!isOnline()) {
            Log.e(TAG, "No internet; not preloading $type ($adUnitId)")
            callback?.onAdFailedToLoad("no_internet", "No internet connection")
            return
        }
        RewardedAdLoader.preload(adUnitId, preloadKey ?: adUnitId, type, callback)
    }

    /**
     * Shows the preloaded ad right away; without one, loads it and then shows. The reward comes in
     * [NextGenAdCallback.onUserEarnedReward]. [NextGenAdCallback.onAdHidden] means nothing will be shown.
     */
    @JvmStatic
    @JvmOverloads
    fun showRewarded(
        activity: ComponentActivity,
        adUnitId: String,
        type: RewardedType = RewardedType.REWARDED,
        isEnabled: Boolean,
        callback: NextGenAdCallback? = null,
        onPaidEvent: Boolean = true,
        preloadKey: String? = null,
    ) {
        if (!isEnabled) {
            Log.e(TAG, "$type disabled ($adUnitId)")
            callback?.onAdHidden()
            return
        }
        if (!NextGenAdsManager.isInitialized()) {
            NextGenAdsManager.initialize(activity)
            callback?.onAdHidden()
            return
        }
        if (!isInitializeCalled) {
            Log.e(TAG, "NextGenAds.initialize() must be called before showRewarded()")
            callback?.onAdHidden()
            return
        }
        if (!isOnline()) {
            Log.e(TAG, "No internet; not showing $type ($adUnitId)")
            callback?.onAdHidden()
            return
        }
        RewardedAdLoader.show(activity, adUnitId, preloadKey ?: adUnitId, type, callback, onPaidEvent)
    }

    @JvmStatic
    @JvmOverloads
    fun clearPreloadedRewarded(adUnitId: String, type: RewardedType = RewardedType.REWARDED, preloadKey: String? = null) =
        RewardedAdLoader.clear(preloadKey ?: adUnitId, type)

    /** Logs every preloaded (ready or loading) ad under the "NextGenAds" tag. Call on the main thread. */
    @JvmStatic
    fun logPreloadedAds(from: String) {
        val ads = buildList {
            BannerAdPreloader.status().forEach { add("banner $it") }
            NativeAdPreloader.status().forEach { add("native $it") }
            GoogleInterAds.status().forEach { add("inter $it") }
            RewardedAdLoader.status().forEach { add("rewarded $it") }
            AppOpenAds.status()?.let { add("app_open: $it") }
        }
        Log.e(TAG, "[$from] preloaded ads: " + if (ads.isEmpty()) "none" else ads.joinToString())
    }

    @JvmStatic
    @JvmOverloads
    fun logEvent(name: String, params: Bundle = Bundle()) = NativeAdAnalytics.logEventE(name, params)

}
