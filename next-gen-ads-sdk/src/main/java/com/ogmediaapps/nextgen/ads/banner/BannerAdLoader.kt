package com.ogmediaapps.nextgen.ads.banner

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.ogmediaapps.nextgen.ads.NextGenAdsManager
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.ogmediaapps.nextgen.ads.NextGenPaidEventManager
import com.ogmediaapps.nextgen.ads.R
import com.ogmediaapps.nextgen.ads.appopen.AdTouchObserverLayout
import com.ogmediaapps.nextgen.ads.moreapps.NextGenMoreAppsManager
import com.ogmediaapps.nextgen.ads.moreapps.model.MoreAppsApp
import com.ogmediaapps.nextgen.ads.moreapps.ui.MoreAppsCardBinder
import com.ogmediaapps.nextgen.ads.moreapps.ui.MoreAppsCardBinder.CardStyle
import com.ogmediaapps.nextgen.ads.nativeads.ui.NativeAdShimmerView

internal class BannerAdLoader(
    private val activity: ComponentActivity,
    private val container: ViewGroup,
    private val adUnitId: String,
    private val type: BannerType,
    private val preloadKey: String,
    private val showMoreApp: Boolean,
    private val onlyShowMoreApp: Boolean,
    private val callback: NextGenAdCallback? = null,
    private val onPaidEvent: Boolean = false,
) : DefaultLifecycleObserver {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var adView: AdView? = null
    private var keepAd = false
    private var slot: FrameLayout? = null
    private var shimmer: NativeAdShimmerView? = null
    private var isReleased = false
    private var isMoreAppsRequested = false
    private val placement = "banner_" + type.name.lowercase()

    private var slotHeightPx = 0
    private var preloadWaiter: ((BannerAd?) -> Unit)? = null

    fun load() {
        if (activity.lifecycle.currentState == Lifecycle.State.DESTROYED) return

        release(container)
        container.setTag(R.id.next_gen_ads_banner_loader, this)
        activity.lifecycle.addObserver(this)

        val adSize = adSize()
        slotHeightPx = if (type == BannerType.INLINE) BannerAdRequests.inlineHeightPx(activity) else adSize.getHeightInPixels(activity)
        if (onlyShowMoreApp) {
            slotHeightPx = moreAppsCardHeightPx()
        } else if (showMoreApp) {
            slotHeightPx = maxOf(slotHeightPx, moreAppsCardHeightPx())
        }

        val placeholder = NativeAdShimmerView(activity)
        val frame: FrameLayout = AdTouchObserverLayout(activity).apply {
            addView(placeholder, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        shimmer = placeholder
        slot = frame
        container.addView(frame, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, slotHeightPx))
        container.visibility = View.VISIBLE

        if (onlyShowMoreApp) {
            loadMoreApps()
        } else {
            loadGoogleAd(adSize)
        }
    }

    private fun loadGoogleAd(adSize: AdSize) {
        val frame = slot ?: return
        val view = AdView(activity)
        adView = view
        frame.addView(
            view,
            0,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )

        val waiter: (BannerAd?) -> Unit = { ad ->
            preloadWaiter = null
            if (ad != null) showPreloadedAd(view, ad) else if (!isReleased) requestGoogleAd(view, adSize)
        }
        preloadWaiter = waiter
        if (!BannerAdPreloader.take(preloadKey, type, waiter)) {
            preloadWaiter = null
            requestGoogleAd(view, adSize)
        }
    }

    private fun showPreloadedAd(view: AdView, ad: BannerAd) {
        keepAd = !NextGenAds.reloadPreloadAfterShow
        if (isReleased) {
            if (!keepAd) ad.destroy()
            return
        }
        trackEvents(ad)
        view.registerBannerAd(ad, activity)
        onGoogleAdLoaded()
        // The ad came from a preload (the user preloaded first): load a fresh one for the next visit
        if (NextGenAds.reloadPreloadAfterShow) NextGenAds.preloadBanner(activity.applicationContext, adUnitId, type, preloadKey = preloadKey)
    }

    private fun requestGoogleAd(view: AdView, adSize: AdSize) {
        val request = BannerAdRequests.build(adUnitId, type, adSize)

        NextGenAds.adsExecutor.execute {
            mainHandler.post {
                if (isReleased) return@post
                NativeAdAnalytics.logRequested(placement, adUnitId)
                callback?.onAdRequested()
                view.loadAd(request, object : AdLoadCallback<BannerAd> {
                    override fun onAdLoaded(ad: BannerAd) {
                        NativeAdAnalytics.logLoaded(placement, adUnitId)
                        trackEvents(ad)
                        mainHandler.post { onGoogleAdLoaded() }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        Log.e(TAG, "$type banner failed to load ($adUnitId): ${adError.code} ${adError.message}")
                        NativeAdAnalytics.logFailed(placement, adUnitId, adError.code, adError.message)
                        mainHandler.post {
                            if (!isReleased) callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                            onGoogleAdFailed()
                        }
                    }
                })
            }
        }
    }

    private fun trackEvents(ad: BannerAd) {
        ad.adEventCallback = object : BannerAdEventCallback {
            override fun onAdImpression() {
                NativeAdAnalytics.logShowed(placement)
                mainHandler.post { callback?.onAdShowed() }
            }

            override fun onAdPaid(value: AdValue) {

                mainHandler.post { callback?.onAdPaid(value) }

                if (onPaidEvent) NextGenPaidEventManager.trackAdRevenueMicros(value.valueMicros, value.currencyCode)
            }

            override fun onAdClicked() {
                NativeAdAnalytics.logClicked(placement)
                mainHandler.post { callback?.onAdClicked() }
            }
        }
    }

    private fun onGoogleAdLoaded() {
        if (isReleased) return
        Log.e(TAG, "$type banner loaded ($adUnitId)")
        removeShimmer()
        callback?.onAdLoaded()
    }

    private fun onGoogleAdFailed() {
        if (isReleased) return
        adView?.let { slot?.removeView(it) }
        adView?.destroy()
        adView = null

        if (showMoreApp) {
            loadMoreApps()
        } else {
            hideSlot()
        }
    }

    private fun loadMoreApps() {
        if (isMoreAppsRequested) return
        isMoreAppsRequested = true
        activity.lifecycleScope.launch {
            val apps = NextGenMoreAppsManager.awaitApps()
            if (isReleased) return@launch
            if (apps.isNotEmpty() && NextGenAds.isOnline()) showMoreAppsCard(apps.random()) else hideSlot()
        }
    }

    private fun showMoreAppsCard(app: MoreAppsApp) {
        val frame = slot ?: return
        val card = MoreAppsCardBinder.inflate(frame, moreAppsCardStyle(), app) {
            NativeAdAnalytics.onMoreAppsClicked()
            callback?.onMoreAppsClicked()
        }
        frame.addView(card, 0, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val cardHeightPx = moreAppsCardHeightPx()
        if (slotHeightPx != cardHeightPx) {
            slotHeightPx = cardHeightPx
            frame.layoutParams = frame.layoutParams.apply { height = cardHeightPx }
        }
        Log.e(TAG, "$type slot showing More Apps")
        removeShimmer()
        callback?.onMoreAppsShowed()
    }

    private fun removeShimmer() {
        val placeholder = shimmer ?: return
        shimmer = null
        placeholder.animate()
            .alpha(0f)
            .setDuration(SHIMMER_FADE_MS)
            .withEndAction { (placeholder.parent as? ViewGroup)?.removeView(placeholder) }
            .start()
    }

    private fun hideSlot() {
        if (isReleased) return
        destroy()
        container.visibility = View.GONE
        callback?.onAdHidden()
    }

    override fun onDestroy(owner: LifecycleOwner) = destroy()

    private fun destroy() {
        if (isReleased) return
        isReleased = true
        activity.lifecycle.removeObserver(this)
        mainHandler.removeCallbacksAndMessages(null)
        preloadWaiter?.let { BannerAdPreloader.cancel(preloadKey, type, it) }
        preloadWaiter = null
        shimmer?.animate()?.cancel()
        shimmer = null
        slot?.let { container.removeView(it) }
        slot = null
        if (keepAd) adView?.let { it.parent.let { p -> (p as? ViewGroup)?.removeView(it) } } else adView?.destroy()
        adView = null
        if (container.getTag(R.id.next_gen_ads_banner_loader) === this) {
            container.setTag(R.id.next_gen_ads_banner_loader, null)
        }
    }

    private fun moreAppsCardStyle(): CardStyle = when (type) {
        BannerType.ADAPTIVE -> CardStyle.SMALL_120
        BannerType.COLLAPSIBLE -> CardStyle.SMALL_72
        else -> CardStyle.forHeight(adSize().height)
    }

    private fun moreAppsCardHeightPx(): Int =
        (moreAppsCardStyle().heightDp * activity.resources.displayMetrics.density).toInt()

    private fun adSize(): AdSize = BannerAdRequests.adSize(activity, type)

    companion object {
        private const val SHIMMER_FADE_MS = 200L

        fun release(container: ViewGroup) {
            (container.getTag(R.id.next_gen_ads_banner_loader) as? BannerAdLoader)?.destroy()
            container.removeAllViews()
        }

        fun hide(container: ViewGroup) {
            release(container)
            container.visibility = View.GONE
        }
    }
}
