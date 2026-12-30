package com.ogmediaapps.nextgen.ads.splash

import android.app.Activity
import android.os.Handler
import android.os.Looper
import com.ogmediaapps.nextgen.ads.common.log.Log
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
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
import com.ogmediaapps.paidevent.PaidEventManager
import java.lang.ref.WeakReference

object SplashAds {

    const val LOAD_TIMEOUT_MS = 5_000L

    internal enum class Format { INTER, OPEN }

    // RETRY: the load failed while the splash was in the background; show() tries it again
    private enum class State { IDLE, LOADING, LOADED, SHOWING, FAILED, RETRY }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var steps: List<Format> = emptyList()
    private var stepIndex = 0
    private var interAdUnitId = ""
    private var openAdUnitId = ""

    private var callback: NextGenAdCallback? = null
    private var onPaidEvent = true

    private var state = State.IDLE
    private var loadedAd: Ad? = null

    private var generation = 0
    private var timeout: Runnable? = null

    private var showActivity: WeakReference<Activity>? = null
    private var onDone: (() -> Unit)? = null
    private var onShowed: (() -> Unit)? = null

    @Volatile
    @JvmStatic
    var isShowingAd = false
        private set

    @JvmStatic
    @JvmOverloads
    fun load(
        type: SplashAdType,
        interAdUnitId: String,
        openAdUnitId: String,
        callback: NextGenAdCallback? = null,
        /** true: the SDK also records the ad's revenue with [NextGenPaidEventManager]. [NextGenAdCallback.onAdPaid] is called either way. */
        onPaidEvent: Boolean = true,
    ) = mainHandler.post {
        reset()
        this.callback = callback
        this.onPaidEvent = onPaidEvent
        steps = type.steps
        this.interAdUnitId = interAdUnitId
        this.openAdUnitId = openAdUnitId
        Log.e(TAG, "Splash ad: ${type.value}")
        loadStep()
    }

    /**
     * Registers the splash Activity right after [load] and shows the ad as soon as it is loaded (and the
     * Activity is resumed), then calls [onDone]. [onDone] also runs when every format failed to load.
     * Call it again from a recreated Activity or from onResume: the new Activity and [onDone] replace the
     * old ones, a loaded ad is shown, and an ad already on screen keeps showing.
     */
    @JvmStatic
    fun show(activity: Activity, onShowed: (() -> Unit)? = null, onDone: () -> Unit) = mainHandler.post {
        showActivity = WeakReference(activity)
        this.onShowed = onShowed
        this.onDone = onDone
        when (state) {
            State.LOADED -> showLoaded()
            State.LOADING -> Log.e(TAG, "Splash ad: waiting for the load")
            State.SHOWING -> Log.e(TAG, "Splash ad: already showing; continuing when it is closed")
            State.RETRY -> loadStep()
            State.IDLE, State.FAILED -> finish("nothing to show")
        }
    }

    /**
     * The splash time limit is over: stop waiting and call [onDone] now, unless the ad is already on
     * screen (then [onDone] runs when it is closed). An ad that loads later is destroyed.
     */
    @JvmStatic
    fun giveUp(activity: Activity, onDone: () -> Unit) = mainHandler.post {
        showActivity = WeakReference(activity)
        this.onDone = onDone
        if (state == State.SHOWING) {
            Log.e(TAG, "Splash ad: time limit reached while showing; continuing when it is closed")
        } else {
            generation++
            finish("time limit reached")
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
        // Starts the SDK init if needed. Not a reason to give up: on a first install the SDK is often
        // still initializing here, and the request below is queued on adsExecutor, which is held until
        // the SDK is ready. The load timeout covers an init that never finishes.
        if (!NextGenAds.ensureSdkInitialized()) Log.e(TAG, "Splash ad: SDK still initializing; request queued")
        state = State.LOADING
        val gen = ++generation
        val adUnitId = if (format == Format.INTER) interAdUnitId else openAdUnitId

        val request = AdRequest.Builder(adUnitId).build()
        NativeAdAnalytics.logRequested(placement(format), adUnitId)
        callback?.onAdRequested()
        NextGenAds.adsExecutor.execute {
            // Runs only once adsExecutor is free, i.e. after the SDK init that holds it. The load timeout
            // starts here, so the wait for a slow first-install init is not counted as a failed load.
            mainHandler.post {
                if (gen != generation) return@post
                timeout = Runnable { onStepFailed(gen, "$format load timed out") }.also {
                    mainHandler.postDelayed(it, LOAD_TIMEOUT_MS)
                }
            }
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
        if (onDone != null) showLoaded()
    }

    private fun onStepFailed(gen: Int, reason: String) {
        if (gen != generation) return
        cancelTimeout()
        steps.getOrNull(stepIndex)?.let { NativeAdAnalytics.logFailed(placement(it), reason = reason) }
        callback?.onAdFailedToLoad("splash", reason)
        // The user left the app: don't skip the format or move on from here, try again when they are back.
        // An ad that still arrives for this request (after a timeout) is kept.
        if (isSplashInBackground()) {
            state = State.RETRY
            Log.e(TAG, "Splash ad: splash is in the background; will retry when it is back")
            return
        }
        stepIndex++
        loadStep()
    }

    private fun isSplashInBackground(): Boolean {
        val owner = showActivity?.get() as? LifecycleOwner ?: return false
        return !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }

    private fun showLoaded() {
        val activity = showActivity?.get()
        val ad = loadedAd
        if (activity == null || activity.isFinishing || ad == null) return finish("splash screen is gone")
        if (activity is LifecycleOwner && !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            // e.g. the consent form is on top: keep the ad, SplashActivity.onResume calls show() again
            Log.e(TAG, "Splash ad: loaded, waiting for the splash screen to be resumed")
            return
        }
        loadedAd = null
        state = State.SHOWING
        val format = steps[stepIndex]
        Log.e(TAG, "Splash ad: showing $format")
        when (ad) {
            is InterstitialAd -> {
                ad.adEventCallback = object : InterstitialAdEventCallback {
                    override fun onAdShowedFullScreenContent() = onShowed(format)

                    override fun onAdPaid(value: AdValue) {
                        mainHandler.post { callback?.onAdPaid(value) }
                        if (onPaidEvent) PaidEventManager.trackAdRevenueMicros(value.valueMicros, value.currencyCode)
                    }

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

                    override fun onAdPaid(value: AdValue) {
                        mainHandler.post { callback?.onAdPaid(value) }
                        if (onPaidEvent) PaidEventManager.trackAdRevenueMicros(value.valueMicros, value.currencyCode)
                    }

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
            onShowed?.invoke()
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
        onShowed = null
    }

    private fun cancelTimeout() {
        timeout?.let(mainHandler::removeCallbacks)
        timeout = null
    }
}
