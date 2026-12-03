package com.ogmediaapps.nextgen.ads.sample.common

import android.content.Context
import android.os.Bundle
import com.ogmediaapps.nextgen.ads.NextGenAds
import androidx.appcompat.app.AppCompatActivity
import com.ogmediaapps.nextgen.ads.sample.databinding.ViewHeaderBinding
import com.ogmediaapps.nextgen.ads.sample.language.NextGenLanguage
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

open class BaseActivity : AppCompatActivity() {

    private val eventPrefix get() = javaClass.simpleName.removeSuffix("Activity") + "Act"

    protected fun logScreenEvent(action: String, params: Bundle = Bundle()) =
        NextGenAds.logEvent(eventPrefix + action, params)

    private var attachedLanguage: String? = null

    override fun attachBaseContext(newBase: Context) {
        attachedLanguage = NextGenLanguage.savedCode(newBase)
        super.attachBaseContext(NextGenLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = resources.configuration.layoutDirection
        NextGenLanguage.clearAppLocale()
    }

    override fun onStart() {
        super.onStart()
        // The language was changed on a screen above this one.
        if (attachedLanguage != NextGenLanguage.savedCode(this)) recreate()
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
