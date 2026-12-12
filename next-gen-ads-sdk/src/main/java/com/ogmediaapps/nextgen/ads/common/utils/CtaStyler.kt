package com.ogmediaapps.nextgen.ads.common.utils

import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.ogmediaapps.nextgen.ads.CtaShape
import com.ogmediaapps.nextgen.ads.R

internal object CtaStyler {

    private const val RIPPLE_ALPHA = 0x40

    fun apply(cta: TextView, shape: CtaShape) {
        val context = cta.context
        val radius = when (shape) {
            CtaShape.ROUND -> context.resources.getDimension(R.dimen.nextgen_ad_cta_round_corner_radius)
            CtaShape.SQUARE -> context.resources.getDimension(R.dimen.nextgen_ad_cta_square_corner_radius)
        }
        val fill = GradientDrawable().apply {
            setColor(ContextCompat.getColor(context, R.color.nextgen_ad_cta_background_color))
            cornerRadius = radius
        }
        // The mask bounds the ripple, so the press animation keeps the button's shape
        val mask = GradientDrawable().apply {
            setColor(0xFFFFFFFF.toInt())
            cornerRadius = radius
        }
        val rippleColor = ColorUtils.setAlphaComponent(
            ContextCompat.getColor(context, R.color.nextgen_ad_cta_textColor),
            RIPPLE_ALPHA,
        )
        cta.background = RippleDrawable(ColorStateList.valueOf(rippleColor), fill, mask)
        // The layouts' rectangular selectableItemBackground would draw square corners over a round button
        cta.foreground = null
    }
}
