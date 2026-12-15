package com.ogmediaapps.nextgen.ads.nativeads.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.ogmediaapps.nextgen.ads.R

class NativeAdShimmerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val baseColor = ContextCompat.getColor(context, R.color.next_gen_ads_shimmer_base)
    private val highlightColor = ContextCompat.getColor(context, R.color.next_gen_ads_shimmer_highlight)
    private val transparentHighlight = ColorUtils.setAlphaComponent(highlightColor, 0)
    private val sweepHighlight = ColorUtils.setAlphaComponent(highlightColor, SWEEP_ALPHA)

    private val basePaint = Paint().apply { color = baseColor }
    private val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaderMatrix = Matrix()
    private var progress = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = SWEEP_DURATION_MS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            progress = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        shimmerPaint.shader = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            intArrayOf(transparentHighlight, sweepHighlight, transparentHighlight),
            floatArrayOf(0.3f, 0.5f, 0.7f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), basePaint)
        val shader = shimmerPaint.shader ?: return
        shaderMatrix.setTranslate((progress * 2f - 1f) * width, 0f)
        shader.setLocalMatrix(shaderMatrix)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), shimmerPaint)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateAnimation()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateAnimation()
    }

    private fun updateAnimation() {
        if (isAttachedToWindow && isShown) {
            if (!animator.isStarted) animator.start()
        } else {
            animator.cancel()
        }
    }

    private companion object {
        const val SWEEP_DURATION_MS = 1200L

        const val SWEEP_ALPHA = 190
    }
}
