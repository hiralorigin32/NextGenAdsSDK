package com.ogmediaapps.nextgen.ads.inter

import android.app.Activity
import android.os.CountDownTimer
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds
import com.ogmediaapps.nextgen.ads.common.network.NetworkState

object GoogleInterAds {

    private const val PLACEMENT = "inter"

    const val DEFAULT_MAX_SHOW = 10
    const val DEFAULT_GAP_BETWEEN_INTER = 1
    const val DEFAULT_COUNTDOWN_MS = 3000L

    @JvmStatic
    var callback: NextGenAdCallback? = null

    private var adUnitId: String? = null
    private var isEnabled = true

    private var maxShow = DEFAULT_MAX_SHOW
    private var gapBetweenInter = DEFAULT_GAP_BETWEEN_INTER
    private var countdownMs = DEFAULT_COUNTDOWN_MS

    private var ad: InterstitialAd? = null
    private var loading = false
    private var shownCount = 0
    private var skippedSinceLastShow = 0
    private var cooldownActive = false
    private var cooldownTimer: CountDownTimer? = null

    @Volatile
    @JvmStatic
    var isShowingAd = false
        private set

    @JvmStatic
    fun isLoaded(): Boolean = ad != null

    @JvmStatic
    fun isLoading(): Boolean = loading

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
        onResult: ((loaded: Boolean) -> Unit)? = null,
    ) {
        activity.runOnUiThread {
            this.adUnitId = adUnitId
            this.isEnabled = isEnabled
            loadInternal(activity, onResult)
        }
    }

    private fun loadInternal(activity: Activity, onResult: ((Boolean) -> Unit)?) {
        val unitId = adUnitId ?: return skipLoad("load() was never called", onResult, false)
        when {
            !isEnabled -> return skipLoad("disabled", onResult, false)
            !NetworkState.isOnline(activity) -> return skipLoad("no internet", onResult, false)
            shownCount >= maxShow -> return skipLoad("max_show $maxShow reached", onResult, false)
            loading -> return skipLoad("already loading", null, false)
            ad != null -> return skipLoad("already loaded", onResult, true)
        }
        loading = true
        logDebug("Requesting Google interstitial, adUnitId=$unitId")
        val request = AdRequest.Builder(unitId).build()
        NativeAdAnalytics.logRequested(PLACEMENT, unitId)
        callback?.onAdRequested()

        NextGenAds.adsExecutor.execute {
            InterstitialAd.load(request, object : AdLoadCallback<InterstitialAd> {
                override fun onAdLoaded(ad: InterstitialAd) {
                    activity.runOnUiThread {
                        loading = false
                        this@GoogleInterAds.ad = ad
                        logDebug("Google interstitial LOADED, adUnitId=$unitId")
                        NativeAdAnalytics.logLoaded(PLACEMENT, unitId)
                        callback?.onAdLoaded()
                        onResult?.invoke(true)
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    activity.runOnUiThread {
                        loading = false
                        logDebug("Google interstitial FAILED, adUnitId=$unitId, code=${adError.code}, message=${adError.message}")
                        NativeAdAnalytics.logFailed(PLACEMENT, unitId, adError.code, adError.message)
                        callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                        onResult?.invoke(false)
                    }
                }
            })
        }
    }

    private fun skipLoad(reason: String, onResult: ((Boolean) -> Unit)?, loaded: Boolean) {
        logDebug("Interstitial load skipped: $reason")
        onResult?.invoke(loaded)
    }

    @JvmStatic
    @JvmOverloads
    fun show(
        activity: Activity,
        maxShow: Int = DEFAULT_MAX_SHOW,
        gapBetweenInter: Int = DEFAULT_GAP_BETWEEN_INTER,
        countdownMs: Long = DEFAULT_COUNTDOWN_MS,
        from: String = "",
        showCallback: NextGenAdCallback? = null,
        onDismissed: (() -> Unit)? = null,
    ) {
        activity.runOnUiThread {
            this.maxShow = maxShow
            this.gapBetweenInter = gapBetweenInter
            this.countdownMs = countdownMs

            fun skip(reason: String) {
                logDebug("Interstitial not shown ($reason), from=$from")
                notify(showCallback) { onAdHidden() }
                onDismissed?.invoke()
            }

            if (isShowingAd) return@runOnUiThread logDebug("Interstitial already showing, from=$from")
            if (!isEnabled) return@runOnUiThread skip("disabled")
            if (!NetworkState.isOnline(activity)) return@runOnUiThread skip("no internet")
            if (shownCount >= maxShow) return@runOnUiThread skip("max_show $maxShow reached")

            if (shownCount > 0) {
                skippedSinceLastShow++
                if (cooldownActive) return@runOnUiThread skip("cooldown running")
                if (skippedSinceLastShow <= gapBetweenInter) {
                    return@runOnUiThread skip("gap $skippedSinceLastShow/$gapBetweenInter")
                }
            }

            val readyAd = ad ?: run {
                skip("no ad ready")
                loadInternal(activity, null)
                return@runOnUiThread
            }

            skippedSinceLastShow = 0
            logDebug("Showing interstitial, from=$from")
            readyAd.adEventCallback = eventCallback(activity, showCallback, onDismissed)
            readyAd.show(activity)
        }
    }

    @JvmStatic
    fun reset() {
        cooldownTimer?.cancel()
        cooldownTimer = null
        cooldownActive = false
        ad = null
        loading = false
        shownCount = 0
        skippedSinceLastShow = 0
        logDebug("Interstitial state reset")
    }

    private fun notify(showCallback: NextGenAdCallback?, event: NextGenAdCallback.() -> Unit) {
        callback?.event()
        showCallback?.event()
    }

    private fun eventCallback(activity: Activity, showCallback: NextGenAdCallback?, onDismissed: (() -> Unit)?) =
        object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() {
                activity.runOnUiThread {
                    isShowingAd = true
                    shownCount++
                    logDebug("Interstitial SHOWED ($shownCount)")
                    NativeAdAnalytics.logShowed(PLACEMENT)
                    notify(showCallback) { onAdShowed() }
                }
            }

            override fun onAdImpression() = logDebug("Interstitial IMPRESSION")

            override fun onAdClicked() {
                logDebug("Interstitial CLICKED")
                NativeAdAnalytics.logClicked(PLACEMENT)
                activity.runOnUiThread { notify(showCallback) { onAdClicked() } }
            }

            override fun onAdDismissedFullScreenContent() {
                activity.runOnUiThread {
                    ad = null
                    isShowingAd = false
                    logDebug("Interstitial DISMISSED")
                    notify(showCallback) { onAdDismissed() }
                    startCooldown(countdownMs)
                    onDismissed?.invoke()
                    loadInternal(activity, null)
                }
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                activity.runOnUiThread {
                    ad = null
                    isShowingAd = false
                    logDebug("Interstitial FAILED TO SHOW: ${fullScreenContentError.message}")
                    NativeAdAnalytics.logShowFailed(PLACEMENT, reason = fullScreenContentError.message)
                    notify(showCallback) { onAdFailedToShow(fullScreenContentError.message) }
                    onDismissed?.invoke()
                    loadInternal(activity, null)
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
