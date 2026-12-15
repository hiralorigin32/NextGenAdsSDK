package com.ogmediaapps.nextgen.ads.splash

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.Ad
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
import java.lang.ref.WeakReference

object SplashAds {

    const val LOAD_TIMEOUT_MS = 8_000L

    internal enum class Format { INTER, OPEN }

    private enum class State { IDLE, LOADING, LOADED, SHOWING, FAILED }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var steps: List<Format> = emptyList()
    private var stepIndex = 0
    private var interAdUnitId = ""
    private var openAdUnitId = ""

    private var callback: NextGenAdCallback? = null

    private var state = State.IDLE
    private var loadedAd: Ad? = null

    private var generation = 0
    private var timeout: Runnable? = null

    private var showActivity: WeakReference<Activity>? = null
    private var onDone: (() -> Unit)? = null

    @Volatile
    @JvmStatic
    var isShowingAd = false
        private set

    @JvmStatic
    @JvmOverloads
    fun load(type: SplashAdType, interAdUnitId: String, openAdUnitId: String, callback: NextGenAdCallback? = null) = mainHandler.post {
        reset()
        this.callback = callback
        steps = type.steps
        this.interAdUnitId = interAdUnitId
        this.openAdUnitId = openAdUnitId
        Log.e(TAG, "Splash ad: ${type.value}")
        loadStep()
    }

    /**
     * Shows the splash ad, then calls [onDone]. Safe to call again from a recreated splash Activity
     * (theme / configuration change): the new Activity and [onDone] replace the old ones, and an ad
     * already on screen keeps showing; [onDone] runs when it is closed.
     */
    @JvmStatic
    fun show(activity: Activity, onDone: () -> Unit) = mainHandler.post {
        showActivity = WeakReference(activity)
        this.onDone = onDone
        when (state) {
            State.LOADED -> showLoaded()
            State.LOADING -> Log.e(TAG, "Splash ad: waiting for the load")
            State.SHOWING -> Log.e(TAG, "Splash ad: already showing; continuing when it is closed")
            State.IDLE, State.FAILED -> finish("nothing to show")
        }
    }

    private fun loadStep() {
        val format = steps.getOrNull(stepIndex) ?: run {
            state = State.FAILED
            if (onDone != null) finish("all formats failed")
            return
        }
        if (!NextGenAds.isOnline()) {
            Log.e(TAG, "Splash ad: no internet")
            state = State.FAILED
            callback?.onAdFailedToLoad("splash", "No internet connection")
            if (onDone != null) finish("no internet")
            return
        }
        if (!NextGenAds.ensureSdkInitialized()) {
            Log.e(TAG, "Splash ad: SDK not initialized")
            state = State.FAILED
            callback?.onAdFailedToLoad("splash", "SDK not initialized")
            if (onDone != null) finish("SDK not initialized")
            return
        }
        state = State.LOADING
        val gen = ++generation
        val adUnitId = if (format == Format.INTER) interAdUnitId else openAdUnitId
        Log.e(TAG, "Splash ad: loading $format, adUnitId=$adUnitId")

        timeout = Runnable { onStepFailed(gen, "$format load timed out") }.also {
            mainHandler.postDelayed(it, LOAD_TIMEOUT_MS)
        }

        val request = AdRequest.Builder(adUnitId).build()
        NativeAdAnalytics.logRequested(placement(format), adUnitId)
        callback?.onAdRequested()
        NextGenAds.adsExecutor.execute {
            when (format) {
                Format.INTER -> InterstitialAd.load(request, object : AdLoadCallback<InterstitialAd> {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        mainHandler.post { onStepLoaded(gen, ad) }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        mainHandler.post { onStepFailed(gen, "INTER failed: ${adError.code} ${adError.message}") }
                    }
                })

                Format.OPEN -> AppOpenAd.load(request, object : AdLoadCallback<AppOpenAd> {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        mainHandler.post { onStepLoaded(gen, ad) }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        mainHandler.post { onStepFailed(gen, "OPEN failed: ${adError.code} ${adError.message}") }
                    }
                })
            }
        }
    }

    private fun onStepLoaded(gen: Int, ad: Ad) {
        if (gen != generation) {
            ad.destroy()
            return
        }
        cancelTimeout()
        loadedAd = ad
        state = State.LOADED
        NativeAdAnalytics.logLoaded(placement(steps[stepIndex]))
        callback?.onAdLoaded()
        Log.e(TAG, "Splash ad: ${steps[stepIndex]} loaded")
        if (onDone != null) showLoaded()
    }

    private fun onStepFailed(gen: Int, reason: String) {
        if (gen != generation) return
        cancelTimeout()
        Log.e(TAG, "Splash ad: $reason")
        steps.getOrNull(stepIndex)?.let { NativeAdAnalytics.logFailed(placement(it), reason = reason) }
        callback?.onAdFailedToLoad("splash", reason)
        stepIndex++
        loadStep()
    }

    private fun showLoaded() {
        val activity = showActivity?.get()
        val ad = loadedAd
        if (activity == null || activity.isFinishing || ad == null) return finish("splash screen is gone")
        if (activity is LifecycleOwner && !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            return finish("app is in the background")
        }
        loadedAd = null
        state = State.SHOWING
        val format = steps[stepIndex]
        Log.e(TAG, "Splash ad: showing $format")
        when (ad) {
            is InterstitialAd -> {
                ad.adEventCallback = object : InterstitialAdEventCallback {
                    override fun onAdShowedFullScreenContent() = onShowed(format)
                    override fun onAdClicked() = onClicked(format)
                    override fun onAdDismissedFullScreenContent() = onDismissed()
                    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
                        onShowFailed(fullScreenContentError.message)
                }
                ad.show(activity)
            }

            is AppOpenAd -> {
                ad.adEventCallback = object : AppOpenAdEventCallback {
                    override fun onAdShowedFullScreenContent() = onShowed(format)
                    override fun onAdClicked() = onClicked(format)
                    override fun onAdDismissedFullScreenContent() = onDismissed()
                    override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) =
                        onShowFailed(fullScreenContentError.message)
                }
                ad.show(activity)
            }
        }
    }

    private fun placement(format: Format) = "splash_" + format.name.lowercase()

    private fun onShowed(format: Format) {
        NativeAdAnalytics.logShowed(placement(format))
        mainHandler.post {
            isShowingAd = true
            callback?.onAdShowed()
        }
    }

    private fun onClicked(format: Format) {
        NativeAdAnalytics.logClicked(placement(format))
        mainHandler.post { callback?.onAdClicked() }
    }

    private fun onDismissed() {
        mainHandler.post {
            isShowingAd = false
            callback?.onAdDismissed()
            finish("ad closed")
        }
    }

    private fun onShowFailed(message: String) {
        mainHandler.post {
            isShowingAd = false
            Log.e(TAG, "Splash ad: ${steps.getOrNull(stepIndex)} failed to show: $message")
            steps.getOrNull(stepIndex)?.let { NativeAdAnalytics.logShowFailed(placement(it), reason = message) }
            callback?.onAdFailedToShow(message)
            stepIndex++
            loadStep()
        }
    }

    private fun finish(reason: String) {
        Log.e(TAG, "Splash ad done ($reason)")
        val callback = onDone
        reset()
        callback?.invoke()
    }

    private fun reset() {
        cancelTimeout()
        callback = null
        generation++
        loadedAd?.destroy()
        loadedAd = null
        state = State.IDLE
        stepIndex = 0
        steps = emptyList()
        showActivity = null
        onDone = null
    }

    private fun cancelTimeout() {
        timeout?.let(mainHandler::removeCallbacks)
        timeout = null
    }
}
