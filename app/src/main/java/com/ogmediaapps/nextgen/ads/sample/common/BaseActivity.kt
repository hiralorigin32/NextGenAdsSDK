package com.ogmediaapps.nextgen.ads.sample.common

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import com.ogmediaapps.nextgen.ads.NextGenAds
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.ogmediaapps.nextgen.ads.sample.databinding.ViewHeaderBinding
import com.ogmediaapps.nextgen.ads.sample.language.NextGenLanguage
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig

open class BaseActivity : AppCompatActivity() {

    private var attachedLanguage: String? = null

    protected open val fixedLanguageCode: String? get() = null

    override fun attachBaseContext(newBase: Context) {
        attachedLanguage = NextGenLanguage.savedCode(newBase)
        val fixedCode = fixedLanguageCode
        super.attachBaseContext(if (fixedCode != null) NextGenLanguage.wrap(newBase, fixedCode) else NextGenLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = resources.configuration.layoutDirection
        NextGenLanguage.clearAppLocale()

        swipeEdgeHeight = (10 * resources.displayMetrics.density).toInt()

        logPreloadedAds("onCreate")
    }


    protected fun logPreloadedAds(event: String) = NextGenAds.logPreloadedAds("${javaClass.simpleName} $event")

    private var swipeEdgeHeight = 0
    private var blockTouch = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (ev.y >= window.decorView.height - swipeEdgeHeight) {
                blockTouch = true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (blockTouch) {
                blockTouch = false
                return true
            }
        }

        if (blockTouch) {
            return true
        }

        return super.dispatchTouchEvent(ev)
    }

    // Remote Config fullScreenHideSystemBars: hide the status bar and navigation bar (a swipe shows them briefly)
     fun applySystemBarVisibility() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (AdsConfig.fullScreenHideSystemBars) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())

            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(Color.BLACK),
                navigationBarStyle = SystemBarStyle.dark(Color.BLACK),
            )
        }
    }

    override fun onStart() {
        super.onStart()
        // The language was changed on a screen above this one.
        if (fixedLanguageCode == null && attachedLanguage != NextGenLanguage.savedCode(this)) recreate()
    }

    protected fun setupHeader(header: ViewHeaderBinding, title: Int) {
        header.tvHeaderTitle.setText(title)
        header.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    protected fun hideNavigationBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }
}
