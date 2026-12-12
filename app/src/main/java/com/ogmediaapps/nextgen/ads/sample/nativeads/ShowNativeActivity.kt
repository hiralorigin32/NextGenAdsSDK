package com.ogmediaapps.nextgen.ads.sample.nativeads

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.nativeads.NativeStyle
import com.ogmediaapps.nextgen.ads.nativeads.NativeType
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityShowNativeBinding

class ShowNativeActivity : BaseActivity() {
    private lateinit var binding: ActivityShowNativeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityShowNativeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        logScreenEvent("Create")
        applySystemBarInsets()

        val type = nativeTypeFromIntent()
        setupHeader(binding.header, type.labelRes())

        setupHeaderClear(binding.header) {
            logScreenEvent("ClearClick")
            NextGenAds.clearPreloadedNative(AdsConfig.nativeAdUnitId(type))
            Toast.makeText(this, R.string.toast_preload_cleared, Toast.LENGTH_SHORT).show()
        }

        setupStyleButtons(type)

        // load and show native ads
        showNative(type, NativeStyle.STYLE_1) // type = NativeType.BIG, NativeType.SMALL_130, NativeType.SMALL_60

        styleButtons().forEach { (button, buttonStyle) -> button.alpha = if (buttonStyle == NativeStyle.STYLE_1) 1f else 0.4f }

        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }

    }

    private fun setupStyleButtons(type: NativeType) {
        // Only the big native ad has more than one style
        binding.styleButtons.isVisible = type == NativeType.BIG
        styleButtons().forEach { (button, style) ->
            button.setOnClickListener {
                logScreenEvent("Style${style.ordinal + 1}Click")

                // The selected style is shown solid, the others faded
                styleButtons().forEach { (button, buttonStyle) -> button.alpha = if (buttonStyle == style) 1f else 0.4f }

                showNative(type, style)
            }
        }
    }

    private fun styleButtons(): List<Pair<Button, NativeStyle>> = with(binding) {
        listOf(btnStyle1, btnStyle2, btnStyle3, btnStyle4, btnStyle5, btnStyle6).zip(NativeStyle.entries)
    }

    private fun showNative(type: NativeType, style: NativeStyle) {

        NextGenAds.showNative(this, binding.nativeContainer as ViewGroup, AdsConfig.nativeAdUnitId(type), type,
            AdsConfig.showNative,
            AdsConfig.nativeShowMoreApp,
            AdsConfig.nativeOnlyShowMoreApp,
            AdCallback("ShowNative"),
            style,
        )
    }


    private fun nativeTypeFromIntent(): NativeType {
        val name = intent.getStringExtra(EXTRA_NATIVE_TYPE)
        return NativeType.entries.firstOrNull { it.name == name } ?: NativeType.BIG
    }

    private fun NativeType.labelRes(): Int = when (this) {
        NativeType.BIG -> R.string.btn_big_native
        NativeType.SMALL_130 -> R.string.btn_small_native_130
        NativeType.SMALL_60 -> R.string.btn_small_native_60
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_NATIVE_TYPE = "extra_native_type"

        fun newIntent(context: Context, type: NativeType): Intent =
            Intent(context, ShowNativeActivity::class.java).putExtra(EXTRA_NATIVE_TYPE, type.name)
    }
}
