package com.ogmediaapps.nextgen.ads.banner

import android.content.Context
import android.os.Bundle
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest

internal object BannerAdRequests {
    private const val INLINE_MAX_HEIGHT_DP = 250

    fun adSize(context: Context, type: BannerType): AdSize {
        val metrics = context.resources.displayMetrics
        val widthDp = (metrics.widthPixels / metrics.density).toInt()
        return when (type) {
            BannerType.SIMPLE -> AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
            BannerType.MEDIUM_RECTANGLE -> AdSize.MEDIUM_RECTANGLE
            BannerType.INLINE -> AdSize.getInlineAdaptiveBannerAdSize(widthDp, INLINE_MAX_HEIGHT_DP)
            BannerType.ADAPTIVE,
            BannerType.COLLAPSIBLE -> AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
        }
    }

    fun build(adUnitId: String, type: BannerType, adSize: AdSize): BannerAdRequest {
        val builder = BannerAdRequest.Builder(adUnitId, adSize)
        if (type == BannerType.COLLAPSIBLE) {
            builder.setGoogleExtrasBundle(Bundle().apply { putString("collapsible", "bottom") })
        }
        return builder.build()
    }

}
