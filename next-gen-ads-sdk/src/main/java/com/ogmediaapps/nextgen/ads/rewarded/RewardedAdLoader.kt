package com.ogmediaapps.nextgen.ads.rewarded

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import com.google.android.libraries.ads.mobile.sdk.common.Ad
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.rewarded.OnUserEarnedRewardListener
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.libraries.ads.mobile.sdk.rewardedinterstitial.RewardedInterstitialAdEventCallback
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.ogmediaapps.paidevent.PaidEventManager

/** Preloads and shows rewarded / rewarded interstitial ads. Call from [NextGenAds] only; everything runs on the main thread. */
internal object RewardedAdLoader {

    private const val AD_EXPIRY_MS = 60 * 60 * 1000L

    // One per type + preload key
    private class Slot(val adUnitId: String) {
        var ad: Ad? = null
        var loadedAtMs = 0L
        var loading = false

        // The show() waiting for the load in flight
        var waiter: ((Ad?) -> Unit)? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val slots = HashMap<String, Slot>()

    @Volatile
    var isShowingAd = false
        private set

    fun preload(adUnitId: String, key: String, type: RewardedType, callback: NextGenAdCallback?) {
        mainHandler.post {
            val slot = slot(adUnitId, key, type)
            if (slot.freshAd() != null) {
                callback?.onAdLoaded()
                return@post
            }
            if (!slot.loading) load(slot, type, callback)
        }
    }

    /** Shows the preloaded ad right away; without one, loads it (or waits for the preload in flight) and then shows. */
    fun show(
        activity: ComponentActivity,
        adUnitId: String,
        key: String,
        type: RewardedType,
        callback: NextGenAdCallback?,
        onPaidEvent: Boolean,
    ) {
        mainHandler.post {
            val slot = slot(adUnitId, key, type)
            // Already showing, or an earlier tap is still waiting for its ad
            if (isShowingAd || slot.waiter != null) return@post

            val ready = slot.freshAd()
            if (ready != null) {
                slot.ad = null
                present(activity, ready, adUnitId, key, type, callback, onPaidEvent, isPreloaded = true)
                return@post
            }

            val wasPreloading = slot.loading
            slot.waiter = { ad ->
                when {
                    ad == null -> callback?.onAdHidden()
                    // The user left the screen meanwhile: keep the ad for the next tap
                    !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) -> {
                        slot.ad = ad
                        callback?.onAdHidden()
                    }

                    else -> {
                        if (wasPreloading) callback?.onAdLoaded()
                        present(activity, ad, adUnitId, key, type, callback, onPaidEvent, isPreloaded = wasPreloading)
                    }
                }
            }
            if (wasPreloading) callback?.onAdRequested() else load(slot, type, callback)
        }
    }

    fun clear(key: String, type: RewardedType) {
        mainHandler.post {
            val slot = slots["${type.name}/$key"] ?: return@post
            slot.ad?.destroy()
            slot.ad = null
            Log.e(TAG, "Cleared preloaded $type ad ($key)")
        }
    }

    fun status(): List<String> = slots.mapNotNull { (key, slot) ->
        if (slot.freshAd() != null) "$key: ready" else if (slot.loading) "$key: loading" else null
    }

    // A key that now has another ad unit ID (e.g. changed by Remote Config) starts fresh
    private fun slot(adUnitId: String, key: String, type: RewardedType): Slot {
        val slotKey = "${type.name}/$key"
        return slots[slotKey]?.takeIf { it.adUnitId == adUnitId } ?: Slot(adUnitId).also { slots[slotKey] = it }
    }

    private fun Slot.freshAd(): Ad? {
        if (ad != null && SystemClock.elapsedRealtime() - loadedAtMs > AD_EXPIRY_MS) {
            ad?.destroy()
            ad = null
        }
        return ad
    }

    private fun load(slot: Slot, type: RewardedType, callback: NextGenAdCallback?) {
        slot.loading = true
        NativeAdAnalytics.logRequested(type.placement, slot.adUnitId)
        callback?.onAdRequested()

        val request = AdRequest.Builder(slot.adUnitId).build()
        NextGenAds.adsExecutor.execute {
            when (type) {
                RewardedType.REWARDED -> RewardedAd.load(request, loadCallback<RewardedAd>(slot, type, callback))
                RewardedType.REWARDED_INTERSTITIAL ->
                    RewardedInterstitialAd.load(request, loadCallback<RewardedInterstitialAd>(slot, type, callback))
            }
        }
    }

    private fun <T : Ad> loadCallback(slot: Slot, type: RewardedType, callback: NextGenAdCallback?) =
        object : AdLoadCallback<T> {
            override fun onAdLoaded(ad: T) {
                mainHandler.post {
                    slot.loading = false
                    NativeAdAnalytics.logLoaded(type.placement, slot.adUnitId)
                    callback?.onAdLoaded()
                    slot.loadedAtMs = SystemClock.elapsedRealtime()
                    val waiter = slot.waiter
                    slot.waiter = null
                    if (waiter != null) waiter(ad) else slot.ad = ad
                }
            }

            override fun onAdFailedToLoad(adError: LoadAdError) {
                mainHandler.post {
                    slot.loading = false
                    Log.e(TAG, "$type failed to load (${slot.adUnitId}): ${adError.code} ${adError.message}")
                    NativeAdAnalytics.logFailed(type.placement, slot.adUnitId, adError.code, adError.message)
                    callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                    val waiter = slot.waiter
                    slot.waiter = null
                    waiter?.invoke(null)
                }
            }
        }

    private fun present(
        activity: ComponentActivity,
        ad: Ad,
        adUnitId: String,
        key: String,
        type: RewardedType,
        callback: NextGenAdCallback?,
        onPaidEvent: Boolean,
        isPreloaded: Boolean,
    ) {
        isShowingAd = true
        val appContext = activity.applicationContext

        fun showed() = mainHandler.post {
            NativeAdAnalytics.logShowed(type.placement)
            callback?.onAdShowed()
        }

        fun clicked() = mainHandler.post {
            NativeAdAnalytics.logClicked(type.placement)
            callback?.onAdClicked()
        }

        fun paid(value: AdValue) = mainHandler.post {
            callback?.onAdPaid(value)
            if (onPaidEvent) PaidEventManager.trackAdRevenueMicros(value.valueMicros, value.currencyCode)
        }

        // Same as native / banner: a preload that was used is replaced when reloadPreloadAfterShow is on
        fun finished() {
            isShowingAd = false
            if (isPreloaded && NextGenAds.reloadPreloadAfterShow) NextGenAds.preloadRewarded(appContext, adUnitId, type, preloadKey = key)
        }

        fun dismissed() = mainHandler.post {
            callback?.onAdDismissed()
            finished()
        }

        fun failedToShow(message: String) = mainHandler.post {
            NativeAdAnalytics.logShowFailed(type.placement, reason = message)
            callback?.onAdFailedToShow(message)
            finished()
        }

        val reward = OnUserEarnedRewardListener { item -> mainHandler.post { callback?.onUserEarnedReward(item) } }
        when (ad) {
            is RewardedAd -> {
                ad.adEventCallback = object : RewardedAdEventCallback {
                    override fun onAdShowedFullScreenContent() {
                        showed()
                    }

                    override fun onAdClicked() {
                        clicked()
                    }

                    override fun onAdPaid(value: AdValue) {
                        paid(value)
                    }

                    override fun onAdDismissedFullScreenContent() {
                        dismissed()
                    }

                    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                        failedToShow(fullScreenContentError.message)
                    }
                }
                ad.show(activity, reward)
            }

            is RewardedInterstitialAd -> {
                ad.adEventCallback = object : RewardedInterstitialAdEventCallback {
                    override fun onAdShowedFullScreenContent() {
                        showed()
                    }

                    override fun onAdClicked() {
                        clicked()
                    }

                    override fun onAdPaid(value: AdValue) {
                        paid(value)
                    }

                    override fun onAdDismissedFullScreenContent() {
                        dismissed()
                    }

                    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                        failedToShow(fullScreenContentError.message)
                    }
                }
                ad.show(activity, reward)
            }
        }
    }
}
