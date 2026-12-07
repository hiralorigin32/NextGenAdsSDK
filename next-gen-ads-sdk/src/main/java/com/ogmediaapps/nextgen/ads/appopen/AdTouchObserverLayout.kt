package com.ogmediaapps.nextgen.ads.appopen

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.ogmediaapps.nextgen.ads.R

internal class AdTouchObserverLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private var dividerHeight = 0
    private val dividerPaint = Paint()

    /**
     * Draws a line above the ad. Used by native ads only.
     *
     * @return the height of the line, which has to be added to a fixed height of this layout
     */
    fun showDivider(): Int {
        dividerHeight = resources.getDimensionPixelSize(R.dimen.nextgen_ad_divider_height)
        dividerPaint.color = ContextCompat.getColor(context, R.color.nextgen_ad_divider_color)
        // The padding keeps the line from covering any part of the ad
        setPadding(0, dividerHeight, 0, 0)
        setWillNotDraw(false)
        return dividerHeight
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawRect(0f, 0f, width.toFloat(), dividerHeight.toFloat(), dividerPaint)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_UP) AppOpenAds.onAdClicked()
        return super.dispatchTouchEvent(ev)
    }
}
