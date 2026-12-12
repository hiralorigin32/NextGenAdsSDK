package com.ogmediaapps.nextgen.ads.sample.common

import android.content.Context
import android.os.Bundle
import com.ogmediaapps.nextgen.ads.NextGenAds
import androidx.appcompat.app.AppCompatActivity
import com.ogmediaapps.nextgen.ads.sample.databinding.ViewHeaderBinding
import com.ogmediaapps.nextgen.ads.sample.language.NextGenLanguage
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

open class BaseActivity : AppCompatActivity() {

    private val eventPrefix get() = javaClass.simpleName.removeSuffix("Activity") + "Act"

    protected fun logScreenEvent(action: String, params: Bundle = Bundle()) =
        NextGenAds.logEvent(eventPrefix + action, params)

    private var attachedLanguage: String? = null

    /**
     * Language this screen always shows, whatever the user picked or the device uses; null follows the
     * picked language. Read in attachBaseContext, before the subclass is initialised: override with a
     * getter returning a constant, not with a stored property.
     */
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

    /** Shows the header's Clear button and runs [onClear] when it is tapped. */
    protected fun setupHeaderClear(header: ViewHeaderBinding, onClear: () -> Unit) {
        header.btnClear.isVisible = true
        header.btnClear.setOnClickListener { onClear() }
    }

    protected fun hideNavigationBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }
}
