package com.ogmediaapps.nextgen.ads.banner

import android.content.Context
import android.os.Bundle
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import kotlin.math.roundToInt

internal object BannerAdRequests {
    private const val INLINE_WIDTH_TO_HEIGHT = 1.3f

    fun adSize(context: Context, type: BannerType): AdSize {
        val metrics = context.resources.displayMetrics
        val widthDp = (metrics.widthPixels / metrics.density).toInt()
        return when (type) {
            BannerType.SIMPLE -> AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
            BannerType.MEDIUM_RECTANGLE -> AdSize.MEDIUM_RECTANGLE
            BannerType.INLINE -> AdSize.getInlineAdaptiveBannerAdSize(widthDp, (inlineHeightPx(context) / metrics.density).roundToInt())
            BannerType.ADAPTIVE,
            BannerType.COLLAPSIBLE -> AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
        }
    }

    /** Inline banner slot / shimmer height and its max ad height: screen width / 1.3 */
    fun inlineHeightPx(context: Context): Int =
        (context.resources.displayMetrics.widthPixels / INLINE_WIDTH_TO_HEIGHT).roundToInt()

    fun build(adUnitId: String, type: BannerType, adSize: AdSize): BannerAdRequest {
        val builder = BannerAdRequest.Builder(adUnitId, adSize)
        if (type == BannerType.COLLAPSIBLE) {
            builder.setGoogleExtrasBundle(Bundle().apply { putString("collapsible", "bottom") })
        }
        return builder.build()
    }

}
