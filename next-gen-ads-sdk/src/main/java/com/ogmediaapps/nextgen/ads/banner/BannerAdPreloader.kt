package com.ogmediaapps.nextgen.ads.banner

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG

internal object BannerAdPreloader {

    private const val AD_EXPIRY_MS = 60 * 60 * 1000L
    private const val PLACEMENT = "banner_preload"

    private class Entry {
        var ad: BannerAd? = null
        var loadedAtMs = 0L
        var loading = false

        val waiters = ArrayDeque<(BannerAd?) -> Unit>()
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val entries = HashMap<String, Entry>()

    fun preload(context: Context, adUnitId: String, preloadKey: String, type: BannerType, callback: NextGenAdCallback? = null) {
        val request = BannerAdRequests.build(adUnitId, type, BannerAdRequests.adSize(context, type))
        mainHandler.post { load(key(preloadKey, type), adUnitId, request, callback) }
    }

    private fun load(key: String, adUnitId: String, request: BannerAdRequest, callback: NextGenAdCallback?) {
        val entry = entries.getOrPut(key) { Entry() }
        dropIfExpired(entry)
        if (entry.ad != null) callback?.onAdLoaded()
        if (entry.ad != null || entry.loading) return
        entry.loading = true
        Log.e(TAG, "Preloading banner ad ($key)")
        NativeAdAnalytics.logRequested(PLACEMENT, adUnitId)
        callback?.onAdRequested()

        NextGenAds.adsExecutor.execute {
            BannerAd.load(request, object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) {
                    NativeAdAnalytics.logLoaded(PLACEMENT, adUnitId)
                    mainHandler.post {
                        callback?.onAdLoaded()
                        onLoaded(key, entry, ad)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e(TAG, "Banner preload failed ($key): ${adError.code} ${adError.message}")
                    NativeAdAnalytics.logFailed(PLACEMENT, adUnitId, adError.code, adError.message)
                    mainHandler.post {
                        callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                        onFailed(entry)
                    }
                }
            })
        }
    }

    fun take(preloadKey: String, type: BannerType, onResult: (BannerAd?) -> Unit): Boolean {
        val key = key(preloadKey, type)
        val entry = entries[key] ?: return false
        dropIfExpired(entry)
        entry.ad?.let { ad ->
            if (NextGenAds.reloadPreloadAfterShow) entry.ad = null
            Log.e(TAG, "Using preloaded banner ad ($key)")
            onResult(ad)
            return true
        }
        if (!entry.loading) return false
        Log.e(TAG, "Waiting for the banner preload ($key)")
        entry.waiters.addLast(onResult)
        return true
    }

    /** Destroys the preloaded ad kept for [preloadKey] + [type], if any. A request still in flight is left alone. */
    fun clear(preloadKey: String, type: BannerType) {
        mainHandler.post {
            val key = key(preloadKey, type)
            val entry = entries[key] ?: return@post
            entry.ad?.destroy()
            entry.ad = null
            Log.e(TAG, "Cleared preloaded banner ad ($key)")
        }
    }

    fun cancel(preloadKey: String, type: BannerType, onResult: (BannerAd?) -> Unit) {
        entries[key(preloadKey, type)]?.waiters?.remove(onResult)
    }

    // The ad size depends on the type, so a preload only serves the type it was made for.
    private fun key(preloadKey: String, type: BannerType) = "$preloadKey/$type"

    private fun onLoaded(key: String, entry: Entry, ad: BannerAd) {
        entry.loading = false
        val waiter = entry.waiters.removeFirstOrNull()
        failRemainingWaiters(entry)
        if (waiter != null) {
            Log.e(TAG, "Banner preload delivered ($key)")
            if (!NextGenAds.reloadPreloadAfterShow) { entry.ad = ad; entry.loadedAtMs = SystemClock.elapsedRealtime() }
            waiter(ad)
        } else {
            Log.e(TAG, "Banner preload loaded ($key)")
            entry.ad = ad
            entry.loadedAtMs = SystemClock.elapsedRealtime()
        }
    }

    private fun onFailed(entry: Entry) {
        entry.loading = false
        failRemainingWaiters(entry)
    }

    private fun failRemainingWaiters(entry: Entry) {
        while (entry.waiters.isNotEmpty()) entry.waiters.removeFirst()(null)
    }

    /** "key: ready / loading" for every preload that holds or is loading an ad. Main thread only. */
    fun status(): List<String> = entries.mapNotNull { (key, entry) ->
        dropIfExpired(entry)
        if (entry.ad != null) "$key: ready" else if (entry.loading) "$key: loading" else null
    }

    private fun dropIfExpired(entry: Entry) {
        val ad = entry.ad ?: return
        if (SystemClock.elapsedRealtime() - entry.loadedAtMs > AD_EXPIRY_MS) {
            ad.destroy()
            entry.ad = null
        }
    }
}
