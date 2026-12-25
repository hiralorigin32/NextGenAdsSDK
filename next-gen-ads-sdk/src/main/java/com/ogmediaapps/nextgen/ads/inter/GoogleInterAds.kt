package com.ogmediaapps.nextgen.ads.inter

import android.app.Activity
import android.os.CountDownTimer
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.ogmediaapps.nextgen.ads.NextGenPaidEventManager
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.ogmediaapps.nextgen.ads.NextGenAdsManager
import com.ogmediaapps.nextgen.ads.common.network.NetworkState

object GoogleInterAds {

    private const val PLACEMENT = "inter"

    const val DEFAULT_MAX_SHOW = 10
    const val DEFAULT_GAP_BETWEEN_INTER = 1
    const val DEFAULT_COUNTDOWN_MS = 3000L

    @JvmStatic
    var callback: NextGenAdCallback? = null

    // Every preload key (default: the ad unit ID) has its own ad and loading state, so they never replace each other.
    private class Slot(val adUnitId: String) {
        var ad: InterstitialAd? = null
        var loading = false
        var isEnabled = true
        var reloadOnDismiss = true
    }

    private val slots = HashMap<String, Slot>()

    // The key used by show() when neither a preload key nor an ad unit ID is given: that of the last load().
    private var lastKey: String? = null

    // Shared by all preload keys: max show, gap between inters and cooldown count every interstitial.
    private var maxShow = DEFAULT_MAX_SHOW
    private var gapBetweenInter = DEFAULT_GAP_BETWEEN_INTER
    private var countdownMs = DEFAULT_COUNTDOWN_MS

    private var shownCount = 0
    private var skippedSinceLastShow = 0
    private var cooldownActive = false
    private var cooldownTimer: CountDownTimer? = null

    @Volatile
    @JvmStatic
    var isShowingAd = false
        private set

    private fun slotFor(adUnitId: String?, preloadKey: String?): Slot? = (preloadKey ?: adUnitId ?: lastKey)?.let { slots[it] }

    @JvmStatic
    @JvmOverloads
    fun isLoaded(adUnitId: String? = null, preloadKey: String? = null): Boolean = slotFor(adUnitId, preloadKey)?.ad != null

    @JvmStatic
    @JvmOverloads
    fun isLoading(adUnitId: String? = null, preloadKey: String? = null): Boolean = slotFor(adUnitId, preloadKey)?.loading == true

    internal fun status(): List<String> = slots.mapNotNull { (key, slot) ->
        if (slot.ad != null) "$key: ready" else if (slot.loading) "$key: loading" else null
    }

    @JvmStatic
    fun shownCount(): Int = shownCount

    @JvmStatic
    fun skippedCalls(): Int = skippedSinceLastShow

    @JvmStatic
    fun isCooldownActive(): Boolean = cooldownActive

    @JvmStatic
    @JvmOverloads
    fun load(
        activity: Activity,
        adUnitId: String,
        isEnabled: Boolean,
        reloadOnDismiss: Boolean,
        maxShow: Int = DEFAULT_MAX_SHOW,
        gapBetweenInter: Int = DEFAULT_GAP_BETWEEN_INTER,
        countdownMs: Long = DEFAULT_COUNTDOWN_MS,
        preloadKey: String? = null,
        onResult: ((loaded: Boolean) -> Unit)? = null,
    ) {
        activity.runOnUiThread {
            // Shared by every ad unit ID (the last load() call wins)
            this.maxShow = maxShow
            this.gapBetweenInter = gapBetweenInter
            this.countdownMs = countdownMs
            val key = preloadKey ?: adUnitId
            // A key that now has another ad unit ID (e.g. changed by Remote Config) starts fresh
            val slot = slots[key]?.takeIf { it.adUnitId == adUnitId } ?: Slot(adUnitId).also { slots[key] = it }
            slot.isEnabled = isEnabled
            slot.reloadOnDismiss = reloadOnDismiss
            lastKey = key
            loadInternal(activity, adUnitId, slot, onResult)
        }
    }

    private fun loadInternal(activity: Activity, unitId: String, slot: Slot, onResult: ((Boolean) -> Unit)?) {
        when {
            !slot.isEnabled -> return skipLoad(unitId, "disabled", onResult, false)
            !NextGenAdsManager.isInitialized() -> {
                NextGenAdsManager.initialize(activity)
                return skipLoad(unitId, "SDK not initialized", onResult, false)
            }
            !NetworkState.isOnline(activity) -> return skipLoad(unitId, "no internet", onResult, false)
            shownCount >= maxShow -> return skipLoad(unitId, "max_show $maxShow reached", onResult, false)
            slot.loading -> return skipLoad(unitId, "already loading", null, false)
            slot.ad != null -> return skipLoad(unitId, "already loaded", onResult, true)
        }
        slot.loading = true
        logDebug("Requesting Google interstitial, adUnitId=$unitId")
        val request = AdRequest.Builder(unitId).build()
        NativeAdAnalytics.logRequested(PLACEMENT, unitId)
        callback?.onAdRequested()

        NextGenAds.adsExecutor.execute {
            InterstitialAd.load(request, object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) {
                    activity.runOnUiThread {
                        slot.loading = false
                        slot.ad = ad
                        logDebug("Google interstitial LOADED, adUnitId=$unitId")
                        NativeAdAnalytics.logLoaded(PLACEMENT, unitId)
                        callback?.onAdLoaded()
                        onResult?.invoke(true)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    activity.runOnUiThread {
                        slot.loading = false
                        logDebug("Google interstitial FAILED, adUnitId=$unitId, code=${adError.code}, message=${adError.message}")
                        NativeAdAnalytics.logFailed(PLACEMENT, unitId, adError.code, adError.message)
                        callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                        onResult?.invoke(false)
                    }
                }
            })
        }
    }

    private fun skipLoad(unitId: String, reason: String, onResult: ((Boolean) -> Unit)?, loaded: Boolean) {
        logDebug("Interstitial load skipped ($unitId): $reason")
        onResult?.invoke(loaded)
    }

    /**
     * Shows the interstitial loaded for [preloadKey] (default: [adUnitId]); without both, that of the last [load].
     * Use the same key here as in [load]. Max show, gap and cooldown are set in [load] and shared by every key.
     */
    @JvmStatic
    @JvmOverloads
    fun show(
        activity: Activity,
        from: String = "",
        showCallback: NextGenAdCallback? = null,
        adUnitId: String? = null,
        preloadKey: String? = null,
        /** true: the SDK also records the ad's revenue with [NextGenPaidEventManager]. [NextGenAdCallback.onAdPaid] is called either way. */
        onPaidEvent: Boolean = true,
        onDismissed: (() -> Unit)? = null,
    ) {
        activity.runOnUiThread {
            fun skip(reason: String) {
                logDebug("Interstitial not shown ($reason), from=$from")
                notify(showCallback) { onAdHidden() }
                onDismissed?.invoke()
            }

            val slot = slotFor(adUnitId, preloadKey)
            val unitId = slot?.adUnitId

            if (isShowingAd) return@runOnUiThread logDebug("Interstitial already showing, from=$from")
            if (unitId == null || slot == null) return@runOnUiThread skip("load() was never called for ${preloadKey ?: adUnitId}")
            if (!slot.isEnabled) return@runOnUiThread skip("disabled")
            if (!NetworkState.isOnline(activity)) return@runOnUiThread skip("no internet")
            if (shownCount >= maxShow) return@runOnUiThread skip("max_show $maxShow reached")

            if (shownCount > 0) {
                skippedSinceLastShow++
                if (cooldownActive) return@runOnUiThread skip("cooldown running")
                if (skippedSinceLastShow <= gapBetweenInter) {
                    return@runOnUiThread skip("gap $skippedSinceLastShow/$gapBetweenInter")
                }
            }

            val readyAd = slot.ad ?: return@runOnUiThread skip("no ad ready ($unitId)")

            skippedSinceLastShow = 0
            logDebug("Showing interstitial, adUnitId=$unitId, from=$from")
            readyAd.adEventCallback = eventCallback(activity, unitId, slot, showCallback, onDismissed, onPaidEvent)
            readyAd.show(activity)
        }
    }

    @JvmStatic
    fun reset() {
        cooldownTimer?.cancel()
        cooldownTimer = null
        cooldownActive = false
        slots.values.forEach {
            it.ad = null
            it.loading = false
        }
        shownCount = 0
        skippedSinceLastShow = 0
        logDebug("Interstitial state reset")
    }

    private fun notify(showCallback: NextGenAdCallback?, event: NextGenAdCallback.() -> Unit) {
        callback?.event()
        showCallback?.event()
    }

    private fun eventCallback(
        activity: Activity,
        unitId: String,
        slot: Slot,
        showCallback: NextGenAdCallback?,
        onDismissed: (() -> Unit)?,
        onPaidEvent: Boolean,
    ) = object : InterstitialAdEventCallback {
        override fun onAdShowedFullScreenContent() {
            activity.runOnUiThread {
                isShowingAd = true
                shownCount++
                logDebug("Interstitial SHOWED ($shownCount), adUnitId=$unitId")
                NativeAdAnalytics.logShowed(PLACEMENT)
                notify(showCallback) { onAdShowed() }
            }
        }

        override fun onAdImpression() = logDebug("Interstitial IMPRESSION")


        override fun onAdPaid(value: AdValue) {
            activity.runOnUiThread { notify(showCallback) { onAdPaid(value) } }
            if (onPaidEvent) NextGenPaidEventManager.trackAdRevenueMicros(value.valueMicros, value.currencyCode)
        }

        override fun onAdClicked() {
            logDebug("Interstitial CLICKED")
            NativeAdAnalytics.logClicked(PLACEMENT)
            activity.runOnUiThread { notify(showCallback) { onAdClicked() } }
        }

        override fun onAdDismissedFullScreenContent() {
            activity.runOnUiThread {
                slot.ad = null
                isShowingAd = false
                logDebug("Interstitial DISMISSED")
                notify(showCallback) { onAdDismissed() }
                startCooldown(countdownMs)
                onDismissed?.invoke()
                if (slot.reloadOnDismiss) loadInternal(activity, unitId, slot, null)
            }
        }

        override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
            activity.runOnUiThread {
                slot.ad = null
                isShowingAd = false
                logDebug("Interstitial FAILED TO SHOW: ${fullScreenContentError.message}")
                NativeAdAnalytics.logShowFailed(PLACEMENT, reason = fullScreenContentError.message)
                notify(showCallback) { onAdFailedToShow(fullScreenContentError.message) }
                onDismissed?.invoke()
                if (slot.reloadOnDismiss) loadInternal(activity, unitId, slot, null)
            }
        }
    }

    private fun startCooldown(countdownMs: Long) {
        cooldownTimer?.cancel()
        if (countdownMs <= 0) {
            cooldownActive = false
            return
        }
        cooldownActive = true
        cooldownTimer = object : CountDownTimer(countdownMs, 1000L) {
            override fun onTick(millisUntilFinished: Long) = Unit

            override fun onFinish() {
                cooldownActive = false
                logDebug("Interstitial cooldown finished")
            }
        }.start()
    }

    private fun logDebug(message: String) {
        Log.e(TAG, message)
    }
}
