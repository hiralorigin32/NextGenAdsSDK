package com.ogmediaapps.nextgen.ads.nativeads

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.ads.mobile.sdk.common.AdChoicesPlacement
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.ogmediaapps.nextgen.ads.NextGenPaidEventManager
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.common.utils.CtaStyler
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.ogmediaapps.nextgen.ads.R
import com.ogmediaapps.nextgen.ads.appopen.AdTouchObserverLayout
import com.ogmediaapps.nextgen.ads.moreapps.NextGenMoreAppsManager
import com.ogmediaapps.nextgen.ads.moreapps.model.MoreAppsApp
import com.ogmediaapps.nextgen.ads.moreapps.ui.MoreAppsCardBinder
import kotlinx.coroutines.launch
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader as GoogleNativeAdLoader

internal class NativeAdLoader(
    private val activity: ComponentActivity,
    private val container: ViewGroup,
    private val adUnitId: String,
    private val type: NativeType,
    private val preloadKey: String,
    private val showMoreApp: Boolean,
    private val onlyShowMoreApp: Boolean,
    private val callback: NextGenAdCallback? = null,
    private val style: NativeStyle = NativeStyle.STYLE_5,
    /** Ad height in dp; null, or below the minimum of [type] (BIG: 250), uses the default of [type]. Ignored by [NativeType.FULL_SCREEN]. */
    private val heightDp: Int? = null,
    private val onPaidEvent: Boolean = true,
) : DefaultLifecycleObserver {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var slot: View? = null
    private var nativeAd: NativeAd? = null
    private var isReleased = false
    private var isMoreAppsRequested = false
    private val placement = "native_" + type.name.lowercase()

    fun load() {
        if (activity.lifecycle.currentState == Lifecycle.State.DESTROYED) return

        release(container)
        container.setTag(R.id.next_gen_ads_native_loader, this)
        activity.lifecycle.addObserver(this)

        val root = LayoutInflater.from(activity).inflate(type.layoutRes, container, false)
        if (type == NativeType.BIG) addStyledViews(root as ViewGroup)
        val heightPx = if (type == NativeType.FULL_SCREEN) {
            ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            val dividerPx = (root as? AdTouchObserverLayout)?.showDivider() ?: 0
            val adHeightDp = heightDp?.takeIf { it >= type.minHeightDp } ?: type.heightDp
            (adHeightDp * activity.resources.displayMetrics.density).toInt() + dividerPx
        }
        container.addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx))
        container.visibility = View.VISIBLE
        slot = root

        if (onlyShowMoreApp) {
            loadMoreApps()
        } else {
            loadGoogleAd()
        }
    }

    private fun addStyledViews(root: ViewGroup) {
        val inflater = LayoutInflater.from(activity)
        // Both go above the shimmer, with the More Apps card on top
        listOf(style.layoutRes, style.moreAppsLayoutRes).forEachIndexed { index, layoutRes ->
            val view = inflater.inflate(layoutRes, root, false)
            view.visibility = View.GONE
            root.addView(view, index + 1)
        }
    }

    private var preloadWaiter: ((NativeAd?) -> Unit)? = null
    private var usedPreloadedAd = false
    private var keepAd = false

    private fun loadGoogleAd() {
        val waiter: (NativeAd?) -> Unit = { ad ->
            preloadWaiter = null
            if (ad != null) {
                usedPreloadedAd = true
                onGoogleAdLoaded(ad)
            } else if (!isReleased) {
                requestGoogleAd()
            }
        }
        preloadWaiter = waiter
        if (!NativeAdPreloader.take(preloadKey, waiter)) {
            preloadWaiter = null
            requestGoogleAd()
        }
    }

    private fun requestGoogleAd() {
        val request = NativeAdRequest.Builder(adUnitId, listOf(NativeAd.NativeAdType.NATIVE))
            // The full screen ad's close button sits at the top right, where AdChoices is by default
            .apply { if (type == NativeType.FULL_SCREEN) setAdChoicesPlacement(AdChoicesPlacement.TOP_LEFT) }
            .build()
        NativeAdAnalytics.logRequested(placement, adUnitId)
        callback?.onAdRequested()

        NextGenAds.adsExecutor.execute {
            if (isReleased) return@execute
            GoogleNativeAdLoader.load(request, object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    NativeAdAnalytics.logLoaded(placement, adUnitId)
                    mainHandler.post { onGoogleAdLoaded(nativeAd) }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e(TAG, "$type native failed to load ($adUnitId): ${adError.code} ${adError.message}")
                    NativeAdAnalytics.logFailed(placement, adUnitId, adError.code, adError.message)
                    mainHandler.post {
                        if (!isReleased) callback?.onAdFailedToLoad(adError.code.toString(), adError.message)
                        onGoogleAdFailed()
                    }
                }
            })
        }
    }

    private fun onGoogleAdLoaded(ad: NativeAd) {
        // Reuse mode: the preloaded ad stays in the preloader until cleared, so this screen must not destroy it
        keepAd = usedPreloadedAd && !NextGenAds.reloadPreloadAfterShow
        if (isReleased) {
            if (!keepAd) ad.destroy()
            return
        }
        val adView = slot?.findViewById<NativeAdView>(R.id.nextgen_native_ad_view) ?: run {
            if (!keepAd) ad.destroy()
            return
        }
        nativeAd = ad
        ad.adEventCallback = object : NativeAdEventCallback {


            override fun onAdPaid(value: AdValue) {
                mainHandler.post { callback?.onAdPaid(value) }
                if (onPaidEvent) NextGenPaidEventManager.trackAdRevenueMicros(value.valueMicros, value.currencyCode)
            }


            override fun onAdImpression() {
                NativeAdAnalytics.logShowed(placement)
                mainHandler.post { callback?.onAdShowed() }
            }

            override fun onAdClicked() {
                NativeAdAnalytics.logClicked(placement)
                mainHandler.post { callback?.onAdClicked() }
            }


        }
        bindNativeAd(adView, ad)
        Log.e(TAG, "$type native loaded ($adUnitId)")
        reveal(adView)
        callback?.onAdLoaded()
        // Only when this ad came from a preload (the user preloaded first): load a fresh one for the next visit
        if (usedPreloadedAd && NextGenAds.reloadPreloadAfterShow) NextGenAds.preloadNative(adUnitId, preloadKey = preloadKey)

    }

    private fun bindNativeAd(adView: NativeAdView, ad: NativeAd) {
        val headline = adView.findViewById<TextView>(R.id.nextgen_native_ad_headline)
        val body = adView.findViewById<TextView>(R.id.nextgen_native_ad_body)
        val cta = adView.findViewById<TextView>(R.id.nextgen_native_ad_cta)
        val icon: ImageView? = adView.findViewById(R.id.nextgen_native_ad_icon)
        val media: MediaView? = adView.findViewById(R.id.nextgen_native_ad_media)

        headline.text = ad.headline
        adView.headlineView = headline

        body.setTextOrHide(ad.body)
        adView.bodyView = body

        cta.setTextOrHide(ad.callToAction)
        CtaStyler.apply(cta, NextGenAds.ctaShape)
        adView.callToActionView = cta

        val iconDrawable = ad.icon?.drawable
        icon?.setImageDrawable(iconDrawable)
        icon?.visibility = if (iconDrawable == null) View.GONE else View.VISIBLE
        adView.iconView = icon

        adView.registerNativeAd(ad, media)
    }

    private fun TextView.setTextOrHide(value: String?) {
        text = value
        visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    private fun onGoogleAdFailed() {
        if (isReleased) return
        if (showMoreApp) loadMoreApps() else hideSlot()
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
        val card = slot?.findViewById<View>(R.id.nextgen_more_apps_card) ?: return hideSlot()
        MoreAppsCardBinder.bind(card, app) {
            NativeAdAnalytics.onMoreAppsClicked()
            callback?.onMoreAppsClicked()
        }
        Log.e(TAG, "$type native slot showing More Apps")
        reveal(card)
        callback?.onMoreAppsShowed()
    }

    private fun reveal(content: View) {
        content.visibility = View.VISIBLE
        val shimmer = slot?.findViewById<View>(R.id.nextgen_native_ad_shimmer) ?: return
        shimmer.animate()
            .alpha(0f)
            .setDuration(SHIMMER_FADE_MS)
            .withEndAction { shimmer.visibility = View.GONE }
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
        preloadWaiter?.let { NativeAdPreloader.cancel(preloadKey, it) }
        preloadWaiter = null
        slot?.let { root ->
            root.findViewById<View>(R.id.nextgen_native_ad_shimmer)?.animate()?.cancel()
            if (!keepAd) root.findViewById<NativeAdView>(R.id.nextgen_native_ad_view)?.destroy()
            container.removeView(root)
        }
        slot = null
        if (keepAd) nativeAd?.adEventCallback = null else nativeAd?.destroy()
        nativeAd = null
        if (container.getTag(R.id.next_gen_ads_native_loader) === this) {
            container.setTag(R.id.next_gen_ads_native_loader, null)
        }
    }

    companion object {
        private const val SHIMMER_FADE_MS = 200L

        fun release(container: ViewGroup) {
            (container.getTag(R.id.next_gen_ads_native_loader) as? NativeAdLoader)?.destroy()
            container.removeAllViews()
        }

        fun hide(container: ViewGroup) {
            release(container)
            container.visibility = View.GONE
        }
    }
}
