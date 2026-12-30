package com.ogmediaapps.nextgen.ads.appopen

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAd
import com.google.android.libraries.ads.mobile.sdk.appopen.AppOpenAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.ogmediaapps.nextgen.ads.NextGenAdsManager
import com.ogmediaapps.nextgen.ads.common.network.NetworkState
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds
import com.ogmediaapps.nextgen.ads.rewarded.RewardedAdLoader
import com.ogmediaapps.nextgen.ads.splash.SplashAds
import com.ogmediaapps.paidevent.PaidEventManager
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

object AppOpenAds {

    private const val PLACEMENT = "app_open"
    private const val AD_EXPIRY_MS = 4 * 60 * 60 * 1000L
    private const val AD_CLICK_WINDOW_MS = 10_000L

    // A screen-off this soon after the app stopped means the device was locked from inside the app
    private const val SCREEN_OFF_WINDOW_MS = 2_000L
    private val mainHandler = Handler(Looper.getMainLooper())
    private val excluded = CopyOnWriteArraySet<Class<out Activity>>()
    private val suppressCount = AtomicInteger(0)
    private var installed = false
    private var appContext: Context? = null
    private var adUnitId: String? = null
    private var onPaidEvent = true

    // False until updateAdUnitId() when install(waitForAdUnitId = true): no load before then
    private var isAdUnitIdReady = true

    // Activities seen starting after install(). A stop of one we never saw start (the screen that was
    // already open when install() ran, e.g. Splash) must not count as the app being left.
    private val startedActivities: MutableSet<Activity> = Collections.newSetFromMap(WeakHashMap())
    private val startedCount get() = startedActivities.size
    private var leftApp = false
    private var leftAppAtMs = 0L
    private var skipNextShow = false

    @Volatile
    private var lastAdClickMs = Long.MIN_VALUE / 2
    private var ad: AppOpenAd? = null
    private var loadedAtMs = 0L
    private var loading = false
    private var showing = false

    @Volatile
    @JvmStatic
    var isShowingAd = false
        private set

    @Volatile
    @JvmStatic
    var isEnabled = true

    @JvmStatic
    var callback: NextGenAdCallback? = null

    internal fun onAdClicked() {
        lastAdClickMs = SystemClock.elapsedRealtime()
        // The SDK can report a click only after the ad has already taken the user out of the app.
        mainHandler.post { if (leftApp) skipNextShow = true }
    }

    @JvmStatic
    fun suppress() {
        suppressCount.incrementAndGet()
    }

    @JvmStatic
    fun unsuppress() {
        suppressCount.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    /**
     * Skips App Open once, on the next return to the app. Call it when the app itself sends the
     * user to another app (email, share, browser). Needs no matching unsuppress().
     */
    @JvmStatic
    fun skipAppOpen() {
        skipNextShow = true
    }

    @JvmStatic
    fun excludeActivity(vararg activityClasses: Class<out Activity>) {
        excluded.addAll(activityClasses)
    }

    @JvmStatic
    fun isLoaded(): Boolean = ad != null && !isExpired()

    internal fun status(): String? = if (isLoaded()) "ready" else if (loading) "loading" else null

    @JvmStatic
    @JvmOverloads
    fun install(
        application: Application,
        adUnitId: String,
        isEnabled: Boolean = true,
        waitForAdUnitId: Boolean = false,
        /** true: the SDK also records the ad's revenue with [NextGenPaidEventManager]. [NextGenAdCallback.onAdPaid] is called either way. */
        onPaidEvent: Boolean = true,
    ) {
        this.onPaidEvent = onPaidEvent
        this.adUnitId = adUnitId
        this.isEnabled = isEnabled
        if (!installed) isAdUnitIdReady = !waitForAdUnitId
        if (installed) return
        installed = true
        appContext = application
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivities.add(activity)
            }

            override fun onActivityStopped(activity: Activity) {
                if (!startedActivities.remove(activity)) return
                if (startedCount == 0 && !activity.isChangingConfigurations && !showing) {
                    // Leaving and coming back while another full-screen ad is up must not add an App Open on top of it
                    if (isOtherAdShowing()) return logDebug("App left while a full-screen ad is showing: App Open won't show on return")
                    if (isScreenOff()) {
                        // Device locked / screen timed out while in the app: unlocking is not a return to the app
                        return logDebug("Screen turned off (device locked): App Open won't show on unlock")
                    }
                    leftApp = true
                    leftAppAtMs = SystemClock.elapsedRealtime()
                    if (SystemClock.elapsedRealtime() - lastAdClickMs <= AD_CLICK_WINDOW_MS) {
                        skipNextShow = true
                        logDebug("App left because of an ad click: next return won't show App Open")
                    }
                    logDebug("App left (all activities stopped)")
                }
            }

            override fun onActivityPaused(activity: Activity) {
                if (!isGoogleAdScreen(activity)) load()
            }

            override fun onActivityResumed(activity: Activity) {
                startedActivities.add(activity)
                if (!leftApp || showing || isGoogleAdScreen(activity)) return
                leftApp = false
                if (skipNextShow) {
                    skipNextShow = false
                    return logDebug("App Open skipped: this return was marked to be skipped")
                }
                if (excluded.any { it.isInstance(activity) }) return logDebug("App Open skipped: ${activity.javaClass.simpleName} is excluded")
                if (suppressCount.get() > 0) return logDebug("App Open skipped: suppressed (dialog/sheet showing)")
                show(activity)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        // Some devices stop the activity just before the screen is reported off: undo that "left the app"
        ContextCompat.registerReceiver(
            application,
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    val sinceLeftMs = SystemClock.elapsedRealtime() - leftAppAtMs
                    if (leftApp && startedCount == 0 && sinceLeftMs <= SCREEN_OFF_WINDOW_MS) {
                        leftApp = false
                        logDebug("Screen turned off right after the app stopped (device locked): App Open won't show on unlock")
                    }
                }
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        mainHandler.post { load() }
    }

    private fun isScreenOff(): Boolean =
        appContext?.getSystemService(PowerManager::class.java)?.isInteractive == false

    /**
     * Sets the final App Open ad unit ID after [install], e.g. once Remote Config has been fetched
     * (or has failed, with the default ID). Starts loading if [install] was told to wait.
     * An ad already loaded (or still loading) for an older ID is dropped and never shown.
     */
    @JvmStatic
    fun updateAdUnitId(adUnitId: String) {
        mainHandler.post {
            val wasWaiting = !isAdUnitIdReady
            isAdUnitIdReady = true
            if (this.adUnitId != adUnitId) {
                logDebug("App Open adUnitId changed: ${this.adUnitId} -> $adUnitId")
                this.adUnitId = adUnitId
                ad = null
            } else if (!wasWaiting) {
                return@post
            }
            if (installed) load()
        }
    }

    private fun isOnline() = appContext?.let(NetworkState::isOnline) ?: true

    private fun isExpired() = SystemClock.elapsedRealtime() - loadedAtMs > AD_EXPIRY_MS

    // Interstitial, rewarded / rewarded interstitial or splash
    private fun isOtherAdShowing() = GoogleInterAds.isShowingAd || RewardedAdLoader.isShowingAd || SplashAds.isShowingAd

    private fun isGoogleAdScreen(activity: Activity) = activity.javaClass.name.startsWith("com.google.android.")

    private fun load() {
        if (!isEnabled) return logDebug("App Open load skipped: disabled")
        if (!NextGenAdsManager.isInitialized()) {
            appContext?.let(NextGenAdsManager::initialize)
            return logDebug("App Open load skipped: SDK not initialized")
        }
        if (!isAdUnitIdReady) return logDebug("App Open load skipped: waiting for the ad unit ID (Remote Config)")
        if (loading || showing) return
        if (ad != null && !isExpired()) return
        if (!isOnline()) return logDebug("App Open load skipped: no internet")
        ad = null
        val unitId = adUnitId ?: return logDebug("App Open load skipped: install() was never called")
        loading = true
        logDebug("Requesting Google App Open ad, adUnitId=$unitId")
        val request = AdRequest.Builder(unitId).build()
        NativeAdAnalytics.logRequested(PLACEMENT, unitId)
        callback?.onAdRequested()

        NextGenAds.adsExecutor.execute {
            AppOpenAd.load(request, object : AdLoadCallback<AppOpenAd> {
                override fun onAdLoaded(ad: AppOpenAd) {
                    mainHandler.post {
                        loading = false
                        if (unitId != adUnitId) {
                            // The ID changed while this was loading: drop it and load with the new one
                            logDebug("Google App Open ad LOADED for old adUnitId=$unitId; dropped")
                            return@post load()
                        }
                        this@AppOpenAds.ad = ad
                        loadedAtMs = SystemClock.elapsedRealtime()
                        logDebug("Google App Open ad LOADED, adUnitId=$unitId")
                        NativeAdAnalytics.logLoaded(PLACEMENT, unitId)
                        callback?.onAdLoaded()
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    mainHandler.post {
                        loading = false
                        logDebug("Google App Open ad FAILED, adUnitId=$unitId, code=${adError.code}, message=${adError.message}")
                        NativeAdAnalytics.logFailed(PLACEMENT, unitId, adError.code, adError.message)
                        callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                        // The ID changed while this was loading: try again with the new one
                        if (unitId != adUnitId) load()
                    }
                }
            })
        }
    }

    private fun show(activity: Activity) {
        if (!isEnabled) return
        if (isOtherAdShowing()) return logDebug("App Open skipped: another full-screen ad is showing")
        if (!NetworkState.isOnline(activity)) return logDebug("App Open skipped: no internet")
        val loaded = ad
        if (loaded == null || isExpired()) {
            logDebug("App Open skipped: no fresh ad ready")
            ad = null
            return load()
        }
        loaded.adEventCallback = object : AppOpenAdEventCallback {
            override fun onAdShowedFullScreenContent() {
                mainHandler.post {
                    showing = true
                    isShowingAd = true
                    logDebug("App Open SHOWED")
                    NativeAdAnalytics.logShowed(PLACEMENT)
                    callback?.onAdShowed()
                }
            }

            override fun onAdPaid(value: AdValue) {
                mainHandler.post { callback?.onAdPaid(value) }
                if (onPaidEvent) PaidEventManager.trackAdRevenueMicros(value.valueMicros, value.currencyCode)
            }

            override fun onAdClicked() {
                logDebug("App Open CLICKED")
                NativeAdAnalytics.logClicked(PLACEMENT)
                mainHandler.post { callback?.onAdClicked() }
            }

            override fun onAdDismissedFullScreenContent() {
                mainHandler.post {
                    finishShowing("DISMISSED")
                    callback?.onAdDismissed()
                }
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                NativeAdAnalytics.logShowFailed(PLACEMENT, reason = fullScreenContentError.message)
                mainHandler.post {
                    finishShowing("FAILED TO SHOW: ${fullScreenContentError.message}")
                    callback?.onAdFailedToShow(fullScreenContentError.message)
                }
            }
        }
        ad = null
        showing = true
        loaded.show(activity)
    }

    private fun finishShowing(what: String) {
        logDebug("App Open $what")
        showing = false
        isShowingAd = false
        leftApp = false
        load()
    }

    private fun logDebug(message: String) {
        Log.e(TAG, message)
    }
}
