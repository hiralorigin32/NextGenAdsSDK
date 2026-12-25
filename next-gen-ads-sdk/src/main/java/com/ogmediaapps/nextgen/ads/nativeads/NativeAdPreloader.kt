package com.ogmediaapps.nextgen.ads.nativeads

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader as GoogleNativeAdLoader

internal object NativeAdPreloader {
    private const val AD_EXPIRY_MS = 60 * 60 * 1000L
    private const val PLACEMENT = "native_preload"

    private class Entry {
        var ad: NativeAd? = null
        var loadedAtMs = 0L
        var loading = false

        val waiters = ArrayDeque<(NativeAd?) -> Unit>()
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val entries = HashMap<String, Entry>()

    fun preload(adUnitId: String, key: String, callback: NextGenAdCallback? = null) = mainHandler.post {
        val entry = entries.getOrPut(key) { Entry() }
        dropIfExpired(entry)
        if (entry.ad != null) callback?.onAdLoaded()
        if (entry.ad != null || entry.loading) return@post
        entry.loading = true
        Log.e(TAG, "Preloading native ad ($key)")
        val request = NativeAdRequest.Builder(adUnitId, listOf(NativeAd.NativeAdType.NATIVE)).build()
        NativeAdAnalytics.logRequested(PLACEMENT, adUnitId)
        callback?.onAdRequested()

        NextGenAds.adsExecutor.execute {
            GoogleNativeAdLoader.load(request, object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    NativeAdAnalytics.logLoaded(PLACEMENT, adUnitId)
                    mainHandler.post {
                        callback?.onAdLoaded()
                        onLoaded(key, entry, nativeAd)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e(TAG, "Native preload failed ($adUnitId): ${adError.code} ${adError.message}")
                    NativeAdAnalytics.logFailed(PLACEMENT, adUnitId, adError.code, adError.message)
                    mainHandler.post {
                        callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                        onFailed(entry)
                    }
                }
            })
        }
    }

    fun take(key: String, onResult: (NativeAd?) -> Unit): Boolean {
        val entry = entries[key] ?: return false
        dropIfExpired(entry)
        entry.ad?.let { ad ->
            if (NextGenAds.reloadPreloadAfterShow) entry.ad = null
            Log.e(TAG, "Using preloaded native ad ($key)")
            onResult(ad)
            return true
        }
        if (!entry.loading) return false
        Log.e(TAG, "Waiting for the native preload ($key)")
        entry.waiters.addLast(onResult)
        return true
    }

    /** Destroys the preloaded ad kept for [adUnitId], if any. A request still in flight is left alone. */
    fun clear(key: String) = mainHandler.post {
        val entry = entries[key] ?: return@post
        entry.ad?.destroy()
        entry.ad = null
        Log.e(TAG, "Cleared preloaded native ad ($key)")
    }

    fun cancel(key: String, onResult: (NativeAd?) -> Unit) {
        entries[key]?.waiters?.remove(onResult)
    }

    private fun onLoaded(key: String, entry: Entry, ad: NativeAd) {
        entry.loading = false
        val waiter = entry.waiters.removeFirstOrNull()
        failRemainingWaiters(entry)
        if (waiter != null) {
            Log.e(TAG, "Native preload loaded; ($key)")
            if (!NextGenAds.reloadPreloadAfterShow) { entry.ad = ad; entry.loadedAtMs = SystemClock.elapsedRealtime() }
            waiter(ad)
        } else {
            Log.e(TAG, "Native preload loaded ($key)")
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
