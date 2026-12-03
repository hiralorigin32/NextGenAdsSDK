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

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(NextGenLanguage.wrap(newBase))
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
